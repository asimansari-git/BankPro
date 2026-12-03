package com.screenprog.application.service;

import com.screenprog.application.account.Account;
import com.screenprog.application.account.AccountRepository;
import com.screenprog.application.dtos.*;
import com.screenprog.application.notification.EmailService;
import com.screenprog.application.model.*;
import com.screenprog.application.repo.*;
import jakarta.transaction.Transactional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Service
public class UserService {

    private final AccountRepository accountRepository;
    private final TransactionsRepository transactionsRepository;
    private final CentralizedService centralizedService;
    private final PasswordEncoder encoder;
    private final Logger LOGGER = LoggerFactory.getLogger(UserService.class);

    public UserService(AccountRepository accountRepository, TransactionsRepository transactionsRepository, CentralizedService centralizedService, PasswordEncoder encoder) {
        this.accountRepository = accountRepository;
        this.transactionsRepository = transactionsRepository;
        this.centralizedService = centralizedService;
        this.encoder = encoder;
    }

    /*TODO: Test this end point and it's new functionality of working with pin*/
    @Transactional
    public String transferAmount(TransferDTO transferDTO) {
        String hashedPin = accountRepository.findPinByAccountNumber(transferDTO.accountIdOfSender()).orElse(null);
        if(hashedPin == null) return "Sender account is incorrect";
        if(!encoder.matches(transferDTO.pin(), hashedPin))
            return "Incorrect pin - Transaction failed!";

        Account accountOfReceiver = null;
        Account accountOfSender = null;

        if (transferDTO.accountIdOfReceiver() < transferDTO.accountIdOfSender()){
            accountOfReceiver = getAccount(transferDTO.accountIdOfReceiver());
            accountOfSender = getAccount(transferDTO.accountIdOfSender());
        }
        else {
            accountOfSender = getAccount(transferDTO.accountIdOfSender());
            accountOfReceiver = getAccount(transferDTO.accountIdOfReceiver());
        }

        if (accountOfSender == null)
            return "Sender account is incorrect";
        if (accountOfReceiver == null)
            return "Receiver account is incorrect";

        centralizedService.requireActive(accountOfReceiver);
        centralizedService.requireActive(accountOfSender);

        if (accountOfSender.getBalance().subtract(transferDTO.balance()).compareTo(BigDecimal.valueOf(100)) < 0)
            return "Insufficient balance";

        accountOfReceiver.setBalance(accountOfReceiver.getBalance().add(transferDTO.balance()).setScale(4, RoundingMode.HALF_EVEN));
        accountOfSender.setBalance(accountOfSender.getBalance().subtract(transferDTO.balance()).setScale(4, RoundingMode.HALF_EVEN));

        List<Transaction> transactions = new ArrayList<>(List.of(
                Transaction.builder()
                        .accountId(accountOfReceiver)
                        .description("Deposited by " + transferDTO.accountIdOfSender())
                        .amount(transferDTO.balance().setScale(4, RoundingMode.HALF_EVEN))
                        .balanceLeft(accountOfReceiver.getBalance().setScale(4, RoundingMode.HALF_EVEN))
                        .build(),
                Transaction.builder()
                        .accountId(accountOfSender)
                        .description("Transferred to " + transferDTO.accountIdOfReceiver())
                        .amount(transferDTO.balance().setScale(4, RoundingMode.HALF_EVEN))
                        .balanceLeft(accountOfSender.getBalance().setScale(4, RoundingMode.HALF_EVEN))
                        .build()));
        transactionsRepository.saveAll(transactions);
        accountRepository.saveAll(List.of(accountOfReceiver, accountOfSender));
        return "Transaction Successful";
    }

    private Account getAccount(Long accountNumber) {
        return accountRepository.findByAccountNumberWithLock(accountNumber).orElse(null);
    }

    /*TODO: Test this function it requires pin*/
    @Transactional
    public Transaction withdraw(WithdrawDTO withdrawDTO) {
        String hashedPin = accountRepository.findPinByAccountNumber(withdrawDTO.accountNumber()).orElse(null);
        if (hashedPin == null)
            return null;
        if (!encoder.matches(withdrawDTO.pin(), hashedPin))
            throw new IllegalArgumentException("Incorrect pin - withdrawal failed");

        Account account = getAccount(withdrawDTO.accountNumber());
        if(account == null)
            return null;
        centralizedService.requireActive(account);
        if(account.getBalance().subtract(withdrawDTO.balance()).compareTo(BigDecimal.valueOf(100)) < 0)
            throw new IllegalArgumentException("Insufficient balance");

        account.setBalance(account.getBalance().subtract( withdrawDTO.balance()).setScale(4, RoundingMode.HALF_EVEN));
        Transaction transaction = Transaction.builder()
                .accountId(account)
                .amount(withdrawDTO.balance().setScale(4, RoundingMode.HALF_EVEN))
                .balanceLeft(account.getBalance().setScale(4, RoundingMode.HALF_EVEN))
                .description("Withdrawn by user")
                .build();
        transactionsRepository.save(transaction);
        accountRepository.save(account);

        return transaction;
    }

    /*TODO: Test this function*/
    @Transactional
    public Transaction deposit(WithdrawDTO withdrawDTO) {
        if(withdrawDTO.balance().compareTo(BigDecimal.ZERO) <= 0)
            throw new IllegalArgumentException("Deposit amount must be positive");
        String hashedPin = accountRepository.findPinByAccountNumber(withdrawDTO.accountNumber()).orElse(null);
        if (hashedPin == null)
            return null;
        if (!encoder.matches(withdrawDTO.pin(), hashedPin))
            throw new IllegalArgumentException("Incorrect pin - deposit failed");

        Account account = getAccount(withdrawDTO.accountNumber());
        if(account == null)
            return null;
        centralizedService.requireActive(account);
        account.setBalance(account.getBalance().add(withdrawDTO.balance()).setScale(4, RoundingMode.HALF_EVEN));
        Transaction transaction = Transaction.builder()
                .accountId(account)
                .description("Deposited by user")
                .amount(withdrawDTO.balance().setScale(4, RoundingMode.HALF_EVEN))
                .balanceLeft(account.getBalance().setScale(4, RoundingMode.HALF_EVEN))
                .build();

        transactionsRepository.save(transaction);
        accountRepository.save(account);

        return transaction;
    }

    /*TODO: Test this function*/
    public List<Transaction> getTransactionHistory(Long accountNumber) {
        return transactionsRepository.findAllByAccountId_AccountNumber(accountNumber);
    }

    public Page<Transaction> getTransactionHistory(Long accountNumber, Pageable pageable) {
        return transactionsRepository.findAllByAccountId_AccountNumber(accountNumber, pageable);
    }

}
