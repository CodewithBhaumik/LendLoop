package com.lendloop.service;

import com.lendloop.dao.AdminActionDao;
import com.lendloop.dao.ComplaintDao;
import com.lendloop.dao.ItemDao;
import com.lendloop.dao.RentalDao;
import com.lendloop.dao.ReviewDao;
import com.lendloop.dao.RiskDao;
import com.lendloop.dao.SaleDao;
import com.lendloop.dao.UserDao;
import com.lendloop.database.Database;
import com.lendloop.model.AccountRisk;
import com.lendloop.model.AdminAction;
import com.lendloop.model.AdminActionType;
import com.lendloop.model.Complaint;
import com.lendloop.model.Item;
import com.lendloop.model.ItemStatus;
import com.lendloop.model.Notification;
import com.lendloop.model.NotificationType;
import com.lendloop.model.Rental;
import com.lendloop.model.Review;
import com.lendloop.model.RiskFlag;
import com.lendloop.model.RiskIndicator;
import com.lendloop.model.RiskIndicator.Severity;
import com.lendloop.model.Role;
import com.lendloop.model.Sale;
import com.lendloop.model.TrustCategory;
import com.lendloop.model.User;
import com.lendloop.model.UserStatus;
import com.lendloop.utils.DateUtil;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Trust &amp; Safety.
 *
 * <p>The scanner turns activity facts into <b>explainable</b> risk indicators: every flag
 * states the evidence that raised it and how many points it adds. The score only orders the
 * review queue. It never changes an account by itself: suspensions, restrictions and trust
 * labels are decisions an admin takes, with a written reason, recorded in the append-only
 * audit log, and the student is informed of anything that affects them.</p>
 */
public class TrustSafetyService {

    /** Result of a scan. */
    public record ScanResult(int raised, int updated, int cleared, int accountsWithSignals) {
    }

    /** Everything an admin needs to review one account. */
    public record AccountReview(User user, AccountRisk risk, List<Complaint> complaintsAgainst, List<Complaint> complaintsFiled,
                                List<Rental> rentals, List<Sale> sales, List<Review> reviews, List<Item> listings,
                                List<AdminAction> history) {
    }

    private record Signal(Severity severity, int points, String evidence) {
    }

    private final RiskDao riskDao;
    private final UserDao userDao;
    private final AdminActionDao actionDao;
    private final ComplaintDao complaintDao;
    private final RentalDao rentalDao;
    private final SaleDao saleDao;
    private final ReviewDao reviewDao;
    private final ItemDao itemDao;
    private final NotificationService notifications;
    private final Session session;

    public TrustSafetyService(RiskDao riskDao, UserDao userDao, AdminActionDao actionDao, ComplaintDao complaintDao,
                              RentalDao rentalDao, SaleDao saleDao, ReviewDao reviewDao, ItemDao itemDao,
                              NotificationService notifications, Session session) {
        this.riskDao = riskDao;
        this.userDao = userDao;
        this.actionDao = actionDao;
        this.complaintDao = complaintDao;
        this.rentalDao = rentalDao;
        this.saleDao = saleDao;
        this.reviewDao = reviewDao;
        this.itemDao = itemDao;
        this.notifications = notifications;
        this.session = session;
    }

    // ---- scanning --------------------------------------------------------------------------

    /** Re-evaluates every indicator for every student (admin button; also run by the background job). */
    public ScanResult scan() {
        session.requireAdmin();
        return runScan();
    }

