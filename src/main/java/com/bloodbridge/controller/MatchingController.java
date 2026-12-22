package com.bloodbridge.controller;

import com.bloodbridge.dto.ConnectionResponse;
import com.bloodbridge.dto.MatchResult;
import com.bloodbridge.dto.MatchingDonorHistoryResponse;
import com.bloodbridge.dto.MatchingConnectionRequest;
import com.bloodbridge.security.AuthUser;
import com.bloodbridge.service.MatchingService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/matching")
public class MatchingController {

    private final MatchingService matchingService;

    public MatchingController(MatchingService matchingService) {
        this.matchingService = matchingService;
    }

    @GetMapping("/donors")
    public List<MatchResult> findDonors(@AuthenticationPrincipal AuthUser user,
                                        @RequestParam String bloodGroup,
                                        @RequestParam String city,
                                        @RequestParam(required = false) String locality,
                                        @RequestParam(required = false) Double latitude,
                                        @RequestParam(required = false) Double longitude,
                                        @RequestParam(required = false) Integer radiusKm) {
        return matchingService.searchDonors(user, bloodGroup, city, locality,
                latitude, longitude, radiusKm);
    }

    @GetMapping("/donors/{donorId}")
    public MatchingDonorHistoryResponse donorHistory(@AuthenticationPrincipal AuthUser user,
                                                      @PathVariable UUID donorId) {
        return matchingService.donorHistory(user, donorId);
    }

    @PostMapping("/connections")
    public ConnectionResponse connect(@AuthenticationPrincipal AuthUser user,
                                      @Valid @RequestBody MatchingConnectionRequest request) {
        return matchingService.createConnection(user, request.requestId(), request.donorId());
    }
}
