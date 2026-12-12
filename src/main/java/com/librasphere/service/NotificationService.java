package com.librasphere.service;

import com.librasphere.dto.NotificationDtos;
import com.librasphere.dto.PagedResponse;
import com.librasphere.entity.AppUser;
import com.librasphere.entity.Notification;
import com.librasphere.entity.enums.NotificationType;
import com.librasphere.exception.ResourceNotFoundException;
import com.librasphere.exception.UnauthorizedActionException;
import com.librasphere.mapper.EntityMapper;
import com.librasphere.repository.NotificationRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final EntityMapper mapper;

    public NotificationService(NotificationRepository notificationRepository, EntityMapper mapper) {
        this.notificationRepository = notificationRepository;
        this.mapper = mapper;
    }

    @Transactional
    public void send(AppUser user, NotificationType type, String title, String message,
                     String referenceType, Long referenceId) {
        Notification notification = new Notification();
        notification.setUser(user);
        notification.setType(type);
        notification.setTitle(title);
        notification.setMessage(message);
        notification.setReferenceType(referenceType);
        notification.setReferenceId(referenceId);
        notification.setRead(false);
        notificationRepository.save(notification);
    }

    @Transactional
    public void sendIfNotRecentlySent(AppUser user, NotificationType type, String title, String message,
                                        String referenceType, Long referenceId, int withinHours) {
        LocalDateTime cutoff = LocalDateTime.now().minusHours(withinHours);
        boolean exists = notificationRepository.existsByUserIdAndTypeAndReferenceTypeAndReferenceIdAndCreatedAtAfter(
                user.getId(), type, referenceType, referenceId, cutoff);
        if (!exists) {
            send(user, type, title, message, referenceType, referenceId);
        }
    }

    @Transactional(readOnly = true)
    public PagedResponse<NotificationDtos.NotificationResponse> getUserNotifications(
            Long userId, Boolean unreadOnly, Pageable pageable) {
        Page<Notification> page = Boolean.TRUE.equals(unreadOnly)
                ? notificationRepository.findByUserIdAndIsReadOrderByCreatedAtDesc(userId, false, pageable)
                : notificationRepository.findByUserIdOrderByCreatedAtDesc(userId, pageable);
        return PagedResponse.from(page.map(mapper::toNotificationResponse));
    }

    @Transactional(readOnly = true)
    public long getUnreadCount(Long userId) {
        return notificationRepository.countByUserIdAndIsReadFalse(userId);
    }

    @Transactional
    public NotificationDtos.NotificationResponse markAsRead(Long notificationId, Long userId) {
        Notification n = notificationRepository.findById(notificationId)
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found."));
        if (!n.getUser().getId().equals(userId)) {
            throw new UnauthorizedActionException("You cannot modify another user's notification.");
        }
        if (!n.isRead()) {
            n.setRead(true);
            n.setReadAt(LocalDateTime.now());
            notificationRepository.save(n);
        }
        return mapper.toNotificationResponse(n);
    }

    @Transactional
    public int markAllAsRead(Long userId) {
        return notificationRepository.markAllAsReadForUser(userId, LocalDateTime.now());
    }
}
