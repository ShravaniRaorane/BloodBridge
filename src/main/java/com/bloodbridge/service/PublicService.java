package com.bloodbridge.service;

import com.bloodbridge.dto.PublicStatsResponse;
import com.bloodbridge.dto.PublicUrgentRequestResponse;
import com.bloodbridge.dsa.RequestPriorityQueue;
import com.bloodbridge.entity.BloodRequest;
import com.bloodbridge.repository.BloodRequestRepository;
import com.bloodbridge.repository.DonorRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class PublicService {

    private static final List<String> ACTIVE_STATUSES = List.of("pending", "matching", "matched");
    private final DonorRepository donorRepository;
    private final BloodRequestRepository requestRepository;
    private final BloodRequestService requestService;

    public PublicService(DonorRepository donorRepository, BloodRequestRepository requestRepository,
                         BloodRequestService requestService) {
        this.donorRepository = donorRepository;
        this.requestRepository = requestRepository;
        this.requestService = requestService;
    }

    @Transactional
    public PublicStatsResponse stats() {
        requestService.expireOverdueRequests();
        return new PublicStatsResponse(donorRepository.count(),
                requestRepository.countByStatusInAndFlaggedFalse(ACTIVE_STATUSES),
                requestRepository.countByStatus("fulfilled"));
    }

    @Transactional
    public List<PublicUrgentRequestResponse> urgentRequests() {
        requestService.expireOverdueRequests();
        RequestPriorityQueue queue = new RequestPriorityQueue();
        requestRepository.findByStatusInAndFlaggedFalse(ACTIVE_STATUSES).forEach(queue::add);
        return queue.orderedRequests().stream().limit(6)
                .map(PublicService::publicResponse)
                .toList();
    }

    private static PublicUrgentRequestResponse publicResponse(BloodRequest request) {
        return new PublicUrgentRequestResponse(request.getId(), request.getBloodGroup(), request.getCity(),
                request.getLocality(), request.getHospitalName(), request.getUnitsRequired(),
                request.getUrgency(), request.getRequiredDate(), request.getStatus());
    }
}
