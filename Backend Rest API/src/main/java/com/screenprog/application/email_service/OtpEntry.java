package com.screenprog.application.email_service;

import java.time.Instant;

public record OtpEntry(
        String otp, Instant expiresAt, int attempts
) {
}
