package com.bloodbridge.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record BloodRequestResponse(
        UUID id,
        UUID requesterId,
        String patientName,
        String bloodGroup,
        int unitsRequired,
        String hospitalName,
        String hospitalAddress,
        String city,
        String locality,
        String contactPerson,
        String contactNumber,
        String urgency,
        String status,
        boolean flagged,
        LocalDate requiredDate,
        String additionalDetails,
        boolean consentGiven,
        Instant createdAt,
        Double latitude,
        Double longitude,
        int radiusKm) {
}
