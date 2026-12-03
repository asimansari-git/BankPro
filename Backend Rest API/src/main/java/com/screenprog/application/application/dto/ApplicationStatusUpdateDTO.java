package com.screenprog.application.application.dto;

import com.screenprog.application.application.ApplicationStatus;
import jakarta.validation.constraints.NotNull;

public record ApplicationStatusUpdateDTO(
        @NotNull Long id,
        @NotNull ApplicationStatus status
) {
}
