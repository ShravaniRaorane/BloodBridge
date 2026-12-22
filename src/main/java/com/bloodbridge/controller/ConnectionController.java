package com.bloodbridge.controller;

import com.bloodbridge.dto.ConnectionResponse;
import com.bloodbridge.dto.ConnectionActionRequest;
import com.bloodbridge.dto.DonationCompletionRequest;
import com.bloodbridge.security.AuthUser;
import com.bloodbridge.service.ConnectionService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api")
public class ConnectionController {

    private final ConnectionService connectionService;

    public ConnectionController(ConnectionService connectionService) {
        this.connectionService = connectionService;
    }

    @GetMapping("/requests/{requestId}/connections")
    public List<ConnectionResponse> forRequest(@AuthenticationPrincipal AuthUser user,
                                               @PathVariable UUID requestId) {
        return connectionService.listForRequest(user, requestId);
    }

    @GetMapping("/connections/me")
    public List<ConnectionResponse> mine(@AuthenticationPrincipal AuthUser user) {
        return connectionService.listMine(user);
    }

    @PatchMapping("/connections/{connectionId}")
    public ConnectionResponse respond(@AuthenticationPrincipal AuthUser user,
                                      @PathVariable UUID connectionId,
                                      @Valid @RequestBody ConnectionActionRequest request) {
        return connectionService.respond(user, connectionId, request.action());
    }

    @PatchMapping("/connections/{connectionId}/complete")
    public ConnectionResponse complete(@AuthenticationPrincipal AuthUser user,
                                       @PathVariable UUID connectionId,
                                       @Valid @RequestBody(required = false) DonationCompletionRequest request) {
        return connectionService.complete(user, connectionId, request);
    }
}
