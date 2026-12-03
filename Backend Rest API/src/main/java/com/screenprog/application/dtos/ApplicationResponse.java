package com.screenprog.application.dtos;

import com.screenprog.application.model.Application;
import com.screenprog.application.model.ApplicationStatus;
import com.screenprog.application.model.Gender;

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
