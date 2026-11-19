package com.lendloop.service;

import com.lendloop.dao.ItemDao;
import com.lendloop.dao.RentalDao;
import com.lendloop.database.Database;
import com.lendloop.model.Item;
import com.lendloop.model.ItemStatus;
import com.lendloop.model.Notification;
import com.lendloop.model.NotificationType;
import com.lendloop.model.Rental;
import com.lendloop.utils.AppConfig;
import com.lendloop.utils.DateUtil;

import java.time.LocalDate;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Background housekeeping that keeps the marketplace up to date without anyone clicking:
 * expires unanswered offers and old listings, closes missed pickups, sends "due soon"
 * reminders and overdue alerts, refunds deposits owners forgot to settle and refreshes the
 * Trust &amp; Safety signals. Each step records what it did, so it never notifies twice.
 */
public class ReminderService {

    /** Days after a return before an unsettled deposit is refunded automatically. */
    static final int DEPOSIT_SETTLEMENT_DAYS = 7;

    /** How many changes one maintenance run made. */
    public record Summary(int expiredOffers, int expiredListings, int missedPickups, int reminders, int overdueAlerts,
                          int autoRefunds) {
        public int total() {
            return expiredOffers + expiredListings + missedPickups + reminders + overdueAlerts + autoRefunds;
        }
    }

    private final ItemDao itemDao;
    private final RentalDao rentalDao;
    private final ItemService items;
    private final OfferService offers;
    private final DealService deals;
    private final TrustSafetyService trust;
    private final NotificationService notifications;
    private ScheduledExecutorService executor;

    public ReminderService(ItemDao itemDao, RentalDao rentalDao, ItemService items, OfferService offers, DealService deals,
                           TrustSafetyService trust, NotificationService notifications) {
        this.itemDao = itemDao;
        this.rentalDao = rentalDao;
        this.items = items;
        this.offers = offers;
        this.deals = deals;
        this.trust = trust;
        this.notifications = notifications;
    }

    public synchronized void start() {
        if (executor != null) {
            return;
        }
        executor = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "lendloop-reminders");
            t.setDaemon(true);
            return t;
        });
        executor.scheduleWithFixedDelay(this::runSafely, 0, AppConfig.reminderIntervalMinutes(), TimeUnit.MINUTES);
    }

    public synchronized void stop() {
        if (executor != null) {
            executor.shutdownNow();
            executor = null;
        }
    }

    private void runSafely() {
        try {
            runMaintenance();
        } catch (RuntimeException e) {
            System.err.println("[LendLoop] Maintenance run failed: " + e.getMessage());
        }
    }

    public Summary runMaintenance() {
        int expiredOffers = offers.expireOffers();
        Summary summary = Database.inTransaction(c -> {
            int expiredListings = 0;
            for (Item item : itemDao.lockExpired(c)) {
                items.cancelPendingOffers(c, item, "The listing expired.");
                itemDao.updateStatus(c, item.getId(), ItemStatus.EXPIRED, null);
                notifications.notify(c, item.getOwnerId(), NotificationType.LISTING_EXPIRED, "Listing expired",
                        "“" + item.getTitle() + "” expired after " + AppConfig.listingLifetimeDays()
                                + " days. Renew it from My Listings if it is still available.", Notification.Link.item(item.getId()));
                expiredListings++;
            }

            int missed = 0;
            for (Rental r : rentalDao.findMissedPickups(c)) {
                deals.cancelRentalInternal(c, r, null, "The item was never picked up.");
                String msg = "The booking of " + r.getItemTitle() + " (" + DateUtil.range(r.getStartDate(), r.getEndDate())
                        + ") ended without a pickup and was closed. Anything paid is recorded as refunded.";
                notifications.notify(c, r.getRenterId(), NotificationType.BOOKING_CANCELLED, "Booking closed", msg,
                        Notification.Link.rental(r.getId()));
                notifications.notify(c, r.getOwnerId(), NotificationType.BOOKING_CANCELLED, "Booking closed", msg,
                        Notification.Link.rental(r.getId()));
                missed++;
            }

            int reminders = 0;
            for (Rental r : rentalDao.findDueSoonWithoutReminder(c)) {
                boolean today = r.getEndDate().equals(LocalDate.now());
                notifications.notify(c, r.getRenterId(), NotificationType.RETURN_REMINDER,
                        today ? "Return due today" : "Return due tomorrow",
                        r.getItemTitle() + " is due " + (today ? "today" : "tomorrow") + ". Return it to " + r.getOwnerName()
                                + " and let them scan your return QR code."
                                + (r.getLateFeeDaily().signum() > 0 ? " Late returns cost " + com.lendloop.utils.Money.format(r.getLateFeeDaily())
                                + " per day." : ""),
                        Notification.Link.rental(r.getId()));
                rentalDao.markReminderSent(c, r.getId());
                reminders++;
            }

            int overdue = 0;
            for (Rental r : rentalDao.findOverdueWithoutNotice(c)) {
                notifications.notify(c, r.getRenterId(), NotificationType.OVERDUE, "Return overdue",
                        r.getItemTitle() + " was due on " + DateUtil.date(r.getEndDate()) + ". Please return it to "
                                + r.getOwnerName() + " as soon as possible.", Notification.Link.rental(r.getId()));
                notifications.notify(c, r.getOwnerId(), NotificationType.OVERDUE, "Your item is overdue",
                        r.getRenterName() + " has not yet returned " + r.getItemTitle() + ".", Notification.Link.rental(r.getId()));
                rentalDao.markOverdueNotified(c, r.getId());
                overdue++;
            }

            int refunds = 0;
            for (Rental r : rentalDao.findUnsettledDeposits(c, DEPOSIT_SETTLEMENT_DAYS)) {
                deals.settle(c, r, java.math.BigDecimal.ZERO, null, true);
                notifications.notify(c, r.getOwnerId(), NotificationType.DEPOSIT_SETTLED, "Deposit settled automatically",
                        "The deposit for " + r.getItemTitle() + " was not settled within " + DEPOSIT_SETTLEMENT_DAYS
                                + " days, so it was refunded (minus any late fee).", Notification.Link.rental(r.getId()));
                refunds++;
            }
            return new Summary(expiredOffers, expiredListings, missed, reminders, overdue, refunds);
        });
        trust.runScan();
        return summary;
    }
}
