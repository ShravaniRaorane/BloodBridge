package com.bloodbridge.dto;

import com.bloodbridge.entity.BloodRequest;

import java.time.LocalDate;
import java.util.UUID;

public record DonationRequestResponse(
        UUID requestId,
        String bloodGroup,
        String hospitalName,
        String city,
        String locality,
        int unitsRequired,
        String urgency,
        LocalDate requiredDate,
        String status,
        boolean alreadyOffered) {

    public static DonationRequestResponse from(BloodRequest request, boolean alreadyOffered) {
        return new DonationRequestResponse(request.getId(), request.getBloodGroup(), request.getHospitalName(),
                request.getCity(), request.getLocality(), request.getUnitsRequired(), request.getUrgency(),
                request.getRequiredDate(), request.getStatus(), alreadyOffered);
    }
}
