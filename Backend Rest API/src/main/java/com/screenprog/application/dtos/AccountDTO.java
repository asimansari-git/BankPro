package com.screenprog.application.dtos;

import com.screenprog.application.model.AccountType;
import com.screenprog.application.model.Status;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;

public record AccountDTO (
    @NotNull Long customerId,
    @PositiveOrZero BigDecimal balance,
    Status status,
    @NotNull AccountType type,
    @NotNull @Pattern(regexp = "^\\d{4}$") String pin
){}
