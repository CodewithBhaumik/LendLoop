package com.lendloop.service;

import com.lendloop.dao.AvailabilityDao;
import com.lendloop.dao.CampusLocationDao;
import com.lendloop.dao.CategoryDao;
import com.lendloop.dao.ItemDao;
import com.lendloop.dao.NegotiationDao;
import com.lendloop.dao.OfferDao;
import com.lendloop.dao.RentalDao;
import com.lendloop.dao.SaleDao;
import com.lendloop.dao.UserDao;
import com.lendloop.dao.WishlistDao;
import com.lendloop.database.Database;
import com.lendloop.model.AvailabilityBlock;
import com.lendloop.model.CampusLocation;
import com.lendloop.model.Category;
import com.lendloop.model.DateRange;
import com.lendloop.model.Item;
import com.lendloop.model.ItemFilter;
import com.lendloop.model.ItemStatus;
import com.lendloop.model.ListingType;
import com.lendloop.model.Notification;
import com.lendloop.model.NotificationType;
import com.lendloop.model.OfferStatus;
import com.lendloop.model.PriceInsight;
import com.lendloop.model.User;
import com.lendloop.utils.AppConfig;
import com.lendloop.utils.DateUtil;
import com.lendloop.utils.ImageUtil;
import com.lendloop.utils.Money;
import com.lendloop.utils.RentalPricing;
import com.lendloop.utils.ValidationUtil;

import java.io.File;
import java.io.IOException;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/** Browsing, managing and saving listings, plus the "smart" discovery features. */
public class ItemService {

    /** Rent-vs-buy hint shown on rental listings when a similar item is for sale. */
    public record RentVsBuy(Item saleItem, BigDecimal weekRent, BigDecimal salePrice) {
    }

    private final ItemDao itemDao;
    private final CategoryDao categoryDao;
    private final CampusLocationDao locationDao;
    private final AvailabilityDao availabilityDao;
    private final WishlistDao wishlistDao;
    private final RentalDao rentalDao;
    private final SaleDao saleDao;
    private final OfferDao offerDao;
    private final NegotiationDao negotiationDao;
    private final UserDao userDao;
    private final NotificationService notifications;
    private final Session session;

    public ItemService(ItemDao itemDao, CategoryDao categoryDao, CampusLocationDao locationDao, AvailabilityDao availabilityDao,
                       WishlistDao wishlistDao, RentalDao rentalDao, SaleDao saleDao, OfferDao offerDao,
                       NegotiationDao negotiationDao, UserDao userDao, NotificationService notifications, Session session) {
        this.itemDao = itemDao;
        this.categoryDao = categoryDao;
        this.locationDao = locationDao;
        this.availabilityDao = availabilityDao;
        this.wishlistDao = wishlistDao;
        this.rentalDao = rentalDao;
        this.saleDao = saleDao;
        this.offerDao = offerDao;
        this.negotiationDao = negotiationDao;
        this.userDao = userDao;
        this.notifications = notifications;
        this.session = session;
    }

    public List<Category> categories() {
        return categoryDao.findAll();
    }

    public List<CampusLocation> locations() {
        return locationDao.findAll();
    }

    // ---- browsing -------------------------------------------------------------------------

    /** Explore results. The user's own listings are excluded: they live under My Listings. */
    public List<Item> browse(ItemFilter filter) {
        User me = session.require();
        filter.setExcludeOwnerId(me.getId());
        return itemDao.search(filter, me.getId());
    }

    public List<Item> recentlyAdded(int limit) {
        return browse(new ItemFilter().setLimit(limit));
    }

    /** Listing details. Deleted or removed listings are only visible to their owner and admins. */
    public Item getItem(int itemId) {
        User me = session.require();
        Item item = itemDao.findById(itemId, me.getId()).orElseThrow(() -> new ServiceException("This listing no longer exists."));
        boolean privileged = me.isAdmin() || item.getOwnerId() == me.getId();
        if (!privileged && (item.getStatus() == ItemStatus.DELETED || item.getStatus() == ItemStatus.REMOVED)) {
            throw new ServiceException("This listing is no longer available.");
        }
        return item;
    }

    /** Opens a listing and records the view for "recently viewed" and trending. */
    public Item viewItem(int itemId) {
        Item item = getItem(itemId);
        User me = session.require();
        if (!me.isAdmin() && item.getOwnerId() != me.getId()) {
            wishlistDao.recordView(me.getId(), itemId);
        }
        return item;
    }

