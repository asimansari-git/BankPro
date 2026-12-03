package com.screenprog.application.controller;

import com.screenprog.application.dtos.*;
import com.screenprog.application.email_service.OtpService;
import com.screenprog.application.model.*;
import com.screenprog.application.security.RateLimiterService;
import com.screenprog.application.service.CentralizedService;
import com.screenprog.application.service.UserService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/user")
public class UserController {

    private final UserService userService;
    private final CentralizedService service;
    private final OtpService otpService;
    private final RateLimiterService rateLimiterService;
    private final Logger LOGGER = LoggerFactory.getLogger(UserController.class);

    public UserController(UserService userService, CentralizedService service, OtpService otpService, RateLimiterService rateLimiterService) {
        this.userService = userService;
        this.service = service;
        this.otpService = otpService;
        this.rateLimiterService = rateLimiterService;
    }

    @PostMapping("forgot-pass-email")
    public ResponseEntity<String> forgotPassEmail(@RequestBody @Valid EmailRequest emailRequest) {
        LOGGER.info("Inside forgotPassEmail");
        rateLimiterService.checkLimit("otp:" + emailRequest.email(), 3, java.time.Duration.ofMinutes(10));
        service.verifyEmailForPassWord(emailRequest.email());
        return ResponseEntity.ok("If an account exists for this email, an OTP has been sent.");
    }

    @PostMapping("forgot-pass-change")
    public ResponseEntity<String> forgotPassChange(@RequestBody @Valid ForgotPass forgotPass) {
        if (otpService.verifyOtp(forgotPass.email(), forgotPass.otp(), OtpService.OtpPurpose.PASSWORD_RESET)) {
            otpService.clearOtp(forgotPass.email(), OtpService.OtpPurpose.PASSWORD_RESET);
            return ResponseEntity.ok(service.changePassword(forgotPass.email(), forgotPass.newPass()));
        }
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Invalid or expired OTP");
    }

    @PostMapping("email")
    public ResponseEntity<String> email(@RequestBody @Valid EmailRequest emailRequest) {
        rateLimiterService.checkLimit("otp:" + emailRequest.email(), 3, java.time.Duration.ofMinutes(10));
        return ResponseEntity.ok(userService.email(emailRequest.email()));
    }

    @PostMapping("verify-email")
    public ResponseEntity<String> verifyOTP(@RequestBody @Valid EmailRequest emailRequest) {
        LOGGER.info("Inside verifyOTP");
        if (otpService.verifyOtp(emailRequest.email(), emailRequest.otp()))
            return ResponseEntity.ok(otpService.clearOtp(emailRequest.email()));
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Invalid OTP");
    }

