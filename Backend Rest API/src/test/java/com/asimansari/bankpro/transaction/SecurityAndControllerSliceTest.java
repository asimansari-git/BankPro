package com.asimansari.bankpro.transaction;

import com.asimansari.bankpro.auth.JsonWebTokenService;
import com.asimansari.bankpro.auth.MyUserDetailsService;
import com.asimansari.bankpro.auth.SecurityService;
import com.asimansari.bankpro.config.JWTFilter;
import com.asimansari.bankpro.config.SecurityConfig;
import com.asimansari.bankpro.shared.GlobalExceptionHandler;
import com.asimansari.bankpro.shared.RateLimiterService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(TransactionController.class)
@Import({SecurityConfig.class, JWTFilter.class, GlobalExceptionHandler.class})
class SecurityAndControllerSliceTest {

    @Autowired
    private WebApplicationContext context;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @MockitoBean
    private TransactionService transactionService;

    @MockitoBean
    private RateLimiterService rateLimiterService;

    @MockitoBean(name = "securityService")
    private SecurityService securityService;

    @MockitoBean
    private MyUserDetailsService myUserDetailsService;

    @MockitoBean
    private JsonWebTokenService jsonWebTokenService;

    @Test
    void withdraw_RejectsUnauthenticatedUser() throws Exception {
        mockMvc.perform(put("/user/withdraw")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accountNumber\":1001,\"balance\":50,\"pin\":\"1234\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "1001", roles = "USER")
    void withdraw_Returns403ProblemDetail_WhenUserDoesNotOwnAccount() throws Exception {
        when(securityService.ownsAccount("1001", 9999L)).thenReturn(false);

        mockMvc.perform(put("/user/withdraw")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accountNumber\":9999,\"balance\":50,\"pin\":\"1234\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").value("Access denied"));
    }

    @Test
    @WithMockUser(username = "1001", roles = "USER")
    void withdraw_Returns429_WhenRateLimiterTrips() throws Exception {
        when(securityService.ownsAccount("1001", 1001L)).thenReturn(true);
        doThrow(new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Too many requests. Please try again later."))
                .when(rateLimiterService).checkLimit(eq("pin:1001"), eq(5), any(Duration.class));

        mockMvc.perform(put("/user/withdraw")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accountNumber\":1001,\"balance\":50,\"pin\":\"1234\"}"))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    @WithMockUser(username = "1001", roles = "USER")
    void staffDeposit_Returns403_ForUserRole() throws Exception {
        mockMvc.perform(post("/staff/deposit")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accountNumber\":1001,\"amount\":100}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "1001", roles = "USER")
    void withdraw_Returns400ProblemDetail_WhenValidationFails() throws Exception {
        when(securityService.ownsAccount("1001", 1001L)).thenReturn(true);

        mockMvc.perform(put("/user/withdraw")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accountNumber\":1001,\"balance\":-10,\"pin\":\"1234\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Validation failed"));
    }
}