    ScanResult runScan() {
        Map<Integer, Map<RiskIndicator, Signal>> signals = detect();
        return Database.inTransaction(c -> {
            Map<String, RiskFlag> existing = new HashMap<>();
            for (RiskFlag f : riskDao.lockAllFlags(c)) {
                existing.put(f.userId() + ":" + f.indicator(), f);
            }
            int raised = 0;
            int updated = 0;
            int cleared = 0;
            for (Map.Entry<Integer, Map<RiskIndicator, Signal>> user : signals.entrySet()) {
                for (Map.Entry<RiskIndicator, Signal> e : user.getValue().entrySet()) {
                    Signal s = e.getValue();
                    RiskFlag old = existing.remove(user.getKey() + ":" + e.getKey());
                    if (old == null) {
                        riskDao.insertFlag(c, user.getKey(), e.getKey(), s.severity(), s.points(), s.evidence());
                        raised++;
                        continue;
                    }
                    boolean worse = s.points() > old.points();
                    boolean reopen = old.status() == RiskIndicator.FlagStatus.CLEARED
                            || (worse && old.status() != RiskIndicator.FlagStatus.OPEN);
                    if (reopen || worse || !s.evidence().equals(old.evidence())) {
                        riskDao.refreshFlag(c, old.id(), s.severity(), s.points(), s.evidence(), reopen);
                        updated++;
                    }
                }
            }
            // Flags whose signal disappeared (e.g. the overdue item came back) are cleared.
            for (RiskFlag gone : existing.values()) {
                if (gone.counts()) {
                    riskDao.clearFlag(c, gone.id());
                    cleared++;
                }
            }
            return new ScanResult(raised, updated, cleared, signals.size());
        });
    }

    /** Applies the indicator rules to the raw numbers. Each rule explains itself in plain words. */
    private Map<Integer, Map<RiskIndicator, Signal>> detect() {
        Map<Integer, Map<RiskIndicator, Signal>> out = new HashMap<>();

        for (RiskDao.ComplaintStats c : riskDao.complaintStats()) {
            if (c.complainants() >= 2) {
                int points = (c.complainants() >= 3 ? 30 : 20) + (c.upheld() > 0 ? 10 : 0);
                put(out, c.userId(), RiskIndicator.MULTIPLE_COMPLAINTS, new Signal(points >= 30 ? Severity.HIGH : Severity.MEDIUM,
                        points, c.total() + " complaints from " + c.complainants() + " different students in the last 6 months ("
                        + c.upheld() + " upheld, " + c.open() + " still open)."));
            }
            if (c.misleading() > 0) {
                int points = c.misleadingUpheld() >= 2 ? 30 : (c.misleading() >= 2 || c.misleadingUpheld() > 0) ? 20 : 10;
                put(out, c.userId(), RiskIndicator.MISLEADING_LISTINGS, new Signal(severityOf(points), points,
                        c.misleading() + (c.misleading() == 1 ? " report" : " reports") + " of a fake or misleading listing"
                                + (c.sampleItem() != null ? ", e.g. “" + c.sampleItem() + "”" : "") + " ("
                                + c.misleadingUpheld() + " upheld)."));
            }
        }

        for (RiskDao.CancellationStats c : riskDao.cancellationStats()) {
            int pct = c.agreed() == 0 ? 0 : c.cancelled() * 100 / c.agreed();
            if (c.cancelled() >= 3 && pct >= 40) {
                int points = c.cancelled() >= 5 ? 25 : 15;
                put(out, c.userId(), RiskIndicator.EXCESSIVE_CANCELLATIONS, new Signal(severityOf(points), points,
                        "Cancelled " + c.cancelled() + " of " + c.agreed() + " agreed deals in the last 90 days (" + pct + "%)."));
            }
        }

        for (RiskDao.DisputeStats d : riskDao.disputeStats()) {
            if (d.disputedDeals() >= 2) {
                int points = d.disputedDeals() >= 3 ? 30 : 20;
                put(out, d.userId(), RiskIndicator.FAILED_TRANSACTIONS, new Signal(severityOf(points), points,
                        d.disputedDeals() + " deals ended in a payment, damage or non-return dispute."));
            }
        }

        for (RiskDao.ReturnStats r : riskDao.returnStats()) {
            int points = 0;
            List<String> parts = new ArrayList<>();
            if (r.overdueNow() > 0 && r.maxDaysOverdue() >= 3) {
                points += r.maxDaysOverdue() >= 7 ? 25 : 15;
                parts.add(r.overdueNow() + (r.overdueNow() == 1 ? " item" : " items") + " overdue (up to "
                        + DateUtil.days(r.maxDaysOverdue()) + ")");
            }
            if (r.lateReturns() >= 2) {
                points += 10;
                parts.add(r.lateReturns() + " late returns in the last 6 months");
            }
            if (points > 0) {
                put(out, r.userId(), RiskIndicator.NON_RETURNS, new Signal(severityOf(points), points, String.join("; ", parts) + "."));
            }
        }

        for (RiskDao.DuplicateStats d : riskDao.duplicateStats()) {
            if (d.copied() > 0) {
                put(out, d.userId(), RiskIndicator.DUPLICATE_LISTINGS, new Signal(Severity.HIGH, 25,
                        d.copied() + (d.copied() == 1 ? " listing copies" : " listings copy")
                                + " the title and description of another account's listing, e.g. “" + d.sampleTitle() + "”."));
            } else if (d.sameOwner() >= 2) {
                put(out, d.userId(), RiskIndicator.DUPLICATE_LISTINGS, new Signal(Severity.LOW, 10,
                        d.sameOwner() + " identical live listings, e.g. “" + d.sampleTitle() + "”."));
            }
        }

        for (RiskDao.RatingStats r : riskDao.ratingStats()) {
            int points = r.reciprocated() >= 3 ? 30 : 20;
            Signal s = new Signal(severityOf(points), points, r.fiveStars() + " of " + r.totalReviews()
                    + " reviews are five-star ratings from the same student (" + r.reviewerName() + ")"
                    + (r.reciprocated() > 0 ? ", who received " + r.reciprocated() + " five-star reviews back" : "") + ".");
            Signal current = out.getOrDefault(r.userId(), Map.of()).get(RiskIndicator.RATING_MANIPULATION);
            if (current == null || current.points() < points) {
                put(out, r.userId(), RiskIndicator.RATING_MANIPULATION, s);
            }
        }

        for (RiskDao.SharedPhone p : riskDao.sharedPhones()) {
            int points = p.others() >= 2 ? 30 : 20;
            put(out, p.userId(), RiskIndicator.SHARED_REGISTRATION_DETAILS, new Signal(severityOf(points), points,
                    "Phone number also used by " + p.others() + (p.others() == 1 ? " other account" : " other accounts") + " ("
                            + p.otherNames() + "). This can be legitimate, e.g. a shared family number; check before acting."));
        }
        return out;
    }

