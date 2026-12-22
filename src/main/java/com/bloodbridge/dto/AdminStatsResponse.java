package com.bloodbridge.dto;

public record AdminStatsResponse(
        long totalUsers,
        long totalDonors,
        long availableDonors,
        long activeRequests,
        long criticalRequests,
        long fulfilledRequests,
        long completedDonations) {
}
