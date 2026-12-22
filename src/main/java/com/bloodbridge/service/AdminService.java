package com.bloodbridge.service;

import com.bloodbridge.dto.AdminStatsResponse;
import com.bloodbridge.dto.AdminAuditLogResponse;
import com.bloodbridge.dto.AdminBloodRequestResponse;
import com.bloodbridge.dto.AdminDonorResponse;
import com.bloodbridge.dto.PageResponse;
import com.bloodbridge.entity.AdminAuditLog;
import com.bloodbridge.entity.BloodRequest;
import com.bloodbridge.entity.Donor;
import com.bloodbridge.entity.Profile;
import com.bloodbridge.exception.ApiException;
import com.bloodbridge.repository.AdminAuditLogRepository;
import com.bloodbridge.repository.BloodRequestRepository;
import com.bloodbridge.repository.DonorRepository;
import com.bloodbridge.repository.DonorConnectionRepository;
import com.bloodbridge.repository.ProfileRepository;
import com.bloodbridge.security.AuthUser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

@Service
public class AdminService {

    private static final Logger logger = LoggerFactory.getLogger(AdminService.class);
    private static final List<String> ACTIVE_STATUSES = List.of("pending", "matching", "matched");
    private static final Set<String> REQUEST_STATUSES =
            Set.of("pending", "matching", "matched", "fulfilled", "cancelled");
    private static final Set<String> URGENCIES = Set.of("critical", "urgent", "normal");
    private static final Set<String> BLOOD_GROUPS = Set.of("O+", "O-", "A+", "A-", "B+", "B-", "AB+", "AB-");
    private static final int MAX_PAGE_SIZE = 100;

    private final ProfileRepository profileRepository;
    private final DonorRepository donorRepository;
    private final DonorConnectionRepository connectionRepository;
    private final BloodRequestRepository requestRepository;
    private final BloodRequestService requestService;
    private final AdminAuditLogRepository auditLogRepository;
    private final NotificationService notificationService;
    private final ConcurrentHashMap<UUID, MutationWindow> mutationWindows = new ConcurrentHashMap<>();

    public AdminService(ProfileRepository profileRepository, DonorRepository donorRepository,
                        DonorConnectionRepository connectionRepository,
                        BloodRequestRepository requestRepository, BloodRequestService requestService,
                        AdminAuditLogRepository auditLogRepository,
                        NotificationService notificationService) {
        this.profileRepository = profileRepository;
        this.donorRepository = donorRepository;
        this.connectionRepository = connectionRepository;
        this.requestRepository = requestRepository;
        this.requestService = requestService;
        this.auditLogRepository = auditLogRepository;
        this.notificationService = notificationService;
    }

    @Transactional
    public AdminStatsResponse dashboard(AuthUser admin) {
        requireAdmin(admin);
        return new AdminStatsResponse(profileRepository.count(), donorRepository.count(),
                donorRepository.countByActiveTrueAndAvailabilityTrue(),
                requestRepository.countByStatusIn(ACTIVE_STATUSES),
                requestRepository.countByUrgencyAndStatusIn("critical", ACTIVE_STATUSES),
                requestRepository.countByStatus("fulfilled"),
                connectionRepository.countByStatusIgnoreCase("completed"));
    }

    @Transactional(readOnly = true)
    public PageResponse<AdminDonorResponse> donors(AuthUser admin, String bloodGroup, String city, String search,
                                                   Boolean active, Boolean availability, int page, int size) {
        requireAdmin(admin);
        validatePagination(page, size);
        String normalizedGroup = bloodGroup(bloodGroup);
        String normalizedCity = filter(city, "city", 100);
        String normalizedSearch = filter(search, "search", 100);
        Page<Donor> donors = donorRepository.findAdminPage(filterParameter(normalizedGroup),
                filterParameter(normalizedCity), filterParameter(normalizedSearch),
                active != null, Boolean.TRUE.equals(active),
                availability != null, Boolean.TRUE.equals(availability), PageRequest.of(page, size));
        Map<UUID, Profile> profiles = new HashMap<>();
        profileRepository.findAllById(donors.getContent().stream().map(Donor::getUserId).toList())
                .forEach(profile -> profiles.put(profile.getId(), profile));
        List<AdminDonorResponse> content = donors.getContent().stream()
                .map(donor -> AdminDonorResponse.from(donor, profiles.get(donor.getUserId())))
                .toList();
        return donorPageResponse(donors, content);
    }

