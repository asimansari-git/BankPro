package com.screenprog.application.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ForgotPass(
        @NotBlank @Pattern(regexp = "^\\d{6}$") String otp,
        @NotBlank @Size(min = 8) String newPass,
        @NotBlank @Email String email
) {
}
