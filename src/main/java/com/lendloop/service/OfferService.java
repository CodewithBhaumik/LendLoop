package com.lendloop.service;

import com.lendloop.dao.AvailabilityDao;
import com.lendloop.dao.ItemDao;
import com.lendloop.dao.MessageDao;
import com.lendloop.dao.NegotiationDao;
import com.lendloop.dao.OfferDao;
import com.lendloop.dao.RentalDao;
import com.lendloop.dao.SaleDao;
import com.lendloop.dao.UserDao;
import com.lendloop.database.Database;
import com.lendloop.model.ChatMessage;
import com.lendloop.model.Item;
import com.lendloop.model.ItemStatus;
import com.lendloop.model.ListingType;
import com.lendloop.model.Negotiation;
import com.lendloop.model.NegotiationStatus;
import com.lendloop.model.Notification;
import com.lendloop.model.NotificationType;
import com.lendloop.model.Offer;
import com.lendloop.model.OfferStatus;
import com.lendloop.model.Rental;
import com.lendloop.model.Sale;
import com.lendloop.model.User;
import com.lendloop.utils.AppConfig;
import com.lendloop.utils.DateUtil;
import com.lendloop.utils.Money;
import com.lendloop.utils.RentalPricing;
import com.lendloop.utils.ValidationUtil;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Bargaining: conversations, offers and counter-offers (OLX style), for sales, rentals and
 * free loans alike.
 *
 * <ul>
 *   <li>A buyer/renter sends an offer; the other side can accept, reject or counter.</li>
 *   <li>A new offer in a conversation supersedes the pending one: the other side's pending
 *       offer becomes COUNTERED, an own pending offer WITHDRAWN. So at most one offer is
 *       pending per conversation, and the full history stays visible.</li>
 *   <li>Offers expire after {@code offers.expiry-hours} if nobody answers.</li>
 *   <li>Accepting locks the listing row: a sold or reserved item cannot be accepted twice, and
 *       bookings cannot overlap. Conflicting pending offers are cancelled automatically.</li>
 * </ul>
 */
public class OfferService {

    /** Below this share of the asking price an offer is treated as spam. */
    private static final BigDecimal MIN_OFFER_SHARE = new BigDecimal("0.25");

    /** A conversation with everything the chat screen shows. */
    public record Conversation(Negotiation negotiation, Item item, List<ChatMessage> messages, List<Offer> offers,
                               List<Rental> rentals, List<Sale> sales) {
    }

    /** Price for a booking: the suggested rent and how it was calculated. */
    public record Quote(long days, BigDecimal amount, String breakdown, BigDecimal deposit) {
    }

    /** The deal created when an offer was accepted. */
    public record Deal(Integer rentalId, Integer saleId) {
    }

    private final NegotiationDao negotiationDao;
    private final OfferDao offerDao;
    private final MessageDao messageDao;
    private final ItemDao itemDao;
    private final RentalDao rentalDao;
    private final SaleDao saleDao;
    private final AvailabilityDao availabilityDao;
    private final UserDao userDao;
    private final DealService deals;
    private final NotificationService notifications;
    private final Session session;

    public OfferService(NegotiationDao negotiationDao, OfferDao offerDao, MessageDao messageDao, ItemDao itemDao,
                        RentalDao rentalDao, SaleDao saleDao, AvailabilityDao availabilityDao, UserDao userDao,
                        DealService deals, NotificationService notifications, Session session) {
        this.negotiationDao = negotiationDao;
        this.offerDao = offerDao;
        this.messageDao = messageDao;
        this.itemDao = itemDao;
        this.rentalDao = rentalDao;
        this.saleDao = saleDao;
        this.availabilityDao = availabilityDao;
        this.userDao = userDao;
        this.deals = deals;
        this.notifications = notifications;
        this.session = session;
    }

    // ---- reading --------------------------------------------------------------------------

    public List<Negotiation> conversations() {
        return negotiationDao.findForUser(session.require().getId());
    }

