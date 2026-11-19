package com.lendloop.negotiation;

import com.lendloop.common.ApiException;
import com.lendloop.common.AppProperties;
import com.lendloop.common.Format;
import com.lendloop.common.Money;
import com.lendloop.common.RentalPricing;
import com.lendloop.common.Refs;
import com.lendloop.deal.DealService;
import com.lendloop.deal.Rental;
import com.lendloop.deal.RentalRepository;
import com.lendloop.deal.Sale;
import com.lendloop.deal.SaleRepository;
import com.lendloop.listing.AvailabilityBlockRepository;
import com.lendloop.listing.Listing;
import com.lendloop.listing.ListingRepository;
import com.lendloop.negotiation.NegotiationDtos.Conversation;
import com.lendloop.negotiation.NegotiationDtos.DealCreated;
import com.lendloop.negotiation.NegotiationDtos.DealRef;
import com.lendloop.negotiation.NegotiationDtos.MessageDto;
import com.lendloop.negotiation.NegotiationDtos.OfferDto;
import com.lendloop.negotiation.NegotiationDtos.OfferRequest;
import com.lendloop.negotiation.NegotiationDtos.Summary;
import com.lendloop.notification.Notification;
import com.lendloop.notification.NotificationService;
import com.lendloop.user.Access;
import com.lendloop.user.User;
import com.lendloop.user.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Bargaining (OLX style) for sales, rentals and free loans.
 *
 * <ul>
 *   <li>The interested student sends an offer; the other side accepts, rejects or counters.</li>
 *   <li>A new offer in a conversation supersedes the pending one (the other side's becomes
 *       COUNTERED, an own one WITHDRAWN), so at most one offer is pending and the full history stays.</li>
 *   <li>Offers expire after {@code lendloop.rules.offer-expiry-hours} without an answer.</li>
 *   <li>Accepting locks the listing row: a listing can't be sold twice and bookings can't overlap.
 *       Offers that can no longer succeed are cancelled automatically.</li>
 * </ul>
 * Lock order everywhere: listing, then negotiation, then offer.
 */
@Service
public class OfferService {

    /** Below this share of the asking price an offer is treated as spam. */
    private static final BigDecimal MIN_OFFER_SHARE = new BigDecimal("0.25");
    private static final Set<Rental.Status> OPEN_RENTALS = EnumSet.of(Rental.Status.AWAITING_PICKUP, Rental.Status.ACTIVE);

    private final NegotiationRepository negotiations;
    private final OfferRepository offers;
    private final ChatMessageRepository messages;
    private final ListingRepository listings;
    private final RentalRepository rentals;
    private final SaleRepository sales;
    private final AvailabilityBlockRepository blocks;
    private final UserRepository users;
    private final DealService deals;
    private final NotificationService notifications;
    private final AppProperties props;

    public OfferService(NegotiationRepository negotiations, OfferRepository offers, ChatMessageRepository messages,
                        ListingRepository listings, RentalRepository rentals, SaleRepository sales,
                        AvailabilityBlockRepository blocks, UserRepository users, DealService deals,
                        NotificationService notifications, AppProperties props) {
        this.negotiations = negotiations;
        this.offers = offers;
        this.messages = messages;
        this.listings = listings;
        this.rentals = rentals;
        this.sales = sales;
        this.blocks = blocks;
        this.users = users;
        this.deals = deals;
        this.notifications = notifications;
        this.props = props;
    }

    // ---- reading ----------------------------------------------------------------------------

    @Transactional(readOnly = true)
    public List<Summary> conversations(User me) {
        List<Negotiation> list = negotiations.findForUser(me.getId());
        if (list.isEmpty()) {
            return List.of();
        }
        List<Long> ids = list.stream().map(Negotiation::getId).toList();
        Map<Long, String> last = new HashMap<>();
        messages.findLatest(ids).forEach(m -> last.put(m.getNegotiation().getId(), m.getBody()));
        Map<Long, Long> unread = new HashMap<>();
        messages.countUnreadPerConversation(ids, me.getId()).forEach(row -> unread.put((Long) row[0], (Long) row[1]));
        Map<Long, Offer> pending = new HashMap<>();
        offers.findByNegotiationsAndStatus(ids, Offer.Status.PENDING).forEach(o -> pending.put(o.getNegotiation().getId(), o));
        return list.stream().map(n -> summary(n, me, last.get(n.getId()), unread.getOrDefault(n.getId(), 0L),
                pending.get(n.getId()))).toList();
    }