    @Transactional(readOnly = true)
    public PageResponse<AdminBloodRequestResponse> requests(AuthUser admin, String bloodGroup, String city,
                                                       String status, String urgency, Boolean flagged,
                                                       int page, int size) {
        requireAdmin(admin);
        validatePagination(page, size);
        String normalizedGroup = bloodGroup(bloodGroup);
        String normalizedCity = filter(city, "city", 100);
        String normalizedStatus = requestStatusFilter(status);
        String normalizedUrgency = urgency(urgency);
        Page<BloodRequest> requests = requestRepository.findAdminPage(filterParameter(normalizedGroup),
                filterParameter(normalizedCity), filterParameter(normalizedStatus),
                filterParameter(normalizedUrgency), flagged != null, Boolean.TRUE.equals(flagged),
                PageRequest.of(page, size));
        return requestPageResponse(requests, requests.getContent().stream()
                .map(AdminBloodRequestResponse::from).toList());
    }

    @Transactional
    public AdminDonorResponse deactivateDonor(AuthUser admin, UUID donorId, String idempotencyKey) {
        requireAdmin(admin);
        validateIdempotencyKey(idempotencyKey);
        Donor donor = donorRepository.findByIdForUpdate(donorId)
                .orElseThrow(() -> ApiException.notFound("Donor not found"));
        AdminAuditLog prior = findIdempotentReplay(idempotencyKey, "deactivate", "donor", donorId.toString());
        if (prior != null) {
            Profile profile = profileRepository.findById(donor.getUserId())
                    .orElseThrow(() -> ApiException.notFound("Profile not found"));
            return AdminDonorResponse.from(donor, profile);
        }
        boolean wasActive = donor.isActive();
        if (!wasActive) {
            Profile profile = profileRepository.findById(donor.getUserId())
                    .orElseThrow(() -> ApiException.notFound("Profile not found"));
            if (idempotencyKey != null) {
                audit(admin, "deactivate", "donor", donorId,
                        Map.of("previousActive", false, "active", false, "unchanged", true), idempotencyKey);
            }
            return AdminDonorResponse.from(donor, profile);
        }
        donor.setActive(false);
        donor.setAvailable(false);
        donor.setContactConsent(false);
        donor.setProfileDetailsConsent(false);
        donorRepository.save(donor);
        audit(admin, "deactivate", "donor", donorId,
                Map.of("previousActive", wasActive, "active", false, "availability", false,
                        "contactConsent", false, "profileDetailsConsent", false), idempotencyKey);
        Profile profile = profileRepository.findById(donor.getUserId())
                .orElseThrow(() -> ApiException.notFound("Profile not found"));
        return AdminDonorResponse.from(donor, profile);
    }

    @Transactional
    public AdminBloodRequestResponse setRequestStatus(AuthUser admin, UUID requestId, String status,
                                                      String idempotencyKey) {
        requireAdmin(admin);
        validateIdempotencyKey(idempotencyKey);
        String normalized = status == null ? "" : status.toLowerCase(Locale.ROOT);
        if (!REQUEST_STATUSES.contains(normalized)) {
            throw ApiException.badRequest("Unsupported request status");
        }
        String action = "set_status:" + normalized;
        BloodRequest request = requestService.findRequestForUpdate(requestId);
        AdminAuditLog prior = findIdempotentReplay(idempotencyKey, action, "blood_request", requestId.toString());
        if (prior != null) {
            return AdminBloodRequestResponse.from(request);
        }
        String previousStatus = request.getStatus().toLowerCase(Locale.ROOT);
        if (!canTransition(previousStatus, normalized)) {
            throw ApiException.conflict("This request status cannot be changed from "
                    + previousStatus + " to " + normalized);
        }
        if (previousStatus.equals(normalized)) {
            if (idempotencyKey != null) {
                audit(admin, action, "blood_request", requestId,
                        Map.of("previousStatus", previousStatus, "status", normalized, "unchanged", true),
                        idempotencyKey);
            }
            return AdminBloodRequestResponse.from(request);
        }
        request.setStatus(normalized);
        requestRepository.save(request);
        audit(admin, action, "blood_request", requestId,
                Map.of("previousStatus", previousStatus, "status", normalized), idempotencyKey);
        notificationService.create(request.getRequesterId(), "Request status updated",
                "Your blood request status is now " + normalized + ".");
        return AdminBloodRequestResponse.from(request);
    }