    private static Severity severityOf(int points) {
        return points >= 25 ? Severity.HIGH : points >= 15 ? Severity.MEDIUM : Severity.LOW;
    }

    private static void put(Map<Integer, Map<RiskIndicator, Signal>> out, int userId, RiskIndicator indicator, Signal s) {
        out.computeIfAbsent(userId, k -> new HashMap<>()).put(indicator, s);
    }

    // ---- reading -----------------------------------------------------------------------------

    /**
     * Students ordered for review: highest score first, then accounts already under
     * investigation. {@code onlyAttention} hides accounts without signals or labels.
     */
    public List<AccountRisk> accounts(boolean onlyAttention, String text) {
        session.requireAdmin();
        Map<Integer, List<RiskFlag>> flags = riskDao.findAllFlags().stream().collect(Collectors.groupingBy(RiskFlag::userId));
        Map<Integer, AdminAction> last = actionDao.findLatestPerUser();
        Map<Integer, Integer> complaints = new HashMap<>();
        for (RiskDao.ComplaintStats c : riskDao.complaintStats()) {
            complaints.put(c.userId(), c.total());
        }
        Map<Integer, Integer> failed = new HashMap<>();
        for (RiskDao.DisputeStats d : riskDao.disputeStats()) {
            failed.merge(d.userId(), d.disputedDeals(), Integer::sum);
        }
        for (RiskDao.CancellationStats c : riskDao.cancellationStats()) {
            failed.merge(c.userId(), c.cancelled(), Integer::sum);
        }
        List<AccountRisk> result = new ArrayList<>();
        for (User u : userDao.findAllWithStats(text, Role.STUDENT, null, null, null)) {
            List<RiskFlag> userFlags = flags.getOrDefault(u.getId(), List.of());
            int score = Math.min(100, userFlags.stream().filter(RiskFlag::counts).mapToInt(RiskFlag::points).sum());
            AccountRisk risk = new AccountRisk(u, score, complaints.getOrDefault(u.getId(), 0), failed.getOrDefault(u.getId(), 0),
                    userFlags, last.get(u.getId()));
            boolean attention = score > 0 || u.isSuspended() || u.getTrustCategory() == TrustCategory.FLAGGED
                    || u.getTrustCategory() == TrustCategory.UNDER_INVESTIGATION
                    || u.getTrustCategory() == TrustCategory.CONFIRMED_VIOLATION;
            if (!onlyAttention || attention) {
                result.add(risk);
            }
        }
        result.sort(Comparator.comparingInt(AccountRisk::score).reversed()
                .thenComparing(r -> r.user().getTrustCategory() != TrustCategory.UNDER_INVESTIGATION)
                .thenComparing(r -> r.user().getFullName()));
        return result;
    }

