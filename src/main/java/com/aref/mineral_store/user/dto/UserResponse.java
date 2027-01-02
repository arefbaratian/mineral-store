package com.aref.mineral_store.user.dto;

import com.aref.mineral_store.user.UserRole;

import java.time.Instant;

public record UserResponse(
        Long id,
        String username,
        String phoneNumber,
        String email,
        UserRole role,
        Instant createdAt
) {
}