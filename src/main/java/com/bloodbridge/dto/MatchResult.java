package com.bloodbridge.dto;

import java.time.LocalDate;
import java.util.UUID;

public record MatchResult(
        UUID donorId,
        String displayName,
        String bloodGroup,
        String city,
        String locality,
        LocalDate lastDonationDate,
        String matchReason,
        Double distanceKm) {
}
