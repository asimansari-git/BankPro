package com.screenprog.application.dtos;

import com.screenprog.application.model.Transaction;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record TransactionResponse(
        Long transactionId,
        BigDecimal amount,
        BigDecimal balanceLeft,
        LocalDateTime transactionDate,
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
