package com.bloodbridge.dto;

import com.bloodbridge.entity.Donor;
import com.bloodbridge.entity.Profile;

import java.time.LocalDate;
import java.util.UUID;

public record AdminDonorResponse(
        UUID id,
        UUID userId,
        String displayName,
        int age,
        String gender,
        String bloodGroup,
        LocalDate lastDonationDate,
        String city,
        String locality,
        boolean availability,
        boolean active,
        boolean contactConsent) {

    public static AdminDonorResponse from(Donor donor, Profile profile) {
        return new AdminDonorResponse(donor.getId(), donor.getUserId(), profile.getFullName(), donor.getAge(),
                donor.getGender(), donor.getBloodGroup(), donor.getLastDonationDate(), profile.getCity(),
                profile.getLocality(), donor.isAvailable(), donor.isActive(), donor.hasContactConsent());
    }
}
