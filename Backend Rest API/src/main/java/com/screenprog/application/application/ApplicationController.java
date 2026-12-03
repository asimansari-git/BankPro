package com.screenprog.application.application;

import com.screenprog.application.application.dto.ApplicationDTO;
import com.screenprog.application.application.dto.ApplicationResponse;
import com.screenprog.application.application.dto.ApplicationStatusUpdateDTO;
import com.screenprog.application.notification.OtpService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Exposes public customer registration and staff KYC application review endpoints
 * while preserving {@code /user/*} and {@code /staff/*} URL paths.
 */
@RestController
public class ApplicationController {

    private static final Logger LOGGER = LoggerFactory.getLogger(ApplicationController.class);

    private final ApplicationService applicationService;
    private final OtpService otpService;

    public ApplicationController(ApplicationService applicationService, OtpService otpService) {
        this.applicationService = applicationService;
        this.otpService = otpService;
    }

    @PostMapping("/user/register")
    public ResponseEntity<Map<String, String>> applyToBeACustomer(
            @Valid @ModelAttribute ApplicationDTO applicationDTO,
            @RequestParam("signature") MultipartFile signature,
            @RequestParam("image") MultipartFile image,
            @RequestParam("card") MultipartFile card) {
        LOGGER.info("Inside method");
        validateImageUpload(signature, "signature");
        validateImageUpload(image, "image");
        validateImageUpload(card, "card");
        if (!otpService.consumeVerifiedEmail(applicationDTO.email())) {
            throw new IllegalArgumentException("Email not verified or verification expired");
        }
        String message = applicationService.applyCustomer(applicationDTO, image, card, signature);
        Map<String, String> response = new HashMap<>();
        response.put("message", message);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/staff/get-pending-application")
    public ResponseEntity<List<ApplicationResponse>> getPendingApplications() {
        List<ApplicationResponse> pendingApplications = applicationService.getPendingApplications()
                .stream()
                .map(ApplicationResponse::from)
                .toList();
        return pendingApplications.isEmpty()
                ? ResponseEntity.notFound().build()
                : ResponseEntity.ok(pendingApplications);
    }

    @PostMapping("/staff/update-applications")
    public ResponseEntity<List<ApplicationResponse>> updateApplicationStatus(
            @RequestBody @Valid List<ApplicationStatusUpdateDTO> applications) {
        return ResponseEntity.ok(applicationService.updateApplications(applications)
                .stream()
                .map(ApplicationResponse::from)
                .toList());
    }

    private void validateImageUpload(MultipartFile file, String fieldName) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Missing required file: " + fieldName);
        }
        if (file.getSize() > 5 * 1024 * 1024) {
            throw new IllegalArgumentException("File too large (max 5MB): " + fieldName);
        }
        String contentType = file.getContentType();
        if (contentType == null || (!contentType.equalsIgnoreCase("image/png") && !contentType.equalsIgnoreCase("image/jpeg"))) {
            throw new IllegalArgumentException("Invalid file type for " + fieldName + " (only PNG/JPEG allowed)");
        }
    }
}
