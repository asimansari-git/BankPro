package com.screenprog.application.service;

import com.screenprog.application.dtos.*;
import com.screenprog.application.email_service.EmailService;
import com.screenprog.application.model.*;
import com.screenprog.application.repo.*;
import jakarta.transaction.Transactional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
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

import static com.screenprog.application.security.BCryptEncryption.encoder;

@Service
public class UserService {

    private final ApplicationsRepository applicationsRepository;
    private final AccountRepository accountRepository;
    private final EmailService emailService;
    private final CustomerRepository customerRepository;
    private final DebitCardRepository debitCardRepository;
    private final TransactionsRepository transactionsRepository;
    private final CentralizedService centralizedService;
    private final UsersRepository usersRepository;
    private final Logger LOGGER = LoggerFactory.getLogger(UserService.class);

    public UserService(ApplicationsRepository applicationsRepository, AccountRepository accountRepository, EmailService emailService, CustomerRepository customerRepository, DebitCardRepository debitCardRepository, TransactionsRepository transactionsRepository, CentralizedService centralizedService, UsersRepository usersRepository) {
        this.applicationsRepository = applicationsRepository;
        this.accountRepository = accountRepository;
        this.emailService = emailService;
        this.customerRepository = customerRepository;
        this.debitCardRepository = debitCardRepository;
        this.transactionsRepository = transactionsRepository;
        this.centralizedService = centralizedService;
        this.usersRepository = usersRepository;
    }



    @Transactional
    public String applyCustomer(ApplicationDTO applicationDTO,
                                MultipartFile image,
                                MultipartFile verificationId,
                                MultipartFile signatureImage) {
        LOGGER.info("Inside service");
        if (customerRepository.existsByEmail(applicationDTO.email())) {
            throw new IllegalStateException("Email already registered");
        }
        Application apply = applicationDTO.toApplication();
        try {
            apply.setImage(image.getBytes());
            LOGGER.info("image is converted");
            apply.setVerificationId(verificationId.getBytes());
            LOGGER.info("card is converted");
            apply.setSignatureImage(signatureImage.getBytes());
            LOGGER.info("signature is converted");
        } catch (IOException e) {
            throw new RuntimeException("Image conversion failed" +
                    ":",e);
        }
        LOGGER.info("Done, converted");
        applicationsRepository.save(apply);
        var emailDto = apply.toApplicationReceivedEmailDTO();
        ExecutorService executorService = Executors.newVirtualThreadPerTaskExecutor();
        executorService.submit(() -> {
            try {
                emailService.sendEmail(emailDto);
            } catch (Exception e) {
                LOGGER.error("Failed to send application received email", e);
            }
        });
        executorService.shutdown();
        return "Wait for your verification";

    }


    public BigDecimal getBalance(Long accountNumber) {
        return accountRepository.findById(accountNumber)
                .map(Account::getBalance)
                .orElse(null);
    }

    /*TODO: Test this function and it's working*/
    @Transactional
    public Account openAccount(AccountDTO accountDto) {
        Optional<Customer> byId = customerRepository.findByIdWithLock(accountDto.customerId());
        if (byId.isEmpty())
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Customer not found");

        Customer customer = byId.get();
        if (customer.getAccount().size() == 2)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Can't open more than 2 accounts");
        if (customer.getAccount().size() == 1 && customer.getAccount().getFirst().getType().equals(accountDto.type()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Can't open more than one account of same type");
        var account = new Account();
        account.setCustomer(customer);
        account.setBalance(BigDecimal.ZERO);
        account.setStatus(Status.ACTIVE);
        account.setType(accountDto.type());
        DebitCard card = saveDebitCard(accountDto.pin(), customer.getFirstName() + " " + customer.getLastName());
        account.setCard(card);
        Account savedAccount = accountRepository.save(account);
        customer.getAccount().add(savedAccount);
        var emailDto = customer.toAccountOpenedEmailDTO();
        ExecutorService executorService = Executors.newVirtualThreadPerTaskExecutor();
        executorService.submit(() -> {
            try {
                emailService.sendEmail(emailDto);
            } catch (Exception e) {
                LOGGER.error("Failed to send account opened email", e);
            }
        });
        executorService.shutdown();
        return savedAccount;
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

    /*TODO: Test this function and it's working*/
    @Transactional
    public DebitCard saveDebitCard(String pin, String cardHolderName){
        return debitCardRepository.save(DebitCard.issue(encoder.encode(pin), cardHolderName));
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

    public Optional<Customer> getCustomer(Long id) {
       return customerRepository.findById(id);

    }

    public String email(String email) throws IllegalArgumentException{
        if(customerRepository.existsByEmail(email))
            throw new IllegalArgumentException("Use a different email ID!\n" + email + " already exist.");
        return emailService.sendOTP(email);
    }

    /**
     * This method is used to save the customer credentials after verifying the application.
     * It takes the customerDTO and the image of the customer then it creates a customer object
     * and saves it in the database, then it creates the user credentials and saves them in the
     * database by calling the saveCredentials method.
     * @param customerDTO CustomerDTO object containing the customer details
     * @param image the image of the customer in bytes
     * @return the saved Customer object
     * @see CustomerDTO
     * @see Customer
     * @see Users
     */
    @Transactional
    public Customer registerCustomer(CustomerDTO customerDTO, byte[] image) {
        if (customerRepository.existsByEmail(customerDTO.email())) {
            throw new IllegalStateException("Customer already exists for email: " + customerDTO.email());
        }
        Customer customer = customerDTO.toCustomer();
        customer.setImage(image);
        Customer saved = customerRepository.save(customer);
        Users user = saved.toUser();
        if (usersRepository.existsByUsername(user.getUsername())) {
            throw new IllegalStateException("Credentials already exist for username: " + user.getUsername());
        }
        usersRepository.save(user);
        return saved;
    }

}
