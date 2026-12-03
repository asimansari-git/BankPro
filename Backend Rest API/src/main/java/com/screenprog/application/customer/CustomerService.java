package com.screenprog.application.customer;

import com.screenprog.application.auth.AuthService;
import com.screenprog.application.auth.Users;
import com.screenprog.application.auth.UsersRepository;
import com.screenprog.application.customer.dto.CustomerDTO;
import com.screenprog.application.customer.dto.CustomerDetails;
import com.screenprog.application.notification.EmailService;
import jakarta.transaction.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.Optional;

/**
 * Service managing customer onboarding, profile lookups, and paginated directory queries.
 */
@Service
public class CustomerService {

    private final CustomerRepository customerRepository;
    private final UsersRepository usersRepository;
    private final AuthService authService;
    private final EmailService emailService;

    public CustomerService(
            CustomerRepository customerRepository,
            UsersRepository usersRepository,
            AuthService authService,
            EmailService emailService) {
        this.customerRepository = customerRepository;
        this.usersRepository = usersRepository;
        this.authService = authService;
        this.emailService = emailService;
    }

    /**
     * Creates a new customer directly (staff-initiated), registers credentials,
     * and sends a welcome email asynchronously.
     *
     * @param customerDTO validated customer payload
     * @return persisted {@link Customer} entity
     */
    @Transactional
    public Customer addCustomer(CustomerDTO customerDTO) {
        if (customerRepository.existsByEmail(customerDTO.email())) {
            throw new IllegalStateException("Customer email already exists");
        }
        Customer customer = customerDTO.toCustomer();
        Customer saved = customerRepository.save(customer);
        String encodedPassword = authService.register(saved.toUser()).getPassword();
        saved.setPassword(encodedPassword);
        Customer result = customerRepository.save(saved);
        emailService.sendEmailAsync(result.toCustomerEmail());
        return result;
    }

    /**
     * Registers a customer from a verified KYC application without re-encoding
     * the already-hashed password.
     *
     * @param customerDTO customer details from verified application
     * @param image customer profile image bytes
     * @return persisted {@link Customer} entity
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

    /**
     * Retrieves a customer by ID without eager account fetching.
     *
     * @param id customer ID
     * @return {@link Customer}, or {@code null} if not found
     */
    public Customer getCustomer(Long id) {
        return customerRepository.findById(id).orElse(null);
    }

    /**
     * Retrieves a customer with eagerly fetched accounts and debit cards for the user dashboard.
     *
     * @param id customer ID
     * @return {@link Optional} containing the {@link Customer} if found
     */
    public Optional<Customer> getCustomerWithAccounts(Long id) {
        return customerRepository.findWithAccountsByCustomerID(id);
    }

    /**
     * Returns a paginated projection of customer summaries without N+1 queries.
     *
     * @param pageable pagination parameters
     * @return page of {@link CustomerDetails}
     */
    public Page<CustomerDetails> getAllCustomers(Pageable pageable) {
        return customerRepository.findCustomerDetailsPage(pageable);
    }
}
