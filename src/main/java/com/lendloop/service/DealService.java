package com.lendloop.service;

import com.lendloop.dao.ItemDao;
import com.lendloop.dao.NegotiationDao;
import com.lendloop.dao.PaymentDao;
import com.lendloop.dao.QrVerificationDao;
import com.lendloop.dao.RentalDao;
import com.lendloop.dao.SaleDao;
import com.lendloop.database.Database;
import com.lendloop.model.DepositStatus;
import com.lendloop.model.Item;
import com.lendloop.model.ItemStatus;
import com.lendloop.model.ListingType;
import com.lendloop.model.NegotiationStatus;
import com.lendloop.model.Notification;
import com.lendloop.model.NotificationType;
import com.lendloop.model.Payment;
import com.lendloop.model.PaymentMethod;
import com.lendloop.model.PaymentPurpose;
import com.lendloop.model.PaymentStatus;
import com.lendloop.model.QrPurpose;
import com.lendloop.model.Rental;
import com.lendloop.model.RentalStatus;
import com.lendloop.model.Sale;
import com.lendloop.model.SaleStatus;
import com.lendloop.model.User;
import com.lendloop.utils.DateUtil;
import com.lendloop.utils.Money;
import com.lendloop.utils.ValidationUtil;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

/**
 * Agreed deals: free loans and paid rentals ({@link Rental}) and sales ({@link Sale}).
 *
 * <p>Payments are <b>simulated</b>: LendLoop records amounts, statuses and receipts, but no
 * real UPI or bank transfer takes place. A student can mark a payment as paid with a
 * simulated UPI confirmation, or settle it in cash at the QR handoff.</p>
 */
