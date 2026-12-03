package com.screenprog.application.application;

import com.screenprog.application.application.dto.ApplicationDTO;
import com.screenprog.application.application.dto.ApplicationStatusUpdateDTO;
import com.screenprog.application.customer.Customer;
import com.screenprog.application.customer.CustomerRepository;
import com.screenprog.application.customer.CustomerService;
import com.screenprog.application.notification.EmailService;
import jakarta.transaction.Transactional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;

/**
 * Service managing customer KYC applications: submission, pending review queries,
 * and batch approval/rejection with asynchronous customer provisioning.
 */
@Service
public class ApplicationService {

    private static final Logger LOGGER = LoggerFactory.getLogger(ApplicationService.class);

    private final EmailService emailService;
    private final ApplicationsRepository applicationsRepository;
    private final CustomerService customerService;
    private final CustomerRepository customerRepository;
    private final PasswordEncoder encoder;

    public ApplicationService(
            EmailService emailService,
            ApplicationsRepository applicationsRepository,
            CustomerService customerService,
            CustomerRepository customerRepository,
            PasswordEncoder encoder) {
        this.emailService = emailService;
        this.applicationsRepository = applicationsRepository;
        this.customerService = customerService;
        this.customerRepository = customerRepository;
        this.encoder = encoder;
    }

    /**
     * Submits a new customer KYC application with uploaded identity documents.
     *
     * @param applicationDTO validated application payload
     * @param image profile photo bytes
     * @param verificationId identity card bytes
     * @param signatureImage signature image bytes
     * @return confirmation message
     */
    @Transactional
    public String applyCustomer(
            ApplicationDTO applicationDTO,
            MultipartFile image,
            MultipartFile verificationId,
            MultipartFile signatureImage) {
        LOGGER.info("Inside service");
        if (customerRepository.existsByEmail(applicationDTO.email())) {
            throw new IllegalStateException("Email already registered");
        }
        Application apply = applicationDTO.toApplication(encoder);
        try {
            apply.setImage(image.getBytes());
            apply.setVerificationId(verificationId.getBytes());
            apply.setSignatureImage(signatureImage.getBytes());
        } catch (IOException e) {
            throw new RuntimeException("Image conversion failed:", e);
        }
        applicationsRepository.save(apply);
        emailService.sendEmailAsync(apply.toApplicationReceivedEmailDTO());
        return "Wait for your verification";
    }

    /**
     * Retrieves all applications currently in {@link ApplicationStatus#PENDING}.
     *
     * @return list of pending {@link Application} entities
     */
    public List<Application> getPendingApplications() {
        return applicationsRepository.findAllPendingApplications();
    }

    /**
     * Updates statuses of pending applications and triggers asynchronous customer creation
     * or rejection emails.
     *
     * @param updates list of status update commands
     * @return updated {@link Application} entities
     */
    public List<Application> updateApplications(List<ApplicationStatusUpdateDTO> updates) {
        Map<Long, ApplicationStatus> statusById = updates.stream()
                .collect(Collectors.toMap(ApplicationStatusUpdateDTO::id, ApplicationStatusUpdateDTO::status, (a, b) -> b));

        List<Application> existingApps = applicationsRepository.findAllById(statusById.keySet()).stream()
                .filter(app -> app.getStatus() == ApplicationStatus.PENDING)
                .toList();

        existingApps.forEach(app -> app.setStatus(statusById.get(app.getId())));
        List<Application> savedApplications = applicationsRepository.saveAll(existingApps);

        savedApplications.stream()
                .filter(app -> app.getStatus() == ApplicationStatus.NON_VERIFIED)
                .map(Application::toApplicationNotVerifiedEmail)
                .forEach(emailService::sendEmailAsync);

        List<Application> verifiedApplications = savedApplications.stream()
                .filter(app -> app.getStatus() == ApplicationStatus.VERIFIED)
                .toList();
        ExecutorService executorService = Executors.newVirtualThreadPerTaskExecutor();
        for (Application value : verifiedApplications) {
            executorService.submit(() -> {
                try {
                    var customerDTO = value.toCustomerDTO();
                    Customer customer = customerService.registerCustomer(customerDTO, value.getImage());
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
