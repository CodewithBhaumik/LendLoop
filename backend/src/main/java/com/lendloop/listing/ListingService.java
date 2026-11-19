package com.lendloop.listing;

import com.lendloop.catalog.CampusLocationRepository;
import com.lendloop.catalog.CategoryRepository;
import com.lendloop.common.ApiException;
import com.lendloop.common.AppProperties;
import com.lendloop.common.FileStorageService;
import com.lendloop.common.Money;
import com.lendloop.common.RentalPricing;
import com.lendloop.deal.Rental;
import com.lendloop.deal.RentalRepository;
import com.lendloop.deal.Sale;
import com.lendloop.deal.SaleRepository;
import com.lendloop.negotiation.NegotiationRepository;
import com.lendloop.negotiation.OfferService;
import com.lendloop.notification.Notification;
import com.lendloop.notification.NotificationService;
import com.lendloop.user.Access;
import com.lendloop.user.User;
import com.lendloop.user.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Browsing, managing and saving listings, plus the discovery features (trending, picks, price insight). */
@Service
public class ListingService {

    private static final Set<Rental.Status> OPEN_RENTALS = EnumSet.of(Rental.Status.AWAITING_PICKUP, Rental.Status.ACTIVE);
    /** Words too generic to decide that two listings are the same kind of item. */
    private static final Set<String> STOP_WORDS = Set.of("with", "and", "for", "set", "pack", "pair", "combo", "size",
            "new", "used", "good", "kit", "the", "rent", "sale", "edition", "inch");

    private final ListingRepository listings;
    private final CategoryRepository categories;
    private final CampusLocationRepository locations;
    private final AvailabilityBlockRepository blocks;
    private final WishlistItemRepository wishlist;
    private final ListingViewRepository views;
    private final RentalRepository rentals;
    private final SaleRepository sales;
    private final NegotiationRepository negotiations;
    private final UserRepository users;
    private final OfferService offers;
    private final NotificationService notifications;
    private final FileStorageService files;
    private final ListingCards cards;
    private final AppProperties props;

    public ListingService(ListingRepository listings, CategoryRepository categories, CampusLocationRepository locations,
                          AvailabilityBlockRepository blocks, WishlistItemRepository wishlist, ListingViewRepository views,
                          RentalRepository rentals, SaleRepository sales, NegotiationRepository negotiations,
                          UserRepository users, OfferService offers, NotificationService notifications,
                          FileStorageService files, ListingCards cards, AppProperties props) {
        this.listings = listings;
        this.categories = categories;
        this.locations = locations;
        this.blocks = blocks;
        this.wishlist = wishlist;
        this.views = views;
        this.rentals = rentals;
        this.sales = sales;
        this.negotiations = negotiations;
        this.users = users;
        this.offers = offers;
        this.notifications = notifications;
        this.files = files;
        this.cards = cards;
        this.props = props;
    }

    // ---- browsing ------------------------------------------------------------------------

    @Transactional(readOnly = true)
    public Page<ListingDtos.Card> browse(User viewer, ListingDtos.Search search) {
        Sort sort = switch (search.sort() == null ? "" : search.sort()) {
            case "PRICE_LOW" -> Sort.by(Sort.Order.asc("headlinePrice"), Sort.Order.desc("createdAt"));
            case "PRICE_HIGH" -> Sort.by(Sort.Order.desc("headlinePrice"), Sort.Order.desc("createdAt"));
            default -> Sort.by(Sort.Order.desc("createdAt"));
        };
        int size = Math.min(Math.max(search.size(), 1), 60);
        Page<Listing> page = listings.findAll(ListingSearch.matching(search, viewer.getId()),
                PageRequest.of(Math.max(search.page(), 0), size, sort));
        return new PageImpl<>(cards.toCards(page.getContent(), viewer.getId()), page.getPageable(), page.getTotalElements());
    }

