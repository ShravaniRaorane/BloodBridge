package com.bloodbridge.service;

import com.bloodbridge.dsa.BloodCompatibilityService;
import com.bloodbridge.dsa.RequestPriorityQueue;
import com.bloodbridge.dto.DonationRequestResponse;
import com.bloodbridge.dto.DonationRequestsPageResponse;
import com.bloodbridge.entity.BloodRequest;
import com.bloodbridge.entity.Donor;
import com.bloodbridge.entity.DonorConnection;
import com.bloodbridge.entity.Notification;
import com.bloodbridge.exception.ApiException;
import com.bloodbridge.repository.BloodRequestRepository;
import com.bloodbridge.repository.DonorConnectionRepository;
import com.bloodbridge.repository.DonorRepository;
import com.bloodbridge.repository.NotificationRepository;
import com.bloodbridge.repository.ProfileRepository;
import com.bloodbridge.security.AuthUser;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.assertj.core.api.ThrowableAssert;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class DonateServiceTest {

    private final BloodRequestRepository requestRepository = mock(BloodRequestRepository.class);
    private final DonorRepository donorRepository = mock(DonorRepository.class);
    private final DonorConnectionRepository connectionRepository = mock(DonorConnectionRepository.class);
    private final NotificationRepository notificationRepository = mock(NotificationRepository.class);
    private final NotificationService notificationService = new NotificationService(notificationRepository);
    private final BloodRequestService requestService = new BloodRequestService(
            requestRepository, connectionRepository, mock(ProfileRepository.class), notificationService,
            new DonationCooldownService(90));
    private final ConnectionService connectionService = mock(ConnectionService.class);
    private final DonateService service = new DonateService(requestRepository, donorRepository, connectionRepository,
            requestService, notificationService, new BloodCompatibilityService(), connectionService);

    @Test
    void listsCompatibleNonOwnedRequestsInPriorityOrderWithoutPrivateFields() {
        UUID userId = UUID.randomUUID();
        UUID donorId = UUID.randomUUID();
        Donor donor = donor(donorId, userId, "A+", true, true);
        BloodRequest critical = request(UUID.randomUUID(), UUID.randomUUID(), "A+", "critical");
        critical.setAdditionalDetails("Shareable request details");
        critical.setShareAdditionalDetails(true);
        BloodRequest normal = request(UUID.randomUUID(), UUID.randomUUID(), "AB+", "normal");
        normal.setAdditionalDetails("Private additional details");
        BloodRequest incompatible = request(UUID.randomUUID(), UUID.randomUUID(), "O-", "urgent");
        BloodRequest ownRequest = request(UUID.randomUUID(), userId, "A+", "urgent");
        BloodRequest flagged = request(UUID.randomUUID(), UUID.randomUUID(), "A+", "urgent");
        flagged.setFlagged(true);
        BloodRequest cancelled = request(UUID.randomUUID(), UUID.randomUUID(), "A+", "urgent");
        cancelled.setStatus("cancelled");
        BloodRequest expired = request(UUID.randomUUID(), UUID.randomUUID(), "A+", "urgent");
        expired.setRequiredDate(LocalDate.now().minusDays(1));
        DonorConnection priorOffer = new DonorConnection(
                UUID.randomUUID(), critical.getId(), donorId, "requested", "donor");
        when(donorRepository.findByUserId(userId)).thenReturn(Optional.of(donor));
        candidates(normal, critical, incompatible, ownRequest, flagged, cancelled, expired);
        when(connectionRepository.findByDonorIdAndRequestIdIn(eq(donorId), anyList())).thenReturn(List.of(priorOffer));

        var result = service.requests(new AuthUser(userId, null, "seeker"),
                null, null, null, null, null, null, null, false, "urgency", 0, 10);

        assertThat(result.items()).extracting(DonationRequestResponse::requestId)
                .containsExactly(critical.getId(), normal.getId());
        assertThat(result.items().getFirst().alreadyOffered()).isTrue();
        assertThat(result.items().getFirst().hospitalAddress()).isEqualTo("Private address");
        assertThat(result.items().getFirst().additionalDetails()).isEqualTo("Shareable request details");
        assertThat(result.items().get(1).additionalDetails()).isNull();
        assertThat(java.util.Arrays.stream(DonationRequestResponse.class.getRecordComponents())
                .map(java.lang.reflect.RecordComponent::getName))
                .doesNotContain("patientName", "contactPerson", "contactNumber")
                .contains("hospitalAddress", "additionalDetails");
        assertThat(result.options().bloodGroups()).containsExactly("A+", "AB+");
        assertThat(result.options().cities()).containsExactly("City");
    }

    @Test
    void donorMustHaveAnActiveProfileToBrowse() {
        UUID userId = UUID.randomUUID();
        when(donorRepository.findByUserId(userId)).thenReturn(Optional.empty());

        assertConflict(() -> service.requests(new AuthUser(userId, null, "seeker"),
                        null, null, null, null, null, null, null, false, "urgency", 0, 10),
                "Register as a donor first");
    }

    @Test
    void appliesAllTextAndValueFiltersAfterTrimming() {
        UUID userId = UUID.randomUUID();
        BloodRequest matching = request(UUID.randomUUID(), UUID.randomUUID(), "O+", "critical");
        matching.setCity("New York");
        matching.setLocality("Manhattan");
        matching.setHospitalName("Central Memorial Center");
        matching.setUnitsRequired(5);
        matching.setRequiredDate(LocalDate.now().plusDays(3));
        BloodRequest nonmatching = request(UUID.randomUUID(), UUID.randomUUID(), "AB+", "normal");
        nonmatching.setCity("Yorkshire");
        when(donorRepository.findByUserId(userId)).thenReturn(Optional.of(
                donor(UUID.randomUUID(), userId, "O-", true, true)));
        candidates(matching, nonmatching);

        var result = service.requests(new AuthUser(userId, null, "seeker"), "O+", " YORK ", " manhat ",
                "CRITICAL, urgent", "3", " MEMORIAL ", 4, false, "urgency", 0, 10);

        assertThat(result.items()).extracting(DonationRequestResponse::requestId)
                .containsExactly(matching.getId());
    }

    @Test
    void appliesEachDonationFilterIndependently() {
        UUID userId = UUID.randomUUID();
        AuthUser user = new AuthUser(userId, null, "seeker");
        when(donorRepository.findByUserId(userId)).thenReturn(Optional.of(
                donor(UUID.randomUUID(), userId, "O-", true, true)));
        BloodRequest matching = request(UUID.randomUUID(), UUID.randomUUID(), "O+", "critical");
        matching.setCity("New York");
        matching.setLocality("North Manhattan");
        matching.setHospitalName("Central Memorial Center");
        matching.setUnitsRequired(5);
        matching.setRequiredDate(LocalDate.now().plusDays(3));
        candidates(matching);

        assertThat(service.requests(user, "O+", null, null, null, null, null,
                null, false, "urgency", 0, 10).totalItems()).isEqualTo(1);
        assertThat(service.requests(user, null, "York", null, null, null, null,
                null, false, "urgency", 0, 10).totalItems()).isEqualTo(1);
        assertThat(service.requests(user, null, null, "Manhattan", null, null, null,
                null, false, "urgency", 0, 10).totalItems()).isEqualTo(1);
        assertThat(service.requests(user, null, null, null, "critical", null, null,
                null, false, "urgency", 0, 10).totalItems()).isEqualTo(1);
        assertThat(service.requests(user, null, null, null, null, "3", null,
                null, false, "urgency", 0, 10).totalItems()).isEqualTo(1);
        assertThat(service.requests(user, null, null, null, null, null, "Memorial",
                null, false, "urgency", 0, 10).totalItems()).isEqualTo(1);
        assertThat(service.requests(user, null, null, null, null, null, null,
                5, false, "urgency", 0, 10).totalItems()).isEqualTo(1);
        assertThat(service.requests(user, null, null, null, null, "0", null,
                null, false, "urgency", 0, 10).totalItems()).isZero();
        assertThat(service.requests(user, null, null, null, null, null, null,
                6, false, "urgency", 0, 10).totalItems()).isZero();
    }

    @Test
    void neededWithinDaysSupportsTodayThreeSevenAndIgnoresOtherValues() {
        UUID userId = UUID.randomUUID();
        Donor donor = donor(UUID.randomUUID(), userId, "O-", true, true);
        when(donorRepository.findByUserId(userId)).thenReturn(Optional.of(donor));
        BloodRequest today = request(UUID.randomUUID(), UUID.randomUUID(), "O+", "critical");
        BloodRequest inThreeDays = request(UUID.randomUUID(), UUID.randomUUID(), "O+", "urgent");
        inThreeDays.setRequiredDate(LocalDate.now().plusDays(3));
        BloodRequest inSevenDays = request(UUID.randomUUID(), UUID.randomUUID(), "O+", "normal");
        inSevenDays.setRequiredDate(LocalDate.now().plusDays(7));
        BloodRequest inEightDays = request(UUID.randomUUID(), UUID.randomUUID(), "O+", "critical");
        inEightDays.setRequiredDate(LocalDate.now().plusDays(8));
        candidates(today, inThreeDays, inSevenDays, inEightDays);

        assertThat(requests(userId, "0").totalItems()).isEqualTo(1);
        assertThat(requests(userId, "3").totalItems()).isEqualTo(2);
        assertThat(requests(userId, "7").totalItems()).isEqualTo(3);
        assertThat(requests(userId, "5").totalItems()).isEqualTo(4);
    }

    @Test
    void hideOfferedExcludesExistingOffers() {
        UUID userId = UUID.randomUUID();
        Donor donor = donor(UUID.randomUUID(), userId, "O-", true, true);
        BloodRequest offered = request(UUID.randomUUID(), UUID.randomUUID(), "O+", "urgent");
        BloodRequest other = request(UUID.randomUUID(), UUID.randomUUID(), "O+", "normal");
        when(donorRepository.findByUserId(userId)).thenReturn(Optional.of(donor));
        candidates(offered, other);
        when(connectionRepository.findByDonorIdAndRequestIdIn(eq(donor.getId()), anyList()))
                .thenReturn(List.of(new DonorConnection(UUID.randomUUID(), offered.getId(),
                        donor.getId(), "requested", "donor")));

        var result = service.requests(new AuthUser(userId, null, "seeker"),
                null, null, null, null, null, null, null, true, "urgency", 0, 10);

        assertThat(result.items()).extracting(DonationRequestResponse::requestId).containsExactly(other.getId());
        assertThat(result.totalItems()).isEqualTo(1);
    }

    @Test
    void sortsByUrgencyDateAndNewestAndPaginatesResults() {
        UUID userId = UUID.randomUUID();
        when(donorRepository.findByUserId(userId)).thenReturn(Optional.of(
                donor(UUID.randomUUID(), userId, "O-", true, true)));
        BloodRequest critical = createdRequest("critical", LocalDate.now().plusDays(5), "2026-01-01T00:00:00Z");
        BloodRequest urgent = createdRequest("urgent", LocalDate.now().plusDays(1), "2026-02-01T00:00:00Z");
        BloodRequest normal = createdRequest("normal", LocalDate.now().plusDays(1), "2026-03-01T00:00:00Z");
        candidates(critical, urgent, normal);

        assertThat(requests(userId, null).items()).extracting(DonationRequestResponse::requestId)
                .containsExactly(critical.getId(), urgent.getId(), normal.getId());
        var dateOrdered = service.requests(new AuthUser(userId, null, "seeker"),
                null, null, null, null, null, null, null, false, "date", 0, 10);
        assertThat(dateOrdered.items()).extracting(DonationRequestResponse::requestId)
                .containsExactly(urgent.getId(), normal.getId(), critical.getId());
        var newestFirstPage = service.requests(new AuthUser(userId, null, "seeker"),
                null, null, null, null, null, null, null, false, "newest", 0, 2);
        var newestSecondPage = service.requests(new AuthUser(userId, null, "seeker"),
                null, null, null, null, null, null, null, false, "newest", 1, 2);
        assertThat(newestFirstPage.items()).extracting(DonationRequestResponse::requestId)
                .containsExactly(normal.getId(), urgent.getId());
        assertThat(newestSecondPage.items()).extracting(DonationRequestResponse::requestId)
                .containsExactly(critical.getId());
        assertThat(newestSecondPage.page()).isEqualTo(1);
        assertThat(newestSecondPage.size()).isEqualTo(2);
        assertThat(newestSecondPage.totalItems()).isEqualTo(3);
        assertThat(newestSecondPage.totalPages()).isEqualTo(2);
    }

    @Test
    void invalidFilterValuesAndPaginationLimitsReturnBadRequest() {
        UUID userId = UUID.randomUUID();
        when(donorRepository.findByUserId(userId)).thenReturn(Optional.of(
                donor(UUID.randomUUID(), userId, "A+", true, true)));
        AuthUser user = new AuthUser(userId, null, "seeker");

        assertBadRequest(() -> service.requests(user, "O-", null, null, null, null, null,
                null, false, "urgency", 0, 10));
        assertBadRequest(() -> service.requests(user, null, null, null, "emergency", null, null,
                null, false, "urgency", 0, 10));
        assertBadRequest(() -> service.requests(user, null, null, null, "critical,", null, null,
                null, false, "urgency", 0, 10));
        assertBadRequest(() -> service.requests(user, null, null, null, null, null, null,
                21, false, "urgency", 0, 10));
        assertBadRequest(() -> service.requests(user, null, null, null, null, null, null,
                null, false, "priority", 0, 10));
        assertBadRequest(() -> service.requests(user, null, null, null, null, null, null,
                null, false, "urgency", -1, 10));
        assertBadRequest(() -> service.requests(user, null, null, null, null, null, null,
                null, false, "urgency", 0, 51));
    }

    @Test
    void duplicateOfferReturnsConflictWithSpecificMessage() {
        UUID userId = UUID.randomUUID();
        UUID requestId = UUID.randomUUID();
        Donor donor = donor(UUID.randomUUID(), userId, "O-", true, true);
        when(donorRepository.findByUserId(userId)).thenReturn(Optional.of(donor));
        when(requestRepository.findByIdForUpdate(requestId))
                .thenReturn(Optional.of(request(requestId, UUID.randomUUID(), "O+", "urgent")));
        when(connectionRepository.existsByRequestIdAndDonorId(requestId, donor.getId())).thenReturn(true);

        assertConflict(() -> service.offer(new AuthUser(userId, null, "seeker"), requestId),
                "You already offered for this request");
        verify(connectionRepository, never()).save(any());
    }

    @Test
    void incompatibleOfferIsRejected() {
        UUID userId = UUID.randomUUID();
        UUID requestId = UUID.randomUUID();
        Donor donor = donor(UUID.randomUUID(), userId, "A+", true, true);
        when(donorRepository.findByUserId(userId)).thenReturn(Optional.of(donor));
        when(requestRepository.findByIdForUpdate(requestId))
                .thenReturn(Optional.of(request(requestId, UUID.randomUUID(), "O-", "urgent")));

        assertConflict(() -> service.offer(new AuthUser(userId, null, "seeker"), requestId),
                "not compatible");
        verify(connectionRepository, never()).save(any());
    }

    @Test
    void offerCreatesDonorInitiatedConnectionAndNotifiesRequester() {
        UUID userId = UUID.randomUUID();
        UUID requesterId = UUID.randomUUID();
        UUID requestId = UUID.randomUUID();
        Donor donor = donor(UUID.randomUUID(), userId, "O-", true, true);
        BloodRequest request = request(requestId, requesterId, "O+", "urgent");
        when(donorRepository.findByUserId(userId)).thenReturn(Optional.of(donor));
        when(requestRepository.findByIdForUpdate(requestId)).thenReturn(Optional.of(request));
        when(requestRepository.findById(requestId)).thenReturn(Optional.of(request));
        when(requestRepository.save(request)).thenReturn(request);
        when(connectionRepository.existsByRequestIdAndDonorId(requestId, donor.getId())).thenReturn(false);
        when(connectionRepository.save(any(DonorConnection.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(notificationRepository.save(any(Notification.class))).thenAnswer(invocation -> invocation.getArgument(0));

        service.offer(new AuthUser(userId, null, "seeker"), requestId);

        verify(connectionRepository).save(argThat(connection -> "donor".equals(connection.getInitiatedBy())));
        assertThat(request.getStatus()).isEqualTo("matching");
        verify(notificationRepository, atLeastOnce()).save(argThat(notification ->
                requesterId.equals(notification.getUserId())
                        && notification.getMessage().equals("A donor offered to help with your O+ request")));
    }

    private static BloodRequest request(UUID id, UUID owner, String group, String urgency) {
        return new BloodRequest(id, owner, "Private patient", group, "City Hospital", "Private address",
                "City", "Locality", 2, "Private contact", "555-0100", urgency,
                LocalDate.now(), "pending", null, true, false);
    }

    private DonationRequestsPageResponse requests(UUID userId, String days) {
        return service.requests(new AuthUser(userId, null, "seeker"),
                null, null, null, null, days, null, null, false, "urgency", 0, 10);
    }

    private void candidates(BloodRequest... requests) {
        List<BloodRequest> allRequests = List.of(requests);
        when(connectionRepository.findByDonorIdAndRequestIdIn(any(), anyList())).thenReturn(List.of());
        when(requestRepository.findDonationCities(any(UUID.class), any(LocalDate.class), anyList()))
                .thenAnswer(invocation -> {
                    UUID requesterId = invocation.getArgument(0);
                    LocalDate today = invocation.getArgument(1);
                    List<String> groups = invocation.getArgument(2);
                    return allRequests.stream()
                            .filter(request -> isBaseCandidate(request, requesterId, today, groups))
                            .map(BloodRequest::getCity)
                            .filter(city -> city != null && !city.isBlank())
                            .distinct()
                            .toList();
                });
        when(requestRepository.findDonationPage(
                any(UUID.class), any(UUID.class), any(LocalDate.class), anyList(),
                anyString(), anyString(), anyString(), anyBoolean(), anyList(), anyInt(),
                any(LocalDate.class), anyString(), anyInt(), anyBoolean(), anyString(), any(Pageable.class)))
                .thenAnswer(invocation -> {
                    UUID requesterId = invocation.getArgument(0);
                    UUID donorId = invocation.getArgument(1);
                    LocalDate today = invocation.getArgument(2);
                    List<String> groups = invocation.getArgument(3);
                    String bloodGroup = invocation.getArgument(4);
                    String city = invocation.getArgument(5);
                    String locality = invocation.getArgument(6);
                    boolean filterUrgency = invocation.getArgument(7);
                    List<String> urgencies = invocation.getArgument(8);
                    int neededWithinDays = invocation.getArgument(9);
                    LocalDate requiredBy = invocation.getArgument(10);
                    String hospital = invocation.getArgument(11);
                    int minUnits = invocation.getArgument(12);
                    boolean hideOffered = invocation.getArgument(13);
                    String sort = invocation.getArgument(14);
                    Pageable pageable = invocation.getArgument(15);

                    List<BloodRequest> filtered = allRequests.stream()
                            .filter(request -> isBaseCandidate(request, requesterId, today, groups))
                            .filter(request -> bloodGroup.isEmpty()
                                    || bloodGroup.equalsIgnoreCase(request.getBloodGroup()))
                            .filter(request -> containsIgnoreCase(request.getCity(), city))
                            .filter(request -> containsIgnoreCase(request.getLocality(), locality))
                            .filter(request -> !filterUrgency
                                    || urgencies.contains(request.getUrgency().toLowerCase(Locale.ROOT)))
                            .filter(request -> neededWithinDays < 0
                                    || !request.getRequiredDate().isAfter(requiredBy))
                            .filter(request -> containsIgnoreCase(request.getHospitalName(), hospital))
                            .filter(request -> minUnits == 0 || request.getUnitsRequired() >= minUnits)
                            .toList();
                    if (hideOffered && !filtered.isEmpty()) {
                        Set<UUID> offeredIds = connectionRepository.findByDonorIdAndRequestIdIn(donorId,
                                        filtered.stream().map(BloodRequest::getId).toList()).stream()
                                .map(DonorConnection::getRequestId)
                                .collect(java.util.stream.Collectors.toSet());
                        filtered = filtered.stream()
                                .filter(request -> !offeredIds.contains(request.getId()))
                                .toList();
                    }
                    List<BloodRequest> ordered = orderForTest(filtered, sort);
                    int from = (int) Math.min(pageable.getOffset(), ordered.size());
                    int to = Math.min(from + pageable.getPageSize(), ordered.size());
                    return new PageImpl<>(ordered.subList(from, to), pageable, ordered.size());
                });
    }

    private static boolean isBaseCandidate(BloodRequest request, UUID requesterId, LocalDate today,
                                           List<String> compatibleGroups) {
        return request.getRequesterId() != null
                && !request.getRequesterId().equals(requesterId)
                && request.getRequiredDate() != null
                && !request.getRequiredDate().isBefore(today)
                && !request.isFlagged()
                && Set.of("pending", "matching").contains(request.getStatus().toLowerCase(Locale.ROOT))
                && compatibleGroups.stream().anyMatch(group -> group.equalsIgnoreCase(request.getBloodGroup()));
    }

    private static boolean containsIgnoreCase(String value, String filter) {
        return filter.isEmpty() || (value != null && value.toLowerCase(Locale.ROOT).contains(filter));
    }

    private static List<BloodRequest> orderForTest(List<BloodRequest> requests, String sort) {
        Comparator<BloodRequest> comparator;
        if ("date".equals(sort)) {
            comparator = Comparator.comparing(BloodRequest::getRequiredDate)
                    .thenComparing(Comparator.comparingInt(
                            (BloodRequest request) -> RequestPriorityQueue.urgencyRank(request.getUrgency()))
                            .reversed())
                    .thenComparing(BloodRequest::getCreatedAt,
                            Comparator.nullsFirst(Comparator.naturalOrder()));
        } else if ("newest".equals(sort)) {
            comparator = Comparator.comparing(BloodRequest::getCreatedAt,
                            Comparator.nullsLast(Comparator.reverseOrder()))
                    .thenComparing(BloodRequest::getId);
        } else {
            comparator = Comparator.comparingInt(
                            (BloodRequest request) -> RequestPriorityQueue.urgencyRank(request.getUrgency()))
                    .reversed()
                    .thenComparing(BloodRequest::getCreatedAt,
                            Comparator.nullsFirst(Comparator.naturalOrder()));
        }
        ArrayList<BloodRequest> ordered = new ArrayList<>(requests);
        ordered.sort(comparator);
        return ordered;
    }

    private static BloodRequest createdRequest(String urgency, LocalDate requiredDate, String createdAt) {
        BloodRequest request = request(UUID.randomUUID(), UUID.randomUUID(), "O+", urgency);
        request.setRequiredDate(requiredDate);
        ReflectionTestUtils.setField(request, "createdAt", Instant.parse(createdAt));
        return request;
    }

    private static Donor donor(UUID id, UUID userId, String group, boolean active, boolean available) {
        return new Donor(id, userId, group, 30, "female", null, available, active, true);
    }

    private static void assertConflict(ThrowableAssert.ThrowingCallable action, String message) {
        assertThatThrownBy(action).isInstanceOf(ApiException.class)
                .satisfies(error -> {
                    ApiException apiException = (ApiException) error;
                    assertThat(apiException.getStatus()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(apiException.getMessage()).contains(message);
                });
    }

    private static void assertBadRequest(ThrowableAssert.ThrowingCallable action) {
        assertThatThrownBy(action).isInstanceOf(ApiException.class)
                .satisfies(error -> assertThat(((ApiException) error).getStatus())
                        .isEqualTo(HttpStatus.BAD_REQUEST));
    }
}
