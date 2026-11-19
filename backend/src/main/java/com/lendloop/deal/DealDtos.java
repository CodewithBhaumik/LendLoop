package com.lendloop.deal;

import com.lendloop.common.RentalPricing;
import com.lendloop.common.Refs;
import com.lendloop.user.User;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Request and response bodies of the deal, payment and handoff endpoints. */
public final class DealDtos {

    private DealDtos() {
    }

    public record RentalDto(Long id, String kind, String status, String state, Refs.ListingRef listing, Refs.PersonRef owner,
                            Refs.PersonRef renter, LocalDate startDate, LocalDate endDate, long days, BigDecimal rentalCharge,
                            BigDecimal deposit, BigDecimal lateFeeDaily, BigDecimal lateFeeCharged, BigDecimal depositDeduction,
                            String deductionReason, String depositStatus, BigDecimal amountDue, LocalDateTime pickedUpAt,
                            LocalDateTime returnedAt, String cancelReason, String cancelledBy, boolean iAmOwner,
                            boolean reviewedByMe, Long negotiationId, LocalDateTime createdAt) {

        public static RentalDto of(Rental r, User me, BigDecimal amountDue, boolean reviewedByMe) {
            String state = r.isOverdue() ? "OVERDUE" : r.getStatus().name();
            return new RentalDto(r.getId(), r.getKind().name(), r.getStatus().name(), state, Refs.ListingRef.of(r.getListing()),
                    Refs.PersonRef.of(r.getOwner()), Refs.PersonRef.of(r.getRenter()), r.getStartDate(), r.getEndDate(),
                    RentalPricing.days(r.getStartDate(), r.getEndDate()), r.getRentalCharge(), r.getSecurityDeposit(),
                    r.getLateFeeDaily(), r.getLateFeeCharged(), r.getDepositDeduction(), r.getDeductionReason(),
                    r.getDepositStatus().name(), amountDue, r.getPickedUpAt(), r.getReturnedAt(), r.getCancelReason(),
                    r.getCancelledBy() == null ? (r.getStatus() == Rental.Status.CANCELLED ? "LendLoop" : null)
                            : r.getCancelledBy().getFullName(),
                    r.isOwner(me), reviewedByMe, r.getNegotiation() == null ? null : r.getNegotiation().getId(), r.getCreatedAt());
        }
    }

    public record SaleDto(Long id, String status, Refs.ListingRef listing, Refs.PersonRef seller, Refs.PersonRef buyer,
                          BigDecimal listedPrice, BigDecimal agreedPrice, String paymentStatus, LocalDateTime handedOverAt,
                          String cancelReason, String cancelledBy, boolean iAmSeller, boolean reviewedByMe, Long negotiationId,
                          LocalDateTime createdAt) {

        public static SaleDto of(Sale s, User me, String paymentStatus, boolean reviewedByMe) {
            return new SaleDto(s.getId(), s.getStatus().name(), Refs.ListingRef.of(s.getListing()), Refs.PersonRef.of(s.getSeller()),
                    Refs.PersonRef.of(s.getBuyer()), s.getListedPrice(), s.getAgreedPrice(), paymentStatus, s.getHandedOverAt(),
                    s.getCancelReason(),
                    s.getCancelledBy() == null ? (s.getStatus() == Sale.Status.CANCELLED ? "LendLoop" : null)
                            : s.getCancelledBy().getFullName(),
                    s.isSeller(me), reviewedByMe, s.getNegotiation() == null ? null : s.getNegotiation().getId(), s.getCreatedAt());
        }
    }

    public record PaymentDto(Long id, String receiptNo, String purpose, BigDecimal amount, String method, String status,
                             String reference, Refs.PersonRef payer, Refs.PersonRef payee, Long rentalId, Long saleId,
                             String itemTitle, LocalDateTime createdAt, LocalDateTime paidAt) {

        public static PaymentDto of(Payment p) {
            String title = p.getRental() != null ? p.getRental().getListing().getTitle()
                    : p.getSale() != null ? p.getSale().getListing().getTitle() : null;
            return new PaymentDto(p.getId(), p.getReceiptNo(), p.getPurpose().name(), p.getAmount(),
                    p.getMethod() == null ? null : p.getMethod().name(), p.getStatus().name(), p.getReference(),
                    Refs.PersonRef.of(p.getPayer()), Refs.PersonRef.of(p.getPayee()),
                    p.getRental() == null ? null : p.getRental().getId(), p.getSale() == null ? null : p.getSale().getId(),
                    title, p.getCreatedAt(), p.getPaidAt());
        }
    }

    /** The QR handoff code the customer shows. */
    public record CodeDto(String purpose, String token, String displayCode, String payload) {
        public static CodeDto of(HandoffCode c) {
            return c == null ? null : new CodeDto(c.getPurpose().name(), c.getToken(), c.getDisplayCode(), c.getPayload());
        }
    }

    public record RentalDetail(RentalDto rental, List<PaymentDto> payments, CodeDto code) {
    }

    public record SaleDetail(SaleDto sale, List<PaymentDto> payments, CodeDto code) {
    }

    public record Deals(List<RentalDto> rentals, List<SaleDto> sales) {
    }

    /** How a deposit would be settled: late fee and damage come out of the deposit first. */
    public record Settlement(BigDecimal deposit, BigDecimal lateFee, BigDecimal damage, BigDecimal deductedFromDeposit,
                             BigDecimal refund, BigDecimal stillOwed) {
    }

    public record SettleRequest(BigDecimal damage, @Size(max = 250) String reason) {
    }

    public record CancelRequest(@NotBlank(message = "Tell the other student why you are cancelling.")
                                @Size(min = 5, max = 300, message = "Use 5 to 300 characters.") String reason) {
    }

    public record CodeRequest(@NotBlank(message = "Scan the QR code or type the 12-character code.") String code) {
    }

    /** What the owner sees after scanning, before confirming. */
    public record HandoffPreview(String purpose, String itemTitle, String customerName, String dealReference, boolean canVerify,
                                 String problem, BigDecimal cashToCollect, long lateDays, BigDecimal lateFee,
                                 LocalDate startDate, LocalDate endDate, BigDecimal deposit) {
    }

    public record HandoffResult(String purpose, String itemTitle, BigDecimal cashCollected, long lateDays, BigDecimal lateFee,
                                Long rentalId, Long saleId) {
    }

    public record RecentHandoff(String purpose, String itemTitle, String customerName, LocalDateTime verifiedAt) {
    }
}
