package com.bloodbridge.dto;

import java.util.UUID;

public record MeResponse(
        UUID id,
        String email,
        String fullName,
        String phone,
        String city,
        String locality,
        String role) {
}
