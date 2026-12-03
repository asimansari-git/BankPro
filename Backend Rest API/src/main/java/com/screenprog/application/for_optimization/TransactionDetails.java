package com.screenprog.application.for_optimization;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record TransactionDetails(Long transactionId, BigDecimal amount, BigDecimal balanceLeft, LocalDateTime transactionDate, String description) {
}
