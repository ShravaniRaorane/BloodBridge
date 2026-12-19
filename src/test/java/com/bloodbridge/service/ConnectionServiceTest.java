package com.bloodbridge.service;

import com.bloodbridge.dto.ConnectionResponse;
import com.bloodbridge.entity.BloodRequest;
import com.bloodbridge.entity.Donor;
import com.bloodbridge.entity.DonorConnection;
import com.bloodbridge.entity.Profile;
import com.bloodbridge.exception.ApiException;
import com.bloodbridge.repository.BloodRequestRepository;
import com.bloodbridge.repository.DonorConnectionRepository;
import com.bloodbridge.repository.DonorRepository;
import com.bloodbridge.repository.NotificationRepository;
import com.bloodbridge.repository.ProfileRepository;
import com.bloodbridge.security.AuthUser;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ConnectionServiceTest {

    private final DonorConnectionRepository connectionRepository = mock(DonorConnectionRepository.class);
    private final DonorRepository donorRepository = mock(DonorRepository.class);
    private final ProfileRepository profileRepository = mock(ProfileRepository.class);
    private final BloodRequestRepository requestRepository = mock(BloodRequestRepository.class);
    private final NotificationRepository notificationRepository = mock(NotificationRepository.class);
    private final NotificationService notificationService = new NotificationService(notificationRepository);
    private final BloodRequestService requestService = new BloodRequestService(
            requestRepository, profileRepository, notificationService);
    private final ConnectionService service = new ConnectionService(connectionRepository, donorRepository,
            profileRepository, requestService, notificationService, new com.bloodbridge.dsa.BloodCompatibilityService());

    @Test
    void requesterCannotConnectToIneligibleDonorOrDuplicateConnection() {
        UUID requesterId = UUID.randomUUID();
        UUID donorProfileId = UUID.randomUUID();
        UUID requestId = UUID.randomUUID();
        UUID donorId = UUID.randomUUID();
        BloodRequest request = request(requestId, requesterId);
        when(requestRepository.findByIdForUpdate(requestId)).thenReturn(Optional.of(request));
        when(requestRepository.findById(requestId)).thenReturn(Optional.of(request));
        when(donorRepository.findById(donorId)).thenReturn(Optional.of(
                donor(donorId, donorProfileId, true)));
        when(connectionRepository.existsByRequestIdAndDonorId(requestId, donorId)).thenReturn(true);

        assertThatThrownBy(() -> service.connect(
                new AuthUser(requesterId, null, "seeker"), requestId, donorId))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("already been contacted");
        verify(connectionRepository, never()).save(any());
    }

    @Test
    void connectionRequestMovesPendingRequestToMatchingAndNotifiesDonorAndRequester() {
        UUID requesterId = UUID.randomUUID();
        UUID donorUserId = UUID.randomUUID();
        UUID requestId = UUID.randomUUID();
        UUID donorId = UUID.randomUUID();
        BloodRequest request = request(requestId, requesterId);
        Donor donor = donor(donorId, donorUserId, false);
        when(requestRepository.findByIdForUpdate(requestId)).thenReturn(Optional.of(request));
        when(requestRepository.findById(requestId)).thenReturn(Optional.of(request));
        when(requestRepository.save(request)).thenReturn(request);
        when(donorRepository.findById(donorId)).thenReturn(Optional.of(donor));
        when(connectionRepository.existsByRequestIdAndDonorId(requestId, donorId)).thenReturn(false);
        when(connectionRepository.save(any(DonorConnection.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ConnectionResponse response = service.connect(
                new AuthUser(requesterId, null, "seeker"), requestId, donorId);

        assertThat(response.status()).isEqualTo("requested");
        assertThat(response.contact()).isNull();
        assertThat(request.getStatus()).isEqualTo("matching");
        verify(notificationRepository, times(2)).save(any());
    }

    @Test
    void overdueRequestExpiresBeforeDonorCanBeContacted() {
        UUID requesterId = UUID.randomUUID();
        UUID requestId = UUID.randomUUID();
        UUID donorId = UUID.randomUUID();
        BloodRequest request = request(requestId, requesterId);
        request.setRequiredDate(java.time.LocalDate.now().minusDays(1));
        when(requestRepository.findByIdForUpdate(requestId)).thenReturn(Optional.of(request));
        when(requestRepository.save(request)).thenReturn(request);

        assertThatThrownBy(() -> service.connect(
                new AuthUser(requesterId, null, "seeker"), requestId, donorId))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Only pending or matching");

        assertThat(request.getStatus()).isEqualTo("expired");
        verifyNoInteractions(connectionRepository);
    }

    @Test
    void exactlyOneDonorAcceptanceMatchesRequestAndSharesConsentGatedContacts() {
        UUID requesterId = UUID.randomUUID();
        UUID donorProfileId = UUID.randomUUID();
        UUID donorId = UUID.randomUUID();
        UUID requestId = UUID.randomUUID();
        UUID connectionId = UUID.randomUUID();
        BloodRequest request = request(requestId, requesterId, "matching");
        Donor donor = donor(donorId, donorProfileId, true);
        DonorConnection connection = new DonorConnection(connectionId, requestId, donorId, "requested");
        Profile donorProfile = profile(donorProfileId, "Donor", "+1-555-123-4567", "Center", "North");
        Profile requesterProfile = profile(requesterId, "Requester", "+1-555-222-3333", "Center", "South");

        connection.setStatus("requested");
        when(connectionRepository.findByIdForUpdate(connectionId)).thenReturn(Optional.of(connection));
        when(connectionRepository.findById(connectionId)).thenReturn(Optional.of(connection));
        when(connectionRepository.save(connection)).thenReturn(connection);
        when(donorRepository.findById(donorId)).thenReturn(Optional.of(donor));
        when(requestRepository.findByIdForUpdate(requestId)).thenReturn(Optional.of(request));
        when(requestRepository.findById(requestId)).thenReturn(Optional.of(request));
        when(requestRepository.save(request)).thenReturn(request);
        when(profileRepository.findById(donorProfileId)).thenReturn(Optional.of(donorProfile));
        when(profileRepository.findById(requesterId)).thenReturn(Optional.of(requesterProfile));
        when(connectionRepository.findByRequestIdOrderByCreatedAtDesc(requestId)).thenReturn(List.of(connection));

        ConnectionResponse acceptedByDonor = service.respond(
                new AuthUser(donorProfileId, null, "seeker"), connectionId, "accepted");

        assertThat(acceptedByDonor.status()).isEqualTo("accepted");
        assertThat(acceptedByDonor.requestStatus()).isEqualTo("matched");
        assertThat(acceptedByDonor.requestRequiredDate()).isEqualTo(java.time.LocalDate.now());
        assertThat(acceptedByDonor.contact().phone()).isEqualTo("5551234567");
        assertThat(request.getStatus()).isEqualTo("matched");
        verify(notificationRepository, times(2)).save(any());

        ConnectionResponse visibleToRequester = service.get(
                new AuthUser(requesterId, null, "seeker"), connectionId);
        assertThat(visibleToRequester.contact().phone()).isEqualTo("+1-555-123-4567");
        assertThat(service.listForRequest(
                new AuthUser(requesterId, null, "seeker"), requestId).getFirst().contact().phone())
                .isEqualTo("+1-555-123-4567");
        assertThatThrownBy(() -> service.respond(
                new AuthUser(donorProfileId, null, "seeker"), connectionId, "accepted"))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("already been resolved");
    }

    @Test
    void donorCannotAcceptAConnectionAfterItsRequestExpires() {
        UUID requesterId = UUID.randomUUID();
        UUID donorUserId = UUID.randomUUID();
        UUID donorId = UUID.randomUUID();
        UUID requestId = UUID.randomUUID();
        UUID connectionId = UUID.randomUUID();
        BloodRequest request = request(requestId, requesterId, "matching");
        request.setRequiredDate(java.time.LocalDate.now().minusDays(1));
        DonorConnection connection = new DonorConnection(connectionId, requestId, donorId, "requested");
        when(connectionRepository.findByIdForUpdate(connectionId)).thenReturn(Optional.of(connection));
        when(donorRepository.findById(donorId)).thenReturn(Optional.of(donor(donorId, donorUserId, true)));
        when(requestRepository.findByIdForUpdate(requestId)).thenReturn(Optional.of(request));
        when(requestRepository.save(request)).thenReturn(request);

        assertThatThrownBy(() -> service.respond(
                new AuthUser(donorUserId, null, "seeker"), connectionId, "accepted"))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("no longer matching");

        assertThat(request.getStatus()).isEqualTo("expired");
        verify(connectionRepository, never()).save(any());
    }

    @Test
    void requesterCannotSeeDonorPhoneBeforeAcceptanceOrAfterConsentRevocation() {
        UUID requesterId = UUID.randomUUID();
        UUID donorProfileId = UUID.randomUUID();
        UUID donorId = UUID.randomUUID();
        UUID requestId = UUID.randomUUID();
        UUID connectionId = UUID.randomUUID();
        DonorConnection connection = new DonorConnection(connectionId, requestId, donorId, "requested");
        when(connectionRepository.findById(connectionId)).thenReturn(Optional.of(connection));
        when(requestRepository.findById(requestId))
                .thenReturn(Optional.of(request(requestId, requesterId, "matching")));
        when(donorRepository.findById(donorId)).thenReturn(Optional.of(donor(donorId, donorProfileId, false)));

        assertThat(service.get(new AuthUser(requesterId, null, "seeker"), connectionId).contact()).isNull();
        connection.setStatus("accepted");
        assertThat(service.get(new AuthUser(requesterId, null, "seeker"), connectionId).contact()).isNull();
        assertThatThrownBy(() -> service.get(
                new AuthUser(UUID.randomUUID(), null, "seeker"), connectionId))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("access");
        verifyNoInteractions(profileRepository);
    }

    @Test
    void requesterAcceptsDonorInitiatedOfferAndDonorGetsRequestContactOnlyAfterAcceptance() {
        UUID requesterId = UUID.randomUUID();
        UUID donorUserId = UUID.randomUUID();
        UUID donorId = UUID.randomUUID();
        UUID requestId = UUID.randomUUID();
        UUID connectionId = UUID.randomUUID();
        BloodRequest request = request(requestId, requesterId, "matching");
        Donor donor = donor(donorId, donorUserId, true);
        DonorConnection connection = new DonorConnection(connectionId, requestId, donorId, "requested", "donor");
        Profile donorProfile = profile(donorUserId, "Donor", "+1-555-123-4567", "Center", "North");

        when(connectionRepository.findByIdForUpdate(connectionId)).thenReturn(Optional.of(connection));
        when(connectionRepository.findById(connectionId)).thenReturn(Optional.of(connection));
        when(connectionRepository.save(connection)).thenReturn(connection);
        when(donorRepository.findById(donorId)).thenReturn(Optional.of(donor));
        when(requestRepository.findByIdForUpdate(requestId)).thenReturn(Optional.of(request));
        when(requestRepository.findById(requestId)).thenReturn(Optional.of(request));
        when(requestRepository.save(request)).thenReturn(request);
        when(profileRepository.findById(donorUserId)).thenReturn(Optional.of(donorProfile));

        assertThat(service.get(new AuthUser(donorUserId, null, "seeker"), connectionId).contact()).isNull();
        ConnectionResponse requesterView = service.respond(
                new AuthUser(requesterId, null, "seeker"), connectionId, "accepted");

        assertThat(requesterView.initiatedBy()).isEqualTo("donor");
        assertThat(requesterView.directionLabel()).isEqualTo("Donor offered");
        assertThat(requesterView.canRespond()).isFalse();
        assertThat(requesterView.contact().phone()).isEqualTo("+1-555-123-4567");
        assertThat(request.getStatus()).isEqualTo("matched");

        ConnectionResponse donorView = service.get(
                new AuthUser(donorUserId, null, "seeker"), connectionId);
        assertThat(donorView.contact().phone()).isEqualTo("5551234567");
        assertThat(donorView.contact().hospitalAddress()).isEqualTo("Address");
    }

    @Test
    void onlyTheNonInitiatingPartyCanRespondToDonorOffer() {
        UUID requesterId = UUID.randomUUID();
        UUID donorUserId = UUID.randomUUID();
        UUID donorId = UUID.randomUUID();
        UUID requestId = UUID.randomUUID();
        UUID connectionId = UUID.randomUUID();
        DonorConnection connection = new DonorConnection(connectionId, requestId, donorId, "requested", "donor");
        when(connectionRepository.findByIdForUpdate(connectionId)).thenReturn(Optional.of(connection));
        when(donorRepository.findById(donorId)).thenReturn(Optional.of(donor(donorId, donorUserId, true)));
        when(requestRepository.findByIdForUpdate(requestId))
                .thenReturn(Optional.of(request(requestId, requesterId, "matching")));

        assertThatThrownBy(() -> service.respond(
                new AuthUser(donorUserId, null, "seeker"), connectionId, "accepted"))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Only the other party");
        verify(connectionRepository, never()).save(any());
    }

    @Test
    void requesterConnectionListIncludesDonorOffersAndResponsePermission() {
        UUID requesterId = UUID.randomUUID();
        UUID donorUserId = UUID.randomUUID();
        UUID donorId = UUID.randomUUID();
        UUID requestId = UUID.randomUUID();
        DonorConnection connection = new DonorConnection(
                UUID.randomUUID(), requestId, donorId, "requested", "donor");
        when(donorRepository.findByUserId(requesterId)).thenReturn(Optional.empty());
        when(connectionRepository.findByRequesterId(requesterId)).thenReturn(List.of(connection));
        when(requestRepository.findByStatusInAndRequiredDateBeforeForUpdate(anyList(), any()))
                .thenReturn(List.of());
        when(requestRepository.findById(requestId))
                .thenReturn(Optional.of(request(requestId, requesterId, "matching")));
        when(donorRepository.findById(donorId)).thenReturn(Optional.of(donor(donorId, donorUserId, true)));

        List<ConnectionResponse> connections = service.listMine(
                new AuthUser(requesterId, null, "seeker"));

        assertThat(connections).singleElement().satisfies(response -> {
            assertThat(response.initiatedBy()).isEqualTo("donor");
            assertThat(response.directionLabel()).isEqualTo("Donor offered");
            assertThat(response.canRespond()).isTrue();
            assertThat(response.canDecline()).isTrue();
        });
    }

    @Test
    void outstandingConnectionCanBeDeclinedAfterAnotherConnectionMatchesTheRequest() {
        UUID requesterId = UUID.randomUUID();
        UUID donorUserId = UUID.randomUUID();
        UUID donorId = UUID.randomUUID();
        UUID requestId = UUID.randomUUID();
        UUID connectionId = UUID.randomUUID();
        BloodRequest request = request(requestId, requesterId, "matched");
        Donor donor = donor(donorId, donorUserId, true);
        DonorConnection connection = new DonorConnection(connectionId, requestId, donorId, "requested");
        when(connectionRepository.findByIdForUpdate(connectionId)).thenReturn(Optional.of(connection));
        when(connectionRepository.findById(connectionId)).thenReturn(Optional.of(connection));
        when(connectionRepository.save(connection)).thenReturn(connection);
        when(donorRepository.findById(donorId)).thenReturn(Optional.of(donor));
        when(requestRepository.findByIdForUpdate(requestId)).thenReturn(Optional.of(request));
        when(requestRepository.findById(requestId)).thenReturn(Optional.of(request));

        ConnectionResponse pendingView = service.get(new AuthUser(donorUserId, null, "seeker"), connectionId);
        assertThat(pendingView.canRespond()).isFalse();
        assertThat(pendingView.canDecline()).isTrue();

        ConnectionResponse declined = service.respond(
                new AuthUser(donorUserId, null, "seeker"), connectionId, "declined");
        assertThat(declined.status()).isEqualTo("declined");
        assertThat(request.getStatus()).isEqualTo("matched");
    }

    private static BloodRequest request(UUID id, UUID owner) {
        return request(id, owner, "pending");
    }

    private static BloodRequest request(UUID id, UUID owner, String status) {
        return new BloodRequest(id, owner, "Patient", "O+", "Hospital", "Address", "Center", null,
                1, "Requester", "5551234567", "urgent", java.time.LocalDate.now(),
                status, null, true, false);
    }

    private static Donor donor(UUID id, UUID userId, boolean consent) {
        return new Donor(id, userId, "O-", 30, "female", null, true, true, consent);
    }

    private static Profile profile(UUID id, String name, String phone, String city, String locality) {
        Profile profile = new Profile(id, name, null, "seeker");
        profile.setPhone(phone);
        profile.setCity(city);
        profile.setLocality(locality);
        return profile;
    }
}
