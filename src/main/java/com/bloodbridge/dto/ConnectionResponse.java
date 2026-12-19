package com.bloodbridge.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record ConnectionResponse(
        UUID id,
        UUID requestId,
        UUID donorId,
        String status,
        String requestStatus,
        LocalDate requestRequiredDate,
        Instant createdAt,
        ContactDetails contact,
        String initiatedBy,
        String directionLabel,
        boolean canRespond,
        boolean canDecline) {

    public record ContactDetails(String fullName, String phone, String city, String locality, String hospitalAddress) {
    }
}
