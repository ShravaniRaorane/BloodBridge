package com.bloodbridge.service;

import com.bloodbridge.dto.DonationHistoryResponse;
import com.bloodbridge.entity.BloodRequest;
import com.bloodbridge.entity.Donor;
import com.bloodbridge.entity.DonorConnection;
import com.bloodbridge.exception.ApiException;
import com.bloodbridge.repository.BloodRequestRepository;
import com.bloodbridge.repository.DonorConnectionRepository;
import com.bloodbridge.repository.DonorRepository;
import com.bloodbridge.security.AuthUser;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class DonationHistoryService {

    private static final int MAX_PAGE_SIZE = 50;
    private static final List<Integer> MILESTONES = List.of(1, 3, 5, 10);

    private final DonorRepository donorRepository;
    private final DonorConnectionRepository connectionRepository;
    private final BloodRequestRepository requestRepository;
    private final DonationCooldownService cooldownService;

    public DonationHistoryService(DonorRepository donorRepository,
                                  DonorConnectionRepository connectionRepository,
                                  BloodRequestRepository requestRepository,
                                  DonationCooldownService cooldownService) {
        this.donorRepository = donorRepository;
        this.connectionRepository = connectionRepository;
        this.requestRepository = requestRepository;
        this.cooldownService = cooldownService;
    }

    @Transactional(readOnly = true)
    public DonationHistoryResponse mine(AuthUser user, int page, int size) {
        if (user == null || !user.isSeeker()) {
            throw ApiException.forbidden("Donor access is required");
        }
        if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
            throw ApiException.badRequest("Page must be non-negative and size must be between 1 and 50");
        }
        Donor donor = donorRepository.findByUserId(user.id())
                .orElseThrow(() -> ApiException.notFound("Donor profile not found"));
        long totalDonations = connectionRepository.countByDonorIdAndStatusIgnoreCase(donor.getId(), "completed");
        Page<DonorConnection> completed = connectionRepository.findByDonorIdAndStatusIgnoreCase(
                donor.getId(), "completed", PageRequest.of(page, size,
                        Sort.by(Sort.Direction.DESC, "completedAt").and(Sort.by(Sort.Direction.DESC, "id"))));
        Set<UUID> requestIds = completed.getContent().stream()
                .map(DonorConnection::getRequestId).collect(Collectors.toSet());
        Map<UUID, BloodRequest> requests = requestRepository.findAllById(requestIds).stream()
                .collect(Collectors.toMap(BloodRequest::getId, Function.identity()));
        List<DonationHistoryResponse.Item> items = completed.getContent().stream()
                .map(connection -> historyItem(connection, requests.get(connection.getRequestId())))
                .toList();
        LocalDate nextEligibleDate = cooldownService.nextEligibleDate(donor.getLastDonationDate());
        return new DonationHistoryResponse(totalDonations, donor.getLastDonationDate(), nextEligibleDate,
                donor.isActive() && cooldownService.canDonateNow(donor.getLastDonationDate()),
                MILESTONES.stream().map(milestone ->
                        new DonationHistoryResponse.Milestone(milestone, totalDonations >= milestone)).toList(),
                items, page, size, completed.getTotalPages());
    }

    private static DonationHistoryResponse.Item historyItem(DonorConnection connection, BloodRequest request) {
        if (request == null) {
            throw ApiException.notFound("Donation request details not found");
        }
        return new DonationHistoryResponse.Item(connection.getId(), connection.getCompletedAt(),
                request.getBloodGroup(), request.getHospitalName(), request.getCity(), 1,
                connection.getThankYouNote());
    }
}
