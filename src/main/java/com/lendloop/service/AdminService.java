package com.lendloop.service;

import com.lendloop.dao.AdminActionDao;
import com.lendloop.dao.ItemDao;
import com.lendloop.dao.PaymentDao;
import com.lendloop.dao.RentalDao;
import com.lendloop.dao.SaleDao;
import com.lendloop.dao.StatsDao;
import com.lendloop.dao.UserDao;
import com.lendloop.dao.VerificationDao;
import com.lendloop.database.Database;
import com.lendloop.model.AdminAction;
import com.lendloop.model.AdminActionType;
import com.lendloop.model.Item;
import com.lendloop.model.ItemStatus;
import com.lendloop.model.ListingType;
import com.lendloop.model.Notification;
import com.lendloop.model.NotificationType;
import com.lendloop.model.Payment;
import com.lendloop.model.PaymentStatus;
import com.lendloop.model.PlatformStats;
import com.lendloop.model.Rental;
import com.lendloop.model.RentalState;
import com.lendloop.model.RentalStatus;
import com.lendloop.model.Role;
import com.lendloop.model.Sale;
import com.lendloop.model.SaleStatus;
import com.lendloop.model.TrustCategory;
import com.lendloop.model.User;
import com.lendloop.model.UserStatus;
import com.lendloop.model.VerificationStatus;
import com.lendloop.utils.AppConfig;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Administration: marketplace overview, student verification, listing moderation, deal and
 * payment monitors and the audit log. Every decision is recorded in {@code admin_actions}.
 */
public class AdminService {

    private final StatsDao statsDao;
    private final UserDao userDao;
    private final VerificationDao verificationDao;
    private final ItemDao itemDao;
    private final RentalDao rentalDao;
    private final SaleDao saleDao;
    private final PaymentDao paymentDao;
    private final AdminActionDao actionDao;
    private final ItemService items;
    private final DealService deals;
    private final NotificationService notifications;
    private final Session session;

    public AdminService(StatsDao statsDao, UserDao userDao, VerificationDao verificationDao, ItemDao itemDao, RentalDao rentalDao,
                        SaleDao saleDao, PaymentDao paymentDao, AdminActionDao actionDao, ItemService items, DealService deals,
                        NotificationService notifications, Session session) {
        this.statsDao = statsDao;
        this.userDao = userDao;
        this.verificationDao = verificationDao;
        this.itemDao = itemDao;
        this.rentalDao = rentalDao;
        this.saleDao = saleDao;
        this.paymentDao = paymentDao;
        this.actionDao = actionDao;
        this.items = items;
        this.deals = deals;
        this.notifications = notifications;
        this.session = session;
    }

    public PlatformStats overview() {
        session.requireAdmin();
        return statsDao.platformStats(30);
    }

    public List<User> topOwners(int limit) {
        session.requireAdmin();
        return userDao.findTopOwners(limit);
    }

    // ---- students ---------------------------------------------------------------------------

    public List<User> users(String text, Role role, UserStatus status, VerificationStatus verification, TrustCategory trust) {
        session.requireAdmin();
        return userDao.findAllWithStats(text, role, status, verification, trust);
    }

    /** Manual verification, e.g. after checking the student's ID card at the office. */
    public void verifyStudent(int userId, String reason) {
        User admin = session.requireAdmin();
        String why = ComplaintService.requireNote(reason, "Note how you verified the student (at least 10 characters).");
        Database.inTransaction(c -> {
            User u = userDao.lock(c, userId).orElseThrow(() -> new ServiceException("This user could not be found."));
            if (u.isAdmin()) {
                throw new ServiceException("Admins don't need student verification.");
            }
            if (u.isVerifiedStudent()) {
                throw new ServiceException("This student is already verified.");
            }
            if (verificationDao.lock(c, userId).isEmpty()) {
                verificationDao.insertPending(c, userId);
            }
            verificationDao.markVerified(c, userId, "ADMIN_MANUAL", admin.getId(), why);
            actionDao.insert(c, admin.getId(), userId, null, null, AdminActionType.VERIFY_STUDENT, why, null);
            notifications.notify(c, userId, NotificationType.VERIFICATION, "You're verified",
                    "An admin verified your student account. You can now list items, make offers and chat.", Notification.Link.NONE);
            return null;
        });
    }

    public void rejectVerification(int userId, String reason) {
        User admin = session.requireAdmin();
        String why = ComplaintService.requireNote(reason, "Explain why the verification is rejected (at least 10 characters).");
        Database.inTransaction(c -> {
            User u = userDao.lock(c, userId).orElseThrow(() -> new ServiceException("This user could not be found."));
            if (u.isAdmin()) {
                throw new ServiceException("Admins don't need student verification.");
            }
            if (verificationDao.lock(c, userId).isEmpty()) {
                verificationDao.insertPending(c, userId);
            }
            verificationDao.markRejected(c, userId, admin.getId(), why);
            actionDao.insert(c, admin.getId(), userId, null, null, AdminActionType.REJECT_VERIFICATION, why, null);
            notifications.notify(c, userId, NotificationType.VERIFICATION, "Verification not approved",
                    "Your student verification was not approved: " + why + " Contact the LendLoop team if this is a mistake.",
                    Notification.Link.NONE);
            return null;
        });
    }

