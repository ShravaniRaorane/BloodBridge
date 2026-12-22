package com.bloodbridge.service;

import com.bloodbridge.dto.ConnectionResponse;
import com.bloodbridge.dto.MatchResult;
import com.bloodbridge.dto.MatchingDonorHistoryResponse;
import com.bloodbridge.dsa.DonorMatcher;
import com.bloodbridge.entity.Donor;
import com.bloodbridge.entity.Profile;
import com.bloodbridge.exception.ApiException;
import com.bloodbridge.repository.DonorRepository;
import com.bloodbridge.repository.DonorConnectionRepository;
import com.bloodbridge.repository.ProfileRepository;
import com.bloodbridge.security.AuthUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
public class MatchingService {

    private static final Set<String> BLOOD_GROUPS =
            Set.of("A+", "A-", "B+", "B-", "AB+", "AB-", "O+", "O-");

    private final DonorRepository donorRepository;
    private final ProfileRepository profileRepository;
    private final DonorMatcher donorMatcher;
    private final ConnectionService connectionService;
    private final DonorConnectionRepository connectionRepository;
    private final DonationCooldownService cooldownService;

    public MatchingService(DonorRepository donorRepository, ProfileRepository profileRepository,
                           DonorMatcher donorMatcher, ConnectionService connectionService,
                           DonorConnectionRepository connectionRepository,
                           DonationCooldownService cooldownService) {
        this.donorRepository = donorRepository;
        this.profileRepository = profileRepository;
        this.donorMatcher = donorMatcher;
        this.connectionService = connectionService;
        this.connectionRepository = connectionRepository;
        this.cooldownService = cooldownService;
    }

    @Transactional(readOnly = true)
    public List<MatchResult> searchDonors(AuthUser user, String bloodGroup, String city, String locality,
                                          Double latitude, Double longitude, Integer radiusKm) {
        requireSeeker(user);
        String normalizedGroup = bloodGroup == null ? "" : bloodGroup.toUpperCase(Locale.ROOT);
        if (!BLOOD_GROUPS.contains(normalizedGroup)) {
            throw ApiException.badRequest("A valid recipient blood group is required");
        }
        if (city == null || city.isBlank()) {
            throw ApiException.badRequest("City is required");
        }
        ArrayList<Donor> donors = new ArrayList<>();
        for (Donor donor : donorRepository.findByActiveTrueAndAvailabilityTrue()) {
            if (!cooldownService.canDonateNow(donor.getLastDonationDate())) {
                continue;
            }
            Profile profile = profileRepository.findById(donor.getUserId()).orElse(null);
            if (profile != null) {
                donor.setMatchData(profile.getFullName(), profile.getCity(), profile.getLocality(), profile.getPhone());
                donors.add(donor);
            }
        }
        return donorMatcher.match(donors, normalizedGroup, city.trim(), locality,
                        latitude, longitude, radiusKm == null ? 10 : radiusKm).stream()
                .map(result -> new MatchResult(result.donorId(), null, result.bloodGroup(), result.city(),
                        result.locality(), null, result.matchReason(), result.distanceKm()))
                .toList();
    }

    @Transactional
    public ConnectionResponse createConnection(AuthUser user, UUID requestId, UUID donorId) {
        return connectionService.connect(user, requestId, donorId);
    }

    @Transactional(readOnly = true)
    public MatchingDonorHistoryResponse donorHistory(AuthUser user, UUID donorId) {
        if (user == null || (!user.isSeeker() && !user.isAdmin())) {
            throw ApiException.forbidden("Requester access is required");
        }
        Donor donor = donorRepository.findById(donorId)
                .orElseThrow(() -> ApiException.notFound("Donor not found"));
        boolean self = user.isSeeker() && donor.getUserId().equals(user.id());
        if (!self && !user.isAdmin()
                && connectionRepository.countAcceptedConnectionsForRequester(donorId, user.id()) == 0) {
            throw ApiException.forbidden("Donor details are available after an accepted connection");
        }
        if (!self && !user.isAdmin() && !donor.hasProfileDetailsConsent()) {
            throw ApiException.forbidden("The donor has not consented to share profile details");
        }
        Profile profile = profileRepository.findById(donor.getUserId()).orElse(null);
        return new MatchingDonorHistoryResponse(
                self || user.isAdmin() || donor.hasProfileDetailsConsent()
                        ? profile == null ? null : profile.getFullName() : null,
                self || user.isAdmin() || donor.hasProfileDetailsConsent() ? donor.getAge() : null,
                connectionRepository.countByDonorIdAndStatusIgnoreCase(donorId, "completed"),
                donor.getLastDonationDate(), cooldownService.nextEligibleDate(donor.getLastDonationDate()));
    }

    private static void requireSeeker(AuthUser user) {
        if (user == null || !user.isSeeker()) {
            throw ApiException.forbidden("Requester access is required");
        }
    }
}