    /** Dashboard sections: picks for you, trending, recently viewed and newest. */
    @Transactional(readOnly = true)
    public ListingDtos.Discover discover(User me) {
        User user = users.findById(me.getId()).orElseThrow();
        Long department = user.getDepartment() == null ? null : user.getDepartment().getId();
        List<ListingDtos.Card> recommended = byIds(listings.recommendedIds(me.getId(), department, 8), me);
        List<ListingDtos.Card> trending = byIds(listings.trendingIds(me.getId(), 8), me);
        List<Long> viewed = views.recentlyViewedIds(me.getId(), PageRequest.of(0, 12));
        List<ListingDtos.Card> recent = byIds(viewed, me).stream()
                .filter(c -> c.status().equals("AVAILABLE") && !c.owner().id().equals(me.getId())).limit(8).toList();
        List<ListingDtos.Card> newest = browse(me, new ListingDtos.Search(null, null, null, null, null, null, false, false,
                false, "NEWEST", 0, 8)).getContent();
        return new ListingDtos.Discover(recommended, trending, recent, newest);
    }

    /** The listing page. Deleted or removed listings are only visible to their owner and admins. */
    @Transactional
    public ListingDtos.Detail detail(User viewer, Long id) {
        Listing l = listings.findWithDetailsById(id).orElseThrow(() -> ApiException.notFound("This listing no longer exists."));
        boolean mine = l.isOwnedBy(viewer);
        if (!mine && !viewer.isAdmin() && (l.getStatus() == Listing.Status.DELETED || l.getStatus() == Listing.Status.REMOVED)) {
            throw ApiException.notFound("This listing is no longer available.");
        }
        if (!mine && !viewer.isAdmin() && !views.viewedSince(viewer.getId(), id, LocalDateTime.now().minusMinutes(30))) {
            views.save(new ListingView(users.getReferenceById(viewer.getId()), l));
        }
        List<ListingDtos.Range> booked = l.getType().isBooking()
                ? rentals.findBooked(id, OPEN_RENTALS, LocalDate.now()).stream()
                        .map(r -> new ListingDtos.Range(r.getStartDate(), r.getEndDate())).toList()
                : List.of();
        List<ListingDtos.Block> blocked = blocks.findByListingIdAndEndDateGreaterThanEqualOrderByStartDate(id, LocalDate.now())
                .stream().map(b -> new ListingDtos.Block(b.getId(), b.getStartDate(), b.getEndDate(), b.getReason())).toList();
        Long conversation = negotiations.findByListingIdAndBuyerId(id, viewer.getId()).map(n -> n.getId()).orElse(null);
        return new ListingDtos.Detail(cards.toCard(l, viewer.getId()), l.getDescription(), l.getCategory().getId(),
                l.getPickupLocation() == null ? null : l.getPickupLocation().getId(), l.getPickupNote(), l.getTerms(),
                l.getLateFeeDaily(), l.getMinDays(), l.getMaxDays(), l.getRemovedReason(), mine, booked, blocked,
                priceInsight(l), rentVsBuy(l), conversation);
    }

    @Transactional(readOnly = true)
    public List<ListingDtos.Card> mine(User me) {
        return cards.toCards(listings.findByOwnerIdAndStatusNotOrderByCreatedAtDesc(me.getId(), Listing.Status.DELETED), me.getId());
    }

    /** Another student's live listings, for their public profile. */
    @Transactional(readOnly = true)
    public List<ListingDtos.Card> liveListingsOf(Long ownerId, User viewer) {
        return cards.toCards(listings.findByOwnerIdAndStatusOrderByCreatedAtDesc(ownerId, Listing.Status.AVAILABLE), viewer.getId());
    }

    @Transactional(readOnly = true)
    public List<ListingDtos.Card> saved(User me) {
        return byIds(wishlist.findListingIds(me.getId()), me).stream()
                .filter(c -> !c.status().equals("DELETED") && !c.status().equals("REMOVED")).toList();
    }

