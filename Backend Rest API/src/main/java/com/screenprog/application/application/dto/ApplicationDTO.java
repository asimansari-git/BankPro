package com.screenprog.application.application.dto;

import com.screenprog.application.application.Application;
import com.screenprog.application.application.ApplicationStatus;
import com.screenprog.application.application.Gender;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDate;

public record ApplicationDTO(
        @NotBlank String firstName,
        @NotBlank String lastName,
        @NotBlank @Email String email,
        @NotBlank String phone,
        @NotBlank String dob,
        @NotNull Gender gender,
        @NotBlank String address,
        @NotBlank @Size(min = 8) String password)
{


    /*Converting this DTO into Application object to work store it into database*/
    public Application toApplication(PasswordEncoder passwordEncoder) {
       return new Application(null,firstName(), lastName(), email(), phone(), gender(), LocalDate.parse(dob()), address(), passwordEncoder.encode(password()), null, null, null, ApplicationStatus.PENDING);
    }
}