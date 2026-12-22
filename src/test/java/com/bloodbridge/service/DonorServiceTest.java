package com.bloodbridge.service;

import com.bloodbridge.dto.DonorUpsertRequest;
import com.bloodbridge.entity.Donor;
import com.bloodbridge.entity.Profile;
import com.bloodbridge.exception.ApiException;
import com.bloodbridge.repository.DonorRepository;
import com.bloodbridge.repository.ProfileRepository;
import com.bloodbridge.security.AuthUser;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class DonorServiceTest {

    private final DonorRepository donorRepository = mock(DonorRepository.class);
    private final ProfileRepository profileRepository = mock(ProfileRepository.class);
    private final DonorService service = new DonorService(donorRepository, profileRepository);

    @Test
    void createsOwnDonorProfileAndUpdatesOnlyAllowedProfileFields() {
        UUID userId = UUID.randomUUID();
        AuthUser user = new AuthUser(userId, null, "seeker");
        Profile profile = new Profile(userId, "Seeker", "seeker@example.com", "seeker");
        when(profileRepository.findById(userId)).thenReturn(Optional.of(profile));
        when(profileRepository.save(profile)).thenReturn(profile);
        when(donorRepository.existsByUserId(userId)).thenReturn(false);
        when(donorRepository.save(any(Donor.class))).thenAnswer(invocation -> invocation.getArgument(0));

        DonorUpsertRequest input = new DonorUpsertRequest("O+", 25, "female",
                LocalDate.of(2022, 1, 1), true, true, "+1-555-1234", "City", "Locality", 40.1, -74.0, true);
        var result = service.createMine(user, input);

        assertThat(result.userId()).isEqualTo(userId);
        assertThat(result.availability()).isTrue();
        assertThat(profile.getPhone()).isEqualTo("+1-555-1234");
        assertThat(profile.getCity()).isEqualTo("City");
        assertThat(profile.getLocality()).isEqualTo("Locality");
        assertThat(result.latitude()).isEqualTo(40.1);
        assertThat(result.longitude()).isEqualTo(-74.0);
        assertThat(result.profileDetailsConsent()).isTrue();
        verify(donorRepository).save(any(Donor.class));
    }

    @Test
    void profileDetailsConsentCanBeRevokedIndependentlyOfContactConsent() {
        UUID userId = UUID.randomUUID();
        Profile profile = new Profile(userId, "Seeker", "seeker@example.com", "seeker");
        Donor donor = donor(userId, true, true);
        donor.setProfileDetailsConsent(true);
        when(profileRepository.findById(userId)).thenReturn(Optional.of(profile));
        when(donorRepository.findByUserId(userId)).thenReturn(Optional.of(donor));
        when(profileRepository.save(profile)).thenReturn(profile);
        when(donorRepository.save(donor)).thenReturn(donor);

        DonorUpsertRequest input = new DonorUpsertRequest("O+", 25, "female", null,
                true, true, null, null, null, null, null, false);
        var result = service.updateMine(new AuthUser(userId, null, "seeker"), input);

        assertThat(result.contactConsent()).isTrue();
        assertThat(result.profileDetailsConsent()).isFalse();
    }

    @Test
    void duplicateDonorRegistrationReturnsConflict() {
        UUID userId = UUID.randomUUID();
        when(profileRepository.findById(userId))
                .thenReturn(Optional.of(new Profile(userId, "Seeker", null, "seeker")));
        when(donorRepository.existsByUserId(userId)).thenReturn(true);

        assertThatThrownBy(() -> service.createMine(new AuthUser(userId, null, "seeker"),
                new DonorUpsertRequest("O+", 30, "other", null, true, true,
                        null, null, null, null, null)))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("already exists");
        verify(donorRepository, never()).save(any());
    }

    @Test
    void availabilityAndDeactivationAreLimitedToTheAuthenticatedDonor() {
        UUID userId = UUID.randomUUID();
        Donor donor = donor(userId, true, false);
        Profile profile = new Profile(userId, "Seeker", null, "seeker");
        when(donorRepository.findByUserId(userId)).thenReturn(Optional.of(donor));
        when(donorRepository.findByUserId(UUID.nameUUIDFromBytes("stranger".getBytes())))
                .thenReturn(Optional.empty());
        when(profileRepository.findById(userId)).thenReturn(Optional.of(profile));
        when(donorRepository.save(donor)).thenReturn(donor);

        assertThatThrownBy(() -> service.setAvailability(
                new AuthUser(UUID.nameUUIDFromBytes("stranger".getBytes()), null, "seeker"), true))
                .isInstanceOf(ApiException.class);
        assertThat(service.setAvailability(new AuthUser(userId, null, "seeker"), true).availability()).isTrue();
        service.deactivateMine(new AuthUser(userId, null, "seeker"));

        assertThat(donor.isActive()).isFalse();
        assertThat(donor.isAvailable()).isFalse();
        assertThat(donor.hasContactConsent()).isFalse();
        verify(donorRepository, times(2)).save(donor);
    }

    @Test
    void donorCannotTurnAvailabilityOnDuringCooldown() {
        UUID userId = UUID.randomUUID();
        Donor donor = new Donor(UUID.randomUUID(), userId, "O+", 25, "female",
                LocalDate.now().minusDays(10), false, true, true);
        when(donorRepository.findByUserId(userId)).thenReturn(Optional.of(donor));

        assertThatThrownBy(() -> service.setAvailability(
                new AuthUser(userId, null, "seeker"), true))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining(LocalDate.now().plusDays(80).toString());
        verify(donorRepository, never()).save(any());
    }

    @Test
    void donorCanTurnAvailabilityOnOnTheEligibilityDate() {
        UUID userId = UUID.randomUUID();
        Donor donor = donor(userId, true, false);
        donor.setLastDonationDate(LocalDate.now().minusDays(90));
        when(donorRepository.findByUserId(userId)).thenReturn(Optional.of(donor));
        when(donorRepository.save(donor)).thenReturn(donor);
        when(profileRepository.findById(userId))
                .thenReturn(Optional.of(new Profile(userId, "Seeker", null, "seeker")));

        assertThat(service.setAvailability(new AuthUser(userId, null, "seeker"), true).availability()).isTrue();
        verify(donorRepository).save(donor);
    }

    @Test
    void rejectsAgeOutsidePermittedRangeAndFutureDonation() {
        UUID userId = UUID.randomUUID();
        when(profileRepository.findById(userId))
                .thenReturn(Optional.of(new Profile(userId, "Seeker", null, "seeker")));
        when(donorRepository.existsByUserId(userId)).thenReturn(false);

        assertThatThrownBy(() -> service.createMine(new AuthUser(userId, null, "seeker"),
                new DonorUpsertRequest("A+", 17, "female", null, true, true,
                        null, null, null, null, null)))
                .isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> service.createMine(new AuthUser(userId, null, "seeker"),
                new DonorUpsertRequest("A+", 30, "female", LocalDate.now().plusDays(1),
                        true, true, null, null, null, null, null)))
                .isInstanceOf(ApiException.class);
    }

    private static Donor donor(UUID userId, boolean active, boolean available) {
        return new Donor(UUID.randomUUID(), userId, "O+", 25, "female",
                LocalDate.of(2020, 1, 1), available, active, true);
    }
}
