package com.lendloop.service;

import com.lendloop.dao.ItemDao;
import com.lendloop.dao.NegotiationDao;
import com.lendloop.dao.PaymentDao;
import com.lendloop.dao.QrVerificationDao;
import com.lendloop.dao.RentalDao;
import com.lendloop.dao.SaleDao;
import com.lendloop.database.Database;
import com.lendloop.model.DepositStatus;
import com.lendloop.model.ItemStatus;
import com.lendloop.model.Notification;
import com.lendloop.model.NotificationType;
import com.lendloop.model.PaymentPurpose;
import com.lendloop.model.PaymentStatus;
import com.lendloop.model.QrPurpose;
import com.lendloop.model.QrStatus;
import com.lendloop.model.QrVerification;
import com.lendloop.model.Rental;
import com.lendloop.model.RentalStatus;
import com.lendloop.model.Sale;
import com.lendloop.model.SaleStatus;
import com.lendloop.model.User;
import com.lendloop.utils.DateUtil;
import com.lendloop.utils.ImageUtil;
import com.lendloop.utils.Money;
import com.lendloop.utils.QrUtil;
import com.lendloop.utils.RentalPricing;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.math.BigDecimal;
import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * QR handoff verification.
 *
 * <p>When a deal is agreed the customer (borrower, renter or buyer) receives a single-use code.
 * The owner scans it at the meeting:</p>
 * <ul>
 *   <li><b>PICKUP</b> (rental / loan): the rental becomes active and a RETURN code is issued;</li>
 *   <li><b>RETURN</b>: the rental is completed, a late fee is calculated if it came back late;</li>
 *   <li><b>HANDOFF</b> (sale): the sale is completed and the listing marked as sold.</li>
 * </ul>
 * <p>Unpaid amounts are recorded as paid in cash at that moment. Every check runs inside one
 * database transaction with the code row locked, so a code can never be used twice and only
 * the owner can verify it.</p>
 */
public class QrService {

    /** Unambiguous characters only (no 0/O, 1/I) so codes are easy to type by hand. */
    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int TOKEN_LENGTH = 12;
    private static final SecureRandom RANDOM = new SecureRandom();

    /** A scanned or typed code split into its parts. */
    public record ParsedCode(QrPurpose purpose, String token) {
    }

    /**
     * What the owner sees after scanning, before confirming.
     *
     * @param cashToCollect unpaid rent, deposit or price that will be recorded as paid in cash
     * @param lateFee       late fee that will be charged (returns only)
     */
    public record Preview(QrVerification code, Rental rental, Sale sale, boolean canVerify, String problem,
                          BigDecimal cashToCollect, long lateDays, BigDecimal lateFee) {
        public String itemTitle() {
            return rental != null ? rental.getItemTitle() : sale.getItemTitle();
        }

        public String customerName() {
            return rental != null ? rental.getRenterName() : sale.getBuyerName();
        }
    }

    /** Outcome of a successful verification. */
    public record Result(QrPurpose purpose, Rental rental, Sale sale, BigDecimal cashCollected, long lateDays,
                         BigDecimal lateFee) {
        public String itemTitle() {
            return rental != null ? rental.getItemTitle() : sale.getItemTitle();
        }
    }

    private final QrVerificationDao qrDao;
    private final RentalDao rentalDao;
    private final SaleDao saleDao;
    private final PaymentDao paymentDao;
    private final ItemDao itemDao;
    private final NegotiationDao negotiationDao;
    private final DealService deals;
    private final NotificationService notifications;
    private final Session session;

    public QrService(QrVerificationDao qrDao, RentalDao rentalDao, SaleDao saleDao, PaymentDao paymentDao, ItemDao itemDao,
                     NegotiationDao negotiationDao, DealService deals, NotificationService notifications, Session session) {
        this.qrDao = qrDao;
        this.rentalDao = rentalDao;
        this.saleDao = saleDao;
        this.paymentDao = paymentDao;
        this.itemDao = itemDao;
        this.negotiationDao = negotiationDao;
        this.deals = deals;
        this.notifications = notifications;
        this.session = session;
    }

