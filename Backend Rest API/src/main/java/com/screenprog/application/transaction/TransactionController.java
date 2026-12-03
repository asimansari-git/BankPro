package com.screenprog.application.transaction;

import com.screenprog.application.shared.RateLimiterService;
import com.screenprog.application.transaction.dto.StaffDepositWithdrawDTO;
import com.screenprog.application.transaction.dto.TransactionResponse;
import com.screenprog.application.transaction.dto.TransferDTO;
import com.screenprog.application.transaction.dto.WithdrawDTO;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;

/**
 * Exposes customer and staff financial transaction endpoints
 * while preserving {@code /user/*} and {@code /staff/*} URL paths.
 */
@RestController
public class TransactionController {

    private static final Logger LOGGER = LoggerFactory.getLogger(TransactionController.class);

    private final TransactionService transactionService;
    private final RateLimiterService rateLimiterService;

    public TransactionController(TransactionService transactionService, RateLimiterService rateLimiterService) {
        this.transactionService = transactionService;
        this.rateLimiterService = rateLimiterService;
    }

    @PreAuthorize("@securityService.ownsAccount(authentication.name, #withdrawDTO.accountNumber())")
    @PutMapping("/user/withdraw")
    public ResponseEntity<TransactionResponse> withdraw(@RequestBody @Valid WithdrawDTO withdrawDTO) {
        rateLimiterService.checkLimit("pin:" + withdrawDTO.accountNumber(), 5, Duration.ofMinutes(15));
        Transaction transaction = transactionService.withdraw(withdrawDTO);
        if (transaction == null) {
            return ResponseEntity.notFound().build();
        }
        rateLimiterService.reset("pin:" + withdrawDTO.accountNumber());
        return ResponseEntity.ok(TransactionResponse.from(transaction));
    }

    @PreAuthorize("@securityService.ownsAccount(authentication.name, #withdrawDTO.accountNumber())")
    @PostMapping("/user/deposit")
    public ResponseEntity<String> deposit(@RequestBody @Valid WithdrawDTO withdrawDTO) {
        rateLimiterService.checkLimit("pin:" + withdrawDTO.accountNumber(), 5, Duration.ofMinutes(15));
        Transaction transaction = transactionService.deposit(withdrawDTO);
        if (transaction == null) {
            return ResponseEntity.notFound().build();
        }
        rateLimiterService.reset("pin:" + withdrawDTO.accountNumber());
        return ResponseEntity.ok("Deposit Successful");
    }

    @PutMapping("/user/transfer")
    @PreAuthorize("@securityService.ownsAccount(authentication.name, #transferDTO.accountIdOfSender())")
    public ResponseEntity<String> transferAmount(@RequestBody @Valid TransferDTO transferDTO) {
        rateLimiterService.checkLimit("pin:" + transferDTO.accountIdOfSender(), 5, Duration.ofMinutes(15));
        String result = transactionService.transferAmount(transferDTO);
        if (result.startsWith("Transaction")) {
            rateLimiterService.reset("pin:" + transferDTO.accountIdOfSender());
            return ResponseEntity.ok(result);
        }
        throw new IllegalArgumentException(result);
    }

    @GetMapping("/user/transaction-history")
    @PreAuthorize("@securityService.ownsAccount(authentication.name, #accountNumber)")
    public ResponseEntity<Page<TransactionResponse>> transactions(
            @RequestParam("accountNumber") Long accountNumber,
            @PageableDefault(size = 20) Pageable pageable) {
        LOGGER.info("In transaction history");
        return ResponseEntity.ok(transactionService.getTransactionHistory(accountNumber, pageable)
                .map(TransactionResponse::from));
    }

    @PostMapping("/staff/deposit")
    public ResponseEntity<String> staffDeposit(@RequestBody @Valid StaffDepositWithdrawDTO dto) {
        Transaction transaction = transactionService.staffDeposit(dto.accountNumber(), dto.amount());
        if (transaction == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok("Deposit Successful");
    }

    @PutMapping("/staff/withdraw")
    public ResponseEntity<String> staffWithdraw(@RequestBody @Valid StaffDepositWithdrawDTO dto) {
        LOGGER.info("Inside withdraw");
        Transaction transaction = transactionService.staffWithdraw(dto.accountNumber(), dto.amount());
        if (transaction == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok("Withdrawal Successful");
    }

    @PutMapping("/staff/transfer-amount")
    public ResponseEntity<TransactionResponse> staffTransferAmount(@RequestBody @Valid TransferDTO transferDTO) {
        return ResponseEntity.ok(TransactionResponse.from(transactionService.staffTransferAmount(transferDTO)));
    }

    @GetMapping("/staff/all-transactions")
    public ResponseEntity<Page<TransactionResponse>> allTransactions(@PageableDefault(size = 20) Pageable pageable) {
        return ResponseEntity.ok(transactionService.getAllTransactions(pageable).map(TransactionResponse::from));
    }
}
