package com.lendloop.notification;

import com.lendloop.negotiation.OfferService;
import com.lendloop.security.CurrentUser;
import com.lendloop.user.User;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Notifications and the counters shown as badges in the navigation. */
@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    public record Badges(long notifications, long messages, long offersToAnswer) {
    }

    private final NotificationService notifications;
    private final OfferService offers;
    private final CurrentUser currentUser;

    public NotificationController(NotificationService notifications, OfferService offers, CurrentUser currentUser) {
        this.notifications = notifications;
        this.offers = offers;
        this.currentUser = currentUser;
    }

    @GetMapping
    public List<NotificationService.NotificationDto> list() {
        return notifications.list(currentUser.get());
    }

    @GetMapping("/badges")
    public Badges badges() {
        User me = currentUser.get();
        return new Badges(notifications.unreadCount(me), offers.unreadMessages(me), offers.offersToAnswer(me));
    }

    @PostMapping("/{id}/read")
    public ResponseEntity<Void> read(@PathVariable Long id) {
        notifications.markRead(currentUser.get(), id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/read-all")
    public ResponseEntity<Void> readAll() {
        notifications.markAllRead(currentUser.get());
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        notifications.delete(currentUser.get(), id);
        return ResponseEntity.noContent().build();
    }
}
