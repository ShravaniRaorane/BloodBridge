package com.bloodbridge.service;

import com.bloodbridge.dto.ConnectionResponse;
import com.bloodbridge.dsa.BloodCompatibilityService;
import com.bloodbridge.entity.BloodRequest;
import com.bloodbridge.entity.Donor;
import com.bloodbridge.entity.DonorConnection;
import com.bloodbridge.entity.Profile;
import com.bloodbridge.exception.ApiException;
import com.bloodbridge.repository.DonorConnectionRepository;
import com.bloodbridge.repository.DonorRepository;
import com.bloodbridge.repository.ProfileRepository;
import com.bloodbridge.security.AuthUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.UUID;

@Service
public class ConnectionService {

    private final DonorConnectionRepository connectionRepository;
    private final DonorRepository donorRepository;
    private final ProfileRepository profileRepository;
    private final BloodRequestService requestService;
    private final NotificationService notificationService;
    private final BloodCompatibilityService compatibilityService;

    public ConnectionService(DonorConnectionRepository connectionRepository, DonorRepository donorRepository,
                             ProfileRepository profileRepository, BloodRequestService requestService,
                             NotificationService notificationService,
                             BloodCompatibilityService compatibilityService) {
        this.connectionRepository = connectionRepository;
        this.donorRepository = donorRepository;
        this.profileRepository = profileRepository;
        this.requestService = requestService;
        this.notificationService = notificationService;
        this.compatibilityService = compatibilityService;
    }

    @Transactional
    public ConnectionResponse connect(AuthUser user, UUID requestId, UUID donorId) {
        requireSeeker(user);
        BloodRequest request = requestService.findRequestForUpdate(requestId);
        BloodRequestService.requireOwnerOrAdmin(user, request);
        if (!"pending".equalsIgnoreCase(request.getStatus())
                && !"matching".equalsIgnoreCase(request.getStatus())) {
            throw ApiException.conflict("Only pending or matching requests can contact donors");
        }
        Donor donor = donorRepository.findById(donorId)
                .orElseThrow(() -> ApiException.notFound("Donor not found"));
        if (donor.getUserId().equals(user.id())) {
            throw ApiException.forbidden("You cannot contact your own donor profile");
        }
        if (!donor.isActive() || !donor.isAvailable()
                || !compatibilityService.canDonate(donor.getBloodGroup(), request.getBloodGroup())) {
            throw ApiException.badRequest("Donor is not active, available, and blood compatible");
        }
        if (connectionRepository.existsByRequestIdAndDonorId(requestId, donorId)) {
            throw ApiException.conflict("This donor has already been contacted for the request");
        }
        DonorConnection connection = connectionRepository.save(
                new DonorConnection(UUID.randomUUID(), requestId, donorId, "requested"));
        requestService.moveToMatching(request);
        notificationService.create(donor.getUserId(), "New connection request",
                "A seeker has requested a connection for a blood request.");
        return responseForUser(user, connection);
    }

    @Transactional
    public ConnectionResponse respond(AuthUser user, UUID connectionId, String action) {
        if (user == null) {
            throw ApiException.forbidden("Authentication is required");
        }
        String normalizedAction = action == null ? "" : action.toLowerCase(Locale.ROOT);
        if (!List.of("accepted", "declined").contains(normalizedAction)) {
            throw ApiException.badRequest("Action must be accepted or declined");
        }
        DonorConnection connection = connectionRepository.findByIdForUpdate(connectionId)
                .orElseThrow(() -> ApiException.notFound("Connection not found"));
        Donor donor = donorRepository.findById(connection.getDonorId())
                .orElseThrow(() -> ApiException.notFound("Donor not found"));
        if (!"requested".equalsIgnoreCase(connection.getStatus())) {
            throw ApiException.conflict("This connection has already been resolved");
        }

        BloodRequest request = requestService.findRequestForUpdate(connection.getRequestId());
        boolean donorInitiated = "donor".equalsIgnoreCase(connection.getInitiatedBy());
        boolean responder = donorInitiated
                ? user.isSeeker() && request.getRequesterId().equals(user.id())
                : !donorInitiated && donor.getUserId().equals(user.id());
        if (!responder) {
            throw ApiException.forbidden("Only the other party can respond to this connection");
        }
        if ("accepted".equals(normalizedAction)) {
            if (!"matching".equalsIgnoreCase(request.getStatus())) {
                throw ApiException.conflict("The request is no longer matching");
            }
            if (!donor.isActive() || !donor.isAvailable()
                    || !compatibilityService.canDonate(donor.getBloodGroup(), request.getBloodGroup())) {
                throw ApiException.conflict("Donor is no longer eligible for this request");
            }
            connection.setStatus("accepted");
            requestService.markMatched(request);
            notificationService.create(donorInitiated ? donor.getUserId() : request.getRequesterId(),
                    "Connection accepted", donorInitiated
                            ? "The requester accepted your offer to donate."
                            : "A donor accepted your connection request.");
        } else {
            connection.setStatus("declined");
            notificationService.create(donorInitiated ? donor.getUserId() : request.getRequesterId(),
                    "Connection declined", donorInitiated
                            ? "The requester declined your offer to donate."
                            : "A donor declined your connection request.");
        }
        connectionRepository.save(connection);
        return responseForUser(user, connection);
    }

