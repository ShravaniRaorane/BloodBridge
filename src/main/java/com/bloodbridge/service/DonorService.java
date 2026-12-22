package com.bloodbridge.service;

import com.bloodbridge.dto.DonorResponse;
import com.bloodbridge.dto.DonorUpsertRequest;
import com.bloodbridge.entity.Donor;
import com.bloodbridge.entity.Profile;
import com.bloodbridge.exception.ApiException;
import com.bloodbridge.repository.DonorRepository;
import com.bloodbridge.repository.ProfileRepository;
import com.bloodbridge.security.AuthUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDate;
import java.util.Locale;
import java.util.UUID;

@Service
public class DonorService {

    private final DonorRepository donorRepository;
    private final ProfileRepository profileRepository;
    private final DonationCooldownService cooldownService;

    @Autowired
    public DonorService(DonorRepository donorRepository, ProfileRepository profileRepository,
                       DonationCooldownService cooldownService) {
        this.donorRepository = donorRepository;
        this.profileRepository = profileRepository;
        this.cooldownService = cooldownService;
    }

    DonorService(DonorRepository donorRepository, ProfileRepository profileRepository) {
        this(donorRepository, profileRepository, new DonationCooldownService(90));
    }

    @Transactional
    public DonorResponse createMine(AuthUser user, DonorUpsertRequest input) {
        Profile profile = requireSeekerProfile(user);
        if (donorRepository.existsByUserId(user.id())) {
            throw ApiException.conflict("A donor profile already exists");
        }
        validate(input);
        requireAvailableOutsideCooldown(input.lastDonationDate(), input.availability());
        Donor donor = donor(input, user.id());
        updateProfile(profile, input);
        profileRepository.save(profile);
        return response(donorRepository.save(donor), profile);
    }

    @Transactional(readOnly = true)
    public DonorResponse getMine(AuthUser user) {
        Donor donor = donorRepository.findByUserId(user.id())
                .orElseThrow(() -> ApiException.notFound("Donor profile not found"));
        Profile profile = profileRepository.findById(user.id())
                .orElseThrow(() -> ApiException.notFound("Profile not found"));
        return response(donor, profile);
    }

    @Transactional
    public DonorResponse updateMine(AuthUser user, DonorUpsertRequest input) {
        Profile profile = requireSeekerProfile(user);
        Donor donor = donorRepository.findByUserId(user.id())
                .orElseThrow(() -> ApiException.notFound("Donor profile not found"));
        validate(input);
        requireAvailableOutsideCooldown(donor.getLastDonationDate(), input.availability());
        requireAvailableOutsideCooldown(input.lastDonationDate(), input.availability());
        donor.setBloodGroup(input.bloodGroup().toUpperCase(Locale.ROOT));
        donor.setAge(input.age());
        donor.setGender(input.gender().trim());
        donor.setLastDonationDate(input.lastDonationDate());
        donor.setAvailable(input.availability());
        donor.setContactConsent(input.contactConsent());
        donor.setProfileDetailsConsent(input.profileDetailsConsent());
        donor.setLatitude(input.latitude());
        donor.setLongitude(input.longitude());
        updateProfile(profile, input);
        profileRepository.save(profile);
        return response(donorRepository.save(donor), profile);
    }

    @Transactional
    public DonorResponse setAvailability(AuthUser user, boolean availability) {
        Donor donor = donorRepository.findByUserId(user.id())
                .orElseThrow(() -> ApiException.notFound("Donor profile not found"));
        if (!donor.isActive()) {
            throw ApiException.conflict("An inactive donor cannot change availability");
        }
        requireAvailableOutsideCooldown(donor.getLastDonationDate(), availability);
        donor.setAvailable(availability);
        Profile profile = profileRepository.findById(user.id())
                .orElseThrow(() -> ApiException.notFound("Profile not found"));
        return response(donorRepository.save(donor), profile);
    }

    @Transactional
    public void deactivateMine(AuthUser user) {
        Donor donor = donorRepository.findByUserId(user.id())
                .orElseThrow(() -> ApiException.notFound("Donor profile not found"));
        donor.setActive(false);
        donor.setAvailable(false);
        donor.setContactConsent(false);
        donor.setProfileDetailsConsent(false);
        donorRepository.save(donor);
    }

    private Profile requireSeekerProfile(AuthUser user) {
        Profile profile = profileRepository.findById(user.id())
                .orElseThrow(() -> ApiException.notFound("Profile not found"));
        if (!"seeker".equalsIgnoreCase(profile.getRole())) {
            throw ApiException.forbidden("Only seeker profiles can manage donor registration");
        }
        return profile;
    }

    private void validate(DonorUpsertRequest input) {
        if (input.age() < 18 || input.age() > 65) {
            throw ApiException.badRequest("Donor age must be between 18 and 65");
        }
        if (input.lastDonationDate() != null && input.lastDonationDate().isAfter(cooldownService.today())) {
            throw ApiException.badRequest("Last donation date cannot be in the future");
        }
    }

    private void requireAvailableOutsideCooldown(LocalDate lastDonationDate, boolean availability) {
        LocalDate nextEligibleDate = cooldownService.nextEligibleDate(lastDonationDate);
        if (availability && nextEligibleDate != null && nextEligibleDate.isAfter(cooldownService.today())) {
            throw ApiException.conflict("You can donate again after " + nextEligibleDate);
        }
    }

    private static Donor donor(DonorUpsertRequest input, UUID userId) {
        Donor donor = new Donor(UUID.randomUUID(), userId, input.bloodGroup().toUpperCase(Locale.ROOT),
                input.age(), input.gender().trim(), input.lastDonationDate(), input.availability(),
                true, input.contactConsent());
        donor.setLatitude(input.latitude());
        donor.setLongitude(input.longitude());
        donor.setProfileDetailsConsent(input.profileDetailsConsent());
        return donor;
    }

    private static void updateProfile(Profile profile, DonorUpsertRequest input) {
        if (input.phone() != null) {
            profile.setPhone(input.phone().trim());
        }
        if (input.city() != null) {
            profile.setCity(input.city().trim());
        }
        if (input.locality() != null) {
            profile.setLocality(input.locality().trim());
        }
    }

    public static DonorResponse response(Donor donor, Profile profile) {
        return new DonorResponse(donor.getId(), donor.getUserId(), profile.getFullName(), donor.getAge(),
                donor.getGender(), donor.getBloodGroup(), donor.getLastDonationDate(), profile.getCity(),
                profile.getLocality(), donor.isAvailable(), donor.isActive(), donor.hasContactConsent(),
                donor.getLatitude(), donor.getLongitude(), donor.hasProfileDetailsConsent());
    }
}
