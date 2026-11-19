package com.lendloop.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Marketplace-wide numbers for the admin overview.
 *
 * @param listingsByType   live listings per listing type
 * @param itemsByCategory  live listings per category name (insertion order = category order)
 * @param dealsByCategory  completed deals per category name
 * @param categoryColors   category name to hex colour
 * @param dealsPerDay      new deals (rentals, loans and sales) per day, oldest first
 */
public record PlatformStats(int totalStudents, int verifiedStudents, int suspendedUsers, int newUsersThisMonth,
                            int activeListings, Map<ListingType, Integer> listingsByType,
                            int activeRentals, int overdueRentals, int awaitingHandoff, int pendingOffers,
                            int completedDeals, BigDecimal salesValue, BigDecimal rentalValue, BigDecimal depositsHeld,
                            int averageDiscountPercent, int openComplaints, int accountsNeedingReview,
                            double averageRating,
                            Map<String, Integer> itemsByCategory, Map<String, Integer> dealsByCategory,
                            Map<String, String> categoryColors, List<DailyCount> dealsPerDay) {

    /** Number of new deals on one day. */
    public record DailyCount(LocalDate day, int count) {
    }
}
