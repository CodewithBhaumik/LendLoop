package com.lendloop.negotiation;

import com.lendloop.common.Refs;
import com.lendloop.listing.Listing;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Request and response bodies of the chat and offer endpoints. */
public final class NegotiationDtos {

    private NegotiationDtos() {
    }

    /** An offer: a price for a sale, a total rent with dates for a rental, or dates for a free loan. */
    public record OfferRequest(BigDecimal amount, LocalDate startDate, LocalDate endDate,
                               @Size(max = 300, message = "Keep the note under 300 characters.") String message) {
    }

    public record MessageRequest(@NotBlank(message = "Write a message first.")
                                 @Size(max = 1000, message = "Messages can be at most 1000 characters.") String body) {
    }

    public record ReasonRequest(@Size(max = 300) String reason) {
    }

    public record DealCreated(Long rentalId, Long saleId) {
    }

    public record OfferDto(Long id, Long madeById, String madeByName, BigDecimal amount, LocalDate startDate, LocalDate endDate,
                           String message, String status, Long parentOfferId, LocalDateTime expiresAt,
                           LocalDateTime respondedAt, LocalDateTime createdAt) {
        public static OfferDto of(Offer o) {
            return new OfferDto(o.getId(), o.getMadeBy().getId(), o.getMadeBy().getFullName(), o.getAmount(), o.getStartDate(),
                    o.getEndDate(), o.getMessage(), o.getStatus().name(), o.getParent() == null ? null : o.getParent().getId(),
                    o.getExpiresAt(), o.getRespondedAt(), o.getCreatedAt());
        }
    }

    public record MessageDto(Long id, Long senderId, String senderName, String body, LocalDateTime createdAt) {
        public static MessageDto of(ChatMessage m) {
            return new MessageDto(m.getId(), m.getSender().getId(), m.getSender().getFullName(), m.getBody(), m.getCreatedAt());
        }
    }

    /** The listing terms the chat screen needs to build offers. */
    public record Terms(Long listingId, String title, String type, String status, BigDecimal salePrice, BigDecimal rentDaily,
                        BigDecimal rentWeekly, BigDecimal deposit, BigDecimal lateFeeDaily, int minDays, int maxDays,
                        boolean negotiable) {
        public static Terms of(Listing l) {
            return new Terms(l.getId(), l.getTitle(), l.getType().name(), l.getStatus().name(), l.getSalePrice(), l.getRentDaily(),
                    l.getRentWeekly(), l.getSecurityDeposit(), l.getLateFeeDaily(), l.getMinDays(), l.getMaxDays(),
                    l.isNegotiable());
        }
    }

    /** One row of the Messages list. */
    public record Summary(Long id, Refs.ListingRef listing, BigDecimal listPrice, Refs.PersonRef other, boolean iAmOwner,
                          String status, String lastMessage, LocalDateTime lastActivityAt, long unread, OfferDto pendingOffer) {
    }

    /** A deal that came out of the conversation. */
    public record DealRef(String kind, Long id, String status, LocalDateTime createdAt) {
    }

    public record Conversation(Summary summary, Terms terms, List<MessageDto> messages, List<OfferDto> offers,
                               List<DealRef> deals) {
    }
}
