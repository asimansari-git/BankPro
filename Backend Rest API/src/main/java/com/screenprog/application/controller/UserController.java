package com.screenprog.application.controller;

import com.screenprog.application.dtos.*;
import com.screenprog.application.email_service.OtpService;
import com.screenprog.application.model.*;
import com.screenprog.application.service.CentralizedService;
import com.screenprog.application.service.UserService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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
    private final Logger LOGGER = LoggerFactory.getLogger(UserController.class);

    public UserController(UserService userService, CentralizedService service, OtpService otpService) {
        this.userService = userService;
        this.service = service;
        this.otpService = otpService;
    }

    @PostMapping("forgot-pass-email")
    public ResponseEntity<String> forgotPassEmail(@RequestBody @Valid EmailRequest emailRequest) {
        LOGGER.info("Inside forgotPassEmail");
        String response = service.verifyEmailForPassWord(emailRequest.email());

        return (response == null) ? ResponseEntity.notFound().build() : ResponseEntity.ok(response);

        // after this user will be redirected to forgot-pass-change via endpoint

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
        if (!otpService.consumeVerifiedEmail(applicationDTO.email())) {
            throw new IllegalArgumentException("Email not verified or verification expired");
        }
        String s = userService.applyCustomer(applicationDTO, image, card, signature);
        Map<String, String> response = new HashMap<>();
        response.put("message", s);
        return ResponseEntity.ok(response);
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
        Transaction transaction = userService.withdraw(withdrawDTO);
        if (transaction == null)
            return ResponseEntity.notFound().build();
        return ResponseEntity.ok(TransactionResponse.from(transaction));
    }

    /* TODO: This end-point might get suspension */
    @PreAuthorize("@securityService.ownsAccount(authentication.name, #withdrawDTO.accountNumber())")
    @PostMapping("deposit")
    public ResponseEntity<String> deposit(@RequestBody @Valid WithdrawDTO withdrawDTO) {
        Transaction transaction = userService.deposit(withdrawDTO);
        if (transaction == null)
            return ResponseEntity.notFound().build();
        return ResponseEntity.ok("Deposit Successful");
    }

    /* TODO: Test this endpoint and it's functionality o: DONE */
    /* This end-point is working well */

    @PutMapping("transfer")
    @PreAuthorize("@securityService.ownsAccount(authentication.name, #transferDTO.accountIdOfSender())")
    public ResponseEntity<String> transferAmount(@RequestBody @Valid TransferDTO transferDTO) {
        String s = userService.transferAmount(transferDTO);
        if (s.startsWith("Transaction"))
            return ResponseEntity.ok(s);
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
    public ResponseEntity<List<TransactionResponse>> transactions(@RequestParam("accountNumber") Long accountNumber) {
        LOGGER.info("In transaction history");
        return ResponseEntity.ok(userService.getTransactionHistory(accountNumber)
                .stream()
                .map(TransactionResponse::from)
                .toList());
    }

}
