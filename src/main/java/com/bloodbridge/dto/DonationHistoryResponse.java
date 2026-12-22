package com.bloodbridge.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record DonationHistoryResponse(
        long totalDonations,
        LocalDate lastDonationDate,
        LocalDate nextEligibleDate,
        boolean canDonateNow,
        List<Milestone> milestones,
        List<Item> items,
        int page,
        int size,
        int totalPages) {

    public DonationHistoryResponse {
        milestones = List.copyOf(milestones);
        items = List.copyOf(items);
    }

    public record Milestone(int donations, boolean achieved) {
    }

    public record Item(UUID connectionId, Instant completedAt, String bloodGroup,
                       String hospitalName, String city, int units, String thankYouNote) {
    }
}
