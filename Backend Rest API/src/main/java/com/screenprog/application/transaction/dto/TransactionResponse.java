package com.screenprog.application.transaction.dto;

import com.screenprog.application.transaction.Transaction;

import java.math.BigDecimal;
import java.time.Instant;

public record TransactionResponse(
        Long transactionId,
        BigDecimal amount,
        BigDecimal balanceLeft,
        Instant transactionDate,
        String description
) {
    public static TransactionResponse from(Transaction tx) {
        if (tx == null) return null;
        return new TransactionResponse(
                tx.getTransactionId(),
                tx.getAmount(),
                tx.getBalanceLeft(),
                tx.getTransactionDate(),
                tx.getDescription()
        );
    }
}
