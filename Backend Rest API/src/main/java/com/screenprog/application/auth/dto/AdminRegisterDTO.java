package com.screenprog.application.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.validation.annotation.Validated;

@Validated
public record AdminRegisterDTO(
        @NotBlank String username,
        @NotBlank @Size(min=12) String password
) {
}