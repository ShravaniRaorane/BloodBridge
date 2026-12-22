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
        boolean canDecline,
        RequestDetails requestDetails,
        DonorProfile donorProfile,
        Instant completedAt,
        String thankYouNote) {

    public record ContactDetails(String fullName, String phone, String city, String locality, String hospitalAddress) {
    }

    public record RequestDetails(String bloodGroup, String hospitalName, String hospitalAddress, String city,
                                 String locality, int unitsRequired, String urgency, LocalDate requiredDate,
                                 String status, String additionalDetails) {
    }

    public record DonorProfile(String fullName, int age, LocalDate lastDonationDate) {
    }
}
