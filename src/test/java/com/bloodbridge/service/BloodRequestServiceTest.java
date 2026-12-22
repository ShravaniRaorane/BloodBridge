package com.bloodbridge.service;

import com.bloodbridge.entity.BloodRequest;
import com.bloodbridge.entity.Profile;
import com.bloodbridge.dto.BloodRequestCreateRequest;
import com.bloodbridge.exception.ApiException;
import com.bloodbridge.repository.BloodRequestRepository;
import com.bloodbridge.repository.DonorConnectionRepository;
import com.bloodbridge.repository.NotificationRepository;
import com.bloodbridge.repository.ProfileRepository;
import com.bloodbridge.security.AuthUser;
import org.mockito.ArgumentCaptor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.List;
import java.util.UUID;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class BloodRequestServiceTest {

    private final BloodRequestRepository requestRepository = mock(BloodRequestRepository.class);
    private final DonorConnectionRepository connectionRepository = mock(DonorConnectionRepository.class);
    private final ProfileRepository profileRepository = mock(ProfileRepository.class);
    private final NotificationRepository notificationRepository = mock(NotificationRepository.class);
    private BloodRequestService service;

    @BeforeEach
    void setUp() {
        service = new BloodRequestService(requestRepository, connectionRepository, profileRepository,
                new NotificationService(notificationRepository), new DonationCooldownService(90));
    }

    @Test
    void preventsAnotherUserFromReadingOrCancellingRequest() {
        UUID ownerId = UUID.randomUUID();
        UUID otherId = UUID.randomUUID();
        UUID requestId = UUID.randomUUID();
        when(requestRepository.findById(requestId)).thenReturn(Optional.of(request(requestId, ownerId)));

        assertThatThrownBy(() -> service.get(new AuthUser(otherId, null, "seeker"), requestId))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("do not own");
        assertThatThrownBy(() -> service.setOwnerStatus(
                new AuthUser(otherId, null, "seeker"), requestId, "cancelled"))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("do not own");
        verify(requestRepository, never()).save(any());
    }

    @Test
    void ownerCanCancelAnOpenRequestAndRepeatedCancellationConflicts() {
        UUID ownerId = UUID.randomUUID();
        UUID requestId = UUID.randomUUID();
        BloodRequest request = request(requestId, ownerId);
        when(requestRepository.findById(requestId)).thenReturn(Optional.of(request));
        when(requestRepository.save(request)).thenReturn(request);

        assertThat(service.setOwnerStatus(
                new AuthUser(ownerId, null, "seeker"), requestId, "cancelled").status())
                .isEqualTo("cancelled");
        assertThatThrownBy(() -> service.setOwnerStatus(
                new AuthUser(ownerId, null, "seeker"), requestId, "cancelled"))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Only pending or matching");
    }

    @Test
    void expiredRequestsAreClosedAndTheirOwnerIsNotified() {
        UUID ownerId = UUID.randomUUID();
        UUID requestId = UUID.randomUUID();
        BloodRequest request = request(requestId, ownerId);
        request.setRequiredDate(LocalDate.now().minusDays(1));
        when(requestRepository.findById(requestId)).thenReturn(Optional.of(request));
        when(requestRepository.save(request)).thenReturn(request);

        assertThat(service.get(new AuthUser(ownerId, null, "seeker"), requestId).status())
                .isEqualTo("expired");
        verify(requestRepository).save(request);
        verify(notificationRepository).save(argThat(notification ->
                notification.getMessage().contains("closed to new donor connections")));
    }

    @Test
    void ownerCanDeleteExpiredRequestAndItsUnresolvedConnections() {
        UUID ownerId = UUID.randomUUID();
        UUID requestId = UUID.randomUUID();
        BloodRequest request = request(requestId, ownerId);
        request.setStatus("expired");
        when(requestRepository.findById(requestId)).thenReturn(Optional.of(request));
        when(requestRepository.findByIdForUpdate(requestId)).thenReturn(Optional.of(request));
        when(connectionRepository.countByRequestIdAndStatuses(requestId, List.of("accepted", "completed")))
                .thenReturn(0L);

        service.deleteExpired(new AuthUser(ownerId, null, "seeker"), requestId);

        verify(connectionRepository).deleteAllByRequestId(requestId);
        verify(requestRepository).delete(request);
    }

    @Test
    void expiredRequestDeletionRequiresOwnerOrAdminAndProtectsAcceptedOrCompletedHistory() {
        UUID ownerId = UUID.randomUUID();
        UUID otherId = UUID.randomUUID();
        UUID requestId = UUID.randomUUID();
        BloodRequest request = request(requestId, ownerId);
        request.setStatus("expired");
        when(requestRepository.findById(requestId)).thenReturn(Optional.of(request));
        when(requestRepository.findByIdForUpdate(requestId)).thenReturn(Optional.of(request));
        when(connectionRepository.countByRequestIdAndStatuses(requestId, List.of("accepted", "completed")))
                .thenReturn(1L);

        assertThatThrownBy(() -> service.deleteExpired(new AuthUser(otherId, null, "seeker"), requestId))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("do not own");
        assertThatThrownBy(() -> service.deleteExpired(new AuthUser(ownerId, null, "seeker"), requestId))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("accepted or completed");

        verify(connectionRepository, never()).deleteAllByRequestId(requestId);
        verify(requestRepository, never()).delete(request);
    }

    @Test
    void adminCanDeleteExpiredRequest() {
        UUID ownerId = UUID.randomUUID();
        UUID adminId = UUID.randomUUID();
        UUID requestId = UUID.randomUUID();
        BloodRequest request = request(requestId, ownerId);
        request.setStatus("expired");
        when(requestRepository.findById(requestId)).thenReturn(Optional.of(request));
        when(requestRepository.findByIdForUpdate(requestId)).thenReturn(Optional.of(request));
        when(connectionRepository.countByRequestIdAndStatuses(requestId, List.of("accepted", "completed")))
                .thenReturn(0L);

        service.deleteExpired(new AuthUser(adminId, null, "admin"), requestId);

        verify(connectionRepository).deleteAllByRequestId(requestId);
        verify(requestRepository).delete(request);
    }

    @Test
    void cannotDeleteARequestBeforeItExpires() {
        UUID ownerId = UUID.randomUUID();
        UUID requestId = UUID.randomUUID();
        BloodRequest request = request(requestId, ownerId);
        request.setStatus("matching");
        when(requestRepository.findById(requestId)).thenReturn(Optional.of(request));
        when(requestRepository.findByIdForUpdate(requestId)).thenReturn(Optional.of(request));

        assertThatThrownBy(() -> service.deleteExpired(new AuthUser(ownerId, null, "seeker"), requestId))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Only expired");

        verifyNoInteractions(connectionRepository);
        verify(requestRepository, never()).delete(request);
    }

    @Test
    void scheduledExpiryClosesOnlyOverdueActiveRequests() {
        BloodRequest overdue = request(UUID.randomUUID(), UUID.randomUUID());
        overdue.setRequiredDate(LocalDate.now().minusDays(1));
        when(requestRepository.findByStatusInAndRequiredDateBeforeForUpdate(anyList(), any()))
                .thenReturn(java.util.List.of(overdue));
        when(requestRepository.save(overdue)).thenReturn(overdue);

        service.expireOverdueRequests();

        assertThat(overdue.getStatus()).isEqualTo("expired");
        verify(notificationRepository).save(any());
    }

    @Test
    void listingRequestsDoesNotRunTheScheduledBulkExpiryWrite() {
        UUID ownerId = UUID.randomUUID();
        Profile profile = new Profile(ownerId, "Seeker", "seeker@example.com", "seeker");
        BloodRequest request = request(UUID.randomUUID(), ownerId);
        when(profileRepository.findById(ownerId)).thenReturn(Optional.of(profile));
        when(requestRepository.findByRequesterIdOrderByCreatedAtDesc(ownerId))
                .thenReturn(java.util.List.of(request));

        assertThat(service.listMine(new AuthUser(ownerId, null, "seeker")))
                .hasSize(1);
        verify(requestRepository, never())
                .findByStatusInAndRequiredDateBeforeForUpdate(anyList(), any());
    }

    @Test
    void requestRequiresConsentAndStartsPendingWithSubmissionNotification() {
        UUID userId = UUID.randomUUID();
        Profile profile = new Profile(userId, "Seeker", "seeker@example.com", "seeker");
        when(profileRepository.findById(userId)).thenReturn(Optional.of(profile));
        when(requestRepository.save(any(BloodRequest.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        AuthUser user = new AuthUser(userId, null, "seeker");
        BloodRequestCreateRequest withoutConsent = createInput(false);

        assertThatThrownBy(() -> service.create(user, withoutConsent))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Consent is required");
        verify(requestRepository, never()).save(any());

        var created = service.create(user, createInput(true, true));
        assertThat(created.status()).isEqualTo("pending");
        assertThat(created.latitude()).isEqualTo(40.0);
        assertThat(created.longitude()).isEqualTo(-74.0);
        assertThat(created.radiusKm()).isEqualTo(10);
        ArgumentCaptor<BloodRequest> savedRequest = ArgumentCaptor.forClass(BloodRequest.class);
        verify(requestRepository).save(savedRequest.capture());
        assertThat(savedRequest.getValue().isShareAdditionalDetails()).isTrue();
        verify(notificationRepository).save(any());
    }

    private static BloodRequestCreateRequest createInput(boolean consent) {
        return createInput(consent, false);
    }

    private static BloodRequestCreateRequest createInput(boolean consent, boolean shareAdditionalDetails) {
        return new BloodRequestCreateRequest("Patient", "O+", 2, "Hospital", "Street",
                "City", "Locality", "Contact", "5551234567", "urgent",
                LocalDate.now(), "Details", consent, 40.0, -74.0, null, shareAdditionalDetails);
    }

    private static BloodRequest request(UUID id, UUID owner) {
        return new BloodRequest(id, owner, "Patient", "O+", "Hospital", "Address", "City", null,
                1, "Contact", "5551234567", "urgent", java.time.LocalDate.now(),
                "pending", null, true, false);
    }
}