    /** Opens a conversation and marks the other side's messages as read. */
    @Transactional
    public Conversation conversation(User me, Long id) {
        Negotiation n = negotiations.findWithDetailsById(id).orElseThrow(() -> ApiException.notFound("This conversation no longer exists."));
        if (!n.isParty(me) && !me.isAdmin()) {
            throw ApiException.forbidden("You can only open your own conversations.");
        }
        if (n.isParty(me)) {
            messages.markRead(id, me.getId(), LocalDateTime.now());
        }
        List<OfferDto> history = offers.findByNegotiationIdOrderByCreatedAtAscIdAsc(id).stream().map(OfferDto::of).toList();
        OfferDto pending = history.stream().filter(o -> o.status().equals("PENDING")).reduce((a, b) -> b).orElse(null);
        List<MessageDto> chat = messages.findByNegotiationIdOrderByCreatedAtAscIdAsc(id).stream().map(MessageDto::of).toList();
        List<DealRef> dealRefs = new ArrayList<>();
        rentals.findByNegotiationIdOrderByCreatedAtDesc(id)
                .forEach(r -> dealRefs.add(new DealRef("RENTAL", r.getId(), r.getStatus().name(), r.getCreatedAt())));
        sales.findByNegotiationIdOrderByCreatedAtDesc(id)
                .forEach(s -> dealRefs.add(new DealRef("SALE", s.getId(), s.getStatus().name(), s.getCreatedAt())));
        dealRefs.sort(Comparator.comparing(DealRef::createdAt).reversed());
        Summary summary = new Summary(n.getId(), Refs.ListingRef.of(n.getListing()), n.getListing().getHeadlinePrice(),
                Refs.PersonRef.of(n.otherParty(me)), n.isOwner(me), n.getStatus().name(),
                chat.isEmpty() ? null : chat.get(chat.size() - 1).body(), n.getLastActivityAt(), 0, pending);
        return new Conversation(summary, NegotiationDtos.Terms.of(n.getListing()), chat, history, dealRefs);
    }

    @Transactional(readOnly = true)
    public long unreadMessages(User me) {
        return messages.countUnread(me.getId());
    }

    @Transactional(readOnly = true)
    public long offersToAnswer(User me) {
        return offers.countToAnswer(me.getId(), Offer.Status.PENDING, LocalDateTime.now());
    }

    @Transactional(readOnly = true)
    public boolean hasPendingOffers(Long listingId) {
        return offers.existsForListing(listingId, Offer.Status.PENDING);
    }

    private static Summary summary(Negotiation n, User me, String lastMessage, long unread, Offer pending) {
        return new Summary(n.getId(), Refs.ListingRef.of(n.getListing()), n.getListing().getHeadlinePrice(),
                Refs.PersonRef.of(n.otherParty(me)), n.isOwner(me), n.getStatus().name(), lastMessage, n.getLastActivityAt(),
                unread, pending == null ? null : OfferDto.of(pending));
    }

    // ---- chatting -----------------------------------------------------------------------------

    /** Starts (or continues) the conversation about a listing with a first message. */
    @Transactional
    public Long startConversation(User me, Long listingId, String body) {
        User buyer = freshTrader(me);
        Listing listing = listings.lockById(listingId).orElseThrow(() -> ApiException.notFound("This listing no longer exists."));
        requireOtherPartyListing(listing, buyer);
        if (listing.getStatus() != Listing.Status.AVAILABLE && listing.getStatus() != Listing.Status.RESERVED) {
            throw ApiException.badRequest("This listing is not active any more.");
        }
        Negotiation n = getOrCreate(listing, buyer);
        messages.save(new ChatMessage(n, buyer, body.trim()));
        n.touch();
        return n.getId();
    }

    @Transactional
    public void sendMessage(User me, Long negotiationId, String body) {
        User sender = users.findById(me.getId()).orElseThrow();
        Negotiation n = negotiations.lockById(negotiationId).orElseThrow(() -> ApiException.notFound("This conversation no longer exists."));
        if (!n.isParty(sender)) {
            throw ApiException.forbidden("You can only write in your own conversations.");
        }
        if (n.otherParty(sender).isSuspended()) {
            throw ApiException.badRequest("This student's account is suspended, so messages can't be delivered.");
        }
        messages.save(new ChatMessage(n, sender, body.trim()));
        n.touch();
    }

