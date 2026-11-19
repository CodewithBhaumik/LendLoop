package com.lendloop.trust;

import com.lendloop.common.ApiException;
import com.lendloop.common.Format;
import com.lendloop.common.Refs;
import com.lendloop.complaint.Complaint;
import com.lendloop.complaint.ComplaintRepository;
import com.lendloop.complaint.ComplaintService.ComplaintDto;
import com.lendloop.deal.Rental;
import com.lendloop.deal.RentalRepository;
import com.lendloop.deal.Sale;
import com.lendloop.deal.SaleRepository;
import com.lendloop.listing.Listing;
import com.lendloop.listing.ListingRepository;
import com.lendloop.notification.Notification;
import com.lendloop.notification.NotificationService;
import com.lendloop.review.ReviewService;
import com.lendloop.trust.RiskFlag.Indicator;
import com.lendloop.trust.RiskFlag.Severity;
import com.lendloop.trust.TrustDtos.AccountRisk;
import com.lendloop.trust.TrustDtos.AuditEntry;
import com.lendloop.trust.TrustDtos.FlagDto;
import com.lendloop.trust.TrustDtos.ScanResult;
import com.lendloop.user.User;
import com.lendloop.user.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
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
 * <p>The scanner turns activity facts into <b>explainable</b> risk indicators: every flag says
 * which evidence raised it and how many points it adds. The score only orders the review queue;
 * it never changes an account. Suspensions, restrictions and trust labels are decisions an
 * admin takes, with a written reason, recorded in the append-only audit log, and the student is
 * told about anything that affects them.</p>
 */
@Service
public class TrustSafetyService {

    private record Signal(Severity severity, int points, String evidence) {
    }

    /** Admin view of a student's details. */
    public record Profile(Long id, String name, String rollNumber, String email, String phone, String department, Integer year,
                          String hostel, LocalDateTime joined, LocalDateTime lastLogin, String status, String trustCategory,
                          String verificationStatus, LocalDateTime listingRestrictedUntil, LocalDateTime tradingRestrictedUntil,
                          boolean demo) {
    }

    /** A deal of the student, as one line. */
    public record DealLine(String kind, Long id, String itemTitle, String role, String status, BigDecimal amount,
                           LocalDateTime createdAt) {
    }

    public record AccountReview(AccountRisk risk, Profile profile, List<FlagDto> flags, List<ComplaintDto> complaintsAgainst,
                                List<ComplaintDto> complaintsFiled, List<DealLine> deals, List<ReviewService.ReviewDto> reviews,
                                List<AuditEntry> history) {
    }

    private final RiskQueries queries;
    private final RiskFlagRepository flags;
    private final UserRepository users;
    private final AdminActionRepository actions;
    private final ComplaintRepository complaints;
    private final RentalRepository rentals;
    private final SaleRepository sales;
    private final ListingRepository listings;
    private final ReviewService reviews;
    private final AuditLog audit;
    private final NotificationService notifications;

    public TrustSafetyService(RiskQueries queries, RiskFlagRepository flags, UserRepository users, AdminActionRepository actions,
                              ComplaintRepository complaints, RentalRepository rentals, SaleRepository sales,
                              ListingRepository listings, ReviewService reviews, AuditLog audit,
                              NotificationService notifications) {
        this.queries = queries;
        this.flags = flags;
        this.users = users;
        this.actions = actions;
        this.complaints = complaints;
        this.rentals = rentals;
        this.sales = sales;
        this.listings = listings;
        this.reviews = reviews;
        this.audit = audit;
        this.notifications = notifications;
    }

    // ---- scanning ------------------------------------------------------------------------------------

