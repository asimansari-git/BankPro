package com.asimansari.bankpro.application.dto;

import com.asimansari.bankpro.application.ApplicationStatus;
import jakarta.validation.constraints.NotNull;

public record ApplicationStatusUpdateDTO(
        @NotNull Long id,
        @NotNull ApplicationStatus status
) {
}