public class DealService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final RentalDao rentalDao;
    private final SaleDao saleDao;
    private final PaymentDao paymentDao;
    private final ItemDao itemDao;
    private final NegotiationDao negotiationDao;
    private final QrVerificationDao qrDao;
    private final NotificationService notifications;
    private final Session session;

    public DealService(RentalDao rentalDao, SaleDao saleDao, PaymentDao paymentDao, ItemDao itemDao,
                       NegotiationDao negotiationDao, QrVerificationDao qrDao, NotificationService notifications,
                       Session session) {
        this.rentalDao = rentalDao;
        this.saleDao = saleDao;
        this.paymentDao = paymentDao;
        this.itemDao = itemDao;
        this.negotiationDao = negotiationDao;
        this.qrDao = qrDao;
        this.notifications = notifications;
        this.session = session;
    }

    // ---- creating deals (called by OfferService inside its transaction) --------------------

    /** Books a free loan or paid rental for the accepted dates and price. */
    int createRental(Connection c, Item item, int renterId, Integer negotiationId, Integer offerId, LocalDate start,
                     LocalDate end, BigDecimal charge) throws SQLException {
        ListingType kind = item.getListingType() == ListingType.RENT ? ListingType.RENT : ListingType.FREE;
        BigDecimal rent = kind == ListingType.RENT ? Money.of(charge) : BigDecimal.ZERO;
        BigDecimal deposit = Money.zeroIfNull(item.getSecurityDeposit());
        int rentalId = rentalDao.insert(c, item.getId(), renterId, negotiationId, offerId, kind, start, end, rent, deposit,
                Money.zeroIfNull(item.getLateFeeDaily()), deposit.signum() > 0 ? DepositStatus.PENDING : DepositStatus.NONE);
        if (rent.signum() > 0) {
            paymentDao.insert(c, rentalId, null, renterId, item.getOwnerId(), PaymentPurpose.RENTAL_FEE, rent,
                    PaymentStatus.PENDING, null);
        }
        if (deposit.signum() > 0) {
            paymentDao.insert(c, rentalId, null, renterId, item.getOwnerId(), PaymentPurpose.SECURITY_DEPOSIT, deposit,
                    PaymentStatus.PENDING, null);
        }
        qrDao.insertForRental(c, rentalId, QrPurpose.PICKUP, QrService.newToken(c, qrDao));
        return rentalId;
    }

    /** Reserves the item for the buyer at the agreed price. */
    int createSale(Connection c, Item item, int buyerId, Integer negotiationId, Integer offerId, BigDecimal price)
            throws SQLException {
        int saleId = saleDao.insert(c, item.getId(), buyerId, negotiationId, offerId, item.getSalePrice(), Money.of(price));
        paymentDao.insert(c, null, saleId, buyerId, item.getOwnerId(), PaymentPurpose.SALE_PRICE, Money.of(price),
                PaymentStatus.PENDING, null);
        itemDao.updateStatus(c, item.getId(), ItemStatus.RESERVED, null);
        qrDao.insertForSale(c, saleId, QrService.newToken(c, qrDao));
        return saleId;
    }

    // ---- reading -----------------------------------------------------------------------------

    /** Rentals and loans where the signed-in user is renter or owner. */
    public List<Rental> myRentals() {
        return rentalDao.findForUser(session.require().getId());
    }

    /** Purchases and sales of the signed-in user. */
    public List<Sale> mySales() {
        return saleDao.findForUser(session.require().getId());
    }

    public Rental rental(int rentalId) {
        User me = session.require();
        Rental r = rentalDao.findById(rentalId).orElseThrow(() -> new ServiceException("This rental no longer exists."));
        if (!me.isAdmin() && !r.isRenter(me.getId()) && !r.isOwner(me.getId())) {
            throw new ServiceException("You can only view your own deals.");
        }
        return r;
    }

    public Sale sale(int saleId) {
        User me = session.require();
        Sale s = saleDao.findById(saleId).orElseThrow(() -> new ServiceException("This sale no longer exists."));
        if (!me.isAdmin() && !s.isBuyer(me.getId()) && !s.isSeller(me.getId())) {
            throw new ServiceException("You can only view your own deals.");
        }
        return s;
    }

    public List<Payment> paymentsForRental(int rentalId) {
        rental(rentalId);
        return paymentDao.findByRental(rentalId);
    }

    public List<Payment> paymentsForSale(int saleId) {
        sale(saleId);
        return paymentDao.findBySale(saleId);
    }

    public List<Payment> myPayments() {
        return paymentDao.findForUser(session.require().getId());
    }

    // ---- payments ------------------------------------------------------------------------------

    /**
     * Marks one of the user's pending payments as paid with a <b>simulated</b> UPI
     * confirmation (no money moves). A paid security deposit becomes "held".
     */
    public Payment pay(int paymentId) {
        User me = session.require();
        Database.inTransaction(c -> {
            Payment p = paymentDao.lock(c, paymentId).orElseThrow(() -> new ServiceException("This payment no longer exists."));
            if (p.getPayerId() != me.getId()) {
                throw new ServiceException("Only the payer can confirm this payment.");
            }
            if (p.getStatus() != PaymentStatus.PENDING) {
                throw new ServiceException("This payment is already " + p.getStatus().getLabel().toLowerCase() + ".");
            }
            if (p.getRentalId() != null) {
                Rental r = rentalDao.lock(c, p.getRentalId()).orElseThrow();
                if (r.getStatus() == RentalStatus.CANCELLED) {
                    throw new ServiceException("This booking was cancelled.");
                }
                if (p.getPurpose() == PaymentPurpose.SECURITY_DEPOSIT) {
                    rentalDao.setDepositStatus(c, r.getId(), DepositStatus.HELD);
                }
            } else {
                Sale s = saleDao.lock(c, p.getSaleId()).orElseThrow();
                if (s.getStatus() == SaleStatus.CANCELLED) {
                    throw new ServiceException("This sale was cancelled.");
                }
            }
            paymentDao.markPaid(c, paymentId, PaymentMethod.SIMULATED_UPI, simulatedReference());
            notifications.notify(c, p.getPayeeId(), NotificationType.PAYMENT_RECEIVED, "Payment received (simulated)",
                    me.getFullName() + " paid " + Money.format(p.getAmount()) + " (" + p.getPurpose().getLabel().toLowerCase()
                            + ") for " + p.getItemTitle() + ".",
                    p.getRentalId() != null ? Notification.Link.rental(p.getRentalId()) : Notification.Link.sale(p.getSaleId()));
            return null;
        });
        return paymentDao.findById(paymentId).orElseThrow();
    }

    /** Reference shown on receipts. "SIM" makes clear that no real transfer happened. */
    static String simulatedReference() {
        StringBuilder sb = new StringBuilder("SIM");
        for (int i = 0; i < 10; i++) {
            sb.append(RANDOM.nextInt(10));
        }
        return sb.toString();
    }

    /** Records every still-pending payment of a deal as paid in cash at the handoff. */
    BigDecimal collectCash(Connection c, Integer rentalId, Integer saleId) throws SQLException {
        List<Payment> pending = rentalId != null ? paymentDao.lockPendingForRental(c, rentalId) : paymentDao.lockPendingForSale(c, saleId);
        BigDecimal total = BigDecimal.ZERO;
        for (Payment p : pending) {
            if (p.getPurpose() == PaymentPurpose.LATE_FEE || p.getPurpose() == PaymentPurpose.DAMAGE_CHARGE) {
                continue;
            }
            paymentDao.markPaid(c, p.getId(), PaymentMethod.CASH, null);
            total = total.add(p.getAmount());
        }
        return total;
    }

    // ---- cancellations ---------------------------------------------------------------------------

    /** Cancels a booking before pickup. Paid amounts are recorded as refunded. */
    public void cancelRental(int rentalId, String reason) {
        User me = session.require();
        String why = requireReason(reason);
        Database.inTransaction(c -> {
            Rental r = rentalDao.lock(c, rentalId).orElseThrow(() -> new ServiceException("This booking no longer exists."));
            if (!r.isRenter(me.getId()) && !r.isOwner(me.getId())) {
                throw new ServiceException("You can only cancel your own bookings.");
            }
            if (r.getStatus() != RentalStatus.AWAITING_PICKUP) {
                throw new ServiceException(r.getStatus() == RentalStatus.ACTIVE
                        ? "The item has already been picked up. It has to be returned instead."
                        : "This booking is already closed.");
            }
            cancelRentalInternal(c, r, me.getId(), why);
            int other = r.isRenter(me.getId()) ? r.getOwnerId() : r.getRenterId();
            notifications.notify(c, other, NotificationType.BOOKING_CANCELLED, "Booking cancelled",
                    me.getFullName() + " cancelled the booking of " + r.getItemTitle() + " ("
                            + DateUtil.range(r.getStartDate(), r.getEndDate()) + "). Reason: " + why,
                    Notification.Link.rental(r.getId()));
            return null;
        });
    }

    /** Shared by user cancellations and the missed-pickup job ({@code cancelledBy} null = system). */
    void cancelRentalInternal(Connection c, Rental r, Integer cancelledBy, String reason) throws SQLException {
        paymentDao.refundPaid(c, r.getId(), null);
        paymentDao.cancelPending(c, r.getId(), null);
        rentalDao.cancel(c, r.getId(), cancelledBy, reason);
        if (r.getDepositStatus() == DepositStatus.HELD) {
            rentalDao.setDepositStatus(c, r.getId(), DepositStatus.REFUNDED);
        }
        qrDao.revokePendingForRental(c, r.getId());
        if (r.getNegotiationId() != null) {
            negotiationDao.setStatus(c, r.getNegotiationId(), NegotiationStatus.OPEN);
        }
    }

    /** Cancels a reserved sale before the handoff; the item goes back on sale. */
    public void cancelSale(int saleId, String reason) {
        User me = session.require();
        String why = requireReason(reason);
        Database.inTransaction(c -> {
            Sale s = saleDao.lock(c, saleId).orElseThrow(() -> new ServiceException("This sale no longer exists."));
            if (!s.isBuyer(me.getId()) && !s.isSeller(me.getId())) {
                throw new ServiceException("You can only cancel your own deals.");
            }
            if (s.getStatus() != SaleStatus.AWAITING_HANDOFF) {
                throw new ServiceException("This sale is already " + s.getStatus().getLabel().toLowerCase() + ".");
            }
            cancelSaleInternal(c, s, me.getId(), why);
            int other = s.isBuyer(me.getId()) ? s.getSellerId() : s.getBuyerId();
            notifications.notify(c, other, NotificationType.BOOKING_CANCELLED, "Sale cancelled",
                    me.getFullName() + " cancelled the sale of " + s.getItemTitle() + ". Reason: " + why,
                    Notification.Link.sale(saleId));
            return null;
        });
    }

    /** Shared by user cancellations and admin listing removals ({@code cancelledBy} null = system). */
    void cancelSaleInternal(Connection c, Sale s, Integer cancelledBy, String reason) throws SQLException {
        Item item = itemDao.lockForUpdate(c, s.getItemId()).orElseThrow();
        paymentDao.refundPaid(c, null, s.getId());
        paymentDao.cancelPending(c, null, s.getId());
        saleDao.cancel(c, s.getId(), cancelledBy, reason);
        qrDao.revokePendingForSale(c, s.getId());
        if (item.getStatus() == ItemStatus.RESERVED) {
            itemDao.updateStatus(c, item.getId(), ItemStatus.AVAILABLE, null);
        }
        if (s.getNegotiationId() != null) {
            negotiationDao.setStatus(c, s.getNegotiationId(), NegotiationStatus.OPEN);
        }
    }

    private static String requireReason(String reason) {
        String why = ValidationUtil.trimToNull(reason);
        if (why == null || why.length() < 5) {
            throw new ServiceException("Tell the other student briefly why you are cancelling.");
        }
        return why.length() > 300 ? why.substring(0, 300) : why;
    }

    // ---- deposit settlement ------------------------------------------------------------------------

    /** Breakdown of a deposit settlement, shown before the owner confirms it. */
    public record Settlement(BigDecimal deposit, BigDecimal lateFee, BigDecimal damage, BigDecimal deductedFromDeposit,
                             BigDecimal refund, BigDecimal stillOwed) {
    }

    /** Calculates how a deposit would be settled, without changing anything. */
    public static Settlement previewSettlement(Rental r, BigDecimal damage) {
        BigDecimal deposit = Money.zeroIfNull(r.getSecurityDeposit());
        BigDecimal late = Money.zeroIfNull(r.getLateFeeCharged());
        BigDecimal dmg = Money.zeroIfNull(damage);
        BigDecimal fromDepositLate = late.min(deposit);
        BigDecimal remaining = deposit.subtract(fromDepositLate);
        BigDecimal fromDepositDamage = dmg.min(remaining);
        BigDecimal refund = remaining.subtract(fromDepositDamage);
        BigDecimal owed = late.subtract(fromDepositLate).add(dmg.subtract(fromDepositDamage));
        return new Settlement(deposit, late, dmg, fromDepositLate.add(fromDepositDamage), refund, owed);
    }

    /**
     * The owner settles the security deposit after the return: the late fee (calculated
     * automatically) and an optional damage deduction are kept, the rest is refunded. Amounts
     * the deposit does not cover become pending payments for the renter.
     */
    public Rental settleDeposit(int rentalId, BigDecimal damage, String reason) {
        User me = session.require();
        BigDecimal dmg = Money.zeroIfNull(damage);
        String why = ValidationUtil.trimToNull(reason);
        if (dmg.signum() < 0) {
            throw new ServiceException("The damage deduction can't be negative.");
        }
        if (dmg.signum() > 0 && (why == null || why.length() < 10)) {
            throw new ServiceException("Explain the damage deduction (at least 10 characters). The renter will see it.");
        }
        Database.inTransaction(c -> {
            Rental r = rentalDao.lock(c, rentalId).orElseThrow(() -> new ServiceException("This rental no longer exists."));
            if (!r.isOwner(me.getId())) {
                throw new ServiceException("Only the owner can settle the deposit.");
            }
            if (r.getStatus() != RentalStatus.RETURNED || r.getDepositStatus() != DepositStatus.HELD) {
                throw new ServiceException("There is no held deposit to settle for this rental.");
            }
            if (dmg.compareTo(r.getSecurityDeposit().multiply(BigDecimal.valueOf(3))) > 0) {
                throw new ServiceException("That deduction is unusually high. File a damage complaint instead so an admin can review it.");
            }
            settle(c, r, dmg, why, false);
            return null;
        });
        return rentalDao.findById(rentalId).orElseThrow();
    }

    /** Settlement core, also used to auto-refund deposits owners forgot about. */
    void settle(Connection c, Rental r, BigDecimal damage, String damageReason, boolean automatic) throws SQLException {
        Settlement s = previewSettlement(r, damage);
        BigDecimal fromLate = s.lateFee().min(s.deposit());
        BigDecimal fromDamage = s.deductedFromDeposit().subtract(fromLate);
        if (fromLate.signum() > 0) {
            paymentDao.insert(c, r.getId(), null, r.getRenterId(), r.getOwnerId(), PaymentPurpose.LATE_FEE, fromLate,
                    PaymentStatus.PAID, PaymentMethod.DEPOSIT_ADJUSTMENT);
        }
        if (fromDamage.signum() > 0) {
            paymentDao.insert(c, r.getId(), null, r.getRenterId(), r.getOwnerId(), PaymentPurpose.DAMAGE_CHARGE, fromDamage,
                    PaymentStatus.PAID, PaymentMethod.DEPOSIT_ADJUSTMENT);
        }
        if (s.refund().signum() > 0) {
            paymentDao.insert(c, r.getId(), null, r.getOwnerId(), r.getRenterId(), PaymentPurpose.DEPOSIT_REFUND, s.refund(),
                    PaymentStatus.PAID, PaymentMethod.SIMULATED_UPI);
        }
        BigDecimal lateLeft = s.lateFee().subtract(fromLate);
        BigDecimal damageLeft = s.damage().subtract(fromDamage);
        if (lateLeft.signum() > 0) {
            paymentDao.insert(c, r.getId(), null, r.getRenterId(), r.getOwnerId(), PaymentPurpose.LATE_FEE, lateLeft,
                    PaymentStatus.PENDING, null);
        }
        if (damageLeft.signum() > 0) {
            paymentDao.insert(c, r.getId(), null, r.getRenterId(), r.getOwnerId(), PaymentPurpose.DAMAGE_CHARGE, damageLeft,
                    PaymentStatus.PENDING, null);
        }
        DepositStatus status = s.deductedFromDeposit().signum() == 0 ? DepositStatus.REFUNDED
                : s.refund().signum() == 0 ? DepositStatus.FORFEITED : DepositStatus.PARTIALLY_REFUNDED;
        StringBuilder reason = new StringBuilder();
        if (s.lateFee().signum() > 0) {
            reason.append("Late return: ").append(Money.format(s.lateFee()));
        }
        if (s.damage().signum() > 0) {
            if (reason.length() > 0) {
                reason.append("; ");
            }
            reason.append("Damage: ").append(damageReason);
        }
        rentalDao.settleDeposit(c, r.getId(), s.deductedFromDeposit(), reason.length() == 0 ? null : reason.toString(), status);
        String text = (automatic ? "The deposit for " + r.getItemTitle() + " was settled automatically. "
                : r.getOwnerName() + " settled the deposit for " + r.getItemTitle() + ". ")
                + Money.format(s.refund()) + " refunded"
                + (s.deductedFromDeposit().signum() > 0 ? ", " + Money.format(s.deductedFromDeposit()) + " kept (" + reason + ")" : "")
                + (s.stillOwed().signum() > 0 ? ". You still owe " + Money.format(s.stillOwed()) + "." : ".")
                + (s.deductedFromDeposit().signum() > 0 ? " Disagree? Report a payment dispute from the deal page." : "");
        notifications.notify(c, r.getRenterId(), NotificationType.DEPOSIT_SETTLED, "Deposit settled", text,
                Notification.Link.rental(r.getId()));
    }
}
