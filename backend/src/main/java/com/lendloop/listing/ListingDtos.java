package com.lendloop.listing;

import com.lendloop.common.Refs;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Request and response bodies of the listing endpoints. */
public final class ListingDtos {

    private ListingDtos() {
    }

    /** What the owner fills in when creating or editing a listing. */
    public record ListingRequest(
            @NotBlank(message = "Add a title.") @Size(min = 3, max = 120, message = "The title must be 3 to 120 characters.")
            String title,
            @NotBlank(message = "Add a description.")
            @Size(min = 10, max = 2000, message = "Describe the item in 10 to 2000 characters.") String description,
            @NotNull(message = "Choose a category.") Long categoryId,
            @NotNull(message = "Choose the condition.") Listing.Condition condition,
            @NotNull(message = "Choose free, rent or sell.") Listing.Type type,
            BigDecimal salePrice, BigDecimal rentDaily, BigDecimal rentWeekly, BigDecimal securityDeposit,
            BigDecimal lateFeeDaily, Integer minDays, Integer maxDays, Boolean negotiable,
            @NotNull(message = "Choose a pickup place.") Long pickupLocationId,
            @Size(max = 120) String pickupNote,
            @Size(max = 500) String terms) {
    }

    /** Filters of the Explore page (all optional). */
    public record Search(String q, Long categoryId, Listing.Type type, Long locationId, BigDecimal maxPrice,
                         Listing.Condition condition, boolean availableNow, boolean verifiedOnly, boolean negotiableOnly,
                         String sort, int page, int size) {
    }

    public record Owner(Long id, String name, String avatarUrl, boolean verified, String department, Double rating,
                        long reviewCount) {
    }

    /** A listing as shown on cards and in lists. */
    public record Card(Long id, String title, String type, String status, BigDecimal price, BigDecimal salePrice,
                       BigDecimal rentDaily, BigDecimal rentWeekly, BigDecimal deposit, boolean negotiable, String condition,
                       String imageUrl, Refs.CategoryRef category, Owner owner, String pickupLocation, LocalDate busyUntil,
                       long views, long saves, long deals, long openOffers, boolean saved, LocalDateTime createdAt,
                       LocalDateTime expiresAt) {
    }

    public record Range(LocalDate start, LocalDate end) {
    }

    public record Block(Long id, LocalDate start, LocalDate end, String reason) {
    }

    /**
     * How the price compares with similar listings (same category and type, sharing a title
     * word). Fewer than 3 comparable listings: no verdict.
     */
    public record PriceInsight(int sampleSize, BigDecimal low, BigDecimal median, BigDecimal high, String verdict) {
    }

    /** "Renting for a week costs X; a similar one is for sale at Y." */
    public record RentVsBuy(Long saleListingId, String saleTitle, BigDecimal weekRent, BigDecimal salePrice) {
    }

    /** Suggested rent for chosen dates; the renter may still offer a different total. */
    public record Quote(long days, BigDecimal amount, String breakdown, BigDecimal deposit) {
    }

    /** Everything the listing page needs. */
    public record Detail(Card card, String description, Long categoryId, Long pickupLocationId, String pickupNote, String terms,
                         BigDecimal lateFeeDaily, int minDays, int maxDays, String removedReason, boolean mine,
                         List<Range> booked, List<Block> blocks, PriceInsight insight, RentVsBuy rentVsBuy,
                         Long conversationId) {
    }

    public record BlockRequest(@NotNull LocalDate start, @NotNull LocalDate end, @Size(max = 120) String reason) {
    }

    public record Discover(List<Card> recommended, List<Card> trending, List<Card> recentlyViewed, List<Card> newest) {
    }
}