    public void changeRole(int userId, Role role, String reason) {
        User admin = session.requireAdmin();
        if (userId == admin.getId()) {
            throw new ServiceException("You can't change your own role.");
        }
        String why = ComplaintService.requireNote(reason, "Write why the role changes (at least 10 characters).");
        Database.inTransaction(c -> {
            User u = userDao.lock(c, userId).orElseThrow(() -> new ServiceException("This user could not be found."));
            if (u.getRole() == role) {
                throw new ServiceException("This user already has that role.");
            }
            userDao.updateRole(c, userId, role);
            actionDao.insert(c, admin.getId(), userId, null, null, AdminActionType.CHANGE_ROLE, why,
                    u.getRole() + " -> " + role);
            return null;
        });
    }

    // ---- listings -----------------------------------------------------------------------------

    public List<Item> listings(String text, ItemStatus status, ListingType type) {
        session.requireAdmin();
        return itemDao.findAllForAdmin(text, status, type);
    }

    /**
     * Takes a listing down. Pending offers are cancelled, bookings that were not picked up yet
     * and reserved sales are cancelled (paid amounts recorded as refunded); an item that is
     * currently rented out still has to be returned.
     */
    public void removeListing(int itemId, String reason) {
        User admin = session.requireAdmin();
        String why = ComplaintService.requireNote(reason, "Explain why the listing is removed (at least 10 characters). "
                + "The owner will see it.");
        Database.inTransaction(c -> {
            Item item = itemDao.lockForUpdate(c, itemId).orElseThrow(() -> new ServiceException("This listing no longer exists."));
            if (item.getStatus() == ItemStatus.REMOVED) {
                throw new ServiceException("This listing is already removed.");
            }
            if (item.getStatus() == ItemStatus.SOLD || item.getStatus() == ItemStatus.DELETED) {
                throw new ServiceException("Sold or deleted listings are no longer visible.");
            }
            items.cancelPendingOffers(c, item, "The listing was removed by the LendLoop team.");
            for (Rental r : rentalDao.findOpenForItem(c, itemId)) {
                if (r.getStatus() == RentalStatus.AWAITING_PICKUP) {
                    deals.cancelRentalInternal(c, r, null, "Listing removed by an admin");
                    notifications.notify(c, r.getRenterId(), NotificationType.BOOKING_CANCELLED, "Booking cancelled",
                            "Your booking of " + item.getTitle() + " was cancelled because the listing was removed by the "
                                    + "LendLoop team. Anything you paid is recorded as refunded.", Notification.Link.rental(r.getId()));
                }
            }
            saleDao.findOpenForItem(c, itemId).filter(s -> s.getStatus() == SaleStatus.AWAITING_HANDOFF).ifPresent(s -> {
                try {
                    deals.cancelSaleInternal(c, s, null, "Listing removed by an admin");
                    notifications.notify(c, s.getBuyerId(), NotificationType.BOOKING_CANCELLED, "Purchase cancelled",
                            "Your purchase of " + item.getTitle() + " was cancelled because the listing was removed by the "
                                    + "LendLoop team.", Notification.Link.sale(s.getId()));
                } catch (java.sql.SQLException e) {
                    throw new com.lendloop.database.DataAccessException("Could not cancel the sale.", e);
                }
            });
            itemDao.updateStatus(c, itemId, ItemStatus.REMOVED, why);
            actionDao.insert(c, admin.getId(), item.getOwnerId(), itemId, null, AdminActionType.REMOVE_LISTING, why, item.getTitle());
            notifications.notify(c, item.getOwnerId(), NotificationType.LISTING_REMOVED, "Listing removed",
                    "“" + item.getTitle() + "” was removed by the LendLoop team. Reason: " + why,
                    Notification.Link.item(itemId));
            return null;
        });
    }

    public void restoreListing(int itemId, String reason) {
        User admin = session.requireAdmin();
        String why = ComplaintService.requireNote(reason, "Write why the listing is restored (at least 10 characters).");
        Database.inTransaction(c -> {
            Item item = itemDao.lockForUpdate(c, itemId).orElseThrow(() -> new ServiceException("This listing no longer exists."));
            if (item.getStatus() != ItemStatus.REMOVED) {
                throw new ServiceException("Only removed listings can be restored.");
            }
            itemDao.renew(c, itemId, LocalDateTime.now().plusDays(AppConfig.listingLifetimeDays()));
            actionDao.insert(c, admin.getId(), item.getOwnerId(), itemId, null, AdminActionType.RESTORE_LISTING, why, item.getTitle());
            notifications.notify(c, item.getOwnerId(), NotificationType.LISTING_REMOVED, "Listing restored",
                    "“" + item.getTitle() + "” is visible again. Note from the LendLoop team: " + why,
                    Notification.Link.item(itemId));
            return null;
        });
    }

    // ---- deals, payments, audit -----------------------------------------------------------------

    public List<Rental> rentals(RentalState state, ListingType kind, String text) {
        session.requireAdmin();
        return rentalDao.findAll(state, kind, text);
    }

    public List<Sale> sales(SaleStatus status, String text) {
        session.requireAdmin();
        return saleDao.findAll(status, text);
    }

    public List<Payment> payments(PaymentStatus status, String text) {
        session.requireAdmin();
        return paymentDao.findAll(status, text);
    }

    public List<AdminAction> auditLog(String text, AdminActionType action) {
        session.requireAdmin();
        return actionDao.findAll(text, action, 500);
    }
}