    public List<DateRange> bookedRanges(int itemId) {
        session.require();
        return rentalDao.findBookedRanges(itemId);
    }

    public List<AvailabilityBlock> blockedDates(int itemId) {
        session.require();
        return availabilityDao.findUpcoming(itemId);
    }

    public List<Item> myListings() {
        User me = session.require();
        return itemDao.findByOwner(me.getId(), me.getId());
    }

    public List<Item> saved() {
        return itemDao.findSaved(session.require().getId());
    }

    public List<Item> recentlyViewed(int limit) {
        return itemDao.findRecentlyViewed(session.require().getId(), limit);
    }

    public List<Item> trending(int limit) {
        return itemDao.findTrending(session.require().getId(), limit);
    }

    /** Personal recommendations; falls back to the newest listings for brand-new users. */
    public List<Item> recommended(int limit) {
        User me = session.require();
        List<Item> picks = itemDao.findRecommended(me.getId(), me.getDepartmentId(), limit);
        return picks.isEmpty() ? recentlyAdded(limit) : picks;
    }

    /** Toggles the heart on a listing; returns true when it is now saved. */
    public boolean toggleSaved(int itemId) {
        User me = session.require();
        if (me.isAdmin()) {
            throw new ServiceException("Admin accounts cannot save listings.");
        }
        Item item = getItem(itemId);
        if (item.getOwnerId() == me.getId()) {
            throw new ServiceException("This is your own listing.");
        }
        if (wishlistDao.isSaved(me.getId(), itemId)) {
            wishlistDao.remove(me.getId(), itemId);
            return false;
        }
        wishlistDao.add(me.getId(), itemId);
        return true;
    }

    /** Words too generic to decide that two listings are the same kind of item. */
    private static final java.util.Set<String> STOP_WORDS = java.util.Set.of("with", "and", "for", "set", "pack", "pair",
            "combo", "size", "new", "used", "good", "kit", "the", "rent", "sale", "edition", "inch");

    /**
     * Compares the listing's price with similar listings: same category and type, live or sold
     * recently, and sharing at least one meaningful title word (so a laptop is not compared
     * with a pen drive). Uses quartiles so one extreme listing does not distort the picture.
     * Fewer than 3 comparable listings means "no insight" rather than a misleading one.
     */
    public PriceInsight priceInsight(Item item) {
        if (item.getListingType() == ListingType.FREE || item.getHeadlinePrice() == null) {
            return new PriceInsight(0, null, null, null, null);
        }
        java.util.Set<String> words = keywords(item.getTitle());
        List<BigDecimal> prices = new java.util.ArrayList<>();
        for (ItemDao.PricePoint p : itemDao.comparablePrices(item.getCategoryId(), item.getListingType(), item.getId())) {
            if (p.price() != null && !java.util.Collections.disjoint(words, keywords(p.title()))) {
                prices.add(p.price());
            }
        }
        if (prices.size() < 3) {
            return new PriceInsight(prices.size(), null, null, null, null);
        }
        prices.sort(null);
        BigDecimal low = percentile(prices, 0.25);
        BigDecimal median = percentile(prices, 0.5);
        BigDecimal high = percentile(prices, 0.75);
        BigDecimal price = item.getHeadlinePrice();
        PriceInsight.Verdict verdict;
        if (price.compareTo(low) <= 0) {
            verdict = PriceInsight.Verdict.GREAT_DEAL;
        } else if (price.compareTo(high) <= 0) {
            verdict = PriceInsight.Verdict.FAIR;
        } else {
            verdict = PriceInsight.Verdict.ABOVE_AVERAGE;
        }
        return new PriceInsight(prices.size(), low, median, high, verdict);
    }

    static java.util.Set<String> keywords(String title) {
        java.util.Set<String> out = new java.util.HashSet<>();
        if (title == null) {
            return out;
        }
        for (String w : title.toLowerCase(java.util.Locale.ROOT).split("[^\\p{L}\\p{N}]+")) {
            if (w.length() >= 4 && !STOP_WORDS.contains(w) && !w.chars().allMatch(Character::isDigit)) {
                out.add(w);
            }
        }
        return out;
    }

    private static BigDecimal percentile(List<BigDecimal> sorted, double p) {
        int index = (int) Math.round(p * (sorted.size() - 1));
        return sorted.get(Math.max(0, Math.min(sorted.size() - 1, index)));
    }

