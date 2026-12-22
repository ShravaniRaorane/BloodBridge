package com.bloodbridge.dto;

import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record BloodRequestCreateRequest(
        @NotBlank @Size(max = 120) String patientName,
        @NotBlank @Pattern(regexp = "^(O|A|B|AB)[+-]$") String bloodGroup,
        @Min(1) @Max(20) int unitsRequired,
        @NotBlank @Size(max = 150) String hospitalName,
        @NotBlank @Size(max = 250) String hospitalAddress,
        @NotBlank @Size(max = 100) String city,
        @Size(max = 100) String locality,
        @NotBlank @Size(max = 120) String contactPerson,
        @NotBlank @Pattern(regexp = "^[0-9+ -]{7,15}$") String contactNumber,
        @NotBlank @Pattern(regexp = "^(critical|urgent|normal)$", flags = Pattern.Flag.CASE_INSENSITIVE)
        String urgency,
        @NotNull @FutureOrPresent LocalDate requiredDate,
        @Size(max = 1000) String additionalDetails,
        boolean consentGiven,
        @DecimalMin("-90.0") @DecimalMax("90.0") Double latitude,
        @DecimalMin("-180.0") @DecimalMax("180.0") Double longitude,
        @NotNull @Min(1) @Max(100) Integer radiusKm,
        boolean shareAdditionalDetails) {

    public BloodRequestCreateRequest(String patientName, String bloodGroup, int unitsRequired, String hospitalName,
                                     String hospitalAddress, String city, String locality, String contactPerson,
                                     String contactNumber, String urgency, LocalDate requiredDate,
                                     String additionalDetails, boolean consentGiven, Double latitude,
                                     Double longitude, Integer radiusKm) {
        this(patientName, bloodGroup, unitsRequired, hospitalName, hospitalAddress, city, locality, contactPerson,
                contactNumber, urgency, requiredDate, additionalDetails, consentGiven, latitude, longitude,
                radiusKm, false);
    }

    public BloodRequestCreateRequest {
        if (radiusKm == null) {
            radiusKm = 10;
        }
    }
}
