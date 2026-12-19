package com.bloodbridge.controller;

import com.bloodbridge.dto.PublicStatsResponse;
import com.bloodbridge.dto.PublicUrgentRequestResponse;
import com.bloodbridge.service.PublicService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/public")
public class PublicController {

    private final PublicService publicService;

    public PublicController(PublicService publicService) {
        this.publicService = publicService;
    }

    @GetMapping("/stats")
    public PublicStatsResponse stats() {
        return publicService.stats();
    }

    @GetMapping("/urgent-requests")
    public List<PublicUrgentRequestResponse> urgentRequests() {
        return publicService.urgentRequests();
    }
}