    /** Opens a conversation and marks the other side's messages as read. */
    public Conversation conversation(int negotiationId) {
        User me = session.require();
        Negotiation n = negotiationDao.findById(negotiationId, me.getId())
                .orElseThrow(() -> new ServiceException("This conversation no longer exists."));
        if (!n.isParty(me.getId()) && !me.isAdmin()) {
            throw new ServiceException("You can only open your own conversations.");
        }
        if (n.isParty(me.getId())) {
            messageDao.markRead(negotiationId, me.getId());
        }
        Item item = itemDao.findById(n.getItemId(), me.getId()).orElseThrow();
        return new Conversation(n, item, messageDao.findByNegotiation(negotiationId), offerDao.findByNegotiation(negotiationId),
                rentalDao.findByNegotiation(negotiationId), saleDao.findByNegotiation(negotiationId));
    }

    /** The user's conversation about an item, if one exists. */
    public Integer conversationIdFor(int itemId) {
        return negotiationDao.findId(itemId, session.require().getId()).orElse(null);
    }

    public int unreadMessages() {
        return messageDao.countUnread(session.require().getId());
    }

    /** Suggested rent for the chosen dates (the renter may still offer a different total). */
    public static Quote quote(Item item, LocalDate start, LocalDate end) {
        long days = RentalPricing.days(start, end);
        if (item.getListingType() != ListingType.RENT) {
            return new Quote(days, BigDecimal.ZERO, "Free", Money.zeroIfNull(item.getSecurityDeposit()));
        }
        return new Quote(days, RentalPricing.cost(item.getRentDaily(), item.getRentWeekly(), days),
                RentalPricing.breakdown(item.getRentDaily(), item.getRentWeekly(), days), item.getSecurityDeposit());
    }

    // ---- chatting -------------------------------------------------------------------------

    /** Starts (or continues) a conversation about a listing with a first message. */
    public int startConversation(int itemId, String text) {
        User me = Access.fresh(session, userDao);
        Access.requireCanTrade(me);
        String body = requireMessage(text);
        return Database.inTransaction(c -> {
            Item item = itemDao.lockForUpdate(c, itemId).orElseThrow(() -> new ServiceException("This listing no longer exists."));
            requireOtherPartyListing(item, me);
            if (item.getStatus() != ItemStatus.AVAILABLE && item.getStatus() != ItemStatus.RESERVED) {
                throw new ServiceException("This listing is not active any more.");
            }
            int negotiationId = negotiationDao.getOrCreate(c, itemId, me.getId());
            postMessage(c, negotiationId, me, item.getOwnerId(), item.getTitle(), body);
            return negotiationId;
        });
    }

    public void sendMessage(int negotiationId, String text) {
        User me = Access.fresh(session, userDao);
        String body = requireMessage(text);
        Database.inTransaction(c -> {
            Negotiation n = negotiationDao.lock(c, negotiationId)
                    .orElseThrow(() -> new ServiceException("This conversation no longer exists."));
            if (!n.isParty(me.getId())) {
                throw new ServiceException("You can only write in your own conversations.");
            }
            User other = userDao.findById(c, n.otherParty(me.getId())).orElseThrow();
            if (other.isSuspended()) {
                throw new ServiceException("This student's account is suspended, so messages can't be delivered.");
            }
            postMessage(c, negotiationId, me, other.getId(), n.getItemTitle(), body);
            return null;
        });
    }

    private void postMessage(Connection c, int negotiationId, User me, int recipient, String itemTitle, String body)
            throws SQLException {
        messageDao.insert(c, negotiationId, me.getId(), body);
        negotiationDao.touch(c, negotiationId);
    }

    private static String requireMessage(String text) {
        String body = text == null ? "" : text.trim();
        if (body.isEmpty()) {
            throw new ServiceException("Write a message first.");
        }
        if (body.length() > 1000) {
            throw new ServiceException("Messages can be at most 1000 characters.");
        }
        return body;
    }

    // ---- offers -----------------------------------------------------------------------------

