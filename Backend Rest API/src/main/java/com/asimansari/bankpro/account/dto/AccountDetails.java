package com.asimansari.bankpro.account.dto;

import com.asimansari.bankpro.account.Status;

import java.math.BigDecimal;
import java.time.Instant;

public record AccountDetails(Long accountNumber, BigDecimal balance, Status status, Instant openDate) {
}
