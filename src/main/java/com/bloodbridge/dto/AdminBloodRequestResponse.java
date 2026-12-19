package com.bloodbridge.dto;

import com.bloodbridge.entity.BloodRequest;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record AdminBloodRequestResponse(
        UUID id,
        String bloodGroup,
        int unitsRequired,
        String hospitalName,
        String hospitalAddress,
        String city,
        String locality,
        String urgency,
        String status,
        boolean flagged,
        LocalDate requiredDate,
        Instant createdAt) {

    public static AdminBloodRequestResponse from(BloodRequest request) {
        return new AdminBloodRequestResponse(request.getId(), request.getBloodGroup(),
                request.getUnitsRequired(), request.getHospitalName(), request.getHospitalAddress(),
                request.getCity(), request.getLocality(), request.getUrgency(), request.getStatus(),
                request.isFlagged(), request.getRequiredDate(), request.getCreatedAt());
    }
}
