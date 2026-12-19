package com.bloodbridge.controller;

import com.bloodbridge.dto.MeResponse;
import com.bloodbridge.dto.ProfileUpdateRequest;
import com.bloodbridge.entity.Profile;
import com.bloodbridge.security.AuthUser;
import com.bloodbridge.service.ProfileService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/profile/me")
public class ProfileController {

    private final ProfileService profileService;

    public ProfileController(ProfileService profileService) {
        this.profileService = profileService;
    }

    @PutMapping
    public MeResponse update(@AuthenticationPrincipal AuthUser user,
                             @Valid @RequestBody ProfileUpdateRequest request) {
        return response(profileService.updateMyProfile(user, request));
    }

    private static MeResponse response(Profile profile) {
        return new MeResponse(profile.getId(), profile.getEmail(), profile.getFullName(),
                profile.getPhone(), profile.getCity(), profile.getLocality(), profile.getRole());
    }
}