    /** "Renting for a week costs ₹X; a similar one is for sale at ₹Y." */
    public Optional<RentVsBuy> rentVsBuy(Item item) {
        if (item.getListingType() != ListingType.RENT || item.getTitle() == null) {
            return Optional.empty();
        }
        String keyword = significantWord(item.getTitle());
        if (keyword == null) {
            return Optional.empty();
        }
        return itemDao.findCheapestForSale(item.getCategoryId(), keyword, item.getOwnerId())
                .map(sale -> new RentVsBuy(sale, RentalPricing.cost(item.getRentDaily(), item.getRentWeekly(), 7),
                        sale.getSalePrice()));
    }

    private static String significantWord(String title) {
        String best = null;
        for (String w : title.split("[^\\p{L}\\p{N}]+")) {
            if (w.length() >= 4 && (best == null || w.length() > best.length())) {
                best = w;
            }
        }
        return best;
    }

    // ---- managing listings ----------------------------------------------------------------

    public int create(Item draft, File imageFile) {
        User me = Access.fresh(session, userDao);
        Access.requireCanList(me);
        validate(draft);
        draft.setOwnerId(me.getId());
        draft.setStatus(ItemStatus.AVAILABLE);
        draft.setExpiresAt(LocalDateTime.now().plusDays(AppConfig.listingLifetimeDays()));
        draft.setImagePath(storeImage(imageFile));
        return itemDao.insert(draft);
    }

    /**
     * Saves changes to a listing. When the price drops, students who saved the listing get a
     * price-drop notification. The listing type cannot change while deals or offers are open.
     */
    public void update(int itemId, Item draft, File newImage, boolean removeImage) {
        User me = Access.fresh(session, userDao);
        Access.requireCanList(me);
        validate(draft);
        String image = newImage != null ? storeImage(newImage) : null;
        Database.inTransaction(c -> {
            Item existing = itemDao.lockForUpdate(c, itemId).orElseThrow(() -> new ServiceException("This listing no longer exists."));
            if (existing.getOwnerId() != me.getId() || existing.getStatus() == ItemStatus.DELETED) {
                throw new ServiceException("You can only change your own listings.");
            }
            if (existing.getStatus() == ItemStatus.REMOVED) {
                throw new ServiceException("An administrator removed this listing, so it can no longer be edited.");
            }
            if (existing.getStatus() == ItemStatus.SOLD) {
                throw new ServiceException("Sold listings can't be edited.");
            }
            if (existing.getListingType() != draft.getListingType()
                    && (!rentalDao.findOpenForItem(c, itemId).isEmpty() || saleDao.findOpenForItem(c, itemId).isPresent()
                    || !offerDao.findPendingForItem(c, itemId, 0).isEmpty())) {
                throw new ServiceException("Finish or cancel the open offers and deals before changing the listing type.");
            }
            draft.setId(itemId);
            draft.setOwnerId(me.getId());
            draft.setImagePath(image != null ? image : removeImage ? null : existing.getImagePath());
            itemDao.update(c, draft);
            notifyPriceDrop(c, existing, draft);
            return null;
        });
    }

    private void notifyPriceDrop(Connection c, Item before, Item after) throws SQLException {
        if (before.getListingType() != after.getListingType() || after.getListingType() == ListingType.FREE) {
            return;
        }
        BigDecimal oldPrice = before.getHeadlinePrice();
        BigDecimal newPrice = after.getHeadlinePrice();
        if (oldPrice == null || newPrice == null || newPrice.compareTo(oldPrice) >= 0) {
            return;
        }
        String unit = after.getListingType() == ListingType.RENT ? "/day" : "";
        for (int saver : wishlistDao.findSaverIds(c, before.getId())) {
            notifications.notify(c, saver, NotificationType.PRICE_DROP, "Price drop on a saved item",
                    after.getTitle() + " is now " + Money.format(newPrice) + unit + " (was " + Money.format(oldPrice) + unit + ").",
                    Notification.Link.item(before.getId()));
        }
    }

    /** Pausing hides the listing from Explore without losing it or its history. */
    public void setPaused(int itemId, boolean paused) {
        User me = session.require();
        Item item = requireOwnItem(itemId, me);
        if (item.getStatus() != ItemStatus.AVAILABLE && item.getStatus() != ItemStatus.PAUSED) {
            throw new ServiceException("This listing can't be paused or resumed in its current state.");
        }
        if (!paused) {
            Access.requireCanList(Access.fresh(session, userDao));
        }
        itemDao.updateStatus(itemId, paused ? ItemStatus.PAUSED : ItemStatus.AVAILABLE, null);
    }

