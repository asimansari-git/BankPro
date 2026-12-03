package com.screenprog.application.dtos;


import com.screenprog.application.model.Application;
import com.screenprog.application.model.ApplicationStatus;
import com.screenprog.application.model.Gender;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

import static com.screenprog.application.security.BCryptEncryption.encoder;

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
    public Application toApplication() {
       return new Application(null,firstName(), lastName(), email(), phone(), gender(), LocalDate.parse(dob()), address(), encoder.encode(password()), null, null, null, ApplicationStatus.PENDING);
    }
}