package com.bloodbridge.service;

import com.bloodbridge.dto.ConnectionResponse;
import com.bloodbridge.dto.DonationRequestResponse;
import com.bloodbridge.dto.DonationRequestsPageResponse;
import com.bloodbridge.dsa.BloodCompatibilityService;
import com.bloodbridge.dsa.RequestPriorityQueue;
import com.bloodbridge.entity.BloodRequest;
import com.bloodbridge.entity.Donor;
import com.bloodbridge.entity.DonorConnection;
import com.bloodbridge.exception.ApiException;
import com.bloodbridge.repository.BloodRequestRepository;
import com.bloodbridge.repository.DonorConnectionRepository;
import com.bloodbridge.repository.DonorRepository;
import com.bloodbridge.security.AuthUser;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;

@Service
public class DonateService {

    private static final List<String> BLOOD_GROUPS = List.of("O+", "O-", "A+", "A-", "B+", "B-", "AB+", "AB-");
    private static final Set<String> URGENCIES = Set.of("critical", "urgent", "normal");
    private static final Set<Integer> NEEDED_WITHIN_DAYS = Set.of(0, 3, 7);
    private static final int MAX_PAGE_SIZE = 50;

    private final BloodRequestRepository requestRepository;
    private final DonorRepository donorRepository;
    private final DonorConnectionRepository connectionRepository;
    private final BloodRequestService requestService;
    private final NotificationService notificationService;
    private final BloodCompatibilityService compatibilityService;
    private final ConnectionService connectionService;
    private final DonationCooldownService cooldownService;

    @Autowired
    public DonateService(BloodRequestRepository requestRepository,
                         DonorRepository donorRepository,
                         DonorConnectionRepository connectionRepository,
                         BloodRequestService requestService,
                         NotificationService notificationService,
                         BloodCompatibilityService compatibilityService,
                         ConnectionService connectionService,
                         DonationCooldownService cooldownService) {
        this.requestRepository = requestRepository;
        this.donorRepository = donorRepository;
        this.connectionRepository = connectionRepository;
        this.requestService = requestService;
        this.notificationService = notificationService;
        this.compatibilityService = compatibilityService;
        this.connectionService = connectionService;
        this.cooldownService = cooldownService;
    }

    DonateService(BloodRequestRepository requestRepository,
                  DonorRepository donorRepository,
                  DonorConnectionRepository connectionRepository,
                  BloodRequestService requestService,
                  NotificationService notificationService,
                  BloodCompatibilityService compatibilityService,
                  ConnectionService connectionService) {
        this(requestRepository, donorRepository, connectionRepository, requestService, notificationService,
                compatibilityService, connectionService, new DonationCooldownService(90));
    }

    @Transactional(readOnly = true)
    public DonationRequestsPageResponse requests(AuthUser user, String bloodGroup, String city, String locality,
                                                 String urgency, String neededWithinDays, String hospital,
                                                 Integer minUnits, boolean hideOffered, String sort,
                                                 int page, int size) {
        validatePagination(page, size);
        String normalizedCity = filter(city, "City", 100);
        String normalizedLocality = filter(locality, "Locality", 100);
        String normalizedHospital = filter(hospital, "Hospital", 150);
        Set<String> normalizedUrgencies = urgencies(urgency);
        Integer days = neededWithinDays(neededWithinDays);
        validateMinUnits(minUnits);
        String normalizedSort = sort(sort);

        Donor donor = requireActiveDonor(user);
        List<String> compatibleGroups = compatibleGroups(donor.getBloodGroup());
        String normalizedBloodGroup = bloodGroup(bloodGroup, compatibleGroups);
        LocalDate today = cooldownService.today();
        Map<String, String> citiesByKey = new TreeMap<>();
        requestRepository.findDonationCities(user.id(), today, compatibleGroups).stream()
                .filter(value -> value != null && !value.isBlank())
                .forEach(value -> citiesByKey.putIfAbsent(value.trim().toLowerCase(Locale.ROOT), value.trim()));
        DonationRequestsPageResponse.Options options = new DonationRequestsPageResponse.Options(
                compatibleGroups, List.copyOf(citiesByKey.values()));

        List<String> urgencyValues = normalizedUrgencies.isEmpty()
                ? List.copyOf(URGENCIES)
                : normalizedUrgencies.stream().toList();
        int neededWithin = days == null ? -1 : days;
        Page<BloodRequest> resultPage = requestRepository.findDonationPage(
                user.id(), donor.getId(), today, compatibleGroups,
                normalizedBloodGroup == null ? "" : normalizedBloodGroup,
                normalizedCity == null ? "" : normalizedCity,
                normalizedLocality == null ? "" : normalizedLocality,
                !normalizedUrgencies.isEmpty(), urgencyValues,
                neededWithin, days == null ? today : today.plusDays(days),
                normalizedHospital == null ? "" : normalizedHospital,
                minUnits == null ? 0 : minUnits, hideOffered, normalizedSort,
                PageRequest.of(page, size));
        List<BloodRequest> pageItems = order(resultPage.getContent(), normalizedSort);
        Set<UUID> offeredForPage = offeredRequestIds(donor.getId(), pageItems);
        List<DonationRequestResponse> items = pageItems.stream()
                .map(request -> DonationRequestResponse.from(request, offeredForPage.contains(request.getId())))
                .toList();
        return new DonationRequestsPageResponse(items, page, size, resultPage.getTotalElements(),
                resultPage.getTotalPages(), options);
    }

