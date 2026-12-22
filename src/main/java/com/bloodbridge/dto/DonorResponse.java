package com.bloodbridge.dto;

import java.time.LocalDate;
import java.util.UUID;

public record DonorResponse(
        UUID id,
        UUID userId,
        String displayName,
        int age,
        String gender,
        String bloodGroup,
        LocalDate lastDonationDate,
        String city,
        String locality,
        boolean availability,
        boolean active,
        boolean contactConsent,
        Double latitude,
        Double longitude,
        boolean profileDetailsConsent) {
}