    /** Generates a token that is not used by any other code yet. */
    static String newToken(Connection connection, QrVerificationDao dao) throws SQLException {
        for (int attempt = 0; attempt < 10; attempt++) {
            StringBuilder sb = new StringBuilder(TOKEN_LENGTH);
            for (int i = 0; i < TOKEN_LENGTH; i++) {
                sb.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
            }
            String token = sb.toString();
            if (!dao.tokenExists(connection, token)) {
                return token;
            }
        }
        throw new IllegalStateException("Could not generate a unique QR token");
    }

    /**
     * The code the renter should show right now: the pickup code before pickup, the return
     * code while the item is out. Only the renter may see it.
     */
    public Optional<QrVerification> codeForRental(int rentalId) {
        User me = session.require();
        Rental r = rentalDao.findById(rentalId).orElseThrow(() -> new ServiceException("This booking no longer exists."));
        if (!r.isRenter(me.getId())) {
            throw new ServiceException("Only the borrower can display the handoff code.");
        }
        QrPurpose purpose;
        if (r.getStatus() == RentalStatus.AWAITING_PICKUP) {
            purpose = QrPurpose.PICKUP;
        } else if (r.getStatus() == RentalStatus.ACTIVE) {
            purpose = QrPurpose.RETURN;
        } else {
            return Optional.empty();
        }
        return qrDao.findForRental(rentalId, purpose).filter(q -> q.getStatus() == QrStatus.PENDING);
    }

    /** The buyer's handoff code for a reserved purchase. */
    public Optional<QrVerification> codeForSale(int saleId) {
        User me = session.require();
        Sale s = saleDao.findById(saleId).orElseThrow(() -> new ServiceException("This sale no longer exists."));
        if (!s.isBuyer(me.getId())) {
            throw new ServiceException("Only the buyer can display the handoff code.");
        }
        if (s.getStatus() != SaleStatus.AWAITING_HANDOFF) {
            return Optional.empty();
        }
        return qrDao.findForSale(saleId).filter(q -> q.getStatus() == QrStatus.PENDING);
    }

    public BufferedImage render(QrVerification code, int size) {
        return QrUtil.render(code.getPayload(), size);
    }

    public void exportPng(QrVerification code, File target) {
        try {
            ImageUtil.savePng(QrUtil.render(code.getPayload(), 720), target);
        } catch (IOException e) {
            throw new ServiceException("Could not save the QR image: " + e.getMessage());
        }
    }

    /** Reads a QR code from an image file (photo or screenshot). */
    public String decodeFile(File file) {
        BufferedImage image;
        try {
            image = javax.imageio.ImageIO.read(file);
        } catch (IOException e) {
            throw new ServiceException("That file could not be opened.");
        }
        if (image == null) {
            throw new ServiceException("That file is not an image.");
        }
        return QrUtil.decode(image).orElseThrow(() -> new ServiceException("No QR code was found in that image."));
    }

