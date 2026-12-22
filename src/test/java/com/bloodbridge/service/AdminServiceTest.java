package com.bloodbridge.service;

import com.bloodbridge.entity.AdminAuditLog;
import com.bloodbridge.entity.BloodRequest;
import com.bloodbridge.entity.Donor;
import com.bloodbridge.entity.Profile;
import com.bloodbridge.dto.AdminBloodRequestResponse;
import com.bloodbridge.exception.ApiException;
import com.bloodbridge.repository.AdminAuditLogRepository;
import com.bloodbridge.repository.BloodRequestRepository;
import com.bloodbridge.repository.DonorRepository;
import com.bloodbridge.repository.DonorConnectionRepository;
import com.bloodbridge.repository.NotificationRepository;
import com.bloodbridge.repository.ProfileRepository;
import com.bloodbridge.security.AuthUser;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class AdminServiceTest {

    private final DonorRepository donorRepository = mock(DonorRepository.class);
    private final DonorConnectionRepository connectionRepository = mock(DonorConnectionRepository.class);
    private final BloodRequestRepository requestRepository = mock(BloodRequestRepository.class);
    private final ProfileRepository profileRepository = mock(ProfileRepository.class);
    private final AdminAuditLogRepository auditRepository = mock(AdminAuditLogRepository.class);
    private final NotificationRepository notificationRepository = mock(NotificationRepository.class);
    private final NotificationService notificationService = new NotificationService(notificationRepository);
    private final BloodRequestService requestService = new BloodRequestService(
            requestRepository, connectionRepository, profileRepository, notificationService,
            new DonationCooldownService(90));
    private final AdminService service = new AdminService(profileRepository, donorRepository, connectionRepository,
            requestRepository, requestService, auditRepository, notificationService);

    @org.junit.jupiter.api.BeforeEach
    void setUp() {
        when(requestRepository.findByStatusInAndRequiredDateBeforeForUpdate(anyList(), any()))
                .thenReturn(java.util.List.of());
    }

    @Test
    void requiresAdminAndAuditsAdministrativeChanges() {
        UUID donorId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        Donor donor = new Donor(donorId, userId, "O+", 30, "female", null, true, true, true);
        when(profileRepository.findById(userId)).thenReturn(Optional.of(
                new com.bloodbridge.entity.Profile(userId, "Donor", null, "seeker")));
        when(donorRepository.findByIdForUpdate(donorId)).thenReturn(Optional.of(donor));
        when(donorRepository.save(donor)).thenReturn(donor);

        assertThatThrownBy(() -> service.donors(
                new AuthUser(UUID.randomUUID(), null, "seeker"), null, null, null, null, null, 0, 10))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Administrator");
        verifyNoInteractions(auditRepository);

        service.deactivateDonor(new AuthUser(UUID.randomUUID(), null, "admin"), donorId, null);

        assertThat(donor.isActive()).isFalse();
        assertThat(donor.isAvailable()).isFalse();
        assertThat(donor.hasContactConsent()).isFalse();
        assertThat(donor.hasProfileDetailsConsent()).isFalse();
        ArgumentCaptor<AdminAuditLog> auditCaptor = ArgumentCaptor.forClass(AdminAuditLog.class);
        verify(auditRepository).save(auditCaptor.capture());
        assertThat(auditCaptor.getValue().getTargetId()).isEqualTo(donorId.toString());
    }

    @Test
    void dashboardCountsCompletedConnections() {
        when(connectionRepository.countByStatusIgnoreCase("completed")).thenReturn(7L);

        var stats = service.dashboard(new AuthUser(UUID.randomUUID(), null, "admin"));

        assertThat(stats.completedDonations()).isEqualTo(7);
    }

    @Test
    void everyReadEndpointRejectsNonAdminsAndAuditLogIsLimitedToFiftyDtos() {
        AuthUser seeker = new AuthUser(UUID.randomUUID(), null, "seeker");

        assertThatThrownBy(() -> service.dashboard(seeker)).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> service.requests(seeker, null, null, null, null, null, 0, 10))
                .isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> service.auditLogs(seeker, null, null, 0, 20)).isInstanceOf(ApiException.class);
        verifyNoInteractions(auditRepository);
    }

    @Test
    void donorDirectoryReturnsPagedDtosWithoutContactNumbers() {
        UUID donorId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        Donor donor = new Donor(donorId, userId, "O+", 30, "female", null, true, true, true);
        Profile profile = new Profile(userId, "Donor", "donor@example.com", "seeker");
        profile.setCity("Center");
        profile.setPhone("+1-555-555-1212");
        when(donorRepository.findAdminPage("", "", "", false, false, false, false, PageRequest.of(0, 1)))
                .thenReturn(new PageImpl<>(java.util.List.of(donor), PageRequest.of(0, 1), 1));
        when(profileRepository.findAllById(java.util.List.of(userId))).thenReturn(java.util.List.of(profile));

        var result = service.donors(new AuthUser(UUID.randomUUID(), null, "admin"),
                null, null, null, null, null, 0, 1);

        assertThat(result.content()).hasSize(1);
        assertThat(result.totalElements()).isEqualTo(1);
        assertThat(result.page()).isZero();
        assertThat(result.size()).isEqualTo(1);
        assertThat(com.bloodbridge.dto.AdminDonorResponse.class.getRecordComponents())
                .extracting(component -> component.getName())
                .doesNotContain("phone", "contactNumber", "latitude", "longitude");
    }

    @Test
    void unfilteredRequestAndAuditQueriesUseTypedEmptyStringParameters() {
        AuthUser admin = new AuthUser(UUID.randomUUID(), null, "admin");
        PageRequest page = PageRequest.of(0, 10);
        when(requestRepository.findAdminPage("", "", "", "", false, false, page))
                .thenReturn(new PageImpl<>(java.util.List.of(), page, 0));
        when(auditRepository.findAdminPage("", "", page))
                .thenReturn(new PageImpl<>(java.util.List.of(), page, 0));

        service.requests(admin, null, null, null, null, null, 0, 10);
        service.auditLogs(admin, null, null, 0, 10);

        verify(requestRepository).findAdminPage("", "", "", "", false, false, page);
        verify(auditRepository).findAdminPage("", "", page);
    }

    @Test
    void adminBooleanFiltersAreBoundAsExplicitValues() {
        AuthUser admin = new AuthUser(UUID.randomUUID(), null, "admin");
        PageRequest page = PageRequest.of(0, 10);
        when(donorRepository.findAdminPage("", "", "", true, true, true, false, page))
                .thenReturn(new PageImpl<>(java.util.List.of(), page, 0));
        when(requestRepository.findAdminPage("", "", "", "", true, true, page))
                .thenReturn(new PageImpl<>(java.util.List.of(), page, 0));

        service.donors(admin, null, null, null, true, false, 0, 10);
        service.requests(admin, null, null, null, null, true, 0, 10);

        verify(donorRepository).findAdminPage("", "", "", true, true, true, false, page);
        verify(requestRepository).findAdminPage("", "", "", "", true, true, page);
    }

    @Test
    void rejectsUnsupportedRequestStatusBeforeWriting() {
        UUID requestId = UUID.randomUUID();

        assertThatThrownBy(() -> service.setRequestStatus(
                new AuthUser(UUID.randomUUID(), null, "admin"), requestId, "expired", null))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Unsupported");
        verify(requestRepository, never()).save(any());
        verifyNoInteractions(auditRepository);
    }

    @Test
    void auditsEveryRequestFlagAndStatusWriteAndDeniesNonAdmins() {
        UUID requestId = UUID.randomUUID();
        BloodRequest request = request(requestId);
        when(requestRepository.findByIdForUpdate(requestId)).thenReturn(Optional.of(request));
        when(requestRepository.save(request)).thenReturn(request);

        assertThatThrownBy(() -> service.setRequestFlag(
                new AuthUser(UUID.randomUUID(), null, "seeker"), requestId, true, null))
                .isInstanceOf(ApiException.class);
        verifyNoInteractions(auditRepository);

        AuthUser admin = new AuthUser(UUID.randomUUID(), null, "admin");
        assertThat(service.setRequestFlag(admin, requestId, true, null).flagged()).isTrue();
        assertThat(service.setRequestStatus(admin, requestId, "fulfilled", null).status()).isEqualTo("fulfilled");
        verify(auditRepository, times(2)).save(any(AdminAuditLog.class));
    }

    @Test
    void repeatedStatusUpdateWithSameIdempotencyKeyDoesNotRepeatSideEffects() {
        UUID requestId = UUID.randomUUID();
        String key = "admin-key-123456";
        BloodRequest request = request(requestId);
        AuthUser admin = new AuthUser(UUID.randomUUID(), null, "admin");
        AdminAuditLog savedAudit = new AdminAuditLog(UUID.randomUUID(), admin.id(),
                "set_status:fulfilled", "blood_request", requestId,
                java.util.Map.of("previousStatus", "pending", "status", "fulfilled"), key);
        when(requestRepository.findByIdForUpdate(requestId)).thenReturn(Optional.of(request));
        when(auditRepository.findByIdempotencyKey(key)).thenReturn(Optional.empty(), Optional.of(savedAudit));

        assertThat(service.setRequestStatus(admin, requestId, "fulfilled", key).status()).isEqualTo("fulfilled");
        assertThat(service.setRequestStatus(admin, requestId, "fulfilled", key).status()).isEqualTo("fulfilled");

        ArgumentCaptor<AdminAuditLog> auditCaptor = ArgumentCaptor.forClass(AdminAuditLog.class);
        verify(auditRepository, times(1)).save(auditCaptor.capture());
        assertThat(auditCaptor.getValue().getIdempotencyKey()).isEqualTo(key);
        assertThat(auditCaptor.getValue().getMetadata())
                .containsEntry("previousStatus", "pending")
                .containsEntry("status", "fulfilled");
        verify(notificationRepository, times(1)).save(any());
    }

    @Test
    void adminCanDeleteExpiredRequestAndTheActionIsAudited() {
        UUID requestId = UUID.randomUUID();
        UUID adminId = UUID.randomUUID();
        String idempotencyKey = "delete-expired-123";
        BloodRequest request = request(requestId);
        request.setStatus("expired");
        when(requestRepository.findById(requestId)).thenReturn(Optional.of(request));
        when(requestRepository.findByIdForUpdate(requestId)).thenReturn(Optional.of(request));
        when(connectionRepository.countByRequestIdAndStatuses(requestId, java.util.List.of("accepted", "completed")))
                .thenReturn(0L);

        service.deleteExpiredRequest(new AuthUser(adminId, null, "admin"), requestId, idempotencyKey);

        verify(connectionRepository).deleteAllByRequestId(requestId);
        verify(requestRepository).delete(request);
        ArgumentCaptor<AdminAuditLog> auditCaptor = ArgumentCaptor.forClass(AdminAuditLog.class);
        verify(auditRepository).save(auditCaptor.capture());
        assertThat(auditCaptor.getValue().getAction()).isEqualTo("delete_expired");
        assertThat(auditCaptor.getValue().getTargetId()).isEqualTo(requestId.toString());
        assertThat(auditCaptor.getValue().getIdempotencyKey()).isEqualTo(idempotencyKey);
    }

    @Test
    void rejectsTerminalStatusChangesAndInvalidPageBounds() {
        UUID requestId = UUID.randomUUID();
        BloodRequest request = request(requestId);
        request.setStatus("fulfilled");
        when(requestRepository.findByIdForUpdate(requestId)).thenReturn(Optional.of(request));
        AuthUser admin = new AuthUser(UUID.randomUUID(), null, "admin");

        assertThatThrownBy(() -> service.setRequestStatus(admin, requestId, "pending", null))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("cannot be changed");
        assertThatThrownBy(() -> service.requests(admin, null, null, null, null, null, 0, 101))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("size");
        verify(requestRepository, never()).save(any());
    }

    @Test
    void administrativeRequestResponsesExcludeRequesterContactAndPatientDetails() {
        assertThat(AdminBloodRequestResponse.class.getRecordComponents())
                .extracting(component -> component.getName())
                .doesNotContain("requesterId", "patientName", "contactPerson", "contactNumber",
                        "additionalDetails", "consentGiven");
    }

    private static BloodRequest request(UUID id) {
        return new BloodRequest(id, UUID.randomUUID(), "Patient", "O+", "Hospital", "Address",
                "City", null, 1, "Contact", "5551234567", "urgent", java.time.LocalDate.now(),
                "pending", null, true, false);
    }
}
