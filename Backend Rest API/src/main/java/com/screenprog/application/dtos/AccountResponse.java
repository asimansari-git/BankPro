package com.screenprog.application.dtos;

import com.screenprog.application.model.Account;
import com.screenprog.application.model.AccountType;
import com.screenprog.application.model.Status;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record AccountResponse(
        Long accountNumber,
        BigDecimal balance,
        Status status,
        AccountType type,
        LocalDateTime openDate,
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