    public AccountReview review(int userId) {
        User admin = session.requireAdmin();
        User user = userDao.findById(userId).orElseThrow(() -> new ServiceException("This user could not be found."));
        List<RiskFlag> flags = riskDao.findFlags(userId);
        int score = Math.min(100, flags.stream().filter(RiskFlag::counts).mapToInt(RiskFlag::points).sum());
        List<Complaint> against = complaintDao.findAgainst(userId);
        List<Rental> rentals = rentalDao.findForUser(userId);
        List<Sale> sales = saleDao.findForUser(userId);
        int failed = (int) rentals.stream().filter(r -> r.getCancelledBy() != null && r.getCancelledBy() == userId).count()
                + (int) sales.stream().filter(s -> s.getCancelledBy() != null && s.getCancelledBy() == userId).count();
        List<AdminAction> history = actionDao.findForUser(userId);
        AccountRisk risk = new AccountRisk(user, score, (int) against.stream()
                .filter(c -> c.status() != com.lendloop.model.ComplaintStatus.DISMISSED).count(), failed, flags,
                history.isEmpty() ? null : history.get(0));
        return new AccountReview(user, risk, against, complaintDao.findByComplainant(userId), rentals, sales,
                reviewDao.findForUser(userId), itemDao.findByOwner(userId, admin.getId()), history);
    }

    // ---- decisions (always by an admin, always with a reason, always audited) ---------------

