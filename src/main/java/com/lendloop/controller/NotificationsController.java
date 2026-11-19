package com.lendloop.controller;

import com.lendloop.model.BorrowRequest;
import com.lendloop.model.Notification;
import com.lendloop.model.NotificationType;
import com.lendloop.service.AppContext;
import com.lendloop.view.screens.NotificationsView;

import javax.swing.JComponent;
import java.util.List;

/** Notification centre: list, filter, mark as read, open the related screen. */
public class NotificationsController extends BaseController {

    private final NotificationsView view;

    public NotificationsController(AppContext ctx, Navigator nav) {
        super(ctx, nav);
        view = new NotificationsView(this);
    }

    @Override
    public JComponent getView() {
        return view;
    }

    @Override
    public void load() {
        async(() -> ctx.notifications().list(false), (List<Notification> list) -> view.render(list));
    }

    public void markAllRead() {
        act(() -> ctx.notifications().markAllRead(), "All notifications marked as read.", this::load);
    }

    public void delete(Notification n) {
        act(() -> ctx.notifications().delete(n.getId()), null, this::load);
    }

    /** Marks the notification read and jumps to the screen where the user can act on it. */
    public void open(Notification n) {
        if (!n.isRead()) {
            UiTask.run(() -> {
                ctx.notifications().markRead(n.getId());
                return Boolean.TRUE;
            }, ok -> nav.refreshBadges(), Errors::log);
        }
        if (n.getType() == NotificationType.REVIEW_RECEIVED) {
            nav.go(Route.PROFILE);
            return;
        }
        if (n.getRequestId() != null) {
            // Decide by role: am I the owner (lender) or the borrower of this request?
            async(() -> ctx.borrowing().getRequest(n.getRequestId()), (BorrowRequest r) -> {
                if (r.getOwnerId() == me().getId()) {
                    nav.go(Route.LISTINGS, lenderTab(n.getType()));
                } else {
                    nav.go(Route.BORROWINGS, borrowerTab(n.getType()));
                }
            });
            return;
        }
        switch (n.getType()) {
            case REVIEW_RECEIVED:
                nav.go(Route.PROFILE);
                break;
            case LISTING_REMOVED:
                nav.go(Route.LISTINGS);
                break;
            default:
                if (me().isAdmin() && n.getTitle().toLowerCase().contains("report")) {
                    nav.go(Route.ADMIN_REPORTS);
                } else {
                    load();
                }
        }
    }

    private static String lenderTab(NotificationType type) {
        switch (type) {
            case REQUEST_RECEIVED:
            case REQUEST_CANCELLED:
                return "requests";
            case PICKUP_CONFIRMED:
            case OVERDUE:
            case RETURN_REMINDER:
                return "lent";
            case RETURN_CONFIRMED:
            case REVIEW_RECEIVED:
                return "history";
            default:
                return null;
        }
    }

    private static String borrowerTab(NotificationType type) {
        switch (type) {
            case OVERDUE:
                return "overdue";
            case RETURN_CONFIRMED:
            case REVIEW_RECEIVED:
                return "completed";
            case REQUEST_REJECTED:
            case REQUEST_CANCELLED:
                return "closed";
            default:
                return "active";
        }
    }
}