    /**
     * The interested student sends an offer: a price for a sale, a total rent and dates for a
     * rental, or dates for a free loan (amount 0).
     *
     * @return the conversation id
     */
    public int makeOffer(int itemId, BigDecimal amount, LocalDate start, LocalDate end, String message) {
        User me = Access.fresh(session, userDao);
        Access.requireCanTrade(me);
        String note = optionalNote(message);
        return Database.inTransaction(c -> {
            Item item = itemDao.lockForUpdate(c, itemId).orElseThrow(() -> new ServiceException("This listing no longer exists."));
            requireOtherPartyListing(item, me);
            User owner = userDao.findById(c, item.getOwnerId()).orElseThrow();
            if (owner.isSuspended()) {
                throw new ServiceException("This listing is not available right now.");
            }
            BigDecimal value = validateTerms(c, item, amount, start, end, false);
            int negotiationId = negotiationDao.getOrCreate(c, itemId, me.getId());
            Negotiation n = negotiationDao.lock(c, negotiationId).orElseThrow();
            if (n.getStatus() == NegotiationStatus.AGREED && item.getListingType() == ListingType.SALE) {
                throw new ServiceException("You already agreed on this sale. Open the deal to continue.");
            }
            Integer parent = supersedePending(c, negotiationId, me.getId());
            offerDao.insert(c, negotiationId, me.getId(), value, start, end, note, parent, expiry());
            negotiationDao.setStatus(c, negotiationId, NegotiationStatus.OPEN);
            notifications.notify(c, item.getOwnerId(), parent == null ? NotificationType.OFFER_RECEIVED : NotificationType.OFFER_COUNTERED,
                    parent == null ? offerTitle(item) : "New counter-offer",
                    me.getFullName() + " " + describe(item, value, start, end) + ".",
                    Notification.Link.negotiation(negotiationId));
            return negotiationId;
        });
    }

    /** The recipient of a pending offer answers with different terms. */
    public void counterOffer(int offerId, BigDecimal amount, LocalDate start, LocalDate end, String message) {
        User me = Access.fresh(session, userDao);
        Access.requireCanTrade(me);
        String note = optionalNote(message);
        Database.inTransaction(c -> {
            Offer offer = offerDao.findById(offerId).orElseThrow(() -> new ServiceException("This offer no longer exists."));
            Negotiation n0 = negotiationDao.findById(c, offer.getNegotiationId()).orElseThrow();
            Item item = itemDao.lockForUpdate(c, n0.getItemId()).orElseThrow();
            Negotiation n = negotiationDao.lock(c, offer.getNegotiationId()).orElseThrow();
            Offer current = offerDao.lock(c, offerId).orElseThrow();
            requireRecipient(current, n, me);
            requireStillPending(c, current);
            BigDecimal value = validateTerms(c, item, amount, start, end, n.isOwner(me.getId()));
            if (value.compareTo(current.getAmount()) == 0 && sameDates(current, start, end)) {
                throw new ServiceException("Your counter-offer is the same as their offer. Accept it instead.");
            }
            offerDao.setStatus(c, offerId, OfferStatus.COUNTERED);
            offerDao.insert(c, n.getId(), me.getId(), value, start, end, note, offerId, expiry());
            negotiationDao.touch(c, n.getId());
            notifications.notify(c, current.getMadeBy(), NotificationType.OFFER_COUNTERED, "Counter-offer received",
                    me.getFullName() + " countered: " + describe(item, value, start, end) + ".",
                    Notification.Link.negotiation(n.getId()));
            return null;
        });
    }

