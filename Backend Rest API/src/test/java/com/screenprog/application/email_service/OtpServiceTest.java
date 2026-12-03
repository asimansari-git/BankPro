package com.screenprog.application.email_service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class OtpServiceTest {

    @Test
    void registrationOtp_SucceedsOnce_AndMarksEmailVerified() {
        OtpService otpService = new OtpService();
        String otp = otpService.generateOtp("user@example.com", OtpService.OtpPurpose.REGISTRATION);
        assertNotNull(otp);

        assertTrue(otpService.verifyOtp("user@example.com", otp, OtpService.OtpPurpose.REGISTRATION));
        assertFalse(otpService.verifyOtp("user@example.com", otp, OtpService.OtpPurpose.REGISTRATION));
        assertTrue(otpService.consumeVerifiedEmail("user@example.com"));
        assertFalse(otpService.consumeVerifiedEmail("user@example.com"));
    }

    @Test
    void passwordResetOtp_DoesNotVerifyEmailForRegistration() {
        OtpService otpService = new OtpService();
        String resetOtp = otpService.generateOtp("user@example.com", OtpService.OtpPurpose.PASSWORD_RESET);
        assertNotNull(resetOtp);

        assertTrue(otpService.verifyOtp("user@example.com", resetOtp, OtpService.OtpPurpose.PASSWORD_RESET));
        assertFalse(otpService.consumeVerifiedEmail("user@example.com"));
    }

    @Test
    void verifyOtp_LocksOutAfterFiveWrongAttempts() {
        OtpService otpService = new OtpService();
        String otp = otpService.generateOtp("lock@example.com", OtpService.OtpPurpose.REGISTRATION);
        assertNotNull(otp);

        for (int i = 0; i < 5; i++) {
            assertFalse(otpService.verifyOtp("lock@example.com", "000000".equals(otp) ? "111111" : "000000", OtpService.OtpPurpose.REGISTRATION));
        }
        assertFalse(otpService.verifyOtp("lock@example.com", otp, OtpService.OtpPurpose.REGISTRATION));
    }
}
