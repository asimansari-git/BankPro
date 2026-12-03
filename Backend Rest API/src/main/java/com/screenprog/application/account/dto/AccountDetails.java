package com.screenprog.application.account.dto;

import com.screenprog.application.account.Status;

import java.math.BigDecimal;
import java.time.Instant;

public record AccountDetails(Long accountNumber, BigDecimal balance, Status status, Instant openDate) {
}