    @Transactional
    public AdminBloodRequestResponse setRequestFlag(AuthUser admin, UUID requestId, boolean flagged,
                                                    String idempotencyKey) {
        requireAdmin(admin);
        validateIdempotencyKey(idempotencyKey);
        String action = flagged ? "flag" : "unflag";
        BloodRequest request = requestService.findRequestForUpdate(requestId);
        AdminAuditLog prior = findIdempotentReplay(idempotencyKey, action, "blood_request", requestId.toString());
        if (prior != null) {
            return AdminBloodRequestResponse.from(request);
        }
        boolean previousValue = request.isFlagged();
        if (previousValue == flagged) {
            if (idempotencyKey != null) {
                audit(admin, action, "blood_request", requestId,
                        Map.of("previousFlagged", previousValue, "flagged", flagged, "unchanged", true),
                        idempotencyKey);
            }
            return AdminBloodRequestResponse.from(request);
        }
        request.setFlagged(flagged);
        requestRepository.save(request);
        audit(admin, action, "blood_request", requestId,
                Map.of("previousFlagged", previousValue, "flagged", flagged), idempotencyKey);
        return AdminBloodRequestResponse.from(request);
    }

    @Transactional
    public void deleteExpiredRequest(AuthUser admin, UUID requestId, String idempotencyKey) {
        requireAdmin(admin);
        validateIdempotencyKey(idempotencyKey);
        AdminAuditLog prior = findIdempotentReplay(
                idempotencyKey, "delete_expired", "blood_request", requestId.toString());
        if (prior != null) {
            return;
        }
        requestService.deleteExpired(admin, requestId);
        audit(admin, "delete_expired", "blood_request", requestId,
                Map.of("status", "expired"), idempotencyKey);
    }

    @Transactional(readOnly = true)
    public PageResponse<AdminAuditLogResponse> auditLogs(AuthUser admin, String action, String targetType,
                                                         int page, int size) {
        requireAdmin(admin);
        validatePagination(page, size);
        Page<AdminAuditLog> entries = auditLogRepository.findAdminPage(
                filterParameter(filter(action, "action", 80)),
                filterParameter(filter(targetType, "target type", 40)), PageRequest.of(page, size));
        List<AdminAuditLogResponse> content = entries.getContent().stream()
                .map(entry -> new AdminAuditLogResponse(entry.getId(), entry.getAdminId(), entry.getAction(),
                        entry.getTargetType(), entry.getTargetId(), entry.getCreatedAt(), entry.getMetadata()))
                .toList();
        return auditPageResponse(entries, content);
    }

    private void audit(AuthUser admin, String action, String targetType, UUID targetId,
                       Map<String, Object> metadata, String idempotencyKey) {
        auditLogRepository.save(new AdminAuditLog(UUID.randomUUID(), admin.id(), action, targetType,
                targetId, metadata, idempotencyKey));
        long now = System.currentTimeMillis();
        AtomicBoolean crossedThreshold = new AtomicBoolean();
        mutationWindows.compute(admin.id(), (ignored, current) -> {
            if (current == null || now - current.startedAt() >= 60_000) {
                return new MutationWindow(now, 1);
            }
            int count = current.count() + 1;
            if (count == 20) {
                crossedThreshold.set(true);
            }
            return new MutationWindow(current.startedAt(), count);
        });
        if (crossedThreshold.get()) {
            logger.warn("High volume of admin mutations detected (adminId={}, windowCount=20)",
                    admin.id());
        }
    }

