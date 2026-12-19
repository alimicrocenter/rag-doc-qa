package com.ragdocqa.backend.dto;

import com.ragdocqa.backend.model.User;

public record UserResponse(Long id, String email) {
    public static UserResponse from(User user) {  
        return new UserResponse(user.getId(), user.getEmail());
    }
}
