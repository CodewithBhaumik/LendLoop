package com.lendloop.deal;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.DecodeHintType;
import com.google.zxing.EncodeHintType;
import com.google.zxing.MultiFormatReader;
import com.google.zxing.NotFoundException;
import com.google.zxing.WriterException;
import com.google.zxing.client.j2se.BufferedImageLuminanceSource;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import com.lendloop.common.ApiException;
import com.lendloop.common.Format;
import com.lendloop.common.Money;
import com.lendloop.common.RentalPricing;
import com.lendloop.deal.DealDtos.HandoffPreview;
import com.lendloop.deal.DealDtos.HandoffResult;
import com.lendloop.deal.DealDtos.RecentHandoff;
import com.lendloop.listing.Listing;
import com.lendloop.negotiation.Negotiation;
import com.lendloop.negotiation.NegotiationRepository;
import com.lendloop.notification.Notification;
import com.lendloop.notification.NotificationService;
import com.lendloop.user.User;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * QR handoff verification. When a deal is agreed the customer (borrower, renter or buyer) gets
 * a single-use code; the owner scans it at the meeting:
 * <ul>
 *   <li>PICKUP (rental / loan): the rental becomes active and a RETURN code is issued;</li>
 *   <li>RETURN: the rental is completed; a late fee is calculated if it came back late;</li>
 *   <li>HANDOFF (sale): the sale is completed and the listing marked as sold.</li>
 * </ul>
 * Unpaid amounts are recorded as paid in cash at that moment. The code row is locked, so a code
 * can never be used twice, and only the owner of the item can verify it.
 */
@Service
public class HandoffService {

    private final HandoffCodeRepository codes;
    private final RentalRepository rentals;
    private final SaleRepository sales;
    private final PaymentRepository payments;
    private final NegotiationRepository negotiations;
    private final DealService deals;
    private final NotificationService notifications;

    public HandoffService(HandoffCodeRepository codes, RentalRepository rentals, SaleRepository sales, PaymentRepository payments,
                          NegotiationRepository negotiations, DealService deals, NotificationService notifications) {
        this.codes = codes;
        this.rentals = rentals;
        this.sales = sales;
        this.payments = payments;
        this.negotiations = negotiations;
        this.deals = deals;
        this.notifications = notifications;
    }

    // ---- QR images ------------------------------------------------------------------------------

    /** PNG of the customer's current code for a rental or a sale (only the customer may get it). */
    @Transactional(readOnly = true)
    public byte[] qrImage(User me, String kind, Long dealId) {
        HandoffCode code = switch (kind) {
            case "rental" -> {
                Rental r = rentals.findWithDetailsById(dealId).orElseThrow(() -> ApiException.notFound("Booking not found."));
                if (!r.isRenter(me)) {
                    throw ApiException.forbidden("Only the borrower can display the handoff code.");
                }
                HandoffCode.Purpose purpose = r.getStatus() == Rental.Status.ACTIVE ? HandoffCode.Purpose.RETURN : HandoffCode.Purpose.PICKUP;
                yield codes.findByRentalIdAndPurpose(dealId, purpose).orElse(null);
            }
            case "sale" -> {
                Sale s = sales.findWithDetailsById(dealId).orElseThrow(() -> ApiException.notFound("Sale not found."));
                if (!s.isBuyer(me)) {
                    throw ApiException.forbidden("Only the buyer can display the handoff code.");
                }
                yield codes.findBySaleId(dealId).orElse(null);
            }
            default -> throw ApiException.notFound("Unknown deal type.");
        };
        if (code == null || code.getStatus() != HandoffCode.Status.PENDING) {
            throw ApiException.notFound("There is no handoff code to show right now.");
        }
        return render(code.getPayload(), 480);
    }

