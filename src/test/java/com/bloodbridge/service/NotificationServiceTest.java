package com.bloodbridge.service;

import com.bloodbridge.entity.Notification;
import com.bloodbridge.exception.ApiException;
import com.bloodbridge.repository.NotificationRepository;
import com.bloodbridge.security.AuthUser;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class NotificationServiceTest {

    private final NotificationRepository repository = mock(NotificationRepository.class);
    private final NotificationService service = new NotificationService(repository);

    @Test
    void unreadCountAndReadAllAreScopedToTheCurrentUser() {
        UUID userId = UUID.randomUUID();
        AuthUser user = new AuthUser(userId, null, "seeker");
        Notification first = notification(userId);
        Notification second = notification(userId);
        when(repository.countByUserIdAndReadFalse(userId)).thenReturn(2L);
        when(repository.findByUserIdAndReadFalse(userId)).thenReturn(List.of(first, second));
        when(repository.saveAll(anyList())).thenReturn(List.of(first, second));

        assertThat(service.unreadCount(user)).isEqualTo(2);
        assertThat(service.markAllRead(user)).isEqualTo(2);
        assertThat(first.isRead()).isTrue();
        assertThat(second.isRead()).isTrue();
        verify(repository).findByUserIdAndReadFalse(userId);
    }

    @Test
    void cannotMarkAnotherUsersNotificationRead() {
        UUID notificationId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        when(repository.findByIdAndUserId(notificationId, userId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.markRead(
                new AuthUser(userId, null, "seeker"), notificationId))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Notification not found");
        verify(repository, never()).save(any());
    }

    private static Notification notification(UUID userId) {
        return new Notification(UUID.randomUUID(), userId, "Title", "Message");
    }
}
