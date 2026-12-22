package com.bloodbridge.controller;

import com.bloodbridge.dto.BloodRequestCreateRequest;
import com.bloodbridge.dto.BloodRequestResponse;
import com.bloodbridge.dto.RequestStatusRequest;
import com.bloodbridge.security.AuthUser;
import com.bloodbridge.service.BloodRequestService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.http.ResponseEntity;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/requests")
public class BloodRequestController {

    private final BloodRequestService requestService;

    public BloodRequestController(BloodRequestService requestService) {
        this.requestService = requestService;
    }

    @PostMapping
    public BloodRequestResponse create(@AuthenticationPrincipal AuthUser user,
                                       @Valid @RequestBody BloodRequestCreateRequest request) {
        return requestService.create(user, request);
    }

    @GetMapping("/me")
    public List<BloodRequestResponse> mine(@AuthenticationPrincipal AuthUser user) {
        return requestService.listMine(user);
    }

    @GetMapping("/{requestId}")
    public BloodRequestResponse get(@AuthenticationPrincipal AuthUser user,
                                    @PathVariable UUID requestId) {
        return requestService.get(user, requestId);
    }

    @PatchMapping("/{requestId}/status")
    public BloodRequestResponse setStatus(@AuthenticationPrincipal AuthUser user,
                                          @PathVariable UUID requestId,
                                          @Valid @RequestBody RequestStatusRequest request) {
        return requestService.setOwnerStatus(user, requestId, request.status());
    }

    @DeleteMapping("/{requestId}")
    public BloodRequestResponse cancel(@AuthenticationPrincipal AuthUser user,
                                       @PathVariable UUID requestId) {
        return requestService.setOwnerStatus(user, requestId, "cancelled");
    }

    @DeleteMapping("/{requestId}/expired")
    public ResponseEntity<Void> deleteExpired(@AuthenticationPrincipal AuthUser user,
                                              @PathVariable UUID requestId) {
        requestService.deleteExpired(user, requestId);
        return ResponseEntity.noContent().build();
    }
}