    /**
     * Re-evaluates every indicator for every student. New signals become OPEN flags; a signal
     * that disappeared clears its flag; a flag an admin dismissed stays dismissed unless the
     * evidence gets stronger.
     */
    @Transactional
    public ScanResult scan() {
        Map<Long, Map<Indicator, Signal>> signals = detect();
        Map<String, RiskFlag> existing = new HashMap<>();
        for (RiskFlag f : flags.lockAll()) {
            existing.put(f.getUser().getId() + ":" + f.getIndicator(), f);
        }
        int raised = 0;
        int updated = 0;
        int cleared = 0;
        for (Map.Entry<Long, Map<Indicator, Signal>> user : signals.entrySet()) {
            for (Map.Entry<Indicator, Signal> e : user.getValue().entrySet()) {
                Signal s = e.getValue();
                RiskFlag old = existing.remove(user.getKey() + ":" + e.getKey());
                if (old == null) {
                    flags.save(new RiskFlag(users.getReferenceById(user.getKey()), e.getKey(), s.severity(), s.points(), s.evidence()));
                    raised++;
                    continue;
                }
                boolean worse = s.points() > old.getPoints();
                boolean reopen = old.getStatus() == RiskFlag.Status.CLEARED || (worse && old.getStatus() != RiskFlag.Status.OPEN);
                if (reopen || worse || !s.evidence().equals(old.getEvidence())) {
                    old.refresh(s.severity(), s.points(), s.evidence(), reopen);
                    updated++;
                }
            }
        }
        for (RiskFlag gone : existing.values()) {
            if (gone.counts()) {
                gone.clear();
                cleared++;
            }
        }
        return new ScanResult(raised, updated, cleared, signals.size());
    }

    /** The indicator rules, each explaining itself in plain words. */
    private Map<Long, Map<Indicator, Signal>> detect() {
        Map<Long, Map<Indicator, Signal>> out = new HashMap<>();
        for (RiskQueries.ComplaintStats c : queries.complaints()) {
            if (c.complainants() >= 2) {
                int points = (c.complainants() >= 3 ? 30 : 20) + (c.upheld() > 0 ? 10 : 0);
                put(out, c.userId(), Indicator.MULTIPLE_COMPLAINTS, new Signal(points >= 30 ? Severity.HIGH : Severity.MEDIUM, points,
                        c.total() + " complaints from " + c.complainants() + " different students in the last 6 months ("
                                + c.upheld() + " upheld, " + c.open() + " still open)."));
            }
            if (c.misleading() > 0) {
                int points = c.misleadingUpheld() >= 2 ? 30 : (c.misleading() >= 2 || c.misleadingUpheld() > 0) ? 20 : 10;
                put(out, c.userId(), Indicator.MISLEADING_LISTINGS, new Signal(severityOf(points), points,
                        c.misleading() + (c.misleading() == 1 ? " report" : " reports") + " of a fake or misleading listing"
                                + (c.sampleItem() != null ? ", e.g. “" + c.sampleItem() + "”" : "") + " ("
                                + c.misleadingUpheld() + " upheld)."));
            }
        }
        for (RiskQueries.CancellationStats c : queries.cancellations()) {
            int pct = c.agreed() == 0 ? 0 : c.cancelled() * 100 / c.agreed();
            if (c.cancelled() >= 3 && pct >= 40) {
                int points = c.cancelled() >= 5 ? 25 : 15;
                put(out, c.userId(), Indicator.EXCESSIVE_CANCELLATIONS, new Signal(severityOf(points), points,
                        "Cancelled " + c.cancelled() + " of " + c.agreed() + " agreed deals in the last 90 days (" + pct + "%)."));
            }
        }
        for (RiskQueries.DisputeStats d : queries.disputes()) {
            if (d.disputedDeals() >= 2) {
                int points = d.disputedDeals() >= 3 ? 30 : 20;
                put(out, d.userId(), Indicator.FAILED_TRANSACTIONS, new Signal(severityOf(points), points,
                        d.disputedDeals() + " deals ended in a payment, damage or non-return dispute."));
            }
        }
        for (RiskQueries.ReturnStats r : queries.returns()) {
            int points = 0;
            List<String> parts = new ArrayList<>();
            if (r.overdueNow() > 0 && r.maxDaysOverdue() >= 3) {
                points += r.maxDaysOverdue() >= 7 ? 25 : 15;
                parts.add(r.overdueNow() + (r.overdueNow() == 1 ? " item" : " items") + " overdue (up to "
                        + Format.days(r.maxDaysOverdue()) + ")");
            }
            if (r.lateReturns() >= 2) {
                points += 10;
                parts.add(r.lateReturns() + " late returns in the last 6 months");
            }
            if (points > 0) {
                put(out, r.userId(), Indicator.NON_RETURNS, new Signal(severityOf(points), points, String.join("; ", parts) + "."));
            }
        }
        for (RiskQueries.DuplicateStats d : queries.duplicates()) {
            if (d.copied() > 0) {
                put(out, d.userId(), Indicator.DUPLICATE_LISTINGS, new Signal(Severity.HIGH, 25,
                        d.copied() + (d.copied() == 1 ? " listing copies" : " listings copy")
                                + " the title and description of another account's listing, e.g. “" + d.sampleTitle() + "”."));
            } else if (d.sameOwner() >= 2) {
                put(out, d.userId(), Indicator.DUPLICATE_LISTINGS, new Signal(Severity.LOW, 10,
                        d.sameOwner() + " identical live listings, e.g. “" + d.sampleTitle() + "”."));
            }
        }
        for (RiskQueries.RatingStats r : queries.ratings()) {
            int points = r.reciprocated() >= 3 ? 30 : 20;
            Signal current = out.getOrDefault(r.userId(), Map.of()).get(Indicator.RATING_MANIPULATION);
            if (current == null || current.points() < points) {
                put(out, r.userId(), Indicator.RATING_MANIPULATION, new Signal(severityOf(points), points, r.fiveStars() + " of "
                        + r.totalReviews() + " reviews are five-star ratings from the same student (" + r.reviewerName() + ")"
                        + (r.reciprocated() > 0 ? ", who received " + r.reciprocated() + " five-star reviews back" : "") + "."));
            }
        }
        for (RiskQueries.SharedPhone p : queries.sharedPhones()) {
            int points = p.others() >= 2 ? 30 : 20;
            put(out, p.userId(), Indicator.SHARED_REGISTRATION_DETAILS, new Signal(severityOf(points), points,
                    "Phone number also used by " + p.others() + (p.others() == 1 ? " other account" : " other accounts") + " ("
                            + p.otherNames() + "). This can be legitimate, e.g. a shared family number; check before acting."));
        }
        return out;
    }

