package com.bloodbridge.dto;

import java.time.LocalDate;
import java.util.UUID;

public record PublicUrgentRequestResponse(
        UUID id,
        String bloodGroup,
        String city,
        String locality,
        String hospitalName,
        int unitsRequired,
        String urgency,
        LocalDate requiredDate,
        String status) {
}
