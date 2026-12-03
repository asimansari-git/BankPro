package com.screenprog.application.dtos;

import com.screenprog.application.model.ApplicationStatus;
import jakarta.validation.constraints.NotNull;

public record ApplicationStatusUpdateDTO(
        @NotNull Long id,
        @NotNull ApplicationStatus status
) {
}
