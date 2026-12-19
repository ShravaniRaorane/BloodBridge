package com.bloodbridge.controller;

import com.bloodbridge.dto.ConnectionResponse;
import com.bloodbridge.dto.DonationRequestsPageResponse;
import com.bloodbridge.security.AuthUser;
import com.bloodbridge.service.DonateService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/donate")
public class DonateController {

    private final DonateService donateService;

    public DonateController(DonateService donateService) {
        this.donateService = donateService;
    }

    @GetMapping("/requests")
    public DonationRequestsPageResponse requests(@AuthenticationPrincipal AuthUser user,
                                                 @RequestParam(required = false) String bloodGroup,
                                                 @RequestParam(required = false) String city,
                                                 @RequestParam(required = false) String locality,
                                                 @RequestParam(required = false) String urgency,
                                                 @RequestParam(required = false) String neededWithinDays,
                                                 @RequestParam(required = false) String hospital,
                                                 @RequestParam(required = false) Integer minUnits,
                                                 @RequestParam(defaultValue = "false") boolean hideOffered,
                                                 @RequestParam(defaultValue = "urgency") String sort,
                                                 @RequestParam(defaultValue = "0") int page,
                                                 @RequestParam(defaultValue = "10") int size) {
        return donateService.requests(user, bloodGroup, city, locality, urgency, neededWithinDays, hospital,
                minUnits, hideOffered, sort, page, size);
    }

    @PostMapping("/requests/{requestId}/offer")
    public ConnectionResponse offer(@AuthenticationPrincipal AuthUser user,
                                    @PathVariable UUID requestId) {
        return donateService.offer(user, requestId);
    }
}
