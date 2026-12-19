package com.bloodbridge.service;

import com.bloodbridge.dto.ProfileUpdateRequest;
import com.bloodbridge.entity.Profile;
import com.bloodbridge.exception.ApiException;
import com.bloodbridge.repository.ProfileRepository;
import com.bloodbridge.security.AuthUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProfileService {

    private final ProfileRepository profileRepository;

    public ProfileService(ProfileRepository profileRepository) {
        this.profileRepository = profileRepository;
    }

    @Transactional(readOnly = true)
    public Profile getMyProfile(AuthUser user) {
        return profileRepository.findById(user.id())
                .orElseThrow(() -> ApiException.notFound("Profile not found"));
    }

    @Transactional
    public Profile updateMyProfile(AuthUser user, ProfileUpdateRequest request) {
        Profile profile = profileRepository.findById(user.id())
                .orElseThrow(() -> ApiException.notFound("Profile not found"));
        if (request.fullName() != null) {
            profile.setFullName(request.fullName().trim());
        }
        if (request.phone() != null) {
            profile.setPhone(request.phone().trim());
        }
        if (request.city() != null) {
            profile.setCity(request.city().trim());
        }
        if (request.locality() != null) {
            profile.setLocality(request.locality().trim());
        }
        return profileRepository.save(profile);
    }
}
