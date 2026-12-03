package com.screenprog.application.notification;

import java.time.Instant;

record OtpEntry(
        String otp, Instant expiresAt, int attempts
) {
}
