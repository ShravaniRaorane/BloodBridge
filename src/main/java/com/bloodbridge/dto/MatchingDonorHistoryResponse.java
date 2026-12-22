package com.bloodbridge.dto;

import java.time.LocalDate;

public record MatchingDonorHistoryResponse(
        String displayName,
        Integer age,
        long totalDonations,
        LocalDate lastDonationDate,
        LocalDate nextEligibleDate) {
}
