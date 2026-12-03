package com.screenprog.application.email_service;


import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

@Service
public class OtpService {

    private final ConcurrentHashMap<String, OtpEntry> otpStore = new ConcurrentHashMap<>();
    private final SecureRandom random = new SecureRandom();
    private final ConcurrentHashMap<String, Instant> verifiedEmails = new ConcurrentHashMap<>();

    public String generateOtp(String email) {
        String otp = String.format("%06d", random.nextInt(1000000)); // Generate a 6-digit OTP
        Instant expireAt = Instant.now().plusSeconds(5*60);
        OtpEntry existingEntry = otpStore.get(email);
        if (existingEntry != null && Instant.now().isBefore(existingEntry.expiresAt())) return null;
        otpStore.put(email, new OtpEntry(otp, expireAt, 0));
        return otp;
    }

    public boolean verifyOtp(String email, String otp) {
        if (email == null || otp == null) return false;

        AtomicBoolean matched = new AtomicBoolean(false);
        otpStore.compute(email, (key, existing) -> {
           if(existing == null || existing.attempts() >= 5 || Instant.now().isAfter(existing.expiresAt())) return null;
           if(existing.otp().equals(otp)) {
               matched.set(true);
               verifiedEmails.put(email, Instant.now().plusSeconds(60 * 5 ));
               return null;
           }
           int nextAttempts = existing.attempts() + 1;
           return nextAttempts >= 5 ? null : new OtpEntry(existing.otp(), existing.expiresAt(), nextAttempts);
        });
        return matched.get();
    }

    public boolean consumeVerifiedEmail(String email) {
        Instant validUntil = verifiedEmails.remove(email);
        return validUntil != null && Instant.now().isBefore(validUntil);
    }
    public String clearOtp(String email) {
        otpStore.remove(email);
        return email;
    }
}
