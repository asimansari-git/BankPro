package com.screenprog.application.account;

import com.screenprog.application.account.dto.AccountDTO;
import com.screenprog.application.customer.Customer;
import com.screenprog.application.customer.CustomerRepository;
import com.screenprog.application.notification.EmailService;
import jakarta.transaction.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Optional;

/**
 * Service managing bank account creation, debit card issuance, balance inquiries,
 * and pessimistic locking / active-status enforcement for downstream ledger operations.
 */
@Service
public class AccountService {

    private final AccountRepository accountRepository;
    private final DebitCardRepository debitCardRepository;
    private final CustomerRepository customerRepository;
    private final EmailService emailService;
    private final PasswordEncoder encoder;

    public AccountService(
            AccountRepository accountRepository,
            DebitCardRepository debitCardRepository,
            CustomerRepository customerRepository,
            EmailService emailService,
            PasswordEncoder encoder) {
        this.accountRepository = accountRepository;
        this.debitCardRepository = debitCardRepository;
        this.customerRepository = customerRepository;
        this.emailService = emailService;
        this.encoder = encoder;
    }

    /**
     * Staff-initiated account creation with optional initial balance and debit card issuance.
     *
     * @param accountDto validated account creation payload
     * @return {@link Optional} containing the created {@link Account}, or empty if customer missing
     */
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
     * Customer-initiated account opening with a 2-account limit and 1-per-type rule.
     *
     * @param accountDto validated account creation payload
     * @return persisted {@link Account}
     */
    @Transactional
    public Account openAccount(AccountDTO accountDto) {
        Optional<Customer> byId = customerRepository.findByIdWithLock(accountDto.customerId());
        if (byId.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Customer not found");
        }
        Customer customer = byId.get();
        if (customer.getAccount().size() == 2) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Can't open more than 2 accounts");
        }
        if (customer.getAccount().size() == 1 && customer.getAccount().getFirst().getType().equals(accountDto.type())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Can't open more than one account of same type");
        }
        Account account = new Account();
        account.setCustomer(customer);
        account.setBalance(BigDecimal.ZERO);
        account.setStatus(Status.ACTIVE);
        account.setType(accountDto.type());
        DebitCard card = debitCardRepository.save(
                DebitCard.issue(encoder.encode(accountDto.pin()), customer.getFirstName() + " " + customer.getLastName()));
        account.setCard(card);
        Account savedAccount = accountRepository.save(account);
        customer.getAccount().add(savedAccount);
        emailService.sendEmailAsync(customer.toAccountOpenedEmailDTO());
        return savedAccount;
    }

    /**
     * Returns the current balance for an account, or {@code null} if not found.
     *
     * @param accountNumber account identifier
     * @return current balance or {@code null}
     */
    public BigDecimal getBalance(Long accountNumber) {
        return accountRepository.findById(accountNumber)
                .map(Account::getBalance)
                .orElse(null);
    }

    /**
     * Acquires a pessimistic write lock on the requested account.
     *
     * @param accountId account number
     * @return locked {@link Account}, or {@code null} if not found
     */
    public Account getAccount(Long accountId) {
        return accountRepository.findByAccountNumberWithLock(accountId).orElse(null);
    }

    /**
     * Retrieves an account without locking for read-only endpoints.
     *
     * @param accountId account number
     * @return {@link Account}, or {@code null} if not found
     */
    public Account getAccountReadOnly(Long accountId) {
        return accountRepository.findById(accountId).orElse(null);
    }

    /**
     * Returns a paginated list of all accounts.
     *
     * @param pageable pagination parameters
     * @return page of {@link Account} entities
     */
    public Page<Account> getAllAccounts(Pageable pageable) {
        return accountRepository.findAll(pageable);
    }

    /**
     * Ensures an account is in {@link Status#ACTIVE} before mutating its balance.
     *
     * @param account account to check
     */
    public void requireActive(Account account) {
        if (account.getStatus() != Status.ACTIVE) {
            throw new IllegalStateException("Account is not active");
        }
    }
}