    /**
     * Accepts the full QR text ({@code LENDLOOP:PICKUP:XXXX...}) or a hand-typed code
     * such as {@code K7QX-2MPA-9DHT}.
     */
    public ParsedCode parse(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new ServiceException("Scan a QR code or type the 12-character handoff code.");
        }
        String text = raw.trim().toUpperCase(Locale.ROOT);
        QrPurpose purpose = null;
        if (text.startsWith(QrVerification.PAYLOAD_PREFIX + ":")) {
            String[] parts = text.split(":");
            if (parts.length != 3) {
                throw new ServiceException("That QR code is not a valid LendLoop handoff code.");
            }
            try {
                purpose = QrPurpose.valueOf(parts[1]);
            } catch (IllegalArgumentException e) {
                throw new ServiceException("That QR code is not a valid LendLoop handoff code.");
            }
            text = parts[2];
        } else if (text.contains(":") || text.startsWith("HTTP")) {
            throw new ServiceException("That QR code doesn't belong to LendLoop.");
        }
        String token = text.replaceAll("[^A-Z0-9]", "");
        if (token.length() != TOKEN_LENGTH) {
            throw new ServiceException("Handoff codes have 12 characters, like K7QX-2MPA-9DHT.");
        }
        return new ParsedCode(purpose, token);
    }

    /** Looks a code up without changing anything, so the owner can check the details first. */
    public Preview preview(String raw) {
        User me = session.require();
        ParsedCode parsed = parse(raw);
        QrVerification code = qrDao.findByToken(parsed.token())
                .orElseThrow(() -> new ServiceException("This code was not recognised. Check it and try again."));
        if (parsed.purpose() != null && parsed.purpose() != code.getPurpose()) {
            throw new ServiceException("This QR code has been tampered with.");
        }
        if (code.isForSale()) {
            Sale sale = saleDao.findById(code.getSaleId()).orElseThrow();
            String problem = problemWith(code, sale, me);
            BigDecimal cash = sale.getPaymentStatus() == PaymentStatus.PENDING ? sale.getAgreedPrice() : BigDecimal.ZERO;
            return new Preview(code, null, sale, problem == null, problem, cash, 0, BigDecimal.ZERO);
        }
        Rental rental = rentalDao.findById(code.getRentalId()).orElseThrow();
        String problem = problemWith(code, rental, me);
        BigDecimal cash = code.getPurpose() == QrPurpose.PICKUP ? rental.getAmountDue() : BigDecimal.ZERO;
        long lateDays = code.getPurpose() == QrPurpose.RETURN ? RentalPricing.lateDays(rental.getEndDate(), LocalDate.now()) : 0;
        return new Preview(code, rental, null, problem == null, problem, cash, lateDays,
                RentalPricing.lateFee(rental.getLateFeeDaily(), lateDays));
    }

    /** Verifies a pickup, return or sale handoff. All checks are repeated under row locks. */
    public Result verify(String raw) {
        User me = session.require();
        ParsedCode parsed = parse(raw);
        return Database.inTransaction(c -> {
            QrVerification code = qrDao.lockByToken(c, parsed.token())
                    .orElseThrow(() -> new ServiceException("This code was not recognised. Check it and try again."));
            if (parsed.purpose() != null && parsed.purpose() != code.getPurpose()) {
                throw new ServiceException("This QR code has been tampered with.");
            }
            return code.isForSale() ? verifySale(c, code, me) : verifyRental(c, code, me);
        });
    }

    private Result verifyRental(Connection c, QrVerification code, User me) throws SQLException {
        Rental rental = rentalDao.lock(c, code.getRentalId()).orElseThrow();
        String problem = problemWith(code, rental, me);
        if (problem != null) {
            throw new ServiceException(problem);
        }
        qrDao.markVerified(c, code.getId(), me.getId());
        if (code.getPurpose() == QrPurpose.PICKUP) {
            if (rentalDao.itemIsOut(c, rental.getItemId())) {
                throw new ServiceException("The previous borrower hasn't returned this item yet.");
            }
            BigDecimal cash = deals.collectCash(c, rental.getId(), null);
            if (rental.getSecurityDeposit().signum() > 0) {
                rentalDao.setDepositStatus(c, rental.getId(), DepositStatus.HELD);
            }
            rentalDao.markPickedUp(c, rental.getId());
            qrDao.insertForRental(c, rental.getId(), QrPurpose.RETURN, newToken(c, qrDao));
            notifications.notify(c, rental.getRenterId(), NotificationType.PICKUP_CONFIRMED, "Pickup confirmed",
                    "You picked up " + rental.getItemTitle() + ". Please return it by " + DateUtil.date(rental.getEndDate()) + "."
                            + (cash.signum() > 0 ? " " + Money.format(cash) + " was recorded as paid in cash." : ""),
                    Notification.Link.rental(rental.getId()));
            return new Result(QrPurpose.PICKUP, rentalDao.lock(c, rental.getId()).orElse(rental), null, cash, 0, BigDecimal.ZERO);
        }

        long lateDays = RentalPricing.lateDays(rental.getEndDate(), LocalDate.now());
        BigDecimal lateFee = RentalPricing.lateFee(rental.getLateFeeDaily(), lateDays);
        rentalDao.markReturned(c, rental.getId(), null, lateFee);
        boolean depositHeld = rental.getDepositStatus() == DepositStatus.HELD;
        if (!depositHeld && lateFee.signum() > 0) {
            paymentDao.insert(c, rental.getId(), null, rental.getRenterId(), rental.getOwnerId(), PaymentPurpose.LATE_FEE,
                    lateFee, PaymentStatus.PENDING, null);
        }
        String lateText = lateDays > 0 ? " It came back " + DateUtil.days(lateDays) + " late"
                + (lateFee.signum() > 0 ? " (late fee " + Money.format(lateFee) + ")" : "") + "." : "";
        notifications.notify(c, rental.getRenterId(), NotificationType.RETURN_CONFIRMED, "Return confirmed",
                me.getFullName() + " confirmed the return of " + rental.getItemTitle() + "." + lateText
                        + (depositHeld ? " The owner will now settle your " + Money.format(rental.getSecurityDeposit()) + " deposit." : "")
                        + " Leave a review to help the community.",
                Notification.Link.rental(rental.getId()));
        if (depositHeld) {
            notifications.notify(c, rental.getOwnerId(), NotificationType.PAYMENT_DUE, "Settle the deposit",
                    "Refund or deduct the " + Money.format(rental.getSecurityDeposit()) + " deposit for " + rental.getItemTitle() + ".",
                    Notification.Link.rental(rental.getId()));
        }
        return new Result(QrPurpose.RETURN, rentalDao.lock(c, rental.getId()).orElse(rental), null, BigDecimal.ZERO, lateDays, lateFee);
    }

    private Result verifySale(Connection c, QrVerification code, User me) throws SQLException {
        Sale sale = saleDao.lock(c, code.getSaleId()).orElseThrow();
        String problem = problemWith(code, sale, me);
        if (problem != null) {
            throw new ServiceException(problem);
        }
        itemDao.lockForUpdate(c, sale.getItemId());
        qrDao.markVerified(c, code.getId(), me.getId());
        BigDecimal cash = deals.collectCash(c, null, sale.getId());
        saleDao.complete(c, sale.getId());
        itemDao.updateStatus(c, sale.getItemId(), ItemStatus.SOLD, null);
        if (sale.getNegotiationId() != null) {
            negotiationDao.closeOthers(c, sale.getItemId(), sale.getNegotiationId());
        }
        notifications.notify(c, sale.getBuyerId(), NotificationType.SALE_COMPLETED, "Purchase complete",
                "You received " + sale.getItemTitle() + " for " + Money.format(sale.getAgreedPrice()) + "."
                        + (cash.signum() > 0 ? " The payment was recorded as cash." : "") + " Leave a review for "
                        + sale.getSellerName() + ".",
                Notification.Link.sale(sale.getId()));
        return new Result(QrPurpose.HANDOFF, null, saleDao.lock(c, sale.getId()).orElse(sale), cash, 0, BigDecimal.ZERO);
    }

    /** Returns why this user cannot verify this rental code now, or null when everything is fine. */
    private String problemWith(QrVerification code, Rental rental, User me) {
        String common = commonProblem(code, rental.isOwner(me.getId()), rental.getOwnerName());
        if (common != null) {
            return common;
        }
        if (code.getPurpose() == QrPurpose.PICKUP) {
            if (rental.getStatus() != RentalStatus.AWAITING_PICKUP) {
                return "This booking is not waiting for pickup.";
            }
            if (LocalDate.now().isBefore(rental.getStartDate())) {
                return "This booking starts on " + DateUtil.date(rental.getStartDate()) + ". Pickup can be confirmed from that day.";
            }
            if (LocalDate.now().isAfter(rental.getEndDate())) {
                return "This booking ended on " + DateUtil.date(rental.getEndDate()) + " and can no longer be picked up.";
            }
        } else if (rental.getStatus() != RentalStatus.ACTIVE) {
            return "This item is not currently out on loan.";
        }
        return null;
    }

    private String problemWith(QrVerification code, Sale sale, User me) {
        String common = commonProblem(code, sale.isSeller(me.getId()), sale.getSellerName());
        if (common != null) {
            return common;
        }
        if (sale.getStatus() != SaleStatus.AWAITING_HANDOFF) {
            return "This sale is not waiting for a handoff.";
        }
        return null;
    }

    private static String commonProblem(QrVerification code, boolean isOwner, String ownerName) {
        if (!isOwner) {
            return "Only the item's owner (" + ownerName + ") can verify this handoff.";
        }
        if (code.getStatus() == QrStatus.VERIFIED) {
            return "This code was already used on " + DateUtil.dateTime(code.getVerifiedAt()) + ". Each code works only once.";
        }
        if (code.getStatus() == QrStatus.REVOKED) {
            return "This code is no longer valid because the deal was cancelled or completed.";
        }
        return null;
    }

    public List<QrVerification> recentVerifications() {
        return qrDao.findRecentVerifiedBy(session.require().getId(), 8);
    }
}
