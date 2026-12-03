package com.screenprog.application.transaction.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record TransactionDetails(Long transactionId, BigDecimal amount, BigDecimal balanceLeft, Instant transactionDate, String description) {
}