    /**
     * Accepts a pending offer and creates the deal (rental/loan or sale) in the same database
     * transaction. Runs under the listing's row lock, so two acceptances can never both win.
     */
    public Deal acceptOffer(int offerId) {
        User me = Access.fresh(session, userDao);
        Access.requireCanTrade(me);
        return Database.inTransaction(c -> {
            Offer probe = offerDao.findById(offerId).orElseThrow(() -> new ServiceException("This offer no longer exists."));
            Negotiation n0 = negotiationDao.findById(c, probe.getNegotiationId()).orElseThrow();
            // Lock order everywhere: item, then negotiation, then offer.
            Item item = itemDao.lockForUpdate(c, n0.getItemId()).orElseThrow();
            Negotiation n = negotiationDao.lock(c, probe.getNegotiationId()).orElseThrow();
            Offer offer = offerDao.lock(c, offerId).orElseThrow();
            requireRecipient(offer, n, me);
            requireStillPending(c, offer);
            if (item.getStatus() != ItemStatus.AVAILABLE) {
                throw new ServiceException(item.getStatus() == ItemStatus.RESERVED || item.getStatus() == ItemStatus.SOLD
                        ? "This item has already been promised to someone else."
                        : "This listing is not active any more.");
            }
            User buyer = userDao.findById(c, n.getBuyerId()).orElseThrow();
            if (buyer.isSuspended() || buyer.isTradingRestricted()) {
                throw new ServiceException("This student can't trade at the moment, so the offer can't be accepted.");
            }
            Deal deal;
            if (item.getListingType() == ListingType.SALE) {
                if (saleDao.findOpenForItem(c, item.getId()).isPresent()) {
                    throw new ServiceException("This item has already been promised to someone else.");
                }
                deal = new Deal(null, deals.createSale(c, item, n.getBuyerId(), n.getId(), offer.getId(), offer.getAmount()));
                cancelConflicting(c, item, n.getId(), null, null, "it was sold to another student");
                negotiationDao.closeOthers(c, item.getId(), n.getId());
            } else {
                if (offer.getStartDate().isBefore(LocalDate.now())) {
                    throw new ServiceException("The requested dates have already started. Send a counter-offer with new dates.");
                }
                checkDatesFree(c, item, offer.getStartDate(), offer.getEndDate());
                deal = new Deal(deals.createRental(c, item, n.getBuyerId(), n.getId(), offer.getId(), offer.getStartDate(),
                        offer.getEndDate(), offer.getAmount()), null);
                cancelConflicting(c, item, n.getId(), offer.getStartDate(), offer.getEndDate(), "those dates were just booked");
            }
            offerDao.setStatus(c, offer.getId(), OfferStatus.ACCEPTED);
            negotiationDao.setStatus(c, n.getId(), NegotiationStatus.AGREED);
            String next = item.getListingType() == ListingType.SALE
                    ? "Pay now (simulated) or in cash, then show your QR code at the handoff."
                    : item.getListingType() == ListingType.RENT
                    ? "Pay the rent and deposit (simulated) or in cash, then show your QR code at pickup."
                    : "Show your QR code to the owner at pickup.";
            notifications.notify(c, offer.getMadeBy(), NotificationType.OFFER_ACCEPTED, "Offer accepted",
                    me.getFullName() + " accepted: " + describe(item, offer.getAmount(), offer.getStartDate(), offer.getEndDate())
                            + ". " + next,
                    deal.saleId() != null ? Notification.Link.sale(deal.saleId()) : Notification.Link.rental(deal.rentalId()));
            return deal;
        });
    }

    public void rejectOffer(int offerId, String reason) {
        User me = session.require();
        String note = optionalNote(reason);
        Database.inTransaction(c -> {
            Offer probe = offerDao.findById(offerId).orElseThrow(() -> new ServiceException("This offer no longer exists."));
            Negotiation n = negotiationDao.lock(c, probe.getNegotiationId()).orElseThrow();
            Offer offer = offerDao.lock(c, offerId).orElseThrow();
            requireRecipient(offer, n, me);
            requireStillPending(c, offer);
            offerDao.setStatus(c, offerId, OfferStatus.REJECTED);
            if (note != null) {
                messageDao.insert(c, n.getId(), me.getId(), note);
            }
            negotiationDao.touch(c, n.getId());
            notifications.notify(c, offer.getMadeBy(), NotificationType.OFFER_REJECTED, "Offer declined",
                    me.getFullName() + " declined your offer for " + n.getItemTitle() + (note != null ? ": " + note : "."),
                    Notification.Link.negotiation(n.getId()));
            return null;
        });
    }

    public void withdrawOffer(int offerId) {
        User me = session.require();
        Database.inTransaction(c -> {
            Offer probe = offerDao.findById(offerId).orElseThrow(() -> new ServiceException("This offer no longer exists."));
            Negotiation n = negotiationDao.lock(c, probe.getNegotiationId()).orElseThrow();
            Offer offer = offerDao.lock(c, offerId).orElseThrow();
            if (offer.getMadeBy() != me.getId()) {
                throw new ServiceException("You can only withdraw your own offers.");
            }
            if (offer.getStatus() != OfferStatus.PENDING) {
                throw new ServiceException("This offer is already " + offer.getStatus().getLabel().toLowerCase() + ".");
            }
            offerDao.setStatus(c, offerId, OfferStatus.WITHDRAWN);
            negotiationDao.touch(c, n.getId());
            notifications.notify(c, n.otherParty(me.getId()), NotificationType.OFFER_WITHDRAWN, "Offer withdrawn",
                    me.getFullName() + " withdrew their offer for " + n.getItemTitle() + ".",
                    Notification.Link.negotiation(n.getId()));
            return null;
        });
    }

