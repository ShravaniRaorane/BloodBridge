package com.bloodbridge.controller;

import com.bloodbridge.dto.MeResponse;
import com.bloodbridge.entity.Profile;
import com.bloodbridge.exception.ApiException;
import com.bloodbridge.repository.ProfileRepository;
import com.bloodbridge.security.AuthUser;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final ProfileRepository profileRepository;

    public AuthController(ProfileRepository profileRepository) {
        this.profileRepository = profileRepository;
    }

    @GetMapping("/me")
    public MeResponse me(@AuthenticationPrincipal AuthUser authUser) {
        Profile profile = profileRepository.findById(authUser.id())
                .orElseThrow(() -> ApiException.notFound("Profile not found"));
        return new MeResponse(
                profile.getId(),
                profile.getEmail(),
                profile.getFullName(),
                profile.getPhone(),
                profile.getCity(),
                profile.getLocality(),
                authUser.role());
    }
}
