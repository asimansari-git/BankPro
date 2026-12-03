package com.screenprog.application.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChangePasswordDTO(
        @NotBlank String username,
        @NotBlank String currentPass,
        @NotBlank @Size(min = 8) String newPass
) {
}