    @Transactional
    public ConnectionResponse offer(AuthUser user, UUID requestId) {
        Donor donor = requireActiveDonor(user);
        if (!donor.isAvailable()) {
            throw ApiException.conflict("Your donor profile is not available for new offers");
        }

        BloodRequest request = requestService.findRequestForUpdate(requestId);
        if (!request.getRequesterId().equals(user.id())
                && request.getRequiredDate() != null
                && !request.getRequiredDate().isBefore(cooldownService.today())
                && !request.isFlagged()
                && Set.of("pending", "matching", "matched").contains(request.getStatus().toLowerCase(Locale.ROOT))) {
            long committedConnections = connectionRepository.countByRequestIdAndStatusIgnoreCase(
                    requestId, "accepted") + connectionRepository.countByRequestIdAndStatusIgnoreCase(
                    requestId, "completed");
            if (committedConnections >= request.getUnitsRequired()) {
                throw ApiException.conflict("This request already has enough accepted or completed donations");
            }
            if (!compatibilityService.canDonate(donor.getBloodGroup(), request.getBloodGroup())) {
                throw ApiException.conflict("Your blood group is not compatible with this request");
            }
        } else if (request.getRequesterId().equals(user.id())) {
            throw ApiException.forbidden("You cannot offer to donate to your own request");
        } else {
            throw ApiException.conflict("This request is not available for donation offers");
        }

        if (connectionRepository.existsByRequestIdAndDonorId(requestId, donor.getId())) {
            throw ApiException.conflict("You already offered for this request");
        }

        DonorConnection connection = connectionRepository.save(new DonorConnection(
                UUID.randomUUID(), requestId, donor.getId(), "requested", "donor"));
        if ("pending".equalsIgnoreCase(request.getStatus())) {
            requestService.moveToMatching(request);
        }
        notificationService.create(request.getRequesterId(), "Donor offer received",
                "A donor offered to help with your " + request.getBloodGroup() + " request");
        return connectionService.responseForUser(user, connection);
    }

    private Set<UUID> offeredRequestIds(UUID donorId, List<BloodRequest> requests) {
        List<UUID> requestIds = requests.stream().map(BloodRequest::getId).toList();
        if (requestIds.isEmpty()) {
            return Set.of();
        }
        return connectionRepository.findByDonorIdAndRequestIdIn(donorId, requestIds).stream()
                .map(DonorConnection::getRequestId)
                .collect(java.util.stream.Collectors.toSet());
    }

    private List<BloodRequest> order(List<BloodRequest> requests, String sort) {
        if ("urgency".equals(sort)) {
            RequestPriorityQueue queue = new RequestPriorityQueue();
            requests.forEach(queue::add);
            return queue.orderedRequests();
        }
        if ("date".equals(sort)) {
            return requests.stream().sorted(Comparator.comparing(BloodRequest::getRequiredDate)
                    .thenComparing(Comparator.comparingInt(
                            (BloodRequest request) -> RequestPriorityQueue.urgencyRank(
                                    request.getUrgency())).reversed())
                    .thenComparing(BloodRequest::getCreatedAt,
                            Comparator.nullsFirst(Comparator.naturalOrder()))).toList();
        }
        return requests.stream().sorted(Comparator.comparing(BloodRequest::getCreatedAt,
                        Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(BloodRequest::getId)).toList();
    }

    private List<String> compatibleGroups(String donorBloodGroup) {
        return BLOOD_GROUPS.stream()
                .filter(group -> compatibilityService.canDonate(donorBloodGroup, group))
                .toList();
    }

    private Donor requireActiveDonor(AuthUser user) {
        if (user == null || !user.isSeeker()) {
            throw ApiException.conflict("Register as a donor first");
        }
        return donorRepository.findByUserId(user.id())
                .filter(Donor::isActive)
                .orElseThrow(() -> ApiException.conflict("Register as a donor first"));
    }

    private static String bloodGroup(String value, List<String> compatibleGroups) {
        String normalized = filter(value, "Blood group", 3);
        if (normalized == null) {
            return null;
        }
        normalized = normalized.toUpperCase(Locale.ROOT);
        if (!compatibleGroups.contains(normalized)) {
            throw ApiException.badRequest("Blood group must be compatible with your donor profile");
        }
        return normalized;
    }

    private static Set<String> urgencies(String value) {
        String normalized = filter(value, "Urgency", 100);
        if (normalized == null) {
            return Set.of();
        }
        LinkedHashSet<String> values = new LinkedHashSet<>();
        for (String part : normalized.split(",", -1)) {
            String urgency = part.trim().toLowerCase(Locale.ROOT);
            if (!URGENCIES.contains(urgency)) {
                throw ApiException.badRequest("Urgency values must be critical, urgent, or normal");
            }
            values.add(urgency);
        }
        return Set.copyOf(values);
    }

    private static Integer neededWithinDays(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            int days = Integer.parseInt(value.trim());
            return NEEDED_WITHIN_DAYS.contains(days) ? days : null;
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private static void validateMinUnits(Integer minUnits) {
        if (minUnits != null && (minUnits < 1 || minUnits > 20)) {
            throw ApiException.badRequest("Minimum units must be between 1 and 20");
        }
    }

    private static void validatePagination(int page, int size) {
        if (page < 0) {
            throw ApiException.badRequest("Page must be zero or greater");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw ApiException.badRequest("Page size must be between 1 and " + MAX_PAGE_SIZE);
        }
    }

    private static String sort(String value) {
        String normalized = value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
        if (!Set.of("urgency", "date", "newest").contains(normalized)) {
            throw ApiException.badRequest("Sort must be urgency, date, or newest");
        }
        return normalized;
    }

    private static String filter(String value, String name, int maxLength) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String normalized = value.trim();
        if (normalized.length() > maxLength) {
            throw ApiException.badRequest(name + " filter must be " + maxLength + " characters or fewer");
        }
        return normalized.toLowerCase(Locale.ROOT);
    }

}
