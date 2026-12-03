package com.asimansari.bankpro.account.dto;

import com.asimansari.bankpro.account.Account;
import com.asimansari.bankpro.account.AccountType;
import com.asimansari.bankpro.account.Status;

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
