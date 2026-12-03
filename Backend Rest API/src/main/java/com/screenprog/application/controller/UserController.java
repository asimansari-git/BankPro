package com.screenprog.application.controller;

import com.screenprog.application.dtos.*;
import com.screenprog.application.notification.OtpService;
import com.screenprog.application.model.*;
import com.screenprog.application.shared.RateLimiterService;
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
    private final RateLimiterService rateLimiterService;
    private final Logger LOGGER = LoggerFactory.getLogger(UserController.class);

    public UserController(UserService userService, RateLimiterService rateLimiterService) {
        this.userService = userService;
        this.rateLimiterService = rateLimiterService;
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