    /** Background job: pending offers past their deadline become EXPIRED. */
    public int expireOffers() {
        return Database.inTransaction(c -> {
            List<OfferDao.PendingOffer> expired = offerDao.lockExpired(c);
            for (OfferDao.PendingOffer o : expired) {
                offerDao.setStatus(c, o.offerId(), OfferStatus.EXPIRED);
                notifications.notify(c, o.madeBy(), NotificationType.OFFER_EXPIRED, "Offer expired",
                        "Your offer for " + o.itemTitle() + " expired without an answer. You can send a new one.",
                        Notification.Link.negotiation(o.negotiationId()));
            }
            return expired.size();
        });
    }

    // ---- rules ------------------------------------------------------------------------------

    private static void requireOtherPartyListing(Item item, User me) {
        if (item.getOwnerId() == me.getId()) {
            throw new ServiceException("This is your own listing.");
        }
        if (item.getStatus() == ItemStatus.DELETED || item.getStatus() == ItemStatus.REMOVED) {
            throw new ServiceException("This listing is no longer available.");
        }
    }

    private static void requireRecipient(Offer offer, Negotiation n, User me) {
        if (!n.isParty(me.getId())) {
            throw new ServiceException("You are not part of this conversation.");
        }
        if (offer.getMadeBy() == me.getId()) {
            throw new ServiceException("You made this offer. Wait for the other student to answer, or withdraw it.");
        }
    }

    /**
     * Pending and not yet past its deadline. An offer past its deadline is refused here; the
     * background job then records it as EXPIRED and tells its sender.
     */
    private static void requireStillPending(Connection c, Offer offer) {
        if (offer.getStatus() != OfferStatus.PENDING) {
            throw new ServiceException("This offer is already " + offer.getStatus().getLabel().toLowerCase() + ".");
        }
        if (offer.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new ServiceException("This offer has expired. Send a new offer instead.");
        }
    }

    /**
     * Marks pending offers in the conversation as superseded by a new one.
     *
     * @return the other side's offer that the new one counters, or null
     */
    private Integer supersedePending(Connection c, int negotiationId, int myId) throws SQLException {
        Integer countered = null;
        for (Offer o : offerDao.lockPending(c, negotiationId)) {
            if (o.getMadeBy() == myId) {
                offerDao.setStatus(c, o.getId(), OfferStatus.WITHDRAWN);
            } else {
                offerDao.setStatus(c, o.getId(), OfferStatus.COUNTERED);
                countered = o.getId();
            }
        }
        return countered;
    }

    /**
     * Validates the terms of an offer or counter-offer and returns the normalised amount.
     *
     * @param byOwner true when the owner is countering (owners may ask up to the listed price)
     */
    private BigDecimal validateTerms(Connection c, Item item, BigDecimal amount, LocalDate start, LocalDate end, boolean byOwner)
            throws SQLException {
        if (item.getStatus() != ItemStatus.AVAILABLE) {
            throw new ServiceException(item.getStatus() == ItemStatus.RESERVED || item.getStatus() == ItemStatus.SOLD
                    ? "This item has already been promised to someone else."
                    : "This listing is not taking offers right now.");
        }
        if (item.getListingType() == ListingType.SALE) {
            BigDecimal price = item.getSalePrice();
            BigDecimal value = Money.of(Money.zeroIfNull(amount));
            if (value.signum() <= 0) {
                throw new ServiceException("Enter the amount you want to offer.");
            }
            if (!item.isNegotiable() && value.compareTo(price) != 0) {
                throw new ServiceException("The price is fixed at " + Money.format(price) + ".");
            }
            if (value.compareTo(price) > 0) {
                throw new ServiceException("An offer can't be higher than the listed price of " + Money.format(price) + ".");
            }
            if (value.compareTo(price.multiply(MIN_OFFER_SHARE).setScale(2, RoundingMode.HALF_UP)) < 0) {
                throw new ServiceException("That offer is too low. Offers must be at least 25% of the price ("
                        + Money.format(price.multiply(MIN_OFFER_SHARE)) + ").");
            }
            return value;
        }
        validateBookingDates(c, item, start, end);
        if (item.getListingType() == ListingType.FREE) {
            return BigDecimal.ZERO.setScale(2);
        }
        BigDecimal suggested = RentalPricing.cost(item.getRentDaily(), item.getRentWeekly(), start, end);
        BigDecimal value = amount == null ? suggested : Money.of(amount);
        if (!item.isNegotiable() && value.compareTo(suggested) != 0) {
            throw new ServiceException("The rent is fixed: " + Money.format(suggested) + " for these dates.");
        }
        if (value.compareTo(suggested) > 0) {
            throw new ServiceException("The rent for these dates is " + Money.format(suggested) + "; you can't offer more than that.");
        }
        if (value.compareTo(suggested.multiply(MIN_OFFER_SHARE).setScale(2, RoundingMode.HALF_UP)) < 0 || value.signum() <= 0) {
            throw new ServiceException("That offer is too low. Rent offers must be at least 25% of "
                    + Money.format(suggested) + ".");
        }
        return value;
    }

