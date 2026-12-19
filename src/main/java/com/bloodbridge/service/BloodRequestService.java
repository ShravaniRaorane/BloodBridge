package com.bloodbridge.service;

import com.bloodbridge.dto.BloodRequestCreateRequest;
import com.bloodbridge.dto.BloodRequestResponse;
import com.bloodbridge.entity.BloodRequest;
import com.bloodbridge.entity.Profile;
import com.bloodbridge.exception.ApiException;
import com.bloodbridge.repository.BloodRequestRepository;
import com.bloodbridge.repository.ProfileRepository;
import com.bloodbridge.security.AuthUser;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
public class BloodRequestService {

    private static final Set<String> ACTIVE_STATUSES = Set.of("pending", "matching", "matched");

    private final BloodRequestRepository requestRepository;
    private final ProfileRepository profileRepository;
    private final NotificationService notificationService;

    public BloodRequestService(BloodRequestRepository requestRepository,
                               ProfileRepository profileRepository,
                               NotificationService notificationService) {
        this.requestRepository = requestRepository;
        this.profileRepository = profileRepository;
        this.notificationService = notificationService;
    }

    @Scheduled(cron = "0 * * * * *")
    @Transactional
    public void expireOverdueRequests() {
        List<BloodRequest> overdue = requestRepository.findByStatusInAndRequiredDateBeforeForUpdate(
                List.copyOf(ACTIVE_STATUSES), LocalDate.now());
        overdue.forEach(request -> changeStatus(request, "expired"));
    }

    @Transactional
    public BloodRequestResponse create(AuthUser user, BloodRequestCreateRequest input) {
        Profile profile = requireSeekerProfile(user);
        if (!input.consentGiven()) {
            throw ApiException.badRequest("Consent is required to submit a blood request");
        }
        if (input.requiredDate().isBefore(LocalDate.now())) {
            throw ApiException.badRequest("Required date cannot be in the past");
        }
        BloodRequest request = new BloodRequest(UUID.randomUUID(), user.id(), input.patientName().trim(),
                input.bloodGroup().toUpperCase(Locale.ROOT), input.hospitalName().trim(),
                input.hospitalAddress().trim(), input.city().trim(), trimToNull(input.locality()),
                input.unitsRequired(), input.contactPerson().trim(), input.contactNumber().trim(),
                input.urgency().toLowerCase(Locale.ROOT), input.requiredDate(), "pending",
                trimToNull(input.additionalDetails()), true, false);
        BloodRequest saved = requestRepository.save(request);
        notificationService.create(profile.getId(), "Request submitted",
                "Your blood request has been submitted.");
        return response(saved);
    }

    @Transactional
    public List<BloodRequestResponse> listMine(AuthUser user) {
        requireSeekerProfile(user);
        return requestRepository.findByRequesterIdOrderByCreatedAtDesc(user.id()).stream()
                .map(BloodRequestService::response).toList();
    }

    @Transactional
    public BloodRequestResponse get(AuthUser user, UUID requestId) {
        BloodRequest request = expireIfPastDue(findRequest(requestId));
        requireOwnerOrAdmin(user, request);
        return response(request);
    }

    @Transactional
    public BloodRequestResponse setOwnerStatus(AuthUser user, UUID requestId, String status) {
        BloodRequest request = findRequest(requestId);
        requireOwner(user, request);
        String normalized = status == null ? "" : status.toLowerCase(Locale.ROOT);
        if ("cancelled".equals(normalized)) {
            if (!Set.of("pending", "matching").contains(request.getStatus().toLowerCase(Locale.ROOT))) {
                throw ApiException.conflict("Only pending or matching requests can be cancelled");
            }
        } else if ("fulfilled".equals(normalized)) {
            if (!ACTIVE_STATUSES.contains(request.getStatus().toLowerCase(Locale.ROOT))) {
                throw ApiException.conflict("This request cannot be marked fulfilled");
            }
        } else {
            throw ApiException.badRequest("Owner may only cancel or fulfill a request");
        }
        return response(changeStatus(request, normalized));
    }

    @Transactional
    BloodRequest findRequestForUpdate(UUID requestId) {
        return expireIfPastDue(requestRepository.findByIdForUpdate(requestId)
                .orElseThrow(() -> ApiException.notFound("Blood request not found")));
    }

    @Transactional
    BloodRequest moveToMatching(BloodRequest request) {
        if ("pending".equalsIgnoreCase(request.getStatus())) {
            return changeStatus(request, "matching");
        }
        if (!"matching".equalsIgnoreCase(request.getStatus())) {
            throw ApiException.conflict("Request is no longer available for matching");
        }
        return request;
    }

    @Transactional
    BloodRequest markMatched(BloodRequest request) {
        if (!"matching".equalsIgnoreCase(request.getStatus())) {
            throw ApiException.conflict("Request is no longer matching");
        }
        return changeStatus(request, "matched");
    }

    @Transactional
    public BloodRequest findRequest(UUID id) {
        return expireIfPastDue(requestRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Blood request not found")));
    }

    static void requireOwnerOrAdmin(AuthUser user, BloodRequest request) {
        if (user == null || (!user.isAdmin()
                && (!user.isSeeker() || !request.getRequesterId().equals(user.id())))) {
            throw ApiException.forbidden("You do not own this blood request");
        }
    }

    private static void requireOwner(AuthUser user, BloodRequest request) {
        if (user == null || !user.isSeeker() || !request.getRequesterId().equals(user.id())) {
            throw ApiException.forbidden("You do not own this blood request");
        }
    }

    private Profile requireSeekerProfile(AuthUser user) {
        if (user == null || !user.isSeeker()) {
            throw ApiException.forbidden("Requester access is required");
        }
        Profile profile = profileRepository.findById(user.id())
                .orElseThrow(() -> ApiException.notFound("Profile not found"));
        if (!"seeker".equalsIgnoreCase(profile.getRole())) {
            throw ApiException.forbidden("Requester access is required");
        }
        return profile;
    }

    private BloodRequest changeStatus(BloodRequest request, String status) {
        request.setStatus(status);
        BloodRequest saved = requestRepository.save(request);
        notificationService.create(request.getRequesterId(), "Request status updated",
                "expired".equals(status)
                        ? "Your blood request expired after its needed-by date and is now closed to new donor connections."
                        : "Your blood request status is now " + status + ".");
        return saved;
    }

    private BloodRequest expireIfPastDue(BloodRequest request) {
        if (ACTIVE_STATUSES.contains(request.getStatus().toLowerCase(Locale.ROOT))
                && request.getRequiredDate().isBefore(LocalDate.now())) {
            return changeStatus(request, "expired");
        }
        return request;
    }

    static BloodRequestResponse response(BloodRequest request) {
        return new BloodRequestResponse(request.getId(), request.getRequesterId(), request.getPatientName(),
                request.getBloodGroup(), request.getUnitsRequired(), request.getHospitalName(),
                request.getHospitalAddress(), request.getCity(), request.getLocality(),
                request.getContactPerson(), request.getContactNumber(), request.getUrgency(),
                request.getStatus(), request.isFlagged(), request.getRequiredDate(),
                request.getAdditionalDetails(), request.isConsentGiven(), request.getCreatedAt());
    }

    private static String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
