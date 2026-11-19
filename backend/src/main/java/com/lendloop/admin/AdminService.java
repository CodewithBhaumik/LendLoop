package com.lendloop.admin;

import com.lendloop.common.ApiException;
import com.lendloop.common.AppProperties;
import com.lendloop.deal.DealDtos;
import com.lendloop.deal.DealService;
import com.lendloop.deal.Payment;
import com.lendloop.deal.PaymentRepository;
import com.lendloop.deal.Rental;
import com.lendloop.deal.RentalRepository;
import com.lendloop.deal.Sale;
import com.lendloop.deal.SaleRepository;
import com.lendloop.listing.Listing;
import com.lendloop.listing.ListingCards;
import com.lendloop.listing.ListingDtos;
import com.lendloop.listing.ListingRepository;
import com.lendloop.negotiation.OfferService;
import com.lendloop.notification.Notification;
import com.lendloop.notification.NotificationService;
import com.lendloop.trust.AdminAction;
import com.lendloop.trust.AdminActionRepository;
import com.lendloop.trust.AuditLog;
import com.lendloop.trust.TrustDtos;
import com.lendloop.user.StudentVerification;
import com.lendloop.user.StudentVerificationRepository;
import com.lendloop.user.User;
import com.lendloop.user.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;

/**
 * Administration: overview, student verification, roles, listing moderation, deal and payment
 * monitors and the audit log. Every decision is written to the audit log with its reason.
 */
@Service
public class AdminService {

    private final StatsQueries stats;
    private final UserRepository users;
    private final StudentVerificationRepository verifications;
    private final ListingRepository listings;
    private final ListingCards cards;
    private final RentalRepository rentals;
    private final SaleRepository sales;
    private final PaymentRepository payments;
    private final AdminActionRepository actions;
    private final OfferService offers;
    private final DealService deals;
    private final AuditLog audit;
    private final NotificationService notifications;
    private final AppProperties props;

    public AdminService(StatsQueries stats, UserRepository users, StudentVerificationRepository verifications,
                        ListingRepository listings, ListingCards cards, RentalRepository rentals, SaleRepository sales,
                        PaymentRepository payments, AdminActionRepository actions, OfferService offers, DealService deals,
                        AuditLog audit, NotificationService notifications, AppProperties props) {
        this.stats = stats;
        this.users = users;
        this.verifications = verifications;
        this.listings = listings;
        this.cards = cards;
        this.rentals = rentals;
        this.sales = sales;
        this.payments = payments;
        this.actions = actions;
        this.offers = offers;
        this.deals = deals;
        this.audit = audit;
        this.notifications = notifications;
        this.props = props;
    }

    @Transactional(readOnly = true)
    public StatsQueries.Overview overview() {
        return stats.overview(30);
    }

    // ---- students ----------------------------------------------------------------------------

    @Transactional(readOnly = true)
    public List<StatsQueries.UserRow> users() {
        return stats.users();
    }

    /** Manual verification, e.g. after checking the student's ID card at the office. */
    @Transactional
    public void verifyStudent(User admin, Long userId, String reason) {
        String why = AuditLog.requireReason(reason, "Note how you verified the student (at least 10 characters).");
        User u = student(userId);
        if (u.isVerified()) {
            throw ApiException.badRequest("This student is already verified.");
        }
        StudentVerification v = verifications.lockByUserId(userId).orElseGet(() -> verifications.save(new StudentVerification(u)));
        v.markVerified(StudentVerification.Method.ADMIN_MANUAL, admin, why);
        u.setVerificationStatus(User.Verification.VERIFIED);
        audit.record(admin, u, null, null, AdminAction.Type.VERIFY_STUDENT, why, null);
        notifications.notify(u, Notification.Type.VERIFICATION, "You're verified",
                "An admin verified your student account. You can now list items, make offers and chat.", Notification.Link.NONE);
    }

    @Transactional
    public void rejectVerification(User admin, Long userId, String reason) {
        String why = AuditLog.requireReason(reason, "Explain why the verification is rejected (at least 10 characters).");
        User u = student(userId);
        StudentVerification v = verifications.lockByUserId(userId).orElseGet(() -> verifications.save(new StudentVerification(u)));
        v.markRejected(admin, why);
        u.setVerificationStatus(User.Verification.REJECTED);
        audit.record(admin, u, null, null, AdminAction.Type.REJECT_VERIFICATION, why, null);
        notifications.notify(u, Notification.Type.VERIFICATION, "Verification not approved",
                "Your student verification was not approved: " + why + " Contact the LendLoop team if this is a mistake.",
                Notification.Link.NONE);
    }

    @Transactional
    public void changeRole(User admin, Long userId, User.Role role, String reason) {
        if (userId.equals(admin.getId())) {
            throw ApiException.badRequest("You can't change your own role.");
        }
        String why = AuditLog.requireReason(reason, "Write why the role changes (at least 10 characters).");
        User u = users.lockById(userId).orElseThrow(() -> ApiException.notFound("This user could not be found."));
        if (u.getRole() == role) {
            throw ApiException.badRequest("This user already has that role.");
        }
        User.Role before = u.getRole();
        u.setRole(role);
        audit.record(admin, u, null, null, AdminAction.Type.CHANGE_ROLE, why, before + " -> " + role);
    }