    private static Severity severityOf(int points) {
        return points >= 25 ? Severity.HIGH : points >= 15 ? Severity.MEDIUM : Severity.LOW;
    }

    private static void put(Map<Long, Map<Indicator, Signal>> out, long userId, Indicator indicator, Signal s) {
        out.computeIfAbsent(userId, k -> new HashMap<>()).put(indicator, s);
    }

    // ---- reading ----------------------------------------------------------------------------------------

    /**
     * Students ordered for review: highest score first, then accounts under investigation.
     * {@code attentionOnly} hides accounts without signals or labels.
     */
    @Transactional(readOnly = true)
    public List<AccountRisk> accounts(boolean attentionOnly) {
        Map<Long, List<RiskFlag>> byUser = flags.findAllByOrderByPointsDesc().stream()
                .collect(Collectors.groupingBy(f -> f.getUser().getId()));
        Map<Long, AdminAction> last = new HashMap<>();
        actions.findLatestPerUser().forEach(a -> last.put(a.getTargetUser().getId(), a));
        Map<Long, Integer> complaintCount = new HashMap<>();
        queries.complaints().forEach(c -> complaintCount.put(c.userId(), c.total()));
        Map<Long, Integer> failed = new HashMap<>();
        queries.disputes().forEach(d -> failed.merge(d.userId(), d.disputedDeals(), Integer::sum));
        queries.cancellations().forEach(c -> failed.merge(c.userId(), c.cancelled(), Integer::sum));

        List<AccountRisk> result = new ArrayList<>();
        for (User u : users.findByRoleAndStatus(User.Role.STUDENT, User.Status.ACTIVE)) {
            addRisk(result, u, byUser, last, complaintCount, failed, attentionOnly);
        }
        for (User u : users.findByRoleAndStatus(User.Role.STUDENT, User.Status.SUSPENDED)) {
            addRisk(result, u, byUser, last, complaintCount, failed, attentionOnly);
        }
        result.sort(Comparator.comparingInt(AccountRisk::score).reversed()
                .thenComparing(r -> !r.trustCategory().equals("UNDER_INVESTIGATION"))
                .thenComparing(AccountRisk::name));
        return result;
    }

    private static void addRisk(List<AccountRisk> out, User u, Map<Long, List<RiskFlag>> byUser, Map<Long, AdminAction> last,
                                Map<Long, Integer> complaintCount, Map<Long, Integer> failed, boolean attentionOnly) {
        AccountRisk risk = risk(u, byUser.getOrDefault(u.getId(), List.of()), last.get(u.getId()),
                complaintCount.getOrDefault(u.getId(), 0), failed.getOrDefault(u.getId(), 0));
        boolean attention = risk.score() > 0 || u.isSuspended() || u.getTrustCategory() == User.TrustCategory.FLAGGED
                || u.getTrustCategory() == User.TrustCategory.UNDER_INVESTIGATION
                || u.getTrustCategory() == User.TrustCategory.CONFIRMED_VIOLATION;
        if (!attentionOnly || attention) {
            out.add(risk);
        }
    }

