package com.lendloop.deal;

import com.lendloop.common.ApiException;
import com.lendloop.common.AppProperties;
import com.lendloop.common.Format;
import com.lendloop.common.Money;
import com.lendloop.deal.DealDtos.Deals;
import com.lendloop.deal.DealDtos.PaymentDto;
import com.lendloop.deal.DealDtos.RentalDetail;
import com.lendloop.deal.DealDtos.RentalDto;
import com.lendloop.deal.DealDtos.SaleDetail;
import com.lendloop.deal.DealDtos.SaleDto;
import com.lendloop.deal.DealDtos.Settlement;
import com.lendloop.listing.Listing;
import com.lendloop.negotiation.Negotiation;
import com.lendloop.negotiation.Offer;
import com.lendloop.notification.Notification;
import com.lendloop.notification.NotificationService;
import com.lendloop.review.ReviewRepository;
import com.lendloop.user.User;
import com.lendloop.user.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Agreed deals: free loans and paid rentals, and sales.
 *
 * <p>Payments are <b>simulated</b>: amounts, statuses and receipts are recorded, but no real
 * UPI or bank transfer takes place. A student marks a payment as paid with a simulated UPI
 * confirmation, or it is recorded as cash when the QR handoff is verified.</p>
 */
@Service
public class DealService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final RentalRepository rentals;
    private final SaleRepository sales;
    private final PaymentRepository payments;
    private final HandoffCodeRepository codes;
    private final ReviewRepository reviews;
    private final UserRepository users;
    private final NotificationService notifications;
    private final AppProperties props;

    public DealService(RentalRepository rentals, SaleRepository sales, PaymentRepository payments, HandoffCodeRepository codes,
                       ReviewRepository reviews, UserRepository users, NotificationService notifications, AppProperties props) {
        this.rentals = rentals;
        this.sales = sales;
        this.payments = payments;
        this.codes = codes;
        this.reviews = reviews;
        this.users = users;
        this.notifications = notifications;
        this.props = props;
    }

    // ---- creating deals (called by OfferService inside its transaction) ------------------------

    /** Books a free loan or paid rental for the accepted dates and price. */
    @Transactional
    public Rental createRental(Listing listing, User renter, Negotiation negotiation, Offer offer, LocalDate start, LocalDate end,
                               BigDecimal charge) {
        Rental rental = rentals.save(new Rental(listing, renter, negotiation, offer, start, end, Money.of(charge)));
        if (rental.getRentalCharge().signum() > 0) {
            payments.save(Payment.forRental(rental, renter, listing.getOwner(), Payment.Purpose.RENTAL_FEE, rental.getRentalCharge()));
        }
        if (rental.getSecurityDeposit().signum() > 0) {
            payments.save(Payment.forRental(rental, renter, listing.getOwner(), Payment.Purpose.SECURITY_DEPOSIT,
                    rental.getSecurityDeposit()));
        }
        codes.save(new HandoffCode(rental, null, HandoffCode.Purpose.PICKUP, uniqueToken()));
        return rental;
    }

    /** Reserves the item for the buyer at the agreed price. */
    @Transactional
    public Sale createSale(Listing listing, User buyer, Negotiation negotiation, Offer offer, BigDecimal price) {
        Sale sale = sales.save(new Sale(listing, buyer, negotiation, offer, Money.of(price)));
        payments.save(Payment.forSale(sale, buyer, listing.getOwner(), sale.getAgreedPrice()));
        listing.setStatus(Listing.Status.RESERVED);
        codes.save(new HandoffCode(null, sale, HandoffCode.Purpose.HANDOFF, uniqueToken()));
        return sale;
    }

    String uniqueToken() {
        for (int i = 0; i < 10; i++) {
            String token = HandoffCode.randomToken();
            if (!codes.existsByToken(token)) {
                return token;
            }
        }
        throw new IllegalStateException("Could not generate a unique handoff code");
    }

    // ---- reading -----------------------------------------------------------------------------------

    @Transactional(readOnly = true)
    public Deals myDeals(User me) {
        List<Rental> myRentals = rentals.findForUser(me.getId());
        List<Sale> mySales = sales.findForUser(me.getId());
        return new Deals(rentalDtos(myRentals, me), saleDtos(mySales, me));
    }

    /** Every deal, for the admin monitor. */
    @Transactional(readOnly = true)
    public Deals dealsForAdmin(User admin, List<Rental> allRentals, List<Sale> allSales) {
        return new Deals(rentalDtos(allRentals, admin), saleDtos(allSales, admin));
    }

    List<RentalDto> rentalDtos(List<Rental> list, User me) {
        if (list.isEmpty()) {
            return List.of();
        }
        List<Long> ids = list.stream().map(Rental::getId).toList();
        Map<Long, BigDecimal> due = new HashMap<>();
        payments.sumByRental(ids, Payment.Status.PENDING).forEach(row -> due.put((Long) row[0], (BigDecimal) row[1]));
        Set<Long> reviewed = new HashSet<>(reviews.findReviewedRentals(me.getId(), ids));
        return list.stream().map(r -> RentalDto.of(r, me, r.isRenter(me) ? due.getOrDefault(r.getId(), BigDecimal.ZERO)
                : BigDecimal.ZERO, reviewed.contains(r.getId()))).toList();
    }

    List<SaleDto> saleDtos(List<Sale> list, User me) {
        if (list.isEmpty()) {
            return List.of();
        }
        List<Long> ids = list.stream().map(Sale::getId).toList();
        Map<Long, String> paymentStatus = new HashMap<>();
        payments.statusBySale(ids, Payment.Purpose.SALE_PRICE).forEach(row -> paymentStatus.put((Long) row[0], row[1].toString()));
        Set<Long> reviewed = new HashSet<>(reviews.findReviewedSales(me.getId(), ids));
        return list.stream().map(s -> SaleDto.of(s, me, paymentStatus.get(s.getId()), reviewed.contains(s.getId()))).toList();
    }

    @Transactional(readOnly = true)
    public RentalDetail rentalDetail(User me, Long id) {
        Rental r = rentals.findWithDetailsById(id).orElseThrow(() -> ApiException.notFound("This booking no longer exists."));
        if (!me.isAdmin() && !r.isRenter(me) && !r.isOwner(me)) {
            throw ApiException.forbidden("You can only view your own deals.");
        }
        HandoffCode code = null;
        if (r.isRenter(me)) {
            HandoffCode.Purpose purpose = r.getStatus() == Rental.Status.AWAITING_PICKUP ? HandoffCode.Purpose.PICKUP
                    : r.getStatus() == Rental.Status.ACTIVE ? HandoffCode.Purpose.RETURN : null;
            if (purpose != null) {
                code = codes.findByRentalIdAndPurpose(id, purpose).filter(c -> c.getStatus() == HandoffCode.Status.PENDING).orElse(null);
            }
        }
        return new RentalDetail(rentalDtos(List.of(r), me).get(0),
                payments.findByRentalIdOrderById(id).stream().map(PaymentDto::of).toList(), DealDtos.CodeDto.of(code));
    }

    @Transactional(readOnly = true)
    public SaleDetail saleDetail(User me, Long id) {
        Sale s = sales.findWithDetailsById(id).orElseThrow(() -> ApiException.notFound("This sale no longer exists."));
        if (!me.isAdmin() && !s.isBuyer(me) && !s.isSeller(me)) {
            throw ApiException.forbidden("You can only view your own deals.");
        }
        HandoffCode code = s.isBuyer(me) && s.getStatus() == Sale.Status.AWAITING_HANDOFF
                ? codes.findBySaleId(id).filter(c -> c.getStatus() == HandoffCode.Status.PENDING).orElse(null) : null;
        return new SaleDetail(saleDtos(List.of(s), me).get(0),
                payments.findBySaleIdOrderById(id).stream().map(PaymentDto::of).toList(), DealDtos.CodeDto.of(code));
    }

    @Transactional(readOnly = true)
    public List<PaymentDto> myPayments(User me) {
        return payments.findForUser(me.getId(), Payment.Status.CANCELLED).stream().map(PaymentDto::of).toList();
    }

    // ---- payments ----------------------------------------------------------------------------------------

    /**
     * Marks one of the user's pending payments as paid with a <b>simulated</b> UPI confirmation
     * (no money moves). A paid security deposit is now "held" by the owner.
     */
    @Transactional
    public PaymentDto pay(User me, Long paymentId) {
        Payment p = payments.lockById(paymentId).orElseThrow(() -> ApiException.notFound("This payment no longer exists."));
        if (!p.getPayer().getId().equals(me.getId())) {
            throw ApiException.forbidden("Only the payer can confirm this payment.");
        }
        if (p.getStatus() != Payment.Status.PENDING) {
            throw ApiException.badRequest("This payment is already " + p.getStatus().name().toLowerCase() + ".");
        }
        String itemTitle;
        Notification.Link link;
        if (p.getRental() != null) {
            Rental r = rentals.lockById(p.getRental().getId()).orElseThrow();
            if (r.getStatus() == Rental.Status.CANCELLED) {
                throw ApiException.badRequest("This booking was cancelled.");
            }
            if (p.getPurpose() == Payment.Purpose.SECURITY_DEPOSIT) {
                r.setDepositStatus(Rental.DepositStatus.HELD);
            }
            itemTitle = r.getListing().getTitle();
            link = Notification.Link.rental(r.getId());
        } else {
            Sale s = sales.lockById(p.getSale().getId()).orElseThrow();
            if (s.getStatus() == Sale.Status.CANCELLED) {
                throw ApiException.badRequest("This sale was cancelled.");
            }
            itemTitle = s.getListing().getTitle();
            link = Notification.Link.sale(s.getId());
        }
        markPaid(p, Payment.Method.SIMULATED_UPI, simulatedReference());
        notifications.notify(p.getPayee(), Notification.Type.PAYMENT_RECEIVED, "Payment received (simulated)",
                p.getPayer().getFullName() + " paid " + Money.format(p.getAmount()) + " ("
                        + p.getPurpose().name().toLowerCase().replace('_', ' ') + ") for " + itemTitle + ".", link);
        return PaymentDto.of(p);
    }

    private void markPaid(Payment p, Payment.Method method, String reference) {
        p.markPaid(method, reference);
        payments.saveAndFlush(p);
        p.assignReceipt();
    }

    private Payment record(Payment p, Payment.Method settledWith) {
        if (settledWith != null) {
            p.markPaid(settledWith, settledWith == Payment.Method.SIMULATED_UPI ? simulatedReference() : null);
        }
        Payment saved = payments.saveAndFlush(p);
        saved.assignReceipt();
        return saved;
    }

    /** "SIM" makes clear on receipts that no real transfer happened. */
    static String simulatedReference() {
        StringBuilder sb = new StringBuilder("SIM");
        for (int i = 0; i < 10; i++) {
            sb.append(RANDOM.nextInt(10));
        }
        return sb.toString();
    }

    /** Records the still-pending rent, deposit or price of a deal as paid in cash at the handoff. */
    BigDecimal collectCash(Rental rental, Sale sale) {
        List<Payment> pending = rental != null ? payments.lockByRentalAndStatus(rental.getId(), Payment.Status.PENDING)
                : payments.lockBySaleAndStatus(sale.getId(), Payment.Status.PENDING);
        BigDecimal total = BigDecimal.ZERO;
        for (Payment p : pending) {
            if (p.getPurpose() == Payment.Purpose.LATE_FEE || p.getPurpose() == Payment.Purpose.DAMAGE_CHARGE) {
                continue;
            }
            markPaid(p, Payment.Method.CASH, null);
            total = total.add(p.getAmount());
        }
        return total;
    }

    // ---- cancellations -------------------------------------------------------------------------------------

    /** Cancels a booking before pickup. Paid amounts are recorded as refunded. */
    @Transactional
    public void cancelRental(User me, Long id, String reason) {
        Rental r = rentals.lockById(id).orElseThrow(() -> ApiException.notFound("This booking no longer exists."));
        if (!r.isRenter(me) && !r.isOwner(me)) {
            throw ApiException.forbidden("You can only cancel your own bookings.");
        }
        if (r.getStatus() != Rental.Status.AWAITING_PICKUP) {
            throw ApiException.badRequest(r.getStatus() == Rental.Status.ACTIVE
                    ? "The item has already been picked up. It has to be returned instead." : "This booking is already closed.");
        }
        User actor = users.getReferenceById(me.getId());
        cancelRental(r, actor, reason.trim());
        User other = r.isRenter(me) ? r.getOwner() : r.getRenter();
        notifications.notify(other, Notification.Type.BOOKING_CANCELLED, "Booking cancelled",
                me.getFullName() + " cancelled the booking of " + r.getListing().getTitle() + " ("
                        + Format.range(r.getStartDate(), r.getEndDate()) + "). Reason: " + reason.trim(),
                Notification.Link.rental(r.getId()));
    }

    /** Shared by user cancellations, the missed-pickup job and admin listing removal ({@code by} null = system). */
    public void cancelRental(Rental r, User by, String reason) {
        for (Payment p : payments.findByRentalIdOrderById(r.getId())) {
            if (p.getStatus() == Payment.Status.PENDING) {
                p.setStatus(Payment.Status.CANCELLED);
            } else if (p.getStatus() == Payment.Status.PAID && (p.getPurpose() == Payment.Purpose.RENTAL_FEE
                    || p.getPurpose() == Payment.Purpose.SECURITY_DEPOSIT)) {
                p.setStatus(Payment.Status.REFUNDED);
            }
        }
        r.cancel(by, reason);
        codes.findByRentalIdAndStatus(r.getId(), HandoffCode.Status.PENDING).forEach(HandoffCode::revoke);
        if (r.getNegotiation() != null) {
            r.getNegotiation().setStatus(Negotiation.Status.OPEN);
        }
    }

    /** Cancels a reserved sale before the handoff; the item goes back on sale. */
    @Transactional
    public void cancelSale(User me, Long id, String reason) {
        Sale s = sales.lockById(id).orElseThrow(() -> ApiException.notFound("This sale no longer exists."));
        if (!s.isBuyer(me) && !s.isSeller(me)) {
            throw ApiException.forbidden("You can only cancel your own deals.");
        }
        if (s.getStatus() != Sale.Status.AWAITING_HANDOFF) {
            throw ApiException.badRequest("This sale is already " + s.getStatus().name().toLowerCase().replace('_', ' ') + ".");
        }
        cancelSale(s, users.getReferenceById(me.getId()), reason.trim());
        User other = s.isBuyer(me) ? s.getSeller() : s.getBuyer();
        notifications.notify(other, Notification.Type.BOOKING_CANCELLED, "Sale cancelled",
                me.getFullName() + " cancelled the sale of " + s.getListing().getTitle() + ". Reason: " + reason.trim(),
                Notification.Link.sale(id));
    }

    /** Shared by user cancellations and admin listing removal ({@code by} null = system). */
    public void cancelSale(Sale s, User by, String reason) {
        for (Payment p : payments.findBySaleIdOrderById(s.getId())) {
            if (p.getStatus() == Payment.Status.PENDING) {
                p.setStatus(Payment.Status.CANCELLED);
            } else if (p.getStatus() == Payment.Status.PAID) {
                p.setStatus(Payment.Status.REFUNDED);
            }
        }
        s.cancel(by, reason);
        codes.findBySaleIdAndStatus(s.getId(), HandoffCode.Status.PENDING).forEach(HandoffCode::revoke);
        if (s.getListing().getStatus() == Listing.Status.RESERVED) {
            s.getListing().setStatus(Listing.Status.AVAILABLE);
        }
        if (s.getNegotiation() != null) {
            s.getNegotiation().setStatus(Negotiation.Status.OPEN);
        }
    }

    // ---- deposit settlement -------------------------------------------------------------------------------

    /** How the deposit would be settled with the given damage deduction (late fee first, then damage). */
    public static Settlement previewSettlement(Rental r, BigDecimal damage) {
        BigDecimal deposit = Money.zeroIfNull(r.getSecurityDeposit());
        BigDecimal late = Money.zeroIfNull(r.getLateFeeCharged());
        BigDecimal dmg = Money.zeroIfNull(damage);
        BigDecimal fromLate = late.min(deposit);
        BigDecimal remaining = deposit.subtract(fromLate);
        BigDecimal fromDamage = dmg.min(remaining);
        BigDecimal refund = remaining.subtract(fromDamage);
        BigDecimal owed = late.subtract(fromLate).add(dmg.subtract(fromDamage));
        return new Settlement(deposit, late, dmg, fromLate.add(fromDamage), refund, owed);
    }

    @Transactional(readOnly = true)
    public Settlement settlementPreview(User me, Long rentalId, BigDecimal damage) {
        Rental r = rentals.findWithDetailsById(rentalId).orElseThrow(() -> ApiException.notFound("This rental no longer exists."));
        if (!r.isOwner(me)) {
            throw ApiException.forbidden("Only the owner can settle the deposit.");
        }
        return previewSettlement(r, damage);
    }

    /**
     * The owner settles the deposit after the return: the late fee (calculated automatically)
     * and an optional damage deduction are kept, the rest is refunded. Amounts the deposit does
     * not cover become pending payments for the renter.
     */
    @Transactional
    public RentalDto settleDeposit(User me, Long rentalId, BigDecimal damage, String reason) {
        BigDecimal dmg = Money.zeroIfNull(damage);
        String why = reason == null || reason.isBlank() ? null : reason.trim();
        if (dmg.signum() < 0) {
            throw ApiException.badRequest("The damage deduction can't be negative.");
        }
        if (dmg.signum() > 0 && (why == null || why.length() < 10)) {
            throw ApiException.badRequest("Explain the damage deduction (at least 10 characters). The renter will see it.");
        }
        Rental r = rentals.lockById(rentalId).orElseThrow(() -> ApiException.notFound("This rental no longer exists."));
        if (!r.isOwner(me)) {
            throw ApiException.forbidden("Only the owner can settle the deposit.");
        }
        if (r.getStatus() != Rental.Status.RETURNED || r.getDepositStatus() != Rental.DepositStatus.HELD) {
            throw ApiException.badRequest("There is no held deposit to settle for this rental.");
        }
        if (dmg.compareTo(r.getSecurityDeposit().multiply(BigDecimal.valueOf(3))) > 0) {
            throw ApiException.badRequest("That deduction is unusually high. Report damage as a complaint so an admin can review it.");
        }
        settle(r, dmg, why, false);
        return rentalDtos(List.of(r), me).get(0);
    }

    /** Settlement core, also used to refund deposits that owners forgot about. */
    void settle(Rental r, BigDecimal damage, String damageReason, boolean automatic) {
        Settlement s = previewSettlement(r, damage);
        BigDecimal fromLate = s.lateFee().min(s.deposit());
        BigDecimal fromDamage = s.deductedFromDeposit().subtract(fromLate);
        User renter = r.getRenter();
        User owner = r.getOwner();
        if (fromLate.signum() > 0) {
            record(Payment.forRental(r, renter, owner, Payment.Purpose.LATE_FEE, fromLate), Payment.Method.DEPOSIT_ADJUSTMENT);
        }
        if (fromDamage.signum() > 0) {
            record(Payment.forRental(r, renter, owner, Payment.Purpose.DAMAGE_CHARGE, fromDamage), Payment.Method.DEPOSIT_ADJUSTMENT);
        }
        if (s.refund().signum() > 0) {
            record(Payment.forRental(r, owner, renter, Payment.Purpose.DEPOSIT_REFUND, s.refund()), Payment.Method.SIMULATED_UPI);
        }
        BigDecimal lateLeft = s.lateFee().subtract(fromLate);
        BigDecimal damageLeft = s.damage().subtract(fromDamage);
        if (lateLeft.signum() > 0) {
            record(Payment.forRental(r, renter, owner, Payment.Purpose.LATE_FEE, lateLeft), null);
        }
        if (damageLeft.signum() > 0) {
            record(Payment.forRental(r, renter, owner, Payment.Purpose.DAMAGE_CHARGE, damageLeft), null);
        }
        Rental.DepositStatus status = s.deductedFromDeposit().signum() == 0 ? Rental.DepositStatus.REFUNDED
                : s.refund().signum() == 0 ? Rental.DepositStatus.FORFEITED : Rental.DepositStatus.PARTIALLY_REFUNDED;
        List<String> parts = new ArrayList<>();
        if (s.lateFee().signum() > 0) {
            parts.add("Late return: " + Money.format(s.lateFee()));
        }
        if (s.damage().signum() > 0) {
            parts.add("Damage: " + damageReason);
        }
        String reason = parts.isEmpty() ? null : String.join("; ", parts);
        r.settleDeposit(s.deductedFromDeposit(), reason, status);
        String text = (automatic ? "The deposit for " + r.getListing().getTitle() + " was settled automatically. "
                : owner.getFullName() + " settled the deposit for " + r.getListing().getTitle() + ". ")
                + Money.format(s.refund()) + " refunded"
                + (s.deductedFromDeposit().signum() > 0 ? ", " + Money.format(s.deductedFromDeposit()) + " kept (" + reason + ")" : "")
                + (s.stillOwed().signum() > 0 ? ". You still owe " + Money.format(s.stillOwed()) + "." : ".")
                + (s.deductedFromDeposit().signum() > 0 ? " Disagree? Report a payment dispute from the deal page." : "");
        notifications.notify(renter, Notification.Type.DEPOSIT_SETTLED, "Deposit settled", text, Notification.Link.rental(r.getId()));
    }

    // ---- background jobs ----------------------------------------------------------------------------------

    /** Bookings whose whole period passed without a pickup are closed. */
    @Transactional
    public int closeMissedPickups() {
        List<Rental> missed = rentals.findMissedPickups(Rental.Status.AWAITING_PICKUP, LocalDate.now());
        for (Rental r : missed) {
            cancelRental(r, null, "The item was never picked up.");
            String msg = "The booking of " + r.getListing().getTitle() + " (" + Format.range(r.getStartDate(), r.getEndDate())
                    + ") ended without a pickup and was closed. Anything paid is recorded as refunded.";
            notifications.notify(r.getRenter(), Notification.Type.BOOKING_CANCELLED, "Booking closed", msg, Notification.Link.rental(r.getId()));
            notifications.notify(r.getOwner(), Notification.Type.BOOKING_CANCELLED, "Booking closed", msg, Notification.Link.rental(r.getId()));
        }
        return missed.size();
    }

    /** "Return due today/tomorrow" reminders and overdue alerts; each is sent once. */
    @Transactional
    public int sendReturnReminders() {
        LocalDate today = LocalDate.now();
        int sent = 0;
        for (Rental r : rentals.findDueSoon(Rental.Status.ACTIVE, today, today.plusDays(1))) {
            boolean dueToday = r.getEndDate().equals(today);
            notifications.notify(r.getRenter(), Notification.Type.RETURN_REMINDER, dueToday ? "Return due today" : "Return due tomorrow",
                    r.getListing().getTitle() + " is due " + (dueToday ? "today" : "tomorrow") + ". Return it to "
                            + r.getOwner().getFullName() + " and let them scan your return QR code."
                            + (r.getLateFeeDaily().signum() > 0 ? " Late returns cost " + Money.format(r.getLateFeeDaily()) + " per day." : ""),
                    Notification.Link.rental(r.getId()));
            r.setReminderSentAt(LocalDateTime.now());
            sent++;
        }
        for (Rental r : rentals.findNewlyOverdue(Rental.Status.ACTIVE, today)) {
            notifications.notify(r.getRenter(), Notification.Type.OVERDUE, "Return overdue",
                    r.getListing().getTitle() + " was due on " + Format.date(r.getEndDate()) + ". Please return it to "
                            + r.getOwner().getFullName() + " as soon as possible.", Notification.Link.rental(r.getId()));
            notifications.notify(r.getOwner(), Notification.Type.OVERDUE, "Your item is overdue",
                    r.getRenter().getFullName() + " has not yet returned " + r.getListing().getTitle() + ".",
                    Notification.Link.rental(r.getId()));
            r.setOverdueNotifiedAt(LocalDateTime.now());
            sent++;
        }
        return sent;
    }

    /** Deposits not settled within the configured days after the return are refunded (minus any late fee). */
    @Transactional
    public int autoSettleDeposits() {
        int days = props.rules().depositSettlementDays();
        List<Rental> forgotten = rentals.findUnsettledDeposits(Rental.Status.RETURNED, Rental.DepositStatus.HELD,
                LocalDateTime.now().minusDays(days));
        for (Rental r : forgotten) {
            settle(r, BigDecimal.ZERO, null, true);
            notifications.notify(r.getOwner(), Notification.Type.DEPOSIT_SETTLED, "Deposit settled automatically",
                    "The deposit for " + r.getListing().getTitle() + " was not settled within " + days
                            + " days, so it was refunded (minus any late fee).", Notification.Link.rental(r.getId()));
        }
        return forgotten.size();
    }
}
