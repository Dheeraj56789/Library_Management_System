package com.librasphere.controller;

import com.librasphere.dto.AuthDtos;
import com.librasphere.dto.NotificationDtos;
import com.librasphere.dto.PagedResponse;
import com.librasphere.entity.AppUser;
import com.librasphere.security.SecurityUtils;
import com.librasphere.service.NotificationService;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.PageRequest;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/notifications")
@Tag(name = "Notifications", description = "In-app notifications, unread counters, and read status updates")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    public PagedResponse<NotificationDtos.NotificationResponse> listMyNotifications(
            @RequestParam(required = false) Boolean unreadOnly,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        AppUser user = SecurityUtils.requireCurrentUser();
        return notificationService.getUserNotifications(user.getId(), unreadOnly, PageRequest.of(page, size));
    }

    @GetMapping("/unread-count")
    public NotificationDtos.UnreadCountResponse unreadCount() {
        AppUser user = SecurityUtils.requireCurrentUser();
        return new NotificationDtos.UnreadCountResponse(notificationService.getUnreadCount(user.getId()));
    }

    @PatchMapping("/{id}/read")
    public NotificationDtos.NotificationResponse markRead(@PathVariable Long id) {
        AppUser user = SecurityUtils.requireCurrentUser();
        return notificationService.markAsRead(id, user.getId());
    }

    @PostMapping("/read-all")
    public AuthDtos.MessageResponse markAllRead() {
        AppUser user = SecurityUtils.requireCurrentUser();
        int count = notificationService.markAllAsRead(user.getId());
        return new AuthDtos.MessageResponse("Marked " + count + " notification(s) as read.");
    }
}