    private User student(Long userId) {
        User u = users.lockById(userId).orElseThrow(() -> ApiException.notFound("This user could not be found."));
        if (u.isAdmin()) {
            throw ApiException.badRequest("Admins don't need student verification.");
        }
        return u;
    }

    // ---- listings --------------------------------------------------------------------------------

    @Transactional(readOnly = true)
    public List<ListingDtos.Card> listings(User admin) {
        return cards.toCards(listings.findAllByOrderByCreatedAtDesc().stream()
                .filter(l -> l.getStatus() != Listing.Status.DELETED).toList(), admin.getId());
    }

    /**
     * Takes a listing down: pending offers are cancelled; bookings not yet picked up and reserved
     * sales are cancelled (paid amounts recorded as refunded). An item already rented out still
     * has to be returned.
     */
    @Transactional
    public void removeListing(User admin, Long id, String reason) {
        String why = AuditLog.requireReason(reason, "Explain why the listing is removed (at least 10 characters). The owner will see it.");
        Listing l = listings.lockById(id).orElseThrow(() -> ApiException.notFound("This listing no longer exists."));
        if (l.getStatus() == Listing.Status.REMOVED) {
            throw ApiException.badRequest("This listing is already removed.");
        }
        if (l.getStatus() == Listing.Status.SOLD || l.getStatus() == Listing.Status.DELETED) {
            throw ApiException.badRequest("Sold or deleted listings are no longer visible.");
        }
        offers.cancelPendingOffers(l, "The listing was removed by the LendLoop team.");
        for (Rental r : rentals.findByListingIdAndStatusIn(id, EnumSet.of(Rental.Status.AWAITING_PICKUP))) {
            deals.cancelRental(r, null, "Listing removed by an admin");
            notifications.notify(r.getRenter(), Notification.Type.BOOKING_CANCELLED, "Booking cancelled",
                    "Your booking of " + l.getTitle() + " was cancelled because the listing was removed by the LendLoop team. "
                            + "Anything you paid is recorded as refunded.", Notification.Link.rental(r.getId()));
        }
        sales.findOpenForListing(id, Sale.Status.CANCELLED).filter(s -> s.getStatus() == Sale.Status.AWAITING_HANDOFF)
                .ifPresent(s -> {
                    deals.cancelSale(s, null, "Listing removed by an admin");
                    notifications.notify(s.getBuyer(), Notification.Type.BOOKING_CANCELLED, "Purchase cancelled",
                            "Your purchase of " + l.getTitle() + " was cancelled because the listing was removed by the LendLoop team.",
                            Notification.Link.sale(s.getId()));
                });
        l.setStatus(Listing.Status.REMOVED);
        l.setRemovedReason(why);
        audit.record(admin, l.getOwner(), l, null, AdminAction.Type.REMOVE_LISTING, why, l.getTitle());
        notifications.notify(l.getOwner(), Notification.Type.LISTING_REMOVED, "Listing removed",
                "“" + l.getTitle() + "” was removed by the LendLoop team. Reason: " + why, Notification.Link.listing(id));
    }

    @Transactional
    public void restoreListing(User admin, Long id, String reason) {
        String why = AuditLog.requireReason(reason, "Write why the listing is restored (at least 10 characters).");
        Listing l = listings.lockById(id).orElseThrow(() -> ApiException.notFound("This listing no longer exists."));
        if (l.getStatus() != Listing.Status.REMOVED) {
            throw ApiException.badRequest("Only removed listings can be restored.");
        }
        l.setStatus(Listing.Status.AVAILABLE);
        l.setRemovedReason(null);
        l.setExpiresAt(LocalDateTime.now().plusDays(props.rules().listingLifetimeDays()));
        audit.record(admin, l.getOwner(), l, null, AdminAction.Type.RESTORE_LISTING, why, l.getTitle());
        notifications.notify(l.getOwner(), Notification.Type.LISTING_REMOVED, "Listing restored",
                "“" + l.getTitle() + "” is visible again. Note from the LendLoop team: " + why, Notification.Link.listing(id));
    }

    // ---- monitors ---------------------------------------------------------------------------------

    @Transactional(readOnly = true)
    public DealDtos.Deals allDeals(User admin) {
        return deals.dealsForAdmin(admin, rentals.findAllByOrderByCreatedAtDesc(), sales.findAllByOrderByCreatedAtDesc());
    }

    @Transactional(readOnly = true)
    public List<DealDtos.PaymentDto> payments() {
        return payments.findAllByOrderByCreatedAtDescIdDesc().stream()
                .filter(p -> p.getStatus() != Payment.Status.CANCELLED).map(DealDtos.PaymentDto::of).toList();
    }

    @Transactional(readOnly = true)
    public List<TrustDtos.AuditEntry> auditLog() {
        return actions.findTop500ByOrderByCreatedAtDescIdDesc().stream().map(TrustDtos.AuditEntry::of).toList();
    }
}