    private static AccountRisk risk(User u, List<RiskFlag> userFlags, AdminAction lastAction, long complaints, long failedDeals) {
        int score = Math.min(100, userFlags.stream().filter(RiskFlag::counts).mapToInt(RiskFlag::getPoints).sum());
        List<String> reasons = userFlags.stream().filter(RiskFlag::counts).map(f -> f.getIndicator().label()).toList();
        return new AccountRisk(u.getId(), u.getFullName(), u.getRollNumber(), Refs.imageUrl(u.getAvatarPath()),
                u.getDepartment() == null ? null : u.getDepartment().getCode(), u.getStatus().name(), u.getTrustCategory().name(),
                u.getVerificationStatus().name(), score, TrustDtos.priorityOf(score), complaints, failedDeals, reasons,
                lastAction == null ? null : AuditEntry.of(lastAction));
    }

    @Transactional(readOnly = true)
    public AccountReview review(Long userId) {
        User u = users.findById(userId).orElseThrow(() -> ApiException.notFound("This user could not be found."));
        List<RiskFlag> userFlags = flags.findByUserIdOrderByPointsDesc(userId);
        List<Complaint> against = complaints.findAgainst(userId);
        List<Rental> userRentals = rentals.findForUser(userId);
        List<Sale> userSales = sales.findForUser(userId);
        long failed = userRentals.stream().filter(r -> r.getCancelledBy() != null && r.getCancelledBy().getId().equals(userId)).count()
                + userSales.stream().filter(s -> s.getCancelledBy() != null && s.getCancelledBy().getId().equals(userId)).count();
        List<AdminAction> history = actions.findByTargetUserIdOrderByCreatedAtDescIdDesc(userId);
        AccountRisk risk = risk(u, userFlags, history.isEmpty() ? null : history.get(0),
                against.stream().filter(c -> c.getStatus() != Complaint.Status.DISMISSED).count(), failed);
        Profile profile = new Profile(u.getId(), u.getFullName(), u.getRollNumber(), u.getEmail(), u.getPhone(),
                u.getDepartment() == null ? null : u.getDepartment().getName(), u.getYearOfStudy(),
                u.getHostel() == null ? null : u.getHostel().getName(), u.getCreatedAt(), u.getLastLoginAt(), u.getStatus().name(),
                u.getTrustCategory().name(), u.getVerificationStatus().name(), u.getListingRestrictedUntil(),
                u.getTradingRestrictedUntil(), u.isDemo());
        List<DealLine> deals = new ArrayList<>();
        for (Rental r : userRentals) {
            deals.add(new DealLine(r.getKind().name(), r.getId(), r.getListing().getTitle(),
                    r.getRenter().getId().equals(userId) ? "Renter" : "Owner", r.isOverdue() ? "OVERDUE" : r.getStatus().name(),
                    r.getRentalCharge(), r.getCreatedAt()));
        }
        for (Sale s : userSales) {
            deals.add(new DealLine("SALE", s.getId(), s.getListing().getTitle(), s.getBuyer().getId().equals(userId) ? "Buyer" : "Seller",
                    s.getStatus().name(), s.getAgreedPrice(), s.getCreatedAt()));
        }
        deals.sort(Comparator.comparing(DealLine::createdAt).reversed());
        return new AccountReview(risk, profile, userFlags.stream().map(FlagDto::of).toList(),
                against.stream().map(ComplaintDto::of).toList(),
                complaints.findByComplainantIdOrderByCreatedAtDesc(userId).stream().map(ComplaintDto::of).toList(),
                deals, reviews.reviewsOf(userId), history.stream().map(AuditEntry::of).toList());
    }

    // ---- decisions (always by an admin, always with a reason, always audited) -----------------------

