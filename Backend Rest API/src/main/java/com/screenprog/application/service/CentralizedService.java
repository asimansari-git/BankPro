package com.screenprog.application.service;

import com.screenprog.application.config.AdminProperties;
import com.screenprog.application.dtos.*;
import com.screenprog.application.email_service.EmailService;
import com.screenprog.application.for_optimization.AccountDetails;
import com.screenprog.application.for_optimization.CustomerDetails;
import com.screenprog.application.for_optimization.TransactionDetails;
import com.screenprog.application.model.*;
import com.screenprog.application.repo.*;
import com.screenprog.application.security.BCryptEncryption;
import jakarta.annotation.PostConstruct;
import jakarta.transaction.Transactional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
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

    final private UsersRepository usersRepository;
    final private CustomerRepository customerRepository;
    final private AccountRepository accountRepository;
    final private StaffRepository staffRepository;
    final private TransactionsRepository transactionRepository;
    final private EmailService emailService;
    final private AdminProperties adminProperties;
    final private PasswordEncoder encoder;

    private final Logger LOGGER = LoggerFactory.getLogger(CentralizedService.class);

    /**
     * The constructor for this class
     * @param usersRepository The repository for users
     * @param customerRepository The repository for customers
     * @param accountRepository The repository for accounts
     * @param staffRepository The repository for staff
     * @param transactionRepository The repository for transactions
     * @param emailService The service for sending emails
     * */
    public CentralizedService(UsersRepository usersRepository, CustomerRepository customerRepository, AccountRepository accountRepository, StaffRepository staffRepository, TransactionsRepository transactionRepository, EmailService emailService, AdminProperties adminProperties, PasswordEncoder encoder) {
        this.usersRepository = usersRepository;
        this.customerRepository = customerRepository;
        this.accountRepository = accountRepository;
        this.staffRepository = staffRepository;
        this.transactionRepository = transactionRepository;
        this.emailService = emailService;
        this.adminProperties = adminProperties;
        this.encoder = encoder;
    }

    @PostConstruct
    public void createAdminIfNotExist(){
        if(!this.usersRepository.existsByUsername(adminProperties.username())){
            String encoded =  encoder.encode(adminProperties.password());
            var user = Users
                    .builder()
                    .roles(List.of("ADMIN", "STAFF", "USER"))
                    .username(adminProperties.username())
                    .password(encoded)
                    .build();
            usersRepository.save(user);
        }
    }


    /**
     * This method is used to get all the customers
     * @return {@link List<Customer>} objects
     * */
    public List<CustomerDetails> getAllCustomer() {
        return customerRepository.findCustomerDetailsForFrontend()
                .stream()
                .map(t -> new CustomerDetails(t.get(0, Long.class), t.get(1, String.class), t.get(2, String.class),
                        t.get(3, LocalDate.class), t.get(4, String.class)))
                .toList();
    }


    /**
     * This method ids used to add a new customer.
     * It converts the CustomerDTO to a Customer object,
     * saves it in the customer repository, calls register method and sends a verification email.
     * @param customerDTO {@link CustomerDTO} object containing customer details
     * @see Customer
     * @see CustomerDTO
     * @see CentralizedService#register
     * @see EmailService#sendEmail
     * @return {@link Customer} after being saved in the repository
     */
    @Transactional
    public Customer addCustomer(CustomerDTO customerDTO) {
        if (customerRepository.existsByEmail(customerDTO.email())) {
            throw new IllegalStateException("Customer email already exists");
        }
        Customer customer = customerDTO.toCustomer();
        Customer saved = customerRepository.save(customer);
        String encodedPassword = register(saved.toUser()).getPassword();
        saved.setPassword(encodedPassword);
        Customer result = customerRepository.save(saved);
        emailService.sendEmailAsync(result.toCustomerEmail());
        return result;
    }


    /**
     * @deprecated use {@link CentralizedService#register} instead
     * This method is used to register a customer
     * @param user {@link Users} object to register
     * @return {@link Users} object after being saved in the repository
     * @see BCryptEncryption
     */
    @Deprecated
    private Users registerCustomer(Users user) {
        user.setPassword(encoder.encode(user.getPassword()));
        return usersRepository.save(user);
    }

    /**
     * @return {@link List<Account>} List of all the accounts*/
    public List<AccountDetails> getAllAccounts() {
        return accountRepository.findAccountDetailsForFrontend()
                .stream().map(t -> new AccountDetails(t.get(0, Long.class), t.get(1, BigDecimal.class),
                        t.get(2, Status.class), t.get(3, Instant.class)))
                .toList();
    }

    /**
     * This method is used to add a new account.
     * It creates a new Account object using the AccountDTO,
     * saves it in the account repository and returns the saved account.
     * @param accountDto {@link AccountDTO} object containing account details
     * @return {@link Optional<Account>} object after being saved in the repository
     * @see Account
     * @see AccountDTO
     * @see AccountRepository
     * */
    @Transactional
    public Optional<Account> addAccount(AccountDTO accountDto) {
        Optional<Customer> customerOpt = customerRepository.findById(accountDto.customerId());
        if (customerOpt.isEmpty()) {
            return Optional.empty();
        }
        Customer customer = customerOpt.get();
        BigDecimal initialBalance = accountDto.balance() != null
                ? accountDto.balance().setScale(4, RoundingMode.HALF_EVEN)
                : BigDecimal.ZERO.setScale(4, RoundingMode.HALF_EVEN);
        Account account = new Account();
        account.setCustomer(customer);
        account.setBalance(initialBalance);
        account.setStatus(accountDto.status() != null ? accountDto.status() : Status.ACTIVE);
        account.setType(accountDto.type());
        account.setCard(DebitCard.issue(encoder.encode(accountDto.pin()), customer.getFirstName() + " " + customer.getLastName()));
        accountRepository.save(account);
        return Optional.of(account);
    }

    /**
     * This method is used to add a new staff member.
     * It registers the staff as a user by calling {@link CentralizedService#register},
     * and saves the staff details in the staff repository.
     * @param staff {@link Staff} object containing the staff details
     * @return {@link Staff} object after being saved in the repository
     * @see CentralizedService#register
     * @see Staff
     * @see StaffRepository
     */
    @Transactional
    public Staff addStaff(Staff staff) {
        String encodedPass = register(staff.toUser()).getPassword();
        staff.setPassword(encodedPass);
        return staffRepository.save(staff);
    }

    /**
     * This method is used to retrieve all the staff members details
     * @return {@link List<Staff>} List of Staff
     * @see Staff
     * @see StaffRepository
     * */
    public List<Staff> getAllStaff() {
        return staffRepository.findAll();
    }

    public Page<Staff> getAllStaff(Pageable pageable) {
        return staffRepository.findAll(pageable);
    }

    public Page<Account> getAllAccounts(Pageable pageable) {
        return accountRepository.findAll(pageable);
    }

    public Page<CustomerDetails> getAllCustomers(Pageable pageable) {
        return customerRepository.findCustomerDetailsPage(pageable);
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
     * It retrieves a customer by its id
     * @param id Long id of the customer
     * @return {@link Customer} object
     * @see Customer
     * @see CustomerRepository*/
    public Customer getCustomer(Long id) {
        return customerRepository.findById(id).orElse(null);
    }

    /**
     * It retrieves a staff by its id
     * @param id Long id of the staff
     * @return {@link Staff} object
     * @see Staff
     * @see StaffRepository*/
    public Staff getStaff(Long id) {
        return staffRepository.findById(id).orElse(null);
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

    /**
     * This method is used to register users for their credentials and it encodes the password
     * @param user Users object
     * @return {@link Users} object with id and encoded password
     * @see BCryptEncryption
     * */
    public Users register(Users user) {
        LOGGER.info("Inside register");
        if(user.getUsername() == null)
            throw new IllegalArgumentException("Username cannot be null");
        if(usersRepository.existsByUsername(user.getUsername()))
            throw new IllegalStateException("Username already exists");
        user.setPassword(encoder.encode(user.getPassword()));
        return usersRepository.save(user);
    }

    public void registerAdmin(AdminRegisterDTO adminRegisterDTO) throws RuntimeException {
        var user = this.register(Users.builder()
                .username(adminRegisterDTO.username())
                .password(adminRegisterDTO.password())
                .roles(List.of("USER", "STAFF", "ADMIN"))
                .build()
        );
        if (user == null) {
            throw new RuntimeException("Failed to create user");
        }

    }

    /*TODO: Change the working of this function to receive
       the current password as well and compare it with the
       current password if password does not matched then don't
       change the password just throw an error message :o DONE*/
    /*TODO: Done completed and it's working very well*/
    /**
     * This method is used to change the password of user, staff and admin.
     * It checks the current password if it matches then it encodes and changes the password
     * @param user {@link ChangePasswordDTO} object
     * @return {@link Users} object
     * @see ChangePasswordDTO
     * @see Users
     * */
    @Transactional
    public Users changePassword(ChangePasswordDTO user) {
        Users userInDB = usersRepository.findByUsername(user.username());
        if (userInDB == null)
            return null;
        if(!encoder.matches(user.currentPass(), userInDB.getPassword()))
            throw new IllegalArgumentException("Incorrect current password");
        String encodedNewPass = encoder.encode(user.newPass());
        List<String> roles = userInDB.getRoles() != null ? userInDB.getRoles() : List.of();
        if (roles.contains("ADMIN")) {
            userInDB.setPassword(encodedNewPass);
            userInDB.setTokenVersion(userInDB.getTokenVersion() + 1);
            return usersRepository.save(userInDB);
        }
        if (roles.contains("STAFF")) {
            Staff staff = staffRepository.findByEmail(userInDB.getUsername());
            if (staff == null)
                return null;
            staff.setPassword(encodedNewPass);
            staffRepository.save(staff);
            userInDB.setPassword(encodedNewPass);
            userInDB.setTokenVersion(userInDB.getTokenVersion() + 1);
            return usersRepository.save(userInDB);
        }
        if (roles.contains("USER")) {
            Customer customer = customerRepository.findById(Long.valueOf(userInDB.getUsername())).orElse(null);
            if (customer == null)
                return null;
            customer.setPassword(encodedNewPass);
            customerRepository.save(customer);
            userInDB.setPassword(encodedNewPass);
            userInDB.setTokenVersion(userInDB.getTokenVersion() + 1);
            return usersRepository.save(userInDB);
        }
        return null;
    }


    /*TODO: Move the below code to the separate service class 'Authentication service' if required*/
    @Autowired
    private AuthenticationManager authenticationManager;
    @Autowired
    private JsonWebTokenService jwtService;
    /**
     * This method is used to verify the user
     * @param user Users object
     * @return String - a jwt token
     * @see JsonWebTokenService
     * */
    public String verify(Users user) {
        Authentication authentication = authenticationManager
                .authenticate(new UsernamePasswordAuthenticationToken(user.getUsername(), user.getPassword()));
        if (!authentication.isAuthenticated()) return null;
        long tv = 0L;
        if (authentication.getPrincipal() instanceof UserPrincipal principal) {
            tv = principal.getTokenVersion();
        }
        return jwtService.generateToken(user.getUsername(), tv);
    }

    /**
     * This method is used to get the path of the user
     * @param user {@link Users} object
     * @return String of path */
    public String getPath(Users user) {
        Users byUsername = usersRepository.findByUsername(user.getUsername());
        if (byUsername == null || byUsername.getRoles() == null)
            return "User/Addaccount.html";
        if(byUsername.getRoles().contains("ADMIN"))
            return "Admin/staffCustomer.html";
        if(byUsername.getRoles().contains("STAFF"))
            return "Staff/Staffacces.html";
        return customerRepository.findById(Long.valueOf(byUsername.getUsername()))
                .filter(c -> c.getAccount() != null && !c.getAccount().isEmpty())
                .map(c -> "User/Accountdetail.html")
                .orElse("User/Addaccount.html");
    }

    /**
     * This method is used to get all the transactions
     * @return {@link List<Transaction>} of all the transactions*/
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

    /*TODO: Test this method*/
    public String verifyEmailForPassWord(String email) {
        if(customerRepository.existsByEmail(email) || staffRepository.existsByEmail(email)){
            return emailService.sendOTP(email, com.screenprog.application.email_service.OtpService.OtpPurpose.PASSWORD_RESET);
        }
        return null;
    }

    /*TODO: Test this method*/
    @Transactional
    public String changePassword(String email, String newPass) {
        String encoded = encoder.encode(newPass);
        Customer customer = customerRepository.findByEmail(email);
        if (customer != null) {
            customer.setPassword(encoded);
            Users byUsername = usersRepository.findByUsername(customer.getCustomerID().toString());
            if (byUsername != null) {
                byUsername.setPassword(encoded);
                byUsername.setTokenVersion(byUsername.getTokenVersion() + 1);
                usersRepository.save(byUsername);
            }
            customerRepository.save(customer);
            return "Password changed successfully";
        }
        Staff staff = staffRepository.findByEmail(email);
        if (staff != null) {
            staff.setPassword(encoded);
            Users byUsername = usersRepository.findByUsername(staff.getEmail());
            if (byUsername != null) {
                byUsername.setPassword(encoded);
                byUsername.setTokenVersion(byUsername.getTokenVersion() + 1);
                usersRepository.save(byUsername);
            }
            staffRepository.save(staff);
            return "Password changed successfully";
        }
        throw new IllegalArgumentException("User not found for email");
    }

    public void requireActive(Account account){
        if (account.getStatus() != Status.ACTIVE) throw new IllegalStateException("Account is not active");
    }
}