    /** Puts an expired listing back online for another lifetime period. */
    public void renew(int itemId) {
        User me = Access.fresh(session, userDao);
        Access.requireCanList(me);
        Database.inTransaction(c -> {
            Item item = itemDao.lockForUpdate(c, itemId).orElseThrow(() -> new ServiceException("This listing no longer exists."));
            if (item.getOwnerId() != me.getId()) {
                throw new ServiceException("You can only renew your own listings.");
            }
            if (item.getStatus() != ItemStatus.EXPIRED && item.getStatus() != ItemStatus.AVAILABLE) {
                throw new ServiceException("Only active or expired listings can be renewed.");
            }
            itemDao.renew(c, itemId, LocalDateTime.now().plusDays(AppConfig.listingLifetimeDays()));
            return null;
        });
    }

    /**
     * Soft-deletes a listing. Not allowed while the item is rented out, awaiting pickup or
     * reserved for a buyer; pending offers are cancelled and the other students notified,
     * all in one transaction.
     */
    public void delete(int itemId) {
        User me = session.require();
        Database.inTransaction(c -> {
            Item item = itemDao.lockForUpdate(c, itemId).orElseThrow(() -> new ServiceException("This listing no longer exists."));
            if (item.getOwnerId() != me.getId()) {
                throw new ServiceException("You can only delete your own listings.");
            }
            if (!rentalDao.findOpenForItem(c, itemId).isEmpty()) {
                throw new ServiceException("This item is rented out or awaiting pickup. You can delete it after it is returned.");
            }
            if (saleDao.findOpenForItem(c, itemId).filter(s -> s.getStatus() != com.lendloop.model.SaleStatus.COMPLETED).isPresent()) {
                throw new ServiceException("This item is reserved for a buyer. Cancel that sale first.");
            }
            cancelPendingOffers(c, item, "The owner removed this listing.");
            itemDao.updateStatus(c, itemId, ItemStatus.DELETED, null);
            return null;
        });
    }

    /** Cancels every pending offer on the item and tells the other side why. */
    void cancelPendingOffers(Connection c, Item item, String why) throws SQLException {
        for (OfferDao.PendingOffer o : offerDao.findPendingForItem(c, item.getId(), 0)) {
            offerDao.setStatus(c, o.offerId(), OfferStatus.CANCELLED);
            int buyer = o.buyerId();
            if (buyer != item.getOwnerId()) {
                notifications.notify(c, buyer, NotificationType.BOOKING_CANCELLED, "Offer cancelled",
                        "Your conversation about " + item.getTitle() + " was closed. " + why,
                        Notification.Link.negotiation(o.negotiationId()));
            }
            negotiationDao.setStatus(c, o.negotiationId(), com.lendloop.model.NegotiationStatus.CLOSED);
        }
    }

    // ---- availability blocks -----------------------------------------------------------------

    public void blockDates(int itemId, LocalDate start, LocalDate end, String reason) {
        User me = session.require();
        Item item = requireOwnItem(itemId, me);
        if (!item.getListingType().isBooking()) {
            throw new ServiceException("Blocking dates only applies to free and rental listings.");
        }
        if (start == null || end == null || end.isBefore(start)) {
            throw new ServiceException("Choose a valid date range.");
        }
        if (start.isBefore(LocalDate.now())) {
            throw new ServiceException("Blocked dates must be today or later.");
        }
        if (RentalPricing.days(start, end) > 120) {
            throw new ServiceException("Block at most 120 days at a time. Pause the listing for longer breaks.");
        }
        for (DateRange r : rentalDao.findBookedRanges(itemId)) {
            if (r.overlaps(start, end)) {
                throw new ServiceException("These dates overlap an existing booking (" + DateUtil.range(r.start(), r.end()) + ").");
            }
        }
        availabilityDao.insert(itemId, start, end, ValidationUtil.trimToNull(reason));
    }

    public void unblockDates(int itemId, int blockId) {
        User me = session.require();
        requireOwnItem(itemId, me);
        availabilityDao.delete(blockId, itemId);
    }

    // ---- helpers -----------------------------------------------------------------------------

    private Item requireOwnItem(int itemId, User me) {
        Item item = itemDao.findById(itemId, me.getId()).orElseThrow(() -> new ServiceException("This listing no longer exists."));
        if (item.getOwnerId() != me.getId() || item.getStatus() == ItemStatus.DELETED) {
            throw new ServiceException("You can only change your own listings.");
        }
        return item;
    }

    private String storeImage(File imageFile) {
        if (imageFile == null) {
            return null;
        }
        try {
            return ImageUtil.storeUpload(imageFile);
        } catch (IOException e) {
            throw new ServiceException(e.getMessage());
        }
    }