    @Transactional
    public boolean toggleSaved(User me, Long id) {
        if (me.isAdmin()) {
            throw ApiException.badRequest("Admin accounts cannot save listings.");
        }
        Listing l = listings.findById(id).orElseThrow(() -> ApiException.notFound("This listing no longer exists."));
        if (l.isOwnedBy(me)) {
            throw ApiException.badRequest("This is your own listing.");
        }
        return wishlist.findByUserIdAndListingId(me.getId(), id)
                .map(w -> {
                    wishlist.delete(w);
                    return false;
                })
                .orElseGet(() -> {
                    wishlist.save(new WishlistItem(users.getReferenceById(me.getId()), l));
                    return true;
                });
    }

    /** Suggested rent for the chosen dates. */
    @Transactional(readOnly = true)
    public ListingDtos.Quote quote(Long id, LocalDate start, LocalDate end) {
        Listing l = listings.findById(id).orElseThrow(() -> ApiException.notFound("This listing no longer exists."));
        return quote(l, start, end);
    }

    public static ListingDtos.Quote quote(Listing l, LocalDate start, LocalDate end) {
        long days = RentalPricing.days(start, end);
        if (l.getType() != Listing.Type.RENT) {
            return new ListingDtos.Quote(days, BigDecimal.ZERO, "Free", l.getSecurityDeposit());
        }
        return new ListingDtos.Quote(days, RentalPricing.cost(l.getRentDaily(), l.getRentWeekly(), days),
                RentalPricing.breakdown(l.getRentDaily(), l.getRentWeekly(), days), l.getSecurityDeposit());
    }

    private List<ListingDtos.Card> byIds(List<Long> ids, User viewer) {
        if (ids.isEmpty()) {
            return List.of();
        }
        Map<Long, Listing> found = new HashMap<>();
        listings.findByIdIn(ids).forEach(l -> found.put(l.getId(), l));
        List<Listing> ordered = ids.stream().map(found::get).filter(l -> l != null).toList();
        return cards.toCards(ordered, viewer.getId());
    }

    // ---- insights ------------------------------------------------------------------------------

    /**
     * Compares the price with similar listings: same category and type, live or sold in the last
     * 180 days, sharing at least one meaningful title word (a laptop is never compared with a
     * pen drive). Uses quartiles so one extreme price does not distort the picture.
     */
    ListingDtos.PriceInsight priceInsight(Listing l) {
        if (l.getType() == Listing.Type.FREE) {
            return null;
        }
        Set<String> words = keywords(l.getTitle());
        List<BigDecimal> prices = new ArrayList<>();
        for (Listing other : listings.findComparable(l.getCategory().getId(), l.getType(), l.getId(),
                EnumSet.of(Listing.Status.AVAILABLE, Listing.Status.RESERVED), Listing.Status.SOLD,
                LocalDateTime.now().minusDays(180))) {
            if (!Collections.disjoint(words, keywords(other.getTitle()))) {
                prices.add(other.getHeadlinePrice());
            }
        }
        if (prices.size() < 3) {
            return new ListingDtos.PriceInsight(prices.size(), null, null, null, null);
        }
        Collections.sort(prices);
        BigDecimal low = percentile(prices, 0.25);
        BigDecimal median = percentile(prices, 0.5);
        BigDecimal high = percentile(prices, 0.75);
        BigDecimal price = l.getHeadlinePrice();
        String verdict = price.compareTo(low) <= 0 ? "GREAT_DEAL" : price.compareTo(high) <= 0 ? "FAIR" : "ABOVE_TYPICAL";
        return new ListingDtos.PriceInsight(prices.size(), low, median, high, verdict);
    }

    private static BigDecimal percentile(List<BigDecimal> sorted, double p) {
        int index = (int) Math.round(p * (sorted.size() - 1));
        return sorted.get(Math.max(0, Math.min(sorted.size() - 1, index)));
    }

