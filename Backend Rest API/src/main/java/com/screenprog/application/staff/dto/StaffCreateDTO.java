package com.screenprog.application.staff.dto;

import com.screenprog.application.staff.Staff;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

public record StaffCreateDTO(
        @NotBlank String firstName,
        @NotBlank String lastName,
        @NotBlank @Email String email,
        @NotBlank String phoneNumber,
        @NotBlank String address,
        @NotBlank @Size(min = 8) String password
) {
    public Staff toStaff() {
        Staff staff = new Staff();
        staff.setFirstName(firstName);
        staff.setLastName(lastName);
        staff.setEmail(email);
        staff.setPhoneNumber(phoneNumber);
        staff.setAddress(address);
        staff.setPassword(password);
        staff.setRoles(List.of("STAFF", "USER"));
        return staff;
    }
}