    /**
     * Applies an admin decision to a student account.
     *
     * @param days length of a restriction (RESTRICT_LISTINGS / RESTRICT_TRADING), otherwise ignored
     */
    public void act(int userId, AdminActionType action, String reason, int days) {
        User admin = session.requireAdmin();
        String why = ComplaintService.requireNote(reason, "Write the reason for this decision (at least 10 characters). "
                + "It is stored in the audit log.");
        if (userId == admin.getId()) {
            throw new ServiceException("You can't take Trust & Safety actions on your own account.");
        }
        Database.inTransaction(c -> {
            User u = userDao.lock(c, userId).orElseThrow(() -> new ServiceException("This user could not be found."));
            if (u.isAdmin()) {
                throw new ServiceException("Trust & Safety actions apply to student accounts only.");
            }
            String details = null;
            switch (action) {
                case OPEN_INVESTIGATION:
                    userDao.updateTrustCategory(c, userId, TrustCategory.UNDER_INVESTIGATION);
                    break;
                case FLAG_ACCOUNT:
                    userDao.updateTrustCategory(c, userId, TrustCategory.FLAGGED);
                    break;
                case MARK_TRUSTED:
                    if (!u.isVerifiedStudent() || u.isSuspended()) {
                        throw new ServiceException("Only verified, active students can be marked as trusted.");
                    }
                    userDao.updateTrustCategory(c, userId, TrustCategory.TRUSTED);
                    break;
                case CONFIRM_VIOLATION:
                    if (u.getTrustCategory() != TrustCategory.UNDER_INVESTIGATION) {
                        throw new ServiceException("Open an investigation and review the evidence before confirming a violation.");
                    }
                    userDao.updateTrustCategory(c, userId, TrustCategory.CONFIRMED_VIOLATION);
                    break;
                case WARN:
                    notifications.notify(c, userId, NotificationType.ACCOUNT, "Warning from the LendLoop team", why,
                            Notification.Link.NONE);
                    break;
                case RESTRICT_LISTINGS: {
                    LocalDateTime until = restrictionEnd(days);
                    userDao.setListingRestriction(c, userId, until);
                    int paused = 0;
                    for (Item item : itemDao.findByOwner(userId, 0)) {
                        if (item.getStatus() == ItemStatus.AVAILABLE) {
                            itemDao.updateStatus(c, item.getId(), ItemStatus.PAUSED, null);
                            paused++;
                        }
                    }
                    details = "Until " + DateUtil.dateTime(until) + "; " + paused + " live listings paused";
                    notifications.notify(c, userId, NotificationType.ACCOUNT, "Listings restricted",
                            "You can't post or resume listings until " + DateUtil.dateTime(until) + ". Reason: " + why,
                            Notification.Link.NONE);
                    break;
                }
                case RESTRICT_TRADING: {
                    LocalDateTime until = restrictionEnd(days);
                    userDao.setTradingRestriction(c, userId, until);
                    details = "Until " + DateUtil.dateTime(until);
                    notifications.notify(c, userId, NotificationType.ACCOUNT, "Trading restricted",
                            "You can't make or accept offers until " + DateUtil.dateTime(until) + ". Reason: " + why,
                            Notification.Link.NONE);
                    break;
                }
                case SUSPEND:
                    if (u.isSuspended()) {
                        throw new ServiceException("This account is already suspended.");
                    }
                    userDao.updateStatus(c, userId, UserStatus.SUSPENDED);
                    notifications.notify(c, userId, NotificationType.ACCOUNT, "Account suspended",
                            "Your account was suspended by the LendLoop team. Reason: " + why, Notification.Link.NONE);
                    break;
                case RESTORE:
                    userDao.updateStatus(c, userId, UserStatus.ACTIVE);
                    userDao.updateTrustCategory(c, userId, TrustCategory.NORMAL);
                    userDao.setListingRestriction(c, userId, null);
                    userDao.setTradingRestriction(c, userId, null);
                    notifications.notify(c, userId, NotificationType.ACCOUNT, "Account restored",
                            "Your account is in good standing again. Note: " + why, Notification.Link.NONE);
                    break;
                default:
                    throw new ServiceException("This action is not available here.");
            }
            actionDao.insert(c, admin.getId(), userId, null, null, action, why, details);
            return null;
        });
    }

    /** Marks a flag as a false positive. It stays dismissed unless stronger evidence appears. */
    public void dismissFlag(int flagId, String reason) {
        User admin = session.requireAdmin();
        String why = ComplaintService.requireNote(reason, "Explain why this signal is not a concern (at least 10 characters).");
        RiskFlag flag = riskDao.findFlag(flagId).orElseThrow(() -> new ServiceException("This flag no longer exists."));
        Database.inTransaction(c -> {
            riskDao.setFlagStatus(c, flagId, RiskIndicator.FlagStatus.DISMISSED, admin.getId());
            actionDao.insert(c, admin.getId(), flag.userId(), null, null, AdminActionType.DISMISS_FLAG, why,
                    flag.indicator().getLabel());
            return null;
        });
    }

    private static LocalDateTime restrictionEnd(int days) {
        if (days < 1 || days > 90) {
            throw new ServiceException("Choose a restriction between 1 and 90 days.");
        }
        return LocalDateTime.now().plusDays(days);
    }
}
