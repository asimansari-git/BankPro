package com.screenprog.application.account;

import com.screenprog.application.account.dto.AccountDTO;
import com.screenprog.application.account.dto.AccountResponse;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;

import java.math.BigDecimal;
import java.net.URI;
import java.util.Optional;

/**
 * Exposes customer and staff account management endpoints
 * while preserving {@code /user/*} and {@code /staff/*} URL paths.
 */
@RestController
public class AccountController {

    private static final Logger LOGGER = LoggerFactory.getLogger(AccountController.class);

    private final AccountService accountService;

    public AccountController(AccountService accountService) {
        this.accountService = accountService;
    }

    @PreAuthorize("@securityService.ownsCustomerId(authentication.name, #accountDTO.customerId())")
    @PostMapping("/user/open-account")
    public ResponseEntity<AccountResponse> openAccount(@RequestBody @Valid AccountDTO accountDTO) {
        LOGGER.info("In openAccount");
        return ResponseEntity.ok(AccountResponse.from(accountService.openAccount(accountDTO)));
    }

    @PreAuthorize("@securityService.ownsAccount(authentication.name, #accountNumber)")
    @GetMapping("/user/check-balance")
    public ResponseEntity<String> checkBalance(@RequestParam Long accountNumber) {
        LOGGER.info("Checking balance");
        BigDecimal balance = accountService.getBalance(accountNumber);
        if (balance == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Account number is incorrect");
        }
        return ResponseEntity.ok(balance.toString());
    }

    @PostMapping("/staff/add-one-account")
    public ResponseEntity<Void> addAccount(@RequestBody @Valid AccountDTO account, UriComponentsBuilder ucb) {
        Optional<Account> accountSaved = accountService.addAccount(account);
        if (accountSaved.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        URI locationOfNewAccount = ucb.path("/staff/get-account/{id}")
                .buildAndExpand(accountSaved.get().getAccountNumber())
                .toUri();
        return ResponseEntity.created(locationOfNewAccount).build();
    }

    @GetMapping("/staff/get-account/{id}")
    public ResponseEntity<AccountResponse> getById(@PathVariable Long id) {
        Optional<AccountResponse> account = Optional.ofNullable(accountService.getAccountReadOnly(id))
                .map(AccountResponse::from);
        return account.map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @GetMapping("/staff/get-all-accounts")
    public ResponseEntity<Page<AccountResponse>> getAllAccounts(@PageableDefault(size = 20) Pageable pageable) {
        return ResponseEntity.ok(accountService.getAllAccounts(pageable).map(AccountResponse::from));
    }
}
