package com.screenprog.application.service;

import com.screenprog.application.account.Account;
import com.screenprog.application.account.AccountRepository;
import com.screenprog.application.account.AccountService;
import com.screenprog.application.dtos.*;
import com.screenprog.application.for_optimization.TransactionDetails;
import com.screenprog.application.model.*;
import com.screenprog.application.notification.EmailService;
import com.screenprog.application.repo.*;
import jakarta.transaction.Transactional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Service class responsible for managing user, customer, account, staff, and transaction-related operations.
 * This class leverages multiple repositories to interact with the
 * underlying database and uses EmailService for sending out notifications.
 *
 * <p>
 * The Centerlized Service handles operations related to users, customers, accounts, staff, and transactions using various repositories.
 * It integrates with EmailService for notifications. The service uses Spring's @Service annotation for dependency injection,
 * ensuring seamless interaction with the database while leveraging SLF4J for logging.
 * </p>
 *
 * <p>Annotations:</p>
 * <ul>
 *     <li>@Service: Indicates that this class is a Spring service component, which provides business logic for user management.</li>
 *     <li>@Transactional: Ensures that database operations within the methods are executed within a transaction context.</li>
 *     <li>@Autowired: Injects dependencies using constructor injection.</li>
 *     <li>@Deprecated: Indicates that the method is deprecated and should not be used.</li>
 * </ul>
 *
 * <p>Fields:</p>
 * <ul>
 *     <li>usersRepository: Repository for accessing and managing user data.</li>
 *     <li>customerRepository: Repository for accessing and managing customer data.</li>
 *     <li>accountRepository: Repository for accessing and managing account data.</li>
 *     <li>staffRepository: Repository for accessing and managing staff data.</li>
 *     <li>transactionRepository: Repository for accessing and managing transaction data.</li>
 *     <li>emailService: The service responsible for sending emails to users.</li>
 *     <li>LOGGER: Logger instance for logging messages.</li>
 *     <li>encoder: The encoder used for password encryption.</li>
 *     <li>authenticationManager: Authentication manager for user authentication.</li>
 *     <li>jwtService: The service for generating JWT tokens.</li>
 * </ul>
 *
 * <p>Constructor:</p>
 * <p>The constructor initializes the class with the required dependencies for
 * managing applications and customers. It sets up the email service and the
 * necessary repositories for data access and manipulation.</p>
 *
 * <p>Responsibilities:</p>
 * <ul>
 *     <li>Register and save user credentials in the database.</li>
 *     <li>Save and retrieve staff information from the database.</li>
 *     <li>Save and retrieve customer information from the database.</li>
 *     <li>Save and retrieve account information from the database.</li>
 *     <li>Generate and retrieve transaction information from the database.</li>
 *     <li>Process account-related operations such as deposit, withdraw, and transfer.</li>
 *     <li>Save and retrieve transaction history from the database.</li>
 *     <li>Generate and return JWT tokens for user authentication, using the {@link JsonWebTokenService}.</li>
 *     <li>Send notification emails to customers informing them of their customer verification, using the {@link EmailService}.</li>
 * </ul>
 *
 * <p>Usage:</p>
 * <p>This service can be used by controllers or other services to handle user, customer,
 * account, staff, and transaction-related operations. It ensures that operations are processed
 * efficiently and users are notified appropriately regarding their operations.</p>
 *
 * @see UsersRepository
 * @see CustomerRepository
 * @see AccountRepository
 * @see StaffRepository
 * @see TransactionsRepository
 * @see EmailService
 * @see JsonWebTokenService
 * @see BCryptEncryption
 */
@Service
public class CentralizedService {

    final private AccountRepository accountRepository;
    final private AccountService accountService;
    final private TransactionsRepository transactionRepository;

    private final Logger LOGGER = LoggerFactory.getLogger(CentralizedService.class);

    public CentralizedService(AccountRepository accountRepository, AccountService accountService, TransactionsRepository transactionRepository) {
        this.accountRepository = accountRepository;
        this.accountService = accountService;
        this.transactionRepository = transactionRepository;
    }

    public Page<Transaction> getAllTransactions(Pageable pageable) {
        return transactionRepository.findAll(pageable);
    }


