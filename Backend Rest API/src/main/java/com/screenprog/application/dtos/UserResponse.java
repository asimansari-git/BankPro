package com.screenprog.application.dtos;

import com.screenprog.application.model.Users;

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