    private AdminAuditLog findIdempotentReplay(String key, String action, String targetType, String targetId) {
        if (key == null) {
            return null;
        }
        AdminAuditLog existing = auditLogRepository.findByIdempotencyKey(key).orElse(null);
        if (existing == null) {
            return null;
        }
        if (!existing.getAction().equals(action)
                || !existing.getTargetType().equals(targetType)
                || !targetId.equals(existing.getTargetId())) {
            throw ApiException.conflict("This idempotency key was already used for a different action");
        }
        return existing;
    }

    private static PageResponse<AdminAuditLogResponse> auditPageResponse(
            Page<AdminAuditLog> page, List<AdminAuditLogResponse> content) {
        return new PageResponse<>(content, page.getTotalElements(), page.getNumber(),
                page.getSize(), page.getTotalPages());
    }

    private static PageResponse<AdminDonorResponse> donorPageResponse(
            Page<Donor> page, List<AdminDonorResponse> content) {
        return new PageResponse<>(content, page.getTotalElements(), page.getNumber(),
                page.getSize(), page.getTotalPages());
    }

    private static PageResponse<AdminBloodRequestResponse> requestPageResponse(
            Page<BloodRequest> page, List<AdminBloodRequestResponse> content) {
        return new PageResponse<>(content, page.getTotalElements(), page.getNumber(),
                page.getSize(), page.getTotalPages());
    }

    private static void validatePagination(int page, int size) {
        if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
            throw ApiException.badRequest("Page must be non-negative and size must be between 1 and 100");
        }
    }

    private static String filter(String value, String name, int maximumLength) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String normalized = value.trim();
        if (normalized.length() > maximumLength) {
            throw ApiException.badRequest(name + " filter is too long");
        }
        return normalized;
    }

    private static String filterParameter(String value) {
        return value == null ? "" : value.toLowerCase(Locale.ROOT);
    }

    private static String bloodGroup(String value) {
        String normalized = filter(value, "Blood group", 3);
        if (normalized != null && !BLOOD_GROUPS.contains(normalized.toUpperCase(Locale.ROOT))) {
            throw ApiException.badRequest("Unsupported blood group filter");
        }
        return normalized;
    }

    private static String urgency(String value) {
        String normalized = filter(value, "Urgency", 20);
        if (normalized != null && !URGENCIES.contains(normalized.toLowerCase(Locale.ROOT))) {
            throw ApiException.badRequest("Unsupported urgency filter");
        }
        return normalized;
    }

    private static String requestStatusFilter(String value) {
        String normalized = filter(value, "Status", 20);
        if (normalized != null && !REQUEST_STATUSES.contains(normalized.toLowerCase(Locale.ROOT))
                && !"expired".equalsIgnoreCase(normalized)) {
            throw ApiException.badRequest("Unsupported status filter");
        }
        return normalized;
    }

    private static void validateIdempotencyKey(String key) {
        if (key != null && !key.matches("[A-Za-z0-9._:-]{8,100}")) {
            throw ApiException.badRequest("Idempotency-Key must be 8-100 safe characters");
        }
    }

    private static boolean canTransition(String from, String to) {
        if (from.equals(to)) {
            return true;
        }
        return switch (from) {
            case "pending" -> Set.of("matching", "matched", "fulfilled", "cancelled").contains(to);
            case "matching" -> Set.of("pending", "matched", "fulfilled", "cancelled").contains(to);
            case "matched" -> Set.of("fulfilled", "cancelled").contains(to);
            default -> false;
        };
    }

    private record MutationWindow(long startedAt, int count) {
    }

    private static void requireAdmin(AuthUser user) {
        if (user == null || !user.isAdmin()) {
            throw ApiException.forbidden("Administrator access is required");
        }
    }
}
