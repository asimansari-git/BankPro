package com.screenprog.application.dtos;

import com.screenprog.application.model.Staff;

import java.util.List;

public record StaffResponse(
        Long staffId,
        String firstName,
        String lastName,
        String email,
        String phoneNumber,
        String address,
        List<String> roles
) {
    public static StaffResponse from(Staff staff) {
        if (staff == null) return null;
        return new StaffResponse(
                staff.getStaffId(),
                staff.getFirstName(),
                staff.getLastName(),
                staff.getEmail(),
                staff.getPhoneNumber(),
                staff.getAddress(),
                staff.getRoles()
        );
    }
}
