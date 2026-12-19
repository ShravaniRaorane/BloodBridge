package com.bloodbridge.controller;

import com.bloodbridge.dto.NotificationResponse;
import com.bloodbridge.security.AuthUser;
import com.bloodbridge.service.NotificationService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    public List<NotificationResponse> mine(@AuthenticationPrincipal AuthUser user) {
        return notificationService.listMine(user);
    }

    @GetMapping("/unread-count")
    public long unreadCount(@AuthenticationPrincipal AuthUser user) {
        return notificationService.unreadCount(user);
    }

    @PatchMapping("/read-all")
    public int markAllRead(@AuthenticationPrincipal AuthUser user) {
        return notificationService.markAllRead(user);
    }

    @PatchMapping("/{notificationId}/read")
    public NotificationResponse markRead(@AuthenticationPrincipal AuthUser user,
                                         @PathVariable UUID notificationId) {
        return notificationService.markRead(user, notificationId);
    }
}
