package com.screenprog.application.security;

import com.screenprog.application.config.JsonProperties;
import com.screenprog.application.model.UserPrincipal;
import com.screenprog.application.model.Users;
import com.screenprog.application.service.JsonWebTokenService;
import com.screenprog.application.shared.RateLimiterService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RateLimiterAndJwtRevocationTest {

    @Test
    void rateLimiter_BlocksAfterMaxRequests_AndResetsCleanly() {
        RateLimiterService limiter = new RateLimiterService();
        String key = "login:admin";

        for (int i = 0; i < 5; i++) {
            assertDoesNotThrow(() -> limiter.checkLimit(key, 5, Duration.ofMinutes(15)));
        }
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> limiter.checkLimit(key, 5, Duration.ofMinutes(15)));
        assertEquals(HttpStatus.TOO_MANY_REQUESTS, ex.getStatusCode());

        limiter.reset(key);
        assertDoesNotThrow(() -> limiter.checkLimit(key, 5, Duration.ofMinutes(15)));
    }

    @Test
    void jwtToken_IsRevokedWhenTokenVersionIncrements() {
        String rawSecret = "0123456789abcdef0123456789abcdef";
        String base64Secret = Base64.getEncoder().encodeToString(rawSecret.getBytes(StandardCharsets.UTF_8));
        JsonWebTokenService jwtService = new JsonWebTokenService(new JsonProperties(base64Secret, 60_000L));

        Users user = Users.builder()
                .username("1001")
                .password("encoded")
                .roles(List.of("USER"))
                .tokenVersion(0L)
                .build();

        String token = jwtService.generateToken(user.getUsername(), user.getTokenVersion());
        assertTrue(jwtService.validateToken(token, new UserPrincipal(user)));

        user.setTokenVersion(1L);
        assertFalse(jwtService.validateToken(token, new UserPrincipal(user)));
    }
}