    // ---- offers ---------------------------------------------------------------------------------

    /**
     * The interested student makes an offer. Returns the conversation id.
     */
    @Transactional
    public Long makeOffer(User me, Long listingId, OfferRequest r) {
        User buyer = freshTrader(me);
        Listing listing = listings.lockById(listingId).orElseThrow(() -> ApiException.notFound("This listing no longer exists."));
        requireOtherPartyListing(listing, buyer);
        if (listing.getOwner().isSuspended()) {
            throw ApiException.badRequest("This listing is not available right now.");
        }
        BigDecimal amount = validateTerms(listing, r.amount(), r.startDate(), r.endDate());
        Negotiation n = getOrCreate(listing, buyer);
        if (n.getStatus() == Negotiation.Status.AGREED && listing.getType() == Listing.Type.SALE) {
            throw ApiException.badRequest("You already agreed on this sale. Open the deal to continue.");
        }
        Offer countered = supersedePending(n, buyer);
        offers.save(new Offer(n, buyer, amount, r.startDate(), r.endDate(), note(r.message()), countered, expiry()));
        n.setStatus(Negotiation.Status.OPEN);
        notifications.notify(listing.getOwner(),
                countered == null ? Notification.Type.OFFER_RECEIVED : Notification.Type.OFFER_COUNTERED,
                countered == null ? (listing.getType() == Listing.Type.FREE ? "New borrow request" : "New offer") : "New counter-offer",
                buyer.getFullName() + " " + describe(listing, amount, r.startDate(), r.endDate()) + ".",
                Notification.Link.negotiation(n.getId()));
        return n.getId();
    }

    /** The recipient of a pending offer answers with different terms. */
    @Transactional
    public void counterOffer(User me, Long offerId, OfferRequest r) {
        User actor = freshTrader(me);
        Offer current = lockOfferWithListing(offerId);
        Negotiation n = current.getNegotiation();
        Listing listing = n.getListing();
        requireRecipient(current, n, actor);
        requireStillPending(current);
        BigDecimal amount = validateTerms(listing, r.amount(), r.startDate(), r.endDate());
        if (amount.compareTo(current.getAmount()) == 0 && Objects.equals(current.getStartDate(), r.startDate())
                && Objects.equals(current.getEndDate(), r.endDate())) {
            throw ApiException.badRequest("Your counter-offer is the same as their offer. Accept it instead.");
        }
        current.close(Offer.Status.COUNTERED);
        offers.save(new Offer(n, actor, amount, r.startDate(), r.endDate(), note(r.message()), current, expiry()));
        n.touch();
        notifications.notify(current.getMadeBy(), Notification.Type.OFFER_COUNTERED, "Counter-offer received",
                actor.getFullName() + " countered: " + describe(listing, amount, r.startDate(), r.endDate()) + ".",
                Notification.Link.negotiation(n.getId()));
    }

    /**
     * Accepts a pending offer and creates the deal (rental/loan or sale) in the same transaction,
     * under the listing's row lock, so two acceptances can never both win.
     */
    @Transactional
    public DealCreated acceptOffer(User me, Long offerId) {
        User actor = freshTrader(me);
        Offer offer = lockOfferWithListing(offerId);
        Negotiation n = offer.getNegotiation();
        Listing listing = n.getListing();
        requireRecipient(offer, n, actor);
        requireStillPending(offer);
        if (listing.getStatus() != Listing.Status.AVAILABLE) {
            throw ApiException.conflict(listing.getStatus() == Listing.Status.RESERVED || listing.getStatus() == Listing.Status.SOLD
                    ? "This item has already been promised to someone else." : "This listing is not active any more.");
        }
        User buyer = n.getBuyer();
        if (buyer.isSuspended() || buyer.isTradingRestricted()) {
            throw ApiException.badRequest("This student can't trade at the moment, so the offer can't be accepted.");
        }
        DealCreated deal;
        if (listing.getType() == Listing.Type.SALE) {
            if (sales.findOpenForListing(listing.getId(), Sale.Status.CANCELLED).isPresent()) {
                throw ApiException.conflict("This item has already been promised to someone else.");
            }
            Sale sale = deals.createSale(listing, buyer, n, offer, offer.getAmount());
            deal = new DealCreated(null, sale.getId());
            cancelConflicting(listing, n, null, null, "it was sold to another student");
            negotiations.closeOthers(listing.getId(), n.getId(), Negotiation.Status.OPEN, Negotiation.Status.CLOSED);
        } else {
            if (offer.getStartDate().isBefore(LocalDate.now())) {
                throw ApiException.badRequest("The requested dates have already started. Send a counter-offer with new dates.");
            }
            checkDatesFree(listing, offer.getStartDate(), offer.getEndDate());
            Rental rental = deals.createRental(listing, buyer, n, offer, offer.getStartDate(), offer.getEndDate(), offer.getAmount());
            deal = new DealCreated(rental.getId(), null);
            cancelConflicting(listing, n, offer.getStartDate(), offer.getEndDate(), "those dates were just booked");
        }
        offer.close(Offer.Status.ACCEPTED);
        n.setStatus(Negotiation.Status.AGREED);
        String next = switch (listing.getType()) {
            case SALE -> "Pay now (simulated) or in cash, then show your QR code at the handoff.";
            case RENT -> "Pay the rent and deposit (simulated) or in cash, then show your QR code at pickup.";
            case FREE -> "Show your QR code to the owner at pickup.";
        };
        notifications.notify(offer.getMadeBy(), Notification.Type.OFFER_ACCEPTED, "Offer accepted",
                actor.getFullName() + " accepted: " + describe(listing, offer.getAmount(), offer.getStartDate(), offer.getEndDate())
                        + ". " + next,
                deal.saleId() != null ? Notification.Link.sale(deal.saleId()) : Notification.Link.rental(deal.rentalId()));
        return deal;
    }