    /**
     * This method is used to add a new deposit transaction in the database.
     * It first retrieves the account with the given id,
     * then adds the given amount to the account balance,
     * creates a new Transaction object with the amount and balance,
     * and saves the transaction in the transaction repository.
     * @param accountId {@link Long} id to which the deposit is to be made
     * @param amount {@link Double} amount of money to be deposited
     * @return {@link Transaction} object after being saved in the repository
     * @throws IllegalArgumentException if the deposit amount is negative
     * @see Transaction
     * @see TransactionsRepository
     * @see Account
     * */
    @Transactional
    public Transaction deposit(Long accountId, BigDecimal amount) {
        if(amount == null || amount.compareTo(BigDecimal.ZERO) <= 0)
            throw new IllegalArgumentException("Deposit amount must be positive");

        Account account = getAccount(accountId);
        if(account == null)
            return null;
        requireActive(account);

        account.setBalance(account.getBalance().add(amount).setScale(4, RoundingMode.HALF_EVEN));
        Transaction transaction = Transaction.builder()
                .accountId(account)
                .amount(amount.setScale(4, RoundingMode.HALF_EVEN))
                .balanceLeft(account.getBalance().setScale(4, RoundingMode.HALF_EVEN))
                .description("Deposited through bank")
                .build();

        transactionRepository.save(transaction);
        accountRepository.save(account);

        return transaction;
    }

    /**
     * This method is used to withdraw a specified amount from an account.
     * It retrieves the account with the given accountId, checks if the balance
     * after withdrawal remains above the minimum required balance, and then
     * deducts the specified amount from the account. A transaction record is
     * created and saved in the transaction repository.
     *
     * @param accountId {@link Long} id of the account from which the withdrawal is to be made
     * @param amount {@link Double} amount of money to be withdrawn
     * @return {@link Transaction} object after being saved in the repository
     * @throws IllegalArgumentException if the withdrawal amount is greater than the available balance
     * @see Transaction
     * @see TransactionsRepository
     * @see Account
     * @see AccountRepository
     */
    @Transactional
    public Transaction withdraw(Long accountId, BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0)
            throw new IllegalArgumentException("Withdraw amount must be positive");
        Account account = getAccount(accountId);
        if(account == null) return null;
        requireActive(account);

        if(account.getBalance().subtract(amount).compareTo(BigDecimal.valueOf(100)) < 0)
            throw new IllegalArgumentException("Insufficient balance");

        account.setBalance(account.getBalance().subtract(amount).setScale(4, RoundingMode.HALF_EVEN));
        Transaction transaction = Transaction.builder()
                .accountId(account)
                .description("Withdrawn through bank")
                .amount(amount.setScale(4, RoundingMode.HALF_EVEN))
                .balanceLeft(account.getBalance().setScale(4, RoundingMode.HALF_EVEN))
                .build();
        transactionRepository.save(transaction);
        accountRepository.save(account);

        return transaction;
    }

    /**
     * It retrieves an account by its id
     * @param accountId Long id of the account
     * @return {@link Account} object
     * @see Account
     * @see AccountRepository
     */
    public Account getAccount(Long accountId) {
        return accountRepository.findByAccountNumberWithLock(accountId).orElse(null);
    }

    public Account getAccountReadOnly(Long accountId) {
        return accountRepository.findById(accountId).orElse(null);
    }


    /**
     * It transfers an amount of money from one account to another and updates the balance of both accounts.
     * Generates transaction records for both accounts.
     * @param transferDTO a TransferDTO object which contains the amount, id of sender's account and id of receiver's account.
     * @return {@link Transaction} object.
     * @see TransferDTO
     * @see Transaction
     * @see AccountRepository
     */
    @Transactional
    public Transaction transferAmount(TransferDTO transferDTO) {
        if (transferDTO.balance() ==null || transferDTO.balance().compareTo(BigDecimal.ZERO) <= 0)
            throw  new IllegalArgumentException("Balance must be positive");

        Account accountOfReceiver = null;
        Account accountOfSender = null;
        if (transferDTO.accountIdOfSender() < transferDTO.accountIdOfReceiver()) {
            accountOfSender = getAccount(transferDTO.accountIdOfSender());
            accountOfReceiver = getAccount(transferDTO.accountIdOfReceiver());
        }
        else {
            accountOfReceiver = getAccount(transferDTO.accountIdOfReceiver());
            accountOfSender = getAccount(transferDTO.accountIdOfSender());
        }

        if (accountOfReceiver == null)
            throw new IllegalArgumentException("Receiver account is incorrect");
        if (accountOfSender == null)
            throw new IllegalArgumentException("Sender account is incorrect");

        requireActive(accountOfReceiver);
        requireActive(accountOfSender);

        if (accountOfSender.getBalance().subtract(transferDTO.balance()).compareTo(BigDecimal.valueOf(100)) < 0)
            throw new IllegalArgumentException("Insufficient balance");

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
        transactionRepository.saveAll(transactions);

        return transactions.get(1);
    }

    public List<TransactionDetails> getAllTransactions() {
        return transactionRepository.findTransactionsForFrontEnd()
                .stream()
                .map(t -> new TransactionDetails(
                        t.get(0, Long.class),
                        t.get(1, BigDecimal.class),
                        t.get(2, BigDecimal.class),
                        t.get(3, Instant.class),
                        t.get(4, String.class)))
                .toList();
    }

    public void requireActive(Account account){
        accountService.requireActive(account);
    }
}
