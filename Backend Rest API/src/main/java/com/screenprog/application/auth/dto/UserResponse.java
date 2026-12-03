package com.screenprog.application.auth.dto;

import com.screenprog.application.auth.Users;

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
