package com.lendloop.notification;

import com.lendloop.common.ApiException;
import com.lendloop.user.User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/** Creates in-app notifications (for other services) and serves them to their owner. */
@Service
public class NotificationService {

    /** JSON shape of a notification. */
    public record NotificationDto(Long id, String type, String title, String message, Long listingId, Long negotiationId,
                                  Long rentalId, Long saleId, Long complaintId, boolean read, LocalDateTime createdAt) {
        static NotificationDto of(Notification n) {
            return new NotificationDto(n.getId(), n.getType().name(), n.getTitle(), n.getMessage(), n.getListingId(),
                    n.getNegotiationId(), n.getRentalId(), n.getSaleId(), n.getComplaintId(), n.isRead(), n.getCreatedAt());
        }
    }

    private final NotificationRepository notifications;

    public NotificationService(NotificationRepository notifications) {
        this.notifications = notifications;
    }

    /** Joins the caller's transaction, so the notification is saved only if the change it describes is. */
    @Transactional
    public void notify(User user, Notification.Type type, String title, String message, Notification.Link link) {
        notifications.save(new Notification(user, type, title, message, link));
    }

    @Transactional(readOnly = true)
    public List<NotificationDto> list(User me) {
        return notifications.findTop100ByUserIdOrderByCreatedAtDescIdDesc(me.getId()).stream().map(NotificationDto::of).toList();
    }

    @Transactional(readOnly = true)
    public long unreadCount(User me) {
        return notifications.countByUserIdAndReadFalse(me.getId());
    }

    @Transactional
    public void markRead(User me, Long id) {
        own(me, id).setRead(true);
    }

    @Transactional
    public void markAllRead(User me) {
        notifications.markAllRead(me.getId());
    }

    @Transactional
    public void delete(User me, Long id) {
        notifications.delete(own(me, id));
    }

    private Notification own(User me, Long id) {
        return notifications.findByIdAndUserId(id, me.getId())
                .orElseThrow(() -> ApiException.notFound("This notification no longer exists."));
    }
}
