package com.screenprog.application.application.dto;

import com.screenprog.application.application.Application;
import com.screenprog.application.application.ApplicationStatus;
import com.screenprog.application.application.Gender;

import java.time.LocalDate;

public record ApplicationResponse(
        Long id,
        String firstName,
        String lastName,
        String email,
        String mobileNumber,
        Gender gender,
        LocalDate dob,
        String address,
        ApplicationStatus status
) {
    public static ApplicationResponse from(Application app) {
        if (app == null) return null;
        return new ApplicationResponse(
                app.getId(),
                app.getFirstName(),
                app.getLastName(),
                app.getEmail(),
                app.getMobileNumber(),
                app.getGender(),
                app.getDob(),
                app.getAddress(),
                app.getStatus()
        );
    }
}
