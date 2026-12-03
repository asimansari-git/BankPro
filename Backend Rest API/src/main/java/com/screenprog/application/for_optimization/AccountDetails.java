package com.screenprog.application.for_optimization;

import com.screenprog.application.model.Status;

import java.math.BigDecimal;
import java.time.Instant;

public record AccountDetails(Long accountNumber, BigDecimal balance, Status status, Instant openDate) {
}
