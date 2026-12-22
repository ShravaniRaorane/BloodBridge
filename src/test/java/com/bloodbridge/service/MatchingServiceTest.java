package com.bloodbridge.service;

import com.bloodbridge.dsa.BloodCompatibilityService;
import com.bloodbridge.dsa.DonorMatcher;
import com.bloodbridge.entity.Donor;
import com.bloodbridge.entity.Profile;
import com.bloodbridge.repository.DonorRepository;
import com.bloodbridge.repository.DonorConnectionRepository;
import com.bloodbridge.repository.ProfileRepository;
import com.bloodbridge.security.AuthUser;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class MatchingServiceTest {

    private final DonorRepository donorRepository = mock(DonorRepository.class);
    private final ProfileRepository profileRepository = mock(ProfileRepository.class);
    private final ConnectionService connectionService = mock(ConnectionService.class);
    private final DonorConnectionRepository connectionRepository = mock(DonorConnectionRepository.class);
    private final MatchingService service = new MatchingService(donorRepository, profileRepository,
            new DonorMatcher(new BloodCompatibilityService()), connectionService,
            connectionRepository, new DonationCooldownService(90));

    @Test
    void hidesDonorNameAndDonationHistoryBeforeAnAcceptedConnection() {
        UUID userId = UUID.randomUUID();
        UUID donorUserId = UUID.randomUUID();
        Donor donor = new Donor(UUID.randomUUID(), donorUserId, "O-", 30, "female",
                LocalDate.of(2024, 5, 1), true, true, true);
        when(donorRepository.findByActiveTrueAndAvailabilityTrue()).thenReturn(List.of(donor));
        when(profileRepository.findById(donorUserId))
                .thenReturn(Optional.of(new Profile(donorUserId, "Private donor name", null, "seeker")));

        var matches = service.searchDonors(new AuthUser(userId, null, "seeker"),
                "O+", "City", null, null, null, null);

        assertThat(matches).singleElement().satisfies(match -> {
            assertThat(match.displayName()).isNull();
            assertThat(match.lastDonationDate()).isNull();
        });
    }

    @Test
    void excludesDonorsWithinCooldownEvenIfAvailabilityIsStillOn() {
        UUID userId = UUID.randomUUID();
        UUID donorUserId = UUID.randomUUID();
        Donor donor = new Donor(UUID.randomUUID(), donorUserId, "O-", 30, "female",
                LocalDate.now().minusDays(10), true, true, true);
        when(donorRepository.findByActiveTrueAndAvailabilityTrue()).thenReturn(List.of(donor));

        var matches = service.searchDonors(new AuthUser(userId, null, "seeker"),
                "O+", "City", null, null, null, null);

        assertThat(matches).isEmpty();
    }

    @Test
    void matchingDonorHistoryCountsCompletedConnectionsAndRequiresConsent() {
        UUID requesterId = UUID.randomUUID();
        UUID donorUserId = UUID.randomUUID();
        UUID donorId = UUID.randomUUID();
        Donor donor = new Donor(donorId, donorUserId, "O-", 30, "female",
                LocalDate.now().minusDays(10), false, true, true);
        donor.setProfileDetailsConsent(true);
        when(donorRepository.findById(donorId)).thenReturn(Optional.of(donor));
        when(connectionRepository.countAcceptedConnectionsForRequester(donorId, requesterId)).thenReturn(1L);
        when(connectionRepository.countByDonorIdAndStatusIgnoreCase(donorId, "completed")).thenReturn(3L);
        when(profileRepository.findById(donorUserId))
                .thenReturn(Optional.of(new Profile(donorUserId, "Donor Name", null, "seeker")));

        var history = service.donorHistory(new AuthUser(requesterId, null, "seeker"), donorId);

        assertThat(history.displayName()).isEqualTo("Donor Name");
        assertThat(history.totalDonations()).isEqualTo(3);
        assertThat(history.nextEligibleDate()).isEqualTo(LocalDate.now().plusDays(80));
    }
}