    /* DONE */
    @PostMapping("register")
    public ResponseEntity<Map<String, String>> applyToBeACustomer(@Valid @ModelAttribute ApplicationDTO applicationDTO,
            @RequestParam("signature") MultipartFile signature,
            @RequestParam("image") MultipartFile image,
            @RequestParam("card") MultipartFile card) throws java.io.IOException {
        LOGGER.info("Inside method");
        validateImageUpload(signature, "signature");
        validateImageUpload(image, "image");
        validateImageUpload(card, "card");
        if (!otpService.consumeVerifiedEmail(applicationDTO.email())) {
            throw new IllegalArgumentException("Email not verified or verification expired");
        }
        String s = userService.applyCustomer(applicationDTO, image, card, signature);
        Map<String, String> response = new HashMap<>();
        response.put("message", s);
        return ResponseEntity.ok(response);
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

    @PreAuthorize("@securityService.ownsCustomerId(authentication.name, #id)")
    @GetMapping("dashboard")
    public ResponseEntity<CustomerResponse> dashboard(@RequestParam Long id) {
        LOGGER.info("We passed into dashboard endpoint");
        return userService.getCustomer(id)
                .map(CustomerResponse::from)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    /* TODO: Test this end point :o DONE */
    /* TODO: This endpoint is working well */
    @PreAuthorize("@securityService.ownsCustomerId(authentication.name, #accountDTO.customerId())")
    @PostMapping("open-account")
    public ResponseEntity<AccountResponse> openAccount(@RequestBody @Valid AccountDTO accountDTO) {
        LOGGER.info("In openAccount");
        return ResponseEntity.ok(AccountResponse.from(userService.openAccount(accountDTO)));
    }

    @PreAuthorize("@securityService.ownsAccount(authentication.name, #accountNumber)")
    @GetMapping("check-balance")
    public ResponseEntity<String> checkBalance(@RequestParam Long accountNumber) {
        LOGGER.info("Checking balance");
        BigDecimal balance = userService.getBalance(accountNumber);
        if (balance == null)
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Account number is incorrect");
        return ResponseEntity.ok(balance.toString());
    }

    /* TODO: This end-point might get suspension */
    @PreAuthorize("@securityService.ownsAccount(authentication.name, #withdrawDTO.accountNumber())")
    @PutMapping("withdraw")
    public ResponseEntity<TransactionResponse> withdraw(@RequestBody @Valid WithdrawDTO withdrawDTO) {
        rateLimiterService.checkLimit("pin:" + withdrawDTO.accountNumber(), 5, java.time.Duration.ofMinutes(15));
        Transaction transaction = userService.withdraw(withdrawDTO);
        if (transaction == null)
            return ResponseEntity.notFound().build();
        rateLimiterService.reset("pin:" + withdrawDTO.accountNumber());
        return ResponseEntity.ok(TransactionResponse.from(transaction));
    }

    /* TODO: This end-point might get suspension */
    @PreAuthorize("@securityService.ownsAccount(authentication.name, #withdrawDTO.accountNumber())")
    @PostMapping("deposit")
    public ResponseEntity<String> deposit(@RequestBody @Valid WithdrawDTO withdrawDTO) {
        rateLimiterService.checkLimit("pin:" + withdrawDTO.accountNumber(), 5, java.time.Duration.ofMinutes(15));
        Transaction transaction = userService.deposit(withdrawDTO);
        if (transaction == null)
            return ResponseEntity.notFound().build();
        rateLimiterService.reset("pin:" + withdrawDTO.accountNumber());
        return ResponseEntity.ok("Deposit Successful");
    }

    /* TODO: Test this endpoint and it's functionality o: DONE */
    /* This end-point is working well */

    @PutMapping("transfer")
    @PreAuthorize("@securityService.ownsAccount(authentication.name, #transferDTO.accountIdOfSender())")
    public ResponseEntity<String> transferAmount(@RequestBody @Valid TransferDTO transferDTO) {
        rateLimiterService.checkLimit("pin:" + transferDTO.accountIdOfSender(), 5, java.time.Duration.ofMinutes(15));
        String s = userService.transferAmount(transferDTO);
        if (s.startsWith("Transaction")) {
            rateLimiterService.reset("pin:" + transferDTO.accountIdOfSender());
            return ResponseEntity.ok(s);
        }
        throw new IllegalArgumentException(s);
    }

    /*
     * TODO: Add functionality to check whether the one who is
     * changing the password is the one who is logged in :o DONE
     */
    /* THis end-point is working well */
    @PostMapping("change-password")
    @PreAuthorize("@securityService.ownsUsername(authentication.name, #user.username)")
    public ResponseEntity<UserResponse> changePassword(@RequestBody @Valid ChangePasswordDTO user) {
        Users userWithUpdatedPassword = service.changePassword(user);
        if (userWithUpdatedPassword == null)
            return ResponseEntity.notFound().build();
        return ResponseEntity.ok(UserResponse.from(userWithUpdatedPassword));
    }

    /* TODO: Test this end point :o DONE */
    /* test passed */
    @GetMapping("transaction-history") // ?accountNumber=************
    @PreAuthorize("@securityService.ownsAccount(authentication.name, #accountNumber)")
    public ResponseEntity<Page<TransactionResponse>> transactions(
            @RequestParam("accountNumber") Long accountNumber,
            @PageableDefault(size = 20) Pageable pageable) {
        LOGGER.info("In transaction history");
        return ResponseEntity.ok(userService.getTransactionHistory(accountNumber, pageable)
                .map(TransactionResponse::from));
    }

}
