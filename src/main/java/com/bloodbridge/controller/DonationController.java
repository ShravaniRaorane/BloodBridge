package com.bloodbridge.controller;

import com.bloodbridge.dto.DonationHistoryResponse;
import com.bloodbridge.security.AuthUser;
import com.bloodbridge.service.DonationHistoryService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/donations")
public class DonationController {

    private final DonationHistoryService donationHistoryService;

    public DonationController(DonationHistoryService donationHistoryService) {
        this.donationHistoryService = donationHistoryService;
    }

    @GetMapping("/me")
    public DonationHistoryResponse mine(@AuthenticationPrincipal AuthUser user,
                                        @RequestParam(defaultValue = "0") int page,
                                        @RequestParam(defaultValue = "10") int size) {
        return donationHistoryService.mine(user, page, size);
    }
}
