package com.bloodbridge.controller;

import com.bloodbridge.dto.DonorResponse;
import com.bloodbridge.dto.DonorAvailabilityRequest;
import com.bloodbridge.dto.DonorUpsertRequest;
import com.bloodbridge.security.AuthUser;
import com.bloodbridge.service.DonorService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.http.HttpStatus;

@RestController
@RequestMapping("/api/donors")
public class DonorController {

    private final DonorService donorService;

    public DonorController(DonorService donorService) {
        this.donorService = donorService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DonorResponse create(@AuthenticationPrincipal AuthUser user,
                                @Valid @RequestBody DonorUpsertRequest request) {
        return donorService.createMine(user, request);
    }

    @GetMapping("/me")
    public DonorResponse getMine(@AuthenticationPrincipal AuthUser user) {
        return donorService.getMine(user);
    }

    @PutMapping("/me")
    public DonorResponse update(@AuthenticationPrincipal AuthUser user,
                                @Valid @RequestBody DonorUpsertRequest request) {
        return donorService.updateMine(user, request);
    }

    @DeleteMapping("/me")
    public void deactivate(@AuthenticationPrincipal AuthUser user) {
        donorService.deactivateMine(user);
    }

    @PatchMapping("/availability")
    public DonorResponse setAvailability(@AuthenticationPrincipal AuthUser user,
                                         @Valid @RequestBody DonorAvailabilityRequest request) {
        return donorService.setAvailability(user, request.availability());
    }
}
