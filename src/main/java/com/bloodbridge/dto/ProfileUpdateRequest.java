package com.bloodbridge.dto;

import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Pattern;

public record ProfileUpdateRequest(
        @Size(max = 120) String fullName,
        @Pattern(regexp = "^[0-9+ -]{7,15}$") String phone,
        @Size(max = 100) String city,
        @Size(max = 100) String locality) {
}