    @Transactional
    public List<ConnectionResponse> listForRequest(AuthUser user, UUID requestId) {
        BloodRequest request = requestService.findRequest(requestId);
        BloodRequestService.requireOwnerOrAdmin(user, request);
        return connectionRepository.findByRequestIdOrderByCreatedAtDesc(requestId).stream()
                .map(connection -> responseForUser(user, connection)).toList();
    }

    @Transactional
    public List<ConnectionResponse> listMine(AuthUser user) {
        if (user == null || !user.isSeeker()) {
            throw ApiException.forbidden("Requester or donor access is required");
        }
        requestService.expireOverdueRequests();
        List<DonorConnection> allConnections = new ArrayList<>();
        donorRepository.findByUserId(user.id()).ifPresent(donor ->
                allConnections.addAll(connectionRepository.findByDonorIdOrderByCreatedAtDesc(donor.getId())));
        allConnections.addAll(connectionRepository.findByRequesterId(user.id()));
        LinkedHashMap<UUID, DonorConnection> uniqueById = new LinkedHashMap<>();
        allConnections.forEach(connection -> uniqueById.put(connection.getId(), connection));
        List<DonorConnection> uniqueConnections = uniqueById.values().stream()
                .sorted(Comparator.comparing(DonorConnection::getCreatedAt,
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();
        return uniqueConnections.stream()
                .map(connection -> responseForUser(user, connection)).toList();
    }

    @Transactional
    public ConnectionResponse get(AuthUser user, UUID connectionId) {
        DonorConnection connection = connectionRepository.findById(connectionId)
                .orElseThrow(() -> ApiException.notFound("Connection not found"));
        BloodRequest request = requestService.findRequest(connection.getRequestId());
        Donor donor = donorRepository.findById(connection.getDonorId())
                .orElseThrow(() -> ApiException.notFound("Donor not found"));
        boolean requester = user != null && user.isSeeker()
                && request.getRequesterId().equals(user.id());
        boolean donorOwner = user != null && donor.getUserId().equals(user.id());
        if (!requester && !donorOwner && (user == null || !user.isAdmin())) {
            throw ApiException.forbidden("You do not have access to this connection");
        }
        return responseForUser(user, connection);
    }

    ConnectionResponse responseForUser(AuthUser user, DonorConnection connection) {
        BloodRequest request = requestService.findRequest(connection.getRequestId());
        Donor donor = donorRepository.findById(connection.getDonorId())
                .orElseThrow(() -> ApiException.notFound("Donor not found"));
        boolean donorInitiated = "donor".equalsIgnoreCase(connection.getInitiatedBy());
        boolean currentUserInitiated = user != null && (donorInitiated
                ? donor.getUserId().equals(user.id())
                : request.getRequesterId().equals(user.id()));
        boolean isOtherParty = user != null && user.isSeeker() && (donorInitiated
                ? request.getRequesterId().equals(user.id())
                : donor.getUserId().equals(user.id()));
        boolean canDecline = isOtherParty && "requested".equalsIgnoreCase(connection.getStatus());
        boolean canRespond = canDecline && "matching".equalsIgnoreCase(request.getStatus());
        String directionLabel;
        if (donorInitiated) {
            directionLabel = currentUserInitiated ? "You offered" : "Donor offered";
        } else {
            directionLabel = currentUserInitiated ? "You requested" : "Requested you";
        }
        ConnectionResponse.ContactDetails contact = null;
        if ("accepted".equalsIgnoreCase(connection.getStatus()) && user != null) {
            if (user.isSeeker() && request.getRequesterId().equals(user.id())
                    && donor.hasContactConsent()) {
                contact = donorContact(donor);
            } else if (donor.getUserId().equals(user.id())) {
                contact = requestContact(request);
            }
        }
        return new ConnectionResponse(connection.getId(), connection.getRequestId(), connection.getDonorId(),
                connection.getStatus(), request.getStatus(), request.getRequiredDate(),
                connection.getCreatedAt(), contact, connection.getInitiatedBy(), directionLabel,
                canRespond, canDecline);
    }

    private ConnectionResponse.ContactDetails donorContact(Donor donor) {
        Profile profile = profileRepository.findById(donor.getUserId()).orElse(null);
        return profile == null ? null : new ConnectionResponse.ContactDetails(profile.getFullName(),
                profile.getPhone(), profile.getCity(), profile.getLocality(), null);
    }

    private static ConnectionResponse.ContactDetails requestContact(BloodRequest request) {
        return new ConnectionResponse.ContactDetails(request.getContactPerson(), request.getContactNumber(),
                request.getCity(), request.getLocality(), request.getHospitalAddress());
    }

    private static void requireSeeker(AuthUser user) {
        if (user == null || !user.isSeeker()) {
            throw ApiException.forbidden("Requester access is required");
        }
    }
}