    @Transactional
    public void rejectOffer(User me, Long offerId, String reason) {
        User actor = users.findById(me.getId()).orElseThrow();
        Offer offer = lockOfferInNegotiation(offerId);
        Negotiation n = offer.getNegotiation();
        requireRecipient(offer, n, actor);
        requireStillPending(offer);
        offer.close(Offer.Status.REJECTED);
        String note = note(reason);
        if (note != null) {
            messages.save(new ChatMessage(n, actor, note));
        }
        n.touch();
        notifications.notify(offer.getMadeBy(), Notification.Type.OFFER_REJECTED, "Offer declined",
                actor.getFullName() + " declined your offer for " + n.getListing().getTitle() + (note != null ? ": " + note : "."),
                Notification.Link.negotiation(n.getId()));
    }

    @Transactional
    public void withdrawOffer(User me, Long offerId) {
        User actor = users.findById(me.getId()).orElseThrow();
        Offer offer = lockOfferInNegotiation(offerId);
        Negotiation n = offer.getNegotiation();
        if (!offer.isMadeBy(actor)) {
            throw ApiException.forbidden("You can only withdraw your own offers.");
        }
        if (!offer.isPending()) {
            throw ApiException.badRequest("This offer is already " + offer.getStatus().name().toLowerCase() + ".");
        }
        offer.close(Offer.Status.WITHDRAWN);
        n.touch();
        notifications.notify(n.otherParty(actor), Notification.Type.OFFER_WITHDRAWN, "Offer withdrawn",
                actor.getFullName() + " withdrew their offer for " + n.getListing().getTitle() + ".",
                Notification.Link.negotiation(n.getId()));
    }

    /** Background job: pending offers past their deadline become EXPIRED and their senders are told. */
    @Transactional
    public int expireOffers() {
        List<Offer> expired = offers.lockExpired(Offer.Status.PENDING, LocalDateTime.now());
        for (Offer o : expired) {
            o.close(Offer.Status.EXPIRED);
            notifications.notify(o.getMadeBy(), Notification.Type.OFFER_EXPIRED, "Offer expired",
                    "Your offer for " + o.getNegotiation().getListing().getTitle()
                            + " expired without an answer. You can send a new one.",
                    Notification.Link.negotiation(o.getNegotiation().getId()));
        }
        return expired.size();
    }

    /**
     * Cancels every pending offer on a listing that is going away (deleted, expired or removed
     * by an admin) and closes the conversations. Call while holding the listing lock.
     */
    @Transactional
    public void cancelPendingOffers(Listing listing, String why) {
        for (Offer o : offers.findByListingAndStatus(listing.getId(), Offer.Status.PENDING, -1L)) {
            o.close(Offer.Status.CANCELLED);
            Negotiation n = o.getNegotiation();
            n.setStatus(Negotiation.Status.CLOSED);
            notifications.notify(n.getBuyer(), Notification.Type.BOOKING_CANCELLED, "Offer closed",
                    "Your conversation about " + listing.getTitle() + " was closed. " + why,
                    Notification.Link.negotiation(n.getId()));
        }
    }

