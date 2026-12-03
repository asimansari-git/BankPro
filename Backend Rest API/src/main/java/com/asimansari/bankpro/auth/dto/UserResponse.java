package com.asimansari.bankpro.auth.dto;

import com.asimansari.bankpro.auth.Users;

import java.util.List;

public record UserResponse(
        Long id,
        String username,
        List<String> roles
) {
    public static UserResponse from(Users user) {
        if (user == null) return null;
        return new UserResponse(user.getId(), user.getUsername(), user.getRoles());
    }
}