    /** QR image using ZXing, with high error correction so a slightly blurred phone screen still scans. */
    static byte[] render(String payload, int size) {
        try {
            BitMatrix matrix = new QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, size, size,
                    Map.of(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.H, EncodeHintType.MARGIN, 1));
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            MatrixToImageWriter.writeToStream(matrix, "PNG", out);
            return out.toByteArray();
        } catch (WriterException | IOException e) {
            throw new IllegalStateException("Could not create the QR image", e);
        }
    }

    /** Reads a QR code from a photo or screenshot (for when no camera is available). */
    public String decode(MultipartFile file) {
        BufferedImage image;
        try (InputStream in = file.getInputStream()) {
            image = ImageIO.read(in);
        } catch (IOException e) {
            image = null;
        }
        if (image == null) {
            throw ApiException.badRequest("That file is not an image.");
        }
        try {
            BinaryBitmap bitmap = new BinaryBitmap(new HybridBinarizer(new BufferedImageLuminanceSource(image)));
            return new MultiFormatReader().decode(bitmap, Map.of(DecodeHintType.TRY_HARDER, Boolean.TRUE,
                    DecodeHintType.POSSIBLE_FORMATS, List.of(BarcodeFormat.QR_CODE))).getText();
        } catch (NotFoundException e) {
            throw ApiException.badRequest("No QR code was found in that image.");
        }
    }

    /**
     * Accepts the QR text ({@code LENDLOOP:PICKUP:XXXX...}) or a hand-typed code such as
     * {@code K7QX-2MPA-9DHT}. Returns the purpose (null when typed) and the token.
     */
    static String[] parse(String raw) {
        if (raw == null || raw.isBlank()) {
            throw ApiException.badRequest("Scan a QR code or type the 12-character handoff code.");
        }
        String text = raw.trim().toUpperCase(Locale.ROOT);
        String purpose = null;
        if (text.startsWith(HandoffCode.PAYLOAD_PREFIX + ":")) {
            String[] parts = text.split(":");
            if (parts.length != 3) {
                throw ApiException.badRequest("That QR code is not a valid LendLoop handoff code.");
            }
            purpose = parts[1];
            text = parts[2];
        } else if (text.contains(":") || text.startsWith("HTTP")) {
            throw ApiException.badRequest("That QR code doesn't belong to LendLoop.");
        }
        String token = text.replaceAll("[^A-Z0-9]", "");
        if (token.length() != 12) {
            throw ApiException.badRequest("Handoff codes have 12 characters, like K7QX-2MPA-9DHT.");
        }
        return new String[]{purpose, token};
    }

    // ---- verification -------------------------------------------------------------------------------

    /** Looks a code up without changing anything, so the owner can check the details first. */
    @Transactional(readOnly = true)
    public HandoffPreview preview(User me, String raw) {
        String[] parsed = parse(raw);
        HandoffCode code = codes.findByToken(parsed[1])
                .orElseThrow(() -> ApiException.notFound("This code was not recognised. Check it and try again."));
        requireUntampered(parsed[0], code);
        if (code.getSale() != null) {
            Sale s = code.getSale();
            String problem = problem(code, s, me);
            boolean unpaid = payments.findBySaleIdOrderById(s.getId()).stream().anyMatch(p -> p.getStatus() == Payment.Status.PENDING);
            return new HandoffPreview(code.getPurpose().name(), s.getListing().getTitle(), s.getBuyer().getFullName(),
                    "Sale #" + s.getId(), problem == null, problem, unpaid ? s.getAgreedPrice() : BigDecimal.ZERO, 0,
                    BigDecimal.ZERO, null, null, null);
        }
        Rental r = code.getRental();
        String problem = problem(code, r, me);
        BigDecimal cash = code.getPurpose() == HandoffCode.Purpose.PICKUP
                ? payments.findByRentalIdOrderById(r.getId()).stream()
                        .filter(p -> p.getStatus() == Payment.Status.PENDING && p.getPayer().getId().equals(r.getRenter().getId()))
                        .map(Payment::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add)
                : BigDecimal.ZERO;
        long lateDays = code.getPurpose() == HandoffCode.Purpose.RETURN ? RentalPricing.lateDays(r.getEndDate(), LocalDate.now()) : 0;
        return new HandoffPreview(code.getPurpose().name(), r.getListing().getTitle(), r.getRenter().getFullName(),
                "Rental #" + r.getId(), problem == null, problem, cash, lateDays, RentalPricing.lateFee(r.getLateFeeDaily(), lateDays),
                r.getStartDate(), r.getEndDate(), r.getSecurityDeposit());
    }

    /** Verifies a pickup, return or sale handoff. All checks are repeated under row locks. */
    @Transactional
    public HandoffResult verify(User me, String raw) {
        String[] parsed = parse(raw);
        HandoffCode code = codes.lockByToken(parsed[1])
                .orElseThrow(() -> ApiException.notFound("This code was not recognised. Check it and try again."));
        requireUntampered(parsed[0], code);
        return code.getSale() != null ? verifySale(code, me) : verifyRental(code, me);
    }

    private HandoffResult verifyRental(HandoffCode code, User me) {
        Rental r = rentals.lockById(code.getRental().getId()).orElseThrow();
        String problem = problem(code, r, me);
        if (problem != null) {
            throw ApiException.badRequest(problem);
        }
        code.markVerified(r.getOwner());
        Listing listing = r.getListing();
        if (code.getPurpose() == HandoffCode.Purpose.PICKUP) {
            if (rentals.existsByListingIdAndStatus(listing.getId(), Rental.Status.ACTIVE)) {
                throw ApiException.badRequest("The previous borrower hasn't returned this item yet.");
            }
            BigDecimal cash = deals.collectCash(r, null);
            if (r.getSecurityDeposit().signum() > 0) {
                r.setDepositStatus(Rental.DepositStatus.HELD);
            }
            r.markPickedUp();
            codes.save(new HandoffCode(r, null, HandoffCode.Purpose.RETURN, deals.uniqueToken()));
            notifications.notify(r.getRenter(), Notification.Type.PICKUP_CONFIRMED, "Pickup confirmed",
                    "You picked up " + listing.getTitle() + ". Please return it by " + Format.date(r.getEndDate()) + "."
                            + (cash.signum() > 0 ? " " + Money.format(cash) + " was recorded as paid in cash." : ""),
                    Notification.Link.rental(r.getId()));
            return new HandoffResult("PICKUP", listing.getTitle(), cash, 0, BigDecimal.ZERO, r.getId(), null);
        }
        long lateDays = RentalPricing.lateDays(r.getEndDate(), LocalDate.now());
        BigDecimal lateFee = RentalPricing.lateFee(r.getLateFeeDaily(), lateDays);
        r.markReturned(lateFee);
        boolean depositHeld = r.getDepositStatus() == Rental.DepositStatus.HELD;
        if (!depositHeld && lateFee.signum() > 0) {
            payments.save(Payment.forRental(r, r.getRenter(), r.getOwner(), Payment.Purpose.LATE_FEE, lateFee));
        }
        String lateText = lateDays > 0 ? " It came back " + Format.days(lateDays) + " late"
                + (lateFee.signum() > 0 ? " (late fee " + Money.format(lateFee) + ")" : "") + "." : "";
        notifications.notify(r.getRenter(), Notification.Type.RETURN_CONFIRMED, "Return confirmed",
                r.getOwner().getFullName() + " confirmed the return of " + listing.getTitle() + "." + lateText
                        + (depositHeld ? " The owner will now settle your " + Money.format(r.getSecurityDeposit()) + " deposit." : "")
                        + " Leave a review to help the community.", Notification.Link.rental(r.getId()));
        if (depositHeld) {
            notifications.notify(r.getOwner(), Notification.Type.PAYMENT_DUE, "Settle the deposit",
                    "Refund or deduct the " + Money.format(r.getSecurityDeposit()) + " deposit for " + listing.getTitle() + ".",
                    Notification.Link.rental(r.getId()));
        }
        return new HandoffResult("RETURN", listing.getTitle(), BigDecimal.ZERO, lateDays, lateFee, r.getId(), null);
    }

    private HandoffResult verifySale(HandoffCode code, User me) {
        Sale s = sales.lockById(code.getSale().getId()).orElseThrow();
        String problem = problem(code, s, me);
        if (problem != null) {
            throw ApiException.badRequest(problem);
        }
        code.markVerified(s.getSeller());
        BigDecimal cash = deals.collectCash(null, s);
        s.complete();
        s.getListing().setStatus(Listing.Status.SOLD);
        if (s.getNegotiation() != null) {
            negotiations.closeOthers(s.getListing().getId(), s.getNegotiation().getId(), Negotiation.Status.OPEN,
                    Negotiation.Status.CLOSED);
        }
        notifications.notify(s.getBuyer(), Notification.Type.SALE_COMPLETED, "Purchase complete",
                "You received " + s.getListing().getTitle() + " for " + Money.format(s.getAgreedPrice()) + "."
                        + (cash.signum() > 0 ? " The payment was recorded as cash." : "") + " Leave a review for "
                        + s.getSeller().getFullName() + ".", Notification.Link.sale(s.getId()));
        return new HandoffResult("HANDOFF", s.getListing().getTitle(), cash, 0, BigDecimal.ZERO, null, s.getId());
    }

    private static void requireUntampered(String scannedPurpose, HandoffCode code) {
        if (scannedPurpose != null && !scannedPurpose.equals(code.getPurpose().name())) {
            throw ApiException.badRequest("This QR code has been tampered with.");
        }
    }

    /** Why this user cannot verify this rental code now, or null when everything is fine. */
    private static String problem(HandoffCode code, Rental r, User me) {
        String common = commonProblem(code, r.isOwner(me), r.getOwner().getFullName());
        if (common != null) {
            return common;
        }
        if (code.getPurpose() == HandoffCode.Purpose.PICKUP) {
            if (r.getStatus() != Rental.Status.AWAITING_PICKUP) {
                return "This booking is not waiting for pickup.";
            }
            if (LocalDate.now().isBefore(r.getStartDate())) {
                return "This booking starts on " + Format.date(r.getStartDate()) + ". Pickup can be confirmed from that day.";
            }
            if (LocalDate.now().isAfter(r.getEndDate())) {
                return "This booking ended on " + Format.date(r.getEndDate()) + " and can no longer be picked up.";
            }
        } else if (r.getStatus() != Rental.Status.ACTIVE) {
            return "This item is not currently out on loan.";
        }
        return null;
    }

    private static String problem(HandoffCode code, Sale s, User me) {
        String common = commonProblem(code, s.isSeller(me), s.getSeller().getFullName());
        if (common != null) {
            return common;
        }
        return s.getStatus() != Sale.Status.AWAITING_HANDOFF ? "This sale is not waiting for a handoff." : null;
    }

    private static String commonProblem(HandoffCode code, boolean isOwner, String ownerName) {
        if (!isOwner) {
            return "Only the item's owner (" + ownerName + ") can verify this handoff.";
        }
        if (code.getStatus() == HandoffCode.Status.VERIFIED) {
            return "This code was already used on " + Format.dateTime(code.getVerifiedAt()) + ". Each code works only once.";
        }
        if (code.getStatus() == HandoffCode.Status.REVOKED) {
            return "This code is no longer valid because the deal was cancelled.";
        }
        return null;
    }

    @Transactional(readOnly = true)
    public List<RecentHandoff> recent(User me) {
        return codes.findRecentVerifiedBy(me.getId(), HandoffCode.Status.VERIFIED, PageRequest.of(0, 8)).stream()
                .map(c -> c.getRental() != null
                        ? new RecentHandoff(c.getPurpose().name(), c.getRental().getListing().getTitle(),
                        c.getRental().getRenter().getFullName(), c.getVerifiedAt())
                        : new RecentHandoff(c.getPurpose().name(), c.getSale().getListing().getTitle(),
                        c.getSale().getBuyer().getFullName(), c.getVerifiedAt()))
                .toList();
    }
}