    // ---- rules ------------------------------------------------------------------------------------

    private User freshTrader(User me) {
        User user = users.findById(me.getId()).orElseThrow();
        Access.requireCanTrade(user);
        return user;
    }

    /** Locks listing, negotiation and offer in the fixed order and returns the fresh offer. */
    private Offer lockOfferWithListing(Long offerId) {
        Long negotiationId = offers.findNegotiationId(offerId).orElseThrow(() -> ApiException.notFound("This offer no longer exists."));
        Long listingId = negotiations.findListingId(negotiationId).orElseThrow();
        listings.lockById(listingId);
        negotiations.lockById(negotiationId);
        return offers.lockById(offerId).orElseThrow();
    }

    /** Locks negotiation and offer (enough for rejecting or withdrawing). */
    private Offer lockOfferInNegotiation(Long offerId) {
        Long negotiationId = offers.findNegotiationId(offerId).orElseThrow(() -> ApiException.notFound("This offer no longer exists."));
        negotiations.lockById(negotiationId);
        return offers.lockById(offerId).orElseThrow();
    }

    private Negotiation getOrCreate(Listing listing, User buyer) {
        return negotiations.findIdByListingAndBuyer(listing.getId(), buyer.getId())
                .flatMap(negotiations::lockById)
                .orElseGet(() -> negotiations.save(new Negotiation(listing, buyer)));
    }

    private static void requireOtherPartyListing(Listing listing, User me) {
        if (listing.isOwnedBy(me)) {
            throw ApiException.badRequest("This is your own listing.");
        }
        if (listing.getStatus() == Listing.Status.DELETED || listing.getStatus() == Listing.Status.REMOVED) {
            throw ApiException.notFound("This listing is no longer available.");
        }
    }

    private static void requireRecipient(Offer offer, Negotiation n, User me) {
        if (!n.isParty(me)) {
            throw ApiException.forbidden("You are not part of this conversation.");
        }
        if (offer.isMadeBy(me)) {
            throw ApiException.badRequest("You made this offer. Wait for the other student to answer, or withdraw it.");
        }
    }

    /** Pending and not past its deadline. Expired offers are recorded as EXPIRED by the background job. */
    private static void requireStillPending(Offer offer) {
        if (!offer.isPending()) {
            throw ApiException.badRequest("This offer is already " + offer.getStatus().name().toLowerCase() + ".");
        }
        if (offer.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw ApiException.badRequest("This offer has expired. Send a new offer instead.");
        }
    }

    /** Marks the pending offers of the conversation as superseded; returns the other side's offer that is countered. */
    private Offer supersedePending(Negotiation n, User me) {
        Offer countered = null;
        for (Offer o : offers.lockByNegotiationAndStatus(n.getId(), Offer.Status.PENDING)) {
            if (o.isMadeBy(me)) {
                o.close(Offer.Status.WITHDRAWN);
            } else {
                o.close(Offer.Status.COUNTERED);
                countered = o;
            }
        }
        return countered;
    }

    /** Validates an offer or counter-offer against the listing's terms and returns the amount to store. */
    BigDecimal validateTerms(Listing listing, BigDecimal amount, LocalDate start, LocalDate end) {
        if (listing.getStatus() != Listing.Status.AVAILABLE) {
            throw ApiException.badRequest(listing.getStatus() == Listing.Status.RESERVED || listing.getStatus() == Listing.Status.SOLD
                    ? "This item has already been promised to someone else." : "This listing is not taking offers right now.");
        }
        if (listing.getType() == Listing.Type.SALE) {
            BigDecimal price = listing.getSalePrice();
            BigDecimal value = Money.of(Money.zeroIfNull(amount));
            if (value.signum() <= 0) {
                throw ApiException.badRequest("Enter the amount you want to offer.");
            }
            if (!listing.isNegotiable() && value.compareTo(price) != 0) {
                throw ApiException.badRequest("The price is fixed at " + Money.format(price) + ".");
            }
            if (value.compareTo(price) > 0) {
                throw ApiException.badRequest("An offer can't be higher than the listed price of " + Money.format(price) + ".");
            }
            requireNotTooLow(value, price);
            return value;
        }
        validateBookingDates(listing, start, end);
        if (listing.getType() == Listing.Type.FREE) {
            return BigDecimal.ZERO.setScale(2);
        }
        BigDecimal suggested = RentalPricing.cost(listing.getRentDaily(), listing.getRentWeekly(), start, end);
        BigDecimal value = amount == null ? suggested : Money.of(amount);
        if (!listing.isNegotiable() && value.compareTo(suggested) != 0) {
            throw ApiException.badRequest("The rent is fixed: " + Money.format(suggested) + " for these dates.");
        }
        if (value.compareTo(suggested) > 0) {
            throw ApiException.badRequest("The rent for these dates is " + Money.format(suggested) + "; you can't offer more.");
        }
        requireNotTooLow(value, suggested);
        return value;
    }

