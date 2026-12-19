package com.bloodbridge.dto;

import java.util.List;

public record DonationRequestsPageResponse(
        List<DonationRequestResponse> items,
        int page,
        int size,
        long totalItems,
        int totalPages,
        Options options) {

    public record Options(List<String> bloodGroups, List<String> cities) {
    }
}
