package com.screenprog.application.transaction;

import com.screenprog.application.account.Account;
import com.screenprog.application.account.AccountRepository;
import com.screenprog.application.account.AccountService;
import com.screenprog.application.transaction.dto.TransferDTO;
import com.screenprog.application.transaction.dto.WithdrawDTO;
import jakarta.transaction.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * Service handling all financial ledger mutations (deposits, withdrawals, transfers)
 * with pessimistic lock ordering, {@link BigDecimal} HALF_EVEN arithmetic,
 * minimum balance enforcement, and paginated transaction history.
 */
@Service
public class TransactionService {

    private static final BigDecimal MIN_BALANCE = BigDecimal.valueOf(100);

    private final AccountRepository accountRepository;
    private final AccountService accountService;
    private final TransactionsRepository transactionsRepository;
    private final PasswordEncoder encoder;

    public TransactionService(
            AccountRepository accountRepository,
            AccountService accountService,
            TransactionsRepository transactionsRepository,
            PasswordEncoder encoder) {
        this.accountRepository = accountRepository;
        this.accountService = accountService;
        this.transactionsRepository = transactionsRepository;
        this.encoder = encoder;
    }

    /**
     * Staff-initiated deposit without PIN verification.
     *
     * @param accountId target account number
     * @param amount positive deposit amount
     * @return recorded {@link Transaction}, or {@code null} if account not found
     */
    @Transactional
    public Transaction staffDeposit(Long accountId, BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Deposit amount must be positive");
        }
        Account account = lockAccount(accountId);
        if (account == null) {
            return null;
        }
        accountService.requireActive(account);

