package com.screenprog.application.email_service;

import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

@Service
public class OtpService {

    public enum OtpPurpose {
        REGISTRATION,
        PASSWORD_RESET
    }

    private static final int MAX_ENTRIES = 10_000;
    private static final Duration OTP_TTL = Duration.ofMinutes(5);
    private static final Duration VERIFIED_TTL = Duration.ofMinutes(15);

    private final Map<OtpPurpose, ConcurrentHashMap<String, OtpEntry>> otpStores = new EnumMap<>(OtpPurpose.class);
    private final ConcurrentHashMap<String, Instant> verifiedEmails = new ConcurrentHashMap<>();
    private final SecureRandom random = new SecureRandom();

    public OtpService() {
        otpStores.put(OtpPurpose.REGISTRATION, new ConcurrentHashMap<>());
        otpStores.put(OtpPurpose.PASSWORD_RESET, new ConcurrentHashMap<>());
    }

    public String generateOtp(String email) {
        return generateOtp(email, OtpPurpose.REGISTRATION);
    }

    public String generateOtp(String email, OtpPurpose purpose) {
        if (email == null || email.isBlank() || purpose == null) return null;
        ConcurrentHashMap<String, OtpEntry> store = otpStores.get(purpose);
        evictExpiredIfOversized(store);

        AtomicReference<String> generated = new AtomicReference<>();
        store.compute(email, (key, existing) -> {
            Instant now = Instant.now();
            if (existing != null && now.isBefore(existing.expiresAt())) {
                return existing;
            }
            String otp = String.format("%06d", random.nextInt(1_000_000));
            generated.set(otp);
            return new OtpEntry(otp, now.plus(OTP_TTL), 0);
        });
        return generated.get();
    }

    public boolean verifyOtp(String email, String otp) {
        return verifyOtp(email, otp, OtpPurpose.REGISTRATION);
    }

    public boolean verifyOtp(String email, String otp, OtpPurpose purpose) {
        if (email == null || otp == null || purpose == null) return false;
        ConcurrentHashMap<String, OtpEntry> store = otpStores.get(purpose);

        AtomicBoolean matched = new AtomicBoolean(false);
        store.compute(email, (key, existing) -> {
            Instant now = Instant.now();
            if (existing == null || existing.attempts() >= 5 || now.isAfter(existing.expiresAt())) {
                return null;
            }
            if (existing.otp().equals(otp)) {
                matched.set(true);
                if (purpose == OtpPurpose.REGISTRATION) {
                    evictExpiredIfOversized(verifiedEmails);
                    verifiedEmails.put(email, now.plus(VERIFIED_TTL));
                }
                return null;
            }
            int nextAttempts = existing.attempts() + 1;
            return nextAttempts >= 5 ? null : new OtpEntry(existing.otp(), existing.expiresAt(), nextAttempts);
        });
        return matched.get();
    }

    public boolean consumeVerifiedEmail(String email) {
        if (email == null) return false;
        Instant validUntil = verifiedEmails.remove(email);
        return validUntil != null && Instant.now().isBefore(validUntil);
    }

    public String clearOtp(String email) {
        return clearOtp(email, OtpPurpose.REGISTRATION);
    }

    public String clearOtp(String email, OtpPurpose purpose) {
        if (email != null && purpose != null) {
            otpStores.get(purpose).remove(email);
        }
        return email;
    }

    private void evictExpiredIfOversized(ConcurrentHashMap<String, ?> map) {
        if (map.size() < MAX_ENTRIES) return;
        Instant now = Instant.now();
        map.entrySet().removeIf(entry -> {
            Object val = entry.getValue();
            if (val instanceof OtpEntry otpEntry) return now.isAfter(otpEntry.expiresAt());
            if (val instanceof Instant instant) return now.isAfter(instant);
            return false;
        });
    }
}
