package com.bloodbridge.controller;

import com.bloodbridge.dto.AdminRequestFlagRequest;
import com.bloodbridge.dto.AdminRequestStatusRequest;
import com.bloodbridge.dto.AdminStatsResponse;
import com.bloodbridge.dto.AdminAuditLogResponse;
import com.bloodbridge.dto.AdminBloodRequestResponse;
import com.bloodbridge.dto.AdminDonorResponse;
import com.bloodbridge.dto.PageResponse;
import com.bloodbridge.security.AuthUser;
import com.bloodbridge.service.AdminService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final AdminService adminService;

    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping("/dashboard")
    public AdminStatsResponse dashboard(@AuthenticationPrincipal AuthUser user) {
        return adminService.dashboard(user);
    }

    @GetMapping("/donors")
    public PageResponse<AdminDonorResponse> donors(@AuthenticationPrincipal AuthUser user,
                                      @RequestParam(required = false) String bloodGroup,
                                      @RequestParam(required = false) String city,
                                      @RequestParam(required = false) String search,
                                      @RequestParam(required = false) Boolean active,
                                      @RequestParam(required = false) Boolean availability,
                                      @RequestParam(defaultValue = "0") int page,
                                      @RequestParam(defaultValue = "10") int size) {
        return adminService.donors(user, bloodGroup, city, search, active, availability, page, size);
    }

    @PatchMapping("/donors/{donorId}/deactivate")
    public AdminDonorResponse deactivateDonor(@AuthenticationPrincipal AuthUser user,
                                         @PathVariable UUID donorId,
                                         @RequestHeader(name = "Idempotency-Key", required = false)
                                         String idempotencyKey) {
        return adminService.deactivateDonor(user, donorId, idempotencyKey);
    }

    @GetMapping("/requests")
    public PageResponse<AdminBloodRequestResponse> requests(@AuthenticationPrincipal AuthUser user,
                                               @RequestParam(required = false) String bloodGroup,
                                               @RequestParam(required = false) String city,
                                               @RequestParam(required = false) String status,
                                               @RequestParam(required = false) String urgency,
                                               @RequestParam(required = false) Boolean flagged,
                                               @RequestParam(defaultValue = "0") int page,
                                               @RequestParam(defaultValue = "10") int size) {
        return adminService.requests(user, bloodGroup, city, status, urgency, flagged, page, size);
    }

    @PatchMapping("/requests/{requestId}/status")
    public AdminBloodRequestResponse setRequestStatus(@AuthenticationPrincipal AuthUser user,
                                                 @PathVariable UUID requestId,
                                                 @Valid @RequestBody AdminRequestStatusRequest request,
                                                 @RequestHeader(name = "Idempotency-Key", required = false)
                                                 String idempotencyKey) {
        return adminService.setRequestStatus(user, requestId, request.status(), idempotencyKey);
    }

    @PatchMapping("/requests/{requestId}/flag")
    public AdminBloodRequestResponse setRequestFlag(@AuthenticationPrincipal AuthUser user,
                                               @PathVariable UUID requestId,
                                               @Valid @RequestBody AdminRequestFlagRequest request,
                                               @RequestHeader(name = "Idempotency-Key", required = false)
                                               String idempotencyKey) {
        return adminService.setRequestFlag(user, requestId, request.flagged(), idempotencyKey);
    }

    @DeleteMapping("/requests/{requestId}/expired")
    public void deleteExpiredRequest(@AuthenticationPrincipal AuthUser user,
                                     @PathVariable UUID requestId,
                                     @RequestHeader(name = "Idempotency-Key", required = false)
                                     String idempotencyKey) {
        adminService.deleteExpiredRequest(user, requestId, idempotencyKey);
    }

    @GetMapping("/audit-logs")
    public PageResponse<AdminAuditLogResponse> auditLogs(@AuthenticationPrincipal AuthUser user,
                                                         @RequestParam(required = false) String action,
                                                         @RequestParam(required = false) String targetType,
                                                         @RequestParam(defaultValue = "0") int page,
                                                         @RequestParam(defaultValue = "20") int size) {
        return adminService.auditLogs(user, action, targetType, page, size);
    }
}
