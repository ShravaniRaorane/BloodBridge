package com.bloodbridge.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record DonorUpsertRequest(
        @NotBlank @Pattern(regexp = "^(O|A|B|AB)[+-]$") String bloodGroup,
        @Min(18) @Max(65) int age,
        @NotBlank @Size(max = 30) String gender,
        @PastOrPresent LocalDate lastDonationDate,
        boolean availability,
        boolean contactConsent,
        @Pattern(regexp = "^[0-9+ -]{7,15}$") String phone,
        @Size(max = 100) String city,
        @Size(max = 100) String locality) {
}