    @Transactional
    public void act(User admin, Long userId, AdminAction.Type action, String reason, Integer days) {
        String why = AuditLog.requireReason(reason, "Write the reason for this decision (at least 10 characters). It goes into the audit log.");
        if (userId.equals(admin.getId())) {
            throw ApiException.badRequest("You can't take Trust & Safety actions on your own account.");
        }
        User u = users.lockById(userId).orElseThrow(() -> ApiException.notFound("This user could not be found."));
        if (u.isAdmin()) {
            throw ApiException.badRequest("Trust & Safety actions apply to student accounts only.");
        }
        String details = null;
        switch (action) {
            case OPEN_INVESTIGATION -> u.setTrustCategory(User.TrustCategory.UNDER_INVESTIGATION);
            case FLAG_ACCOUNT -> u.setTrustCategory(User.TrustCategory.FLAGGED);
            case MARK_TRUSTED -> {
                if (!u.isVerified() || u.isSuspended()) {
                    throw ApiException.badRequest("Only verified, active students can be marked as trusted.");
                }
                u.setTrustCategory(User.TrustCategory.TRUSTED);
            }
            case CONFIRM_VIOLATION -> {
                if (u.getTrustCategory() != User.TrustCategory.UNDER_INVESTIGATION) {
                    throw ApiException.badRequest("Open an investigation and review the evidence before confirming a violation.");
                }
                u.setTrustCategory(User.TrustCategory.CONFIRMED_VIOLATION);
            }
            case WARN -> notifications.notify(u, Notification.Type.ACCOUNT, "Warning from the LendLoop team", why, Notification.Link.NONE);
            case RESTRICT_LISTINGS -> {
                LocalDateTime until = restrictionEnd(days);
                u.setListingRestrictedUntil(until);
                int paused = 0;
                for (Listing l : listings.findByOwnerIdAndStatusOrderByCreatedAtDesc(userId, Listing.Status.AVAILABLE)) {
                    l.setStatus(Listing.Status.PAUSED);
                    paused++;
                }
                details = "Until " + Format.dateTime(until) + "; " + paused + " live listings paused";
                notifications.notify(u, Notification.Type.ACCOUNT, "Listings restricted", "You can't post or resume listings until "
                        + Format.dateTime(until) + ". Reason: " + why, Notification.Link.NONE);
            }
            case RESTRICT_TRADING -> {
                LocalDateTime until = restrictionEnd(days);
                u.setTradingRestrictedUntil(until);
                details = "Until " + Format.dateTime(until);
                notifications.notify(u, Notification.Type.ACCOUNT, "Trading restricted", "You can't make or accept offers until "
                        + Format.dateTime(until) + ". Reason: " + why, Notification.Link.NONE);
            }
            case SUSPEND -> {
                if (u.isSuspended()) {
                    throw ApiException.badRequest("This account is already suspended.");
                }
                u.setStatus(User.Status.SUSPENDED);
                notifications.notify(u, Notification.Type.ACCOUNT, "Account suspended",
                        "Your account was suspended by the LendLoop team. Reason: " + why, Notification.Link.NONE);
            }
            case RESTORE -> {
                u.setStatus(User.Status.ACTIVE);
                u.setTrustCategory(User.TrustCategory.NORMAL);
                u.setListingRestrictedUntil(null);
                u.setTradingRestrictedUntil(null);
                notifications.notify(u, Notification.Type.ACCOUNT, "Account restored",
                        "Your account is in good standing again. Note: " + why, Notification.Link.NONE);
            }
            default -> throw ApiException.badRequest("This action is not available here.");
        }
        audit.record(admin, u, null, null, action, why, details);
    }

    /** Marks a flag as a false positive. It stays dismissed unless stronger evidence appears. */
    @Transactional
    public void dismissFlag(User admin, Long flagId, String reason) {
        String why = AuditLog.requireReason(reason, "Explain why this signal is not a concern (at least 10 characters).");
        RiskFlag flag = flags.findById(flagId).orElseThrow(() -> ApiException.notFound("This flag no longer exists."));
        flag.review(RiskFlag.Status.DISMISSED, admin);
        audit.record(admin, flag.getUser(), null, null, AdminAction.Type.DISMISS_FLAG, why, flag.getIndicator().label());
    }

    private static LocalDateTime restrictionEnd(Integer days) {
        if (days == null || days < 1 || days > 90) {
            throw ApiException.badRequest("Choose a restriction between 1 and 90 days.");
        }
        return LocalDateTime.now().plusDays(days);
    }
}
