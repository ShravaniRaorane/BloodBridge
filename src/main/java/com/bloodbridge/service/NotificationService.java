package com.bloodbridge.service;

import com.bloodbridge.dto.NotificationResponse;
import com.bloodbridge.entity.Notification;
import com.bloodbridge.exception.ApiException;
import com.bloodbridge.repository.NotificationRepository;
import com.bloodbridge.security.AuthUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;

    public NotificationService(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    @Transactional(readOnly = true)
    public List<NotificationResponse> listMine(AuthUser user) {
        return notificationRepository.findByUserIdOrderByCreatedAtDesc(user.id()).stream()
                .map(NotificationService::response).toList();
    }

    @Transactional(readOnly = true)
    public long unreadCount(AuthUser user) {
        return notificationRepository.countByUserIdAndReadFalse(user.id());
    }

    @Transactional
    public NotificationResponse markRead(AuthUser user, UUID notificationId) {
        Notification notification = notificationRepository.findByIdAndUserId(notificationId, user.id())
                .orElseThrow(() -> ApiException.notFound("Notification not found"));
        if (!notification.isRead()) {
            notification.setRead(true);
        }
        return response(notificationRepository.save(notification));
    }

    @Transactional
    public int markAllRead(AuthUser user) {
        List<Notification> unread = notificationRepository.findByUserIdAndReadFalse(user.id());
        unread.forEach(notification -> notification.setRead(true));
        notificationRepository.saveAll(unread);
        return unread.size();
    }

    @Transactional
    void create(UUID recipientId, String title, String message) {
        notificationRepository.save(new Notification(UUID.randomUUID(), recipientId, title, message));
    }

    private static NotificationResponse response(Notification notification) {
        return new NotificationResponse(notification.getId(), notification.getTitle(),
                notification.getMessage(), notification.isRead(),
                notification.getCreatedAt());
    }
}
