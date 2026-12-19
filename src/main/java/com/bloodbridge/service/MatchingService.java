package com.bloodbridge.service;

import com.bloodbridge.dto.ConnectionResponse;
import com.bloodbridge.dto.MatchResult;
import com.bloodbridge.dsa.DonorMatcher;
import com.bloodbridge.entity.Donor;
import com.bloodbridge.entity.Profile;
import com.bloodbridge.exception.ApiException;
import com.bloodbridge.repository.DonorRepository;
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

    public MatchingService(DonorRepository donorRepository, ProfileRepository profileRepository,
                           DonorMatcher donorMatcher, ConnectionService connectionService) {
        this.donorRepository = donorRepository;
        this.profileRepository = profileRepository;
        this.donorMatcher = donorMatcher;
        this.connectionService = connectionService;
    }

    @Transactional(readOnly = true)
    public List<MatchResult> searchDonors(AuthUser user, String bloodGroup, String city, String locality) {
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
            Profile profile = profileRepository.findById(donor.getUserId()).orElse(null);
            if (profile != null) {
                donor.setMatchData(profile.getFullName(), profile.getCity(), profile.getLocality(), profile.getPhone());
                donors.add(donor);
            }
        }
        return donorMatcher.match(donors, normalizedGroup, city.trim(), locality);
    }

    @Transactional
    public ConnectionResponse createConnection(AuthUser user, UUID requestId, UUID donorId) {
        return connectionService.connect(user, requestId, donorId);
    }

    private static void requireSeeker(AuthUser user) {
        if (user == null || !user.isSeeker()) {
            throw ApiException.forbidden("Requester access is required");
        }
    }
}