    private static void requireNotTooLow(BigDecimal value, BigDecimal reference) {
        BigDecimal minimum = reference.multiply(MIN_OFFER_SHARE).setScale(2, RoundingMode.HALF_UP);
        if (value.signum() <= 0 || value.compareTo(minimum) < 0) {
            throw ApiException.badRequest("That offer is too low. Offers must be at least 25% of " + Money.format(reference)
                    + " (" + Money.format(minimum) + ").");
        }
    }

    private void validateBookingDates(Listing listing, LocalDate start, LocalDate end) {
        if (start == null || end == null) {
            throw ApiException.badRequest("Choose the start and end dates.");
        }
        if (end.isBefore(start)) {
            throw ApiException.badRequest("The end date must be on or after the start date.");
        }
        LocalDate today = LocalDate.now();
        if (start.isBefore(today)) {
            throw ApiException.badRequest("The start date can't be in the past.");
        }
        int maxAdvance = props.rules().maxAdvanceBookingDays();
        if (start.isAfter(today.plusDays(maxAdvance))) {
            throw ApiException.badRequest("Bookings can start at most " + maxAdvance + " days ahead.");
        }
        long days = RentalPricing.days(start, end);
        if (days < listing.getMinDays()) {
            throw ApiException.badRequest("The minimum rental period for this item is " + Format.days(listing.getMinDays()) + ".");
        }
        if (days > listing.getMaxDays()) {
            throw ApiException.badRequest("You can book this item for at most " + Format.days(listing.getMaxDays()) + ".");
        }
        checkDatesFree(listing, start, end);
    }

    private void checkDatesFree(Listing listing, LocalDate start, LocalDate end) {
        if (rentals.overlaps(listing.getId(), OPEN_RENTALS, start, end)) {
            throw ApiException.conflict("Those dates are already booked. Pick dates that are free in the calendar.");
        }
        if (blocks.overlaps(listing.getId(), start, end)) {
            throw ApiException.badRequest("The owner has blocked some of those dates. Pick other dates.");
        }
    }

    /** After a deal, pending offers that can no longer succeed are cancelled and their senders told why. */
    private void cancelConflicting(Listing listing, Negotiation keep, LocalDate start, LocalDate end, String why) {
        for (Offer o : offers.findByListingAndStatus(listing.getId(), Offer.Status.PENDING, keep.getId())) {
            boolean conflicts = start == null || o.getStartDate() == null
                    || (!o.getStartDate().isAfter(end) && !o.getEndDate().isBefore(start));
            if (conflicts) {
                o.close(Offer.Status.CANCELLED);
                notifications.notify(o.getNegotiation().getBuyer(), Notification.Type.BOOKING_CANCELLED, "Offer closed",
                        "Your offer for " + listing.getTitle() + " was closed because " + why + ".",
                        Notification.Link.negotiation(o.getNegotiation().getId()));
            }
        }
    }

    private LocalDateTime expiry() {
        return LocalDateTime.now().plusHours(props.rules().offerExpiryHours());
    }

    private static String note(String message) {
        return message == null || message.isBlank() ? null : message.trim();
    }

    /** "offered ₹1,000 for ...", "proposed ₹600 to rent ... for 3 - 5 Dec", "asked to borrow ... for ...". */
    static String describe(Listing listing, BigDecimal amount, LocalDate start, LocalDate end) {
        return switch (listing.getType()) {
            case SALE -> "offered " + Money.format(amount) + " for " + listing.getTitle();
            case RENT -> "proposed " + Money.format(amount) + " to rent " + listing.getTitle() + " for " + Format.range(start, end);
            case FREE -> "asked to borrow " + listing.getTitle() + " for " + Format.range(start, end);
        };
    }
}