    static Set<String> keywords(String title) {
        Set<String> out = new HashSet<>();
        if (title == null) {
            return out;
        }
        for (String w : title.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{N}]+")) {
            if (w.length() >= 4 && !STOP_WORDS.contains(w) && !w.chars().allMatch(Character::isDigit)) {
                out.add(w);
            }
        }
        return out;
    }

    /** For rentals: is a similar item for sale, and how does a week of rent compare? */
    ListingDtos.RentVsBuy rentVsBuy(Listing l) {
        if (l.getType() != Listing.Type.RENT) {
            return null;
        }
        for (String word : keywords(l.getTitle())) {
            List<Listing> similar = listings.findSimilar(Listing.Type.SALE, Listing.Status.AVAILABLE, l.getCategory().getId(),
                    "%" + word + "%", l.getOwner().getId(), PageRequest.of(0, 1));
            if (!similar.isEmpty()) {
                Listing sale = similar.get(0);
                return new ListingDtos.RentVsBuy(sale.getId(), sale.getTitle(),
                        RentalPricing.cost(l.getRentDaily(), l.getRentWeekly(), 7), sale.getSalePrice());
            }
        }
        return null;
    }

    // ---- managing ------------------------------------------------------------------------------

    @Transactional
    public Long create(User me, ListingDtos.ListingRequest request, MultipartFile image) {
        User owner = users.findById(me.getId()).orElseThrow();
        Access.requireCanList(owner);
        Listing l = new Listing();
        l.setOwner(owner);
        apply(l, request);
        l.setExpiresAt(LocalDateTime.now().plusDays(props.rules().listingLifetimeDays()));
        if (image != null && !image.isEmpty()) {
            l.setImagePath(files.store(image, FileStorageService.Folder.PUBLIC));
        }
        return listings.save(l).getId();
    }

    /**
     * Saves changes. When the price drops, students who saved the listing get a price-drop
     * notification. The type (free/rent/sale) cannot change while offers or deals are open.
     */
    @Transactional
    public void update(User me, Long id, ListingDtos.ListingRequest request, MultipartFile image, boolean removeImage) {
        Access.requireCanList(users.findById(me.getId()).orElseThrow());
        Listing l = listings.lockById(id).orElseThrow(() -> ApiException.notFound("This listing no longer exists."));
        if (!l.isOwnedBy(me) || l.getStatus() == Listing.Status.DELETED) {
            throw ApiException.forbidden("You can only change your own listings.");
        }
        if (l.getStatus() == Listing.Status.REMOVED) {
            throw ApiException.badRequest("An administrator removed this listing, so it can no longer be edited.");
        }
        if (l.getStatus() == Listing.Status.SOLD) {
            throw ApiException.badRequest("Sold listings can't be edited.");
        }
        if (l.getType() != request.type() && (!rentals.findByListingIdAndStatusIn(id, OPEN_RENTALS).isEmpty()
                || sales.findOpenForListing(id, Sale.Status.CANCELLED).isPresent() || offers.hasPendingOffers(id))) {
            throw ApiException.badRequest("Finish or cancel the open offers and deals before changing free / rent / sell.");
        }
        Listing.Type oldType = l.getType();
        BigDecimal oldPrice = l.getHeadlinePrice();
        apply(l, request);
        if (image != null && !image.isEmpty()) {
            l.setImagePath(files.store(image, FileStorageService.Folder.PUBLIC));
        } else if (removeImage) {
            l.setImagePath(null);
        }
        BigDecimal newPrice = l.getHeadlinePrice();
        if (oldType == l.getType() && l.getType() != Listing.Type.FREE && newPrice.compareTo(oldPrice) < 0) {
            String unit = l.getType() == Listing.Type.RENT ? "/day" : "";
            for (Long saver : wishlist.findUserIds(id)) {
                notifications.notify(users.getReferenceById(saver), Notification.Type.PRICE_DROP, "Price drop on a saved item",
                        l.getTitle() + " is now " + Money.format(newPrice) + unit + " (was " + Money.format(oldPrice) + unit + ").",
                        Notification.Link.listing(id));
            }
        }
    }

    /** Pausing hides the listing from Explore without losing it or its history. */
    @Transactional
    public void setPaused(User me, Long id, boolean paused) {
        Listing l = ownListing(me, id);
        if (l.getStatus() != Listing.Status.AVAILABLE && l.getStatus() != Listing.Status.PAUSED) {
            throw ApiException.badRequest("This listing can't be paused or resumed right now.");
        }
        if (!paused) {
            Access.requireCanList(users.findById(me.getId()).orElseThrow());
        }
        l.setStatus(paused ? Listing.Status.PAUSED : Listing.Status.AVAILABLE);
    }

    /** Puts an expired listing back online for another lifetime period. */
    @Transactional
    public void renew(User me, Long id) {
        Access.requireCanList(users.findById(me.getId()).orElseThrow());
        Listing l = ownListing(me, id);
        if (l.getStatus() != Listing.Status.EXPIRED && l.getStatus() != Listing.Status.AVAILABLE) {
            throw ApiException.badRequest("Only active or expired listings can be renewed.");
        }
        l.setStatus(Listing.Status.AVAILABLE);
        l.setExpiresAt(LocalDateTime.now().plusDays(props.rules().listingLifetimeDays()));
    }

    /**
     * Soft-deletes a listing. Refused while the item is rented out, awaiting pickup or reserved
     * for a buyer; pending offers are cancelled and their senders told why.
     */
    @Transactional
    public void delete(User me, Long id) {
        Listing l = listings.lockById(id).orElseThrow(() -> ApiException.notFound("This listing no longer exists."));
        if (!l.isOwnedBy(me)) {
            throw ApiException.forbidden("You can only delete your own listings.");
        }
        if (!rentals.findByListingIdAndStatusIn(id, OPEN_RENTALS).isEmpty()) {
            throw ApiException.badRequest("This item is rented out or awaiting pickup. You can delete it after it is returned.");
        }
        if (sales.findOpenForListing(id, Sale.Status.CANCELLED).filter(s -> s.getStatus() == Sale.Status.AWAITING_HANDOFF).isPresent()) {
            throw ApiException.badRequest("This item is reserved for a buyer. Cancel that sale first.");
        }
        offers.cancelPendingOffers(l, "The owner removed this listing.");
        l.setStatus(Listing.Status.DELETED);
    }

    @Transactional
    public void blockDates(User me, Long id, ListingDtos.BlockRequest r) {
        Listing l = ownListing(me, id);
        if (!l.getType().isBooking()) {
            throw ApiException.badRequest("Blocking dates only applies to free and rental listings.");
        }
        if (r.end().isBefore(r.start())) {
            throw ApiException.badRequest("The end date must be on or after the start date.");
        }
        if (r.start().isBefore(LocalDate.now())) {
            throw ApiException.badRequest("Blocked dates must be today or later.");
        }
        if (RentalPricing.days(r.start(), r.end()) > 120) {
            throw ApiException.badRequest("Block at most 120 days at a time. Pause the listing for longer breaks.");
        }
        if (rentals.overlaps(id, OPEN_RENTALS, r.start(), r.end())) {
            throw ApiException.badRequest("These dates overlap an existing booking.");
        }
        blocks.save(new AvailabilityBlock(l, r.start(), r.end(), r.reason() == null || r.reason().isBlank() ? null : r.reason().trim()));
    }

    @Transactional
    public void unblockDates(User me, Long id, Long blockId) {
        ownListing(me, id);
        blocks.delete(blocks.findByIdAndListingId(blockId, id).orElseThrow(() -> ApiException.notFound("Block not found.")));
    }

    /** Background job: live listings past their lifetime become EXPIRED. */
    @Transactional
    public int expireListings() {
        List<Listing> expired = listings.lockExpired(EnumSet.of(Listing.Status.AVAILABLE, Listing.Status.PAUSED), LocalDateTime.now());
        for (Listing l : expired) {
            offers.cancelPendingOffers(l, "The listing expired.");
            l.setStatus(Listing.Status.EXPIRED);
            notifications.notify(l.getOwner(), Notification.Type.LISTING_EXPIRED, "Listing expired",
                    "“" + l.getTitle() + "” expired after " + props.rules().listingLifetimeDays()
                            + " days. Renew it from My listings if it is still available.", Notification.Link.listing(l.getId()));
        }
        return expired.size();
    }

    private Listing ownListing(User me, Long id) {
        Listing l = listings.findById(id).orElseThrow(() -> ApiException.notFound("This listing no longer exists."));
        if (!l.isOwnedBy(me) || l.getStatus() == Listing.Status.DELETED) {
            throw ApiException.forbidden("You can only change your own listings.");
        }
        return l;
    }

    /** Validates the request (the form shows the same rules) and copies it onto the listing. */
    private void apply(Listing l, ListingDtos.ListingRequest r) {
        l.setTitle(r.title().trim());
        l.setDescription(r.description().trim());
        l.setCategory(categories.findById(r.categoryId()).orElseThrow(() -> ApiException.badRequest("Choose a category.")));
        l.setCondition(r.condition());
        l.setType(r.type());
        l.setPickupLocation(locations.findById(r.pickupLocationId())
                .orElseThrow(() -> ApiException.badRequest("Choose where on campus the item is handed over.")));
        l.setPickupNote(blankToNull(r.pickupNote()));
        l.setTerms(blankToNull(r.terms()));
        BigDecimal deposit = Money.zeroIfNull(r.securityDeposit());
        BigDecimal lateFee = Money.zeroIfNull(r.lateFeeDaily());
        int min = r.minDays() == null ? 1 : r.minDays();
        int max = r.maxDays() == null ? 7 : r.maxDays();
        switch (r.type()) {
            case SALE -> {
                if (!Money.isPositive(r.salePrice()) || r.salePrice().compareTo(Money.of(500000)) > 0) {
                    throw ApiException.badRequest("Enter a selling price between " + Money.format(1) + " and " + Money.format(500000) + ".");
                }
                l.setSalePrice(Money.of(r.salePrice()));
                l.setRentDaily(null);
                l.setRentWeekly(null);
                l.setNegotiable(r.negotiable() == null || r.negotiable());
                deposit = BigDecimal.ZERO;
                lateFee = BigDecimal.ZERO;
                min = 1;
                max = 1;
            }
            case RENT -> {
                if (!Money.isPositive(r.rentDaily()) || r.rentDaily().compareTo(Money.of(20000)) > 0) {
                    throw ApiException.badRequest("Enter a daily rent between " + Money.format(1) + " and " + Money.format(20000) + ".");
                }
                BigDecimal weekly = Money.isPositive(r.rentWeekly()) ? Money.of(r.rentWeekly()) : null;
                if (weekly != null && (weekly.compareTo(r.rentDaily()) <= 0
                        || weekly.compareTo(r.rentDaily().multiply(BigDecimal.valueOf(7))) >= 0)) {
                    throw ApiException.badRequest("The weekly rate should be a discount: more than the daily rate and less than 7 days of it ("
                            + Money.format(r.rentDaily().multiply(BigDecimal.valueOf(7))) + ").");
                }
                l.setRentDaily(Money.of(r.rentDaily()));
                l.setRentWeekly(weekly);
                l.setSalePrice(null);
                l.setNegotiable(r.negotiable() == null || r.negotiable());
            }
            case FREE -> {
                l.setSalePrice(null);
                l.setRentDaily(null);
                l.setRentWeekly(null);
                l.setNegotiable(false);
            }
        }
        if (r.type().isBooking() && (min < 1 || max > 60 || min > max)) {
            throw ApiException.badRequest("Rental length: minimum at least 1 day, maximum at most 60 days, and the minimum can't exceed the maximum.");
        }
        if (deposit.signum() < 0 || deposit.compareTo(Money.of(100000)) > 0) {
            throw ApiException.badRequest("The deposit must be between " + Money.format(0) + " and " + Money.format(100000) + ".");
        }
        if (lateFee.signum() < 0 || lateFee.compareTo(Money.of(5000)) > 0) {
            throw ApiException.badRequest("The late fee must be between " + Money.format(0) + " and " + Money.format(5000) + " per day.");
        }
        l.setSecurityDeposit(Money.of(deposit));
        l.setLateFeeDaily(Money.of(lateFee));
        l.setMinDays(min);
        l.setMaxDays(max);
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
