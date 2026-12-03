package com.screenprog.application.account.dto;

import com.screenprog.application.account.Account;
import com.screenprog.application.account.AccountType;
import com.screenprog.application.account.Status;

import java.math.BigDecimal;
import java.time.Instant;

public record AccountResponse(
        Long accountNumber,
        BigDecimal balance,
        Status status,
        AccountType type,
        Instant openDate,
        DebitCardSummary card
) {
    public static AccountResponse from(Account account) {
        if (account == null) return null;
        return new AccountResponse(
                account.getAccountNumber(),
                account.getBalance(),
                account.getStatus(),
                account.getType(),
                account.getOpenDate(),
                DebitCardSummary.from(account.getCard())
        );
    }
}
