package com.screenprog.application.auth;

import com.screenprog.application.auth.dto.AdminRegisterDTO;
import com.screenprog.application.auth.dto.ChangePasswordDTO;
import com.screenprog.application.auth.dto.EmailRequest;
import com.screenprog.application.auth.dto.ForgotPass;
import com.screenprog.application.auth.dto.LoginRequest;
import com.screenprog.application.auth.dto.UserResponse;
import com.screenprog.application.auth.dto.Verified;
import com.screenprog.application.notification.OtpService;
import com.screenprog.application.shared.RateLimiterService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;

/**
 * Exposes authentication, admin registration, password management, and OTP verification endpoints
 * while preserving legacy {@code /admin/*} and {@code /user/*} URL routes.
 */
@RestController
public class AuthController {

    private static final Logger LOGGER = LoggerFactory.getLogger(AuthController.class);

    private final AuthService authService;
    private final OtpService otpService;
    private final RateLimiterService rateLimiterService;

    public AuthController(AuthService authService, OtpService otpService, RateLimiterService rateLimiterService) {
        this.authService = authService;
        this.otpService = otpService;
        this.rateLimiterService = rateLimiterService;
    }

    @PostMapping("/admin/login")
    public ResponseEntity<Verified> login(@RequestBody @Valid LoginRequest loginRequest) {
        rateLimiterService.checkLimit("login:" + loginRequest.username(), 5, Duration.ofMinutes(15));
        Users user = Users.builder()
                .username(loginRequest.username())
                .password(loginRequest.password())
                .build();
        String token = authService.verify(user);
        String path = null;
        if (token != null) {
            rateLimiterService.reset("login:" + loginRequest.username());
            path = authService.getPath(user);
        }
        return ResponseEntity.ok(new Verified(token, path));
    }

    @PostMapping("/admin/register")
    public ResponseEntity<String> adminRegister(@RequestBody @Valid AdminRegisterDTO adminRegisterDTO) {
        LOGGER.info("Got into admin register");
        authService.registerAdmin(adminRegisterDTO);
        return ResponseEntity.ok("Admin Created Successfully");
    }

    @PostMapping("/user/change-password")
    @PreAuthorize("@securityService.ownsUsername(authentication.name, #user.username)")
    public ResponseEntity<UserResponse> changePassword(@RequestBody @Valid ChangePasswordDTO user) {
        Users userWithUpdatedPassword = authService.changePassword(user);
        if (userWithUpdatedPassword == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(UserResponse.from(userWithUpdatedPassword));
    }

    @PostMapping("/user/forgot-pass-email")
    public ResponseEntity<String> forgotPassEmail(@RequestBody @Valid EmailRequest emailRequest) {
        LOGGER.info("Inside forgotPassEmail");
        rateLimiterService.checkLimit("otp:" + emailRequest.email(), 3, Duration.ofMinutes(10));
        authService.verifyEmailForPassWord(emailRequest.email());
        return ResponseEntity.ok("If an account exists for this email, an OTP has been sent.");
    }

    @PostMapping("/user/forgot-pass-change")
    public ResponseEntity<String> forgotPassChange(@RequestBody @Valid ForgotPass forgotPass) {
        if (otpService.verifyOtp(forgotPass.email(), forgotPass.otp(), OtpService.OtpPurpose.PASSWORD_RESET)) {
            otpService.clearOtp(forgotPass.email(), OtpService.OtpPurpose.PASSWORD_RESET);
            return ResponseEntity.ok(authService.changePassword(forgotPass.email(), forgotPass.newPass()));
        }
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Invalid or expired OTP");
    }

    @PostMapping("/user/email")
    public ResponseEntity<String> email(@RequestBody @Valid EmailRequest emailRequest) {
        rateLimiterService.checkLimit("otp:" + emailRequest.email(), 3, Duration.ofMinutes(10));
        return ResponseEntity.ok(authService.sendRegistrationEmail(emailRequest.email()));
    }

    @PostMapping("/user/verify-email")
    public ResponseEntity<String> verifyOTP(@RequestBody @Valid EmailRequest emailRequest) {
        LOGGER.info("Inside verifyOTP");
        if (otpService.verifyOtp(emailRequest.email(), emailRequest.otp())) {
            return ResponseEntity.ok(otpService.clearOtp(emailRequest.email()));
        }
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Invalid OTP");
    }
}
