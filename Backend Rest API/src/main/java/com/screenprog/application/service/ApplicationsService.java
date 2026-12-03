package com.screenprog.application.service;

import com.screenprog.application.dtos.ApplicationStatusUpdateDTO;
import com.screenprog.application.dtos.CustomerDTO;
import com.screenprog.application.email_service.EmailService;
import com.screenprog.application.model.Application;
import com.screenprog.application.model.ApplicationStatus;
import com.screenprog.application.model.Customer;
import com.screenprog.application.model.Users;
import com.screenprog.application.repo.ApplicationsRepository;
import com.screenprog.application.repo.CustomerRepository;
import com.screenprog.application.repo.UsersRepository;
import jakarta.transaction.Transactional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;

/**
 * Service class responsible for managing and processing applications in the system.
 * This class provides functionalities to update the status of applications, register
 * customers based on verified applications, and save customer credentials.
 *
 * <p>The ApplicationsService class interacts with various repositories and services
 * to perform operations related to applications and customers. It handles the
 * processing of applications in parallel for efficiency and sends notification emails
 * to customers based on the status of their applications.</p>
 *
 * <p>Annotations:</p>
 * <ul>
 *   <li>@Service: Indicates that this class is a Spring service component, which
 *   provides business logic for application management.</li>
 *   <li>@Transactional: Ensures that database operations within the methods are
 *   executed within a transaction context.</li>
 * </ul>
 *
 * <p>Fields:</p>
 * <ul>
 *   <li>emailService: The service responsible for sending emails to customers.</li>
 *   <li>applicationsRepository: Repository for accessing and managing application
 *   data.</li>
 *   <li>customerRepository: Repository for accessing and managing customer data.</li>
 *   <li>usersRepository: Repository for accessing and managing user data.</li>
 * </ul>
 *
 * <p>Constructor:</p>
 * <p>The constructor initializes the class with the required dependencies for
 * managing applications and customers. It sets up the email service and the
 * necessary repositories for data access and manipulation.</p>
 *
 * <p>Responsibilities:</p>
 * <ul>
 *   <li>Update the status of applications and perform specific actions based on
 *   the updated status.</li>
 *   <li>Register customers from verified applications and save their credentials
 *   in the database.</li>
 *   <li>Send notification emails to customers based on their application status.</li>
 *   <li>Retrieve pending applications from the repository for further processing.</li>
 * </ul>
 *
 * <p>Usage:</p>
 * <p>This service can be used by controllers or other services to handle application
 * and customer-related operations. It ensures that applications are processed
 * efficiently and customers are notified appropriately regarding their application
 * status.</p>
 *
 * @see EmailService
 * @see ApplicationsRepository
 * @see CustomerRepository
 * @see UsersRepository
 * @see Application
 * @see Customer
 */
@Service
public class ApplicationsService {


    private final EmailService emailService;
    private final ApplicationsRepository applicationsRepository;
    private final UserService userService;
    private final Logger LOGGER = LoggerFactory.getLogger(ApplicationsService.class);


    /**
     * Constructor for ApplicationsService
     * @param emailService EmailService
     * @param applicationsRepository ApplicationsRepository
     * @see EmailService
     * @see ApplicationsRepository
     * @see CustomerRepository
     * @see UsersRepository
     * */
    public ApplicationsService(EmailService emailService, ApplicationsRepository applicationsRepository, UserService userService) {
        this.emailService = emailService;
        this.applicationsRepository = applicationsRepository;
        this.userService = userService;
    }

    /**
     * Retrieves a list of pending applications from the repository.
     * The pending applications can then be further processed or analyzed by other components of the
     * application.
     * @return a list of pending Application objects
     * @see ApplicationsRepository#findAllPendingApplications
     */
    public List<Application> getPendingApplications() {
        return applicationsRepository.findAllPendingApplications();
    }

    /**
     * This method updates the status of a list of applications and performs specific actions
     * based on the updated status. It filters out applications with a status of NON_VERIFIED
     * and sends a notification email to VERIFIED and NON_VERIFIED applications indicating their status.
     * The method processes the applications in parallel for efficiency.
     * @param applications List of Application objects to be updated
     * @return List of Application objects after being saved to the repository
     * @see Application
     * @see Application#toApplicationNotVerifiedEmail
     * @see Customer#toApplicationVerifiedEmail
     * @see Executors#newVirtualThreadPerTaskExecutor
     * @see ApplicationStatus
     * @see EmailService#sendEmail
     */
    public List<Application> updateApplications(List<ApplicationStatusUpdateDTO> updates) {
        Map<Long, ApplicationStatus> statusById = updates.stream()
                .collect(Collectors.toMap(ApplicationStatusUpdateDTO::id, ApplicationStatusUpdateDTO::status, (a, b) -> b));

        List<Application> existingApps = applicationsRepository.findAllById(statusById.keySet()).stream()
                .filter(app -> app.getStatus() == ApplicationStatus.PENDING)
                .toList();

        existingApps.forEach(app -> app.setStatus(statusById.get(app.getId())));
        List<Application> savedApplications = applicationsRepository.saveAll(existingApps);

        ExecutorService executorService = Executors.newVirtualThreadPerTaskExecutor();
        savedApplications.stream()
                .filter(app -> app.getStatus() == ApplicationStatus.NON_VERIFIED)
                .map(Application::toApplicationNotVerifiedEmail)
                .forEach(emailDto -> executorService.submit(() -> {
                    try {
                        emailService.sendEmail(emailDto);
                    } catch (Exception e) {
                        LOGGER.error("Failed to send rejection email", e);
                    }
                }));

        List<Application> verifiedApplications = savedApplications.stream()
                .filter(app -> app.getStatus() == ApplicationStatus.VERIFIED)
                .toList();
        for (Application value : verifiedApplications) {
            executorService.submit(() -> {
                try {
                    var customerDTO = value.toCustomerDTO();
                    Customer customer = userService.registerCustomer(customerDTO, value.getImage());
                    emailService.sendEmail(customer.toApplicationVerifiedEmail());
                } catch (Exception e) {
                    LOGGER.error("Failed to register verified application {}", value.getId(), e);
                }
            });
        }
        executorService.shutdown();
        return savedApplications;
    }

}