    private void validateBookingDates(Connection c, Item item, LocalDate start, LocalDate end) throws SQLException {
        if (start == null || end == null) {
            throw new ServiceException("Choose the start and end dates.");
        }
        if (end.isBefore(start)) {
            throw new ServiceException("The end date must be on or after the start date.");
        }
        LocalDate today = LocalDate.now();
        if (start.isBefore(today)) {
            throw new ServiceException("The start date can't be in the past.");
        }
        if (start.isAfter(today.plusDays(AppConfig.maxAdvanceBookingDays()))) {
            throw new ServiceException("Bookings can start at most " + AppConfig.maxAdvanceBookingDays() + " days ahead.");
        }
        long days = RentalPricing.days(start, end);
        if (days < item.getMinDays()) {
            throw new ServiceException("The minimum rental period for this item is " + DateUtil.days(item.getMinDays()) + ".");
        }
        if (days > item.getMaxDays()) {
            throw new ServiceException("You can book this item for at most " + DateUtil.days(item.getMaxDays()) + ".");
        }
        checkDatesFree(c, item, start, end);
    }

    private void checkDatesFree(Connection c, Item item, LocalDate start, LocalDate end) throws SQLException {
        if (rentalDao.overlaps(c, item.getId(), start, end)) {
            throw new ServiceException("Those dates are already booked. Pick dates that are free in the calendar.");
        }
        if (availabilityDao.overlaps(c, item.getId(), start, end)) {
            throw new ServiceException("The owner has blocked some of those dates. Pick other dates.");
        }
    }

    /** After a deal, pending offers that can no longer succeed are cancelled and their senders told why. */
    private void cancelConflicting(Connection c, Item item, int keepNegotiationId, LocalDate start, LocalDate end,
                                   String why) throws SQLException {
        for (OfferDao.PendingOffer o : offerDao.findPendingForItem(c, item.getId(), keepNegotiationId)) {
            boolean conflicts = start == null || o.startDate() == null
                    || (!o.startDate().isAfter(end) && !o.endDate().isBefore(start));
            if (!conflicts) {
                continue;
            }
            offerDao.setStatus(c, o.offerId(), OfferStatus.CANCELLED);
            notifications.notify(c, o.buyerId(), NotificationType.BOOKING_CANCELLED, "Offer closed",
                    "Your offer for " + item.getTitle() + " was closed because " + why + ".",
                    Notification.Link.negotiation(o.negotiationId()));
        }
    }

    private static boolean sameDates(Offer o, LocalDate start, LocalDate end) {
        return java.util.Objects.equals(o.getStartDate(), start) && java.util.Objects.equals(o.getEndDate(), end);
    }

    private static String optionalNote(String message) {
        String note = ValidationUtil.trimToNull(message);
        if (note != null && note.length() > 300) {
            throw new ServiceException("Keep the note under 300 characters.");
        }
        return note;
    }

    private static LocalDateTime expiry() {
        return LocalDateTime.now().plusHours(AppConfig.offerExpiryHours());
    }

    private static String offerTitle(Item item) {
        return item.getListingType() == ListingType.FREE ? "New borrow request" : "New offer";
    }

    /** "offered ₹1,000 for Casio calculator" / "asked to rent Tent for 3-5 Dec for ₹600". */
    static String describe(Item item, BigDecimal amount, LocalDate start, LocalDate end) {
        switch (item.getListingType()) {
            case SALE:
                return "offered " + Money.format(amount) + " for " + item.getTitle();
            case RENT:
                return "proposed " + Money.format(amount) + " to rent " + item.getTitle() + " for "
                        + DateUtil.range(start, end);
            default:
                return "asked to borrow " + item.getTitle() + " for " + DateUtil.range(start, end);
        }
    }
}