    /** Server-side validation of a listing draft (the form shows the same rules live). */
    static void validate(Item d) {
        String title = d.getTitle() == null ? "" : d.getTitle().trim();
        if (title.length() < 3 || title.length() > 120) {
            throw new ServiceException("The title must be between 3 and 120 characters.");
        }
        String description = d.getDescription() == null ? "" : d.getDescription().trim();
        if (description.length() < 10 || description.length() > 2000) {
            throw new ServiceException("Describe the item in 10 to 2000 characters.");
        }
        if (d.getCategoryId() <= 0) {
            throw new ServiceException("Choose a category.");
        }
        if (d.getCondition() == null) {
            throw new ServiceException("Choose the item's condition.");
        }
        if (d.getListingType() == null) {
            throw new ServiceException("Choose whether you lend it for free, rent it out or sell it.");
        }
        if (d.getPickupLocationId() == null) {
            throw new ServiceException("Choose where on campus the item is handed over.");
        }
        String note = ValidationUtil.trimToNull(d.getPickupNote());
        if (note != null && note.length() > 120) {
            throw new ServiceException("Keep the pickup note under 120 characters.");
        }
        if (d.getBorrowingTerms() != null && d.getBorrowingTerms().trim().length() > 500) {
            throw new ServiceException("Keep the terms under 500 characters.");
        }
        BigDecimal deposit = Money.zeroIfNull(d.getSecurityDeposit());
        BigDecimal lateFee = Money.zeroIfNull(d.getLateFeeDaily());
        switch (d.getListingType()) {
            case SALE:
                if (!Money.isPositive(d.getSalePrice())) {
                    throw new ServiceException("Enter the selling price.");
                }
                if (d.getSalePrice().compareTo(Money.of(500000)) > 0) {
                    throw new ServiceException("The price can be at most " + Money.format(500000) + ".");
                }
                d.setRentDaily(null);
                d.setRentWeekly(null);
                deposit = BigDecimal.ZERO;
                lateFee = BigDecimal.ZERO;
                d.setMinDays(1);
                d.setMaxDays(1);
                break;
            case RENT:
                if (!Money.isPositive(d.getRentDaily())) {
                    throw new ServiceException("Enter the rent per day.");
                }
                if (d.getRentDaily().compareTo(Money.of(20000)) > 0) {
                    throw new ServiceException("The daily rent can be at most " + Money.format(20000) + ".");
                }
                if (d.getRentWeekly() != null && d.getRentWeekly().signum() <= 0) {
                    d.setRentWeekly(null);
                }
                if (d.getRentWeekly() != null) {
                    if (d.getRentWeekly().compareTo(d.getRentDaily()) <= 0) {
                        throw new ServiceException("The weekly rate must be more than the daily rate.");
                    }
                    if (d.getRentWeekly().compareTo(d.getRentDaily().multiply(BigDecimal.valueOf(7))) >= 0) {
                        throw new ServiceException("The weekly rate should be a discount: less than 7 x the daily rate ("
                                + Money.format(d.getRentDaily().multiply(BigDecimal.valueOf(7))) + ").");
                    }
                }
                d.setSalePrice(null);
                validateDurations(d);
                break;
            default:
                d.setSalePrice(null);
                d.setRentDaily(null);
                d.setRentWeekly(null);
                d.setNegotiable(false);
                validateDurations(d);
        }
        if (deposit.signum() < 0 || deposit.compareTo(Money.of(100000)) > 0) {
            throw new ServiceException("The deposit must be between " + Money.format(0) + " and " + Money.format(100000) + ".");
        }
        if (lateFee.signum() < 0 || lateFee.compareTo(Money.of(5000)) > 0) {
            throw new ServiceException("The late fee must be between " + Money.format(0) + " and " + Money.format(5000) + " per day.");
        }
        d.setSecurityDeposit(Money.of(deposit));
        d.setLateFeeDaily(Money.of(lateFee));
        d.setTitle(title);
        d.setDescription(description);
        d.setPickupNote(note);
        d.setBorrowingTerms(ValidationUtil.trimToNull(d.getBorrowingTerms()));
    }

    private static void validateDurations(Item d) {
        if (d.getMinDays() < 1 || d.getMaxDays() > 60 || d.getMinDays() > d.getMaxDays()) {
            throw new ServiceException("Rental length: the minimum must be at least 1 day, the maximum at most 60 days, "
                    + "and the minimum can't exceed the maximum.");
        }
    }
}