        account.setBalance(account.getBalance().add(amount).setScale(4, RoundingMode.HALF_EVEN));
        Transaction transaction = Transaction.builder()
                .accountId(account)
                .amount(amount.setScale(4, RoundingMode.HALF_EVEN))
                .balanceLeft(account.getBalance().setScale(4, RoundingMode.HALF_EVEN))
                .description("Deposited through bank")
                .build();
        transactionsRepository.save(transaction);
        accountRepository.save(account);
        return transaction;
    }

    /**
     * Staff-initiated withdrawal without PIN verification.
     *
     * @param accountId source account number
     * @param amount positive withdrawal amount
     * @return recorded {@link Transaction}, or {@code null} if account not found
     */
    @Transactional
    public Transaction staffWithdraw(Long accountId, BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Withdraw amount must be positive");
        }
        Account account = lockAccount(accountId);
        if (account == null) {
            return null;
        }
        accountService.requireActive(account);

        if (account.getBalance().subtract(amount).compareTo(MIN_BALANCE) < 0) {
            throw new IllegalArgumentException("Insufficient balance");
        }

        account.setBalance(account.getBalance().subtract(amount).setScale(4, RoundingMode.HALF_EVEN));
        Transaction transaction = Transaction.builder()
                .accountId(account)
                .description("Withdrawn through bank")
                .amount(amount.setScale(4, RoundingMode.HALF_EVEN))
                .balanceLeft(account.getBalance().setScale(4, RoundingMode.HALF_EVEN))
                .build();
        transactionsRepository.save(transaction);
        accountRepository.save(account);
        return transaction;
    }

    /**
     * Staff-initiated account-to-account transfer without PIN verification.
     *
     * @param transferDTO transfer details
     * @return debit-side {@link Transaction}
     */
    @Transactional
    public Transaction staffTransferAmount(TransferDTO transferDTO) {
        if (transferDTO.balance() == null || transferDTO.balance().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Balance must be positive");
        }

        Account[] locked = lockOrderedPair(transferDTO.accountIdOfSender(), transferDTO.accountIdOfReceiver());
        Account accountOfSender = locked[0];
        Account accountOfReceiver = locked[1];

        if (accountOfReceiver == null) {
            throw new IllegalArgumentException("Receiver account is incorrect");
        }
        if (accountOfSender == null) {
            throw new IllegalArgumentException("Sender account is incorrect");
        }

        accountService.requireActive(accountOfReceiver);
        accountService.requireActive(accountOfSender);

        if (accountOfSender.getBalance().subtract(transferDTO.balance()).compareTo(MIN_BALANCE) < 0) {
            throw new IllegalArgumentException("Insufficient balance");
        }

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
        return transactions.get(1);
    }

    /**
     * Customer-initiated PIN-verified deposit.
     *
     * @param withdrawDTO account, amount, and PIN
     * @return recorded {@link Transaction}, or {@code null} if account not found
     */
    @Transactional
    public Transaction deposit(WithdrawDTO withdrawDTO) {
        if (withdrawDTO.balance().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Deposit amount must be positive");
        }
        String hashedPin = accountRepository.findPinByAccountNumber(withdrawDTO.accountNumber()).orElse(null);
        if (hashedPin == null) {
            return null;
        }
        if (!encoder.matches(withdrawDTO.pin(), hashedPin)) {
            throw new IllegalArgumentException("Incorrect pin - deposit failed");
        }

        Account account = lockAccount(withdrawDTO.accountNumber());
        if (account == null) {
            return null;
        }
        accountService.requireActive(account);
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

    /**
     * Customer-initiated PIN-verified withdrawal.
     *
     * @param withdrawDTO account, amount, and PIN
     * @return recorded {@link Transaction}, or {@code null} if account not found
     */
    @Transactional
    public Transaction withdraw(WithdrawDTO withdrawDTO) {
        String hashedPin = accountRepository.findPinByAccountNumber(withdrawDTO.accountNumber()).orElse(null);
        if (hashedPin == null) {
            return null;
        }
        if (!encoder.matches(withdrawDTO.pin(), hashedPin)) {
            throw new IllegalArgumentException("Incorrect pin - withdrawal failed");
        }

        Account account = lockAccount(withdrawDTO.accountNumber());
        if (account == null) {
            return null;
        }
        accountService.requireActive(account);
        if (account.getBalance().subtract(withdrawDTO.balance()).compareTo(MIN_BALANCE) < 0) {
            throw new IllegalArgumentException("Insufficient balance");
        }

        account.setBalance(account.getBalance().subtract(withdrawDTO.balance()).setScale(4, RoundingMode.HALF_EVEN));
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

    /**
     * Customer-initiated PIN-verified transfer between two accounts.
     *
     * @param transferDTO sender, receiver, amount, and PIN
     * @return status message indicating success or failure reason
     */
    @Transactional
    public String transferAmount(TransferDTO transferDTO) {
        String hashedPin = accountRepository.findPinByAccountNumber(transferDTO.accountIdOfSender()).orElse(null);
        if (hashedPin == null) {
            return "Sender account is incorrect";
        }
        if (!encoder.matches(transferDTO.pin(), hashedPin)) {
            return "Incorrect pin - Transaction failed!";
        }

        Account[] locked = lockOrderedPair(transferDTO.accountIdOfSender(), transferDTO.accountIdOfReceiver());
        Account accountOfSender = locked[0];
        Account accountOfReceiver = locked[1];

        if (accountOfSender == null) {
            return "Sender account is incorrect";
        }
        if (accountOfReceiver == null) {
            return "Receiver account is incorrect";
        }

        accountService.requireActive(accountOfReceiver);
        accountService.requireActive(accountOfSender);

        if (accountOfSender.getBalance().subtract(transferDTO.balance()).compareTo(MIN_BALANCE) < 0) {
            return "Insufficient balance";
        }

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

    /**
     * Returns paginated transaction history for a specific account.
     *
     * @param accountNumber account number
     * @param pageable pagination parameters
     * @return page of {@link Transaction} records
     */
    public Page<Transaction> getTransactionHistory(Long accountNumber, Pageable pageable) {
        return transactionsRepository.findAllByAccountId_AccountNumber(accountNumber, pageable);
    }

    /**
     * Returns paginated ledger transactions across all accounts (staff view).
     *
     * @param pageable pagination parameters
     * @return page of {@link Transaction} records
     */
    public Page<Transaction> getAllTransactions(Pageable pageable) {
        return transactionsRepository.findAll(pageable);
    }

    private Account lockAccount(Long accountNumber) {
        return accountRepository.findByAccountNumberWithLock(accountNumber).orElse(null);
    }

    private Account[] lockOrderedPair(Long senderId, Long receiverId) {
        Account sender;
        Account receiver;
        if (senderId < receiverId) {
            sender = lockAccount(senderId);
            receiver = lockAccount(receiverId);
        } else {
            receiver = lockAccount(receiverId);
            sender = lockAccount(senderId);
        }
        return new Account[]{sender, receiver};
    }
}
