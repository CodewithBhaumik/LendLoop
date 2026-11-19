package com.lendloop.model;

import java.math.BigDecimal;

/**
 * Personal numbers for the dashboard and profile pages.
 *
 * @param activeListings     listings currently live
 * @param dealsAsOwner       completed rentals, loans and sales where the user was the owner
 * @param dealsAsCustomer    completed rentals, loans and purchases where the user was the customer
 * @param itemsWithMe        items the user is currently renting or borrowing
 * @param itemsLentOut       the user's items currently with someone else
 * @param overdueWithMe      of {@code itemsWithMe}, how many are overdue
 * @param offersToAnswer     pending offers waiting for the user's reply
 * @param offersWaiting      the user's own offers waiting for the other side
 * @param awaitingHandoff    agreed deals not yet picked up / handed over
 * @param depositsToSettle   returned rentals whose deposit the user (owner) still has to settle
 * @param amountDue          simulated payments the user still owes
 * @param earned             money received (paid payments to the user, deposits excluded)
 * @param spent              money paid (deposits excluded)
 * @param savedItems         wishlist size
 * @param unreadMessages     unread chat messages
 * @param avgRating          overall rating, 0 when not rated
 * @param reviewCount        number of reviews received
 * @param ownerRating        rating received as lender / seller
 * @param customerRating     rating received as borrower / renter / buyer
 * @param returnsCompleted   rentals and loans the user returned
 * @param returnsOnTime      of those, returned on or before the due date
 */
public record UserStats(int activeListings, int dealsAsOwner, int dealsAsCustomer, int itemsWithMe, int itemsLentOut,
                        int overdueWithMe, int offersToAnswer, int offersWaiting, int awaitingHandoff, int depositsToSettle,
                        BigDecimal amountDue, BigDecimal earned, BigDecimal spent, int savedItems, int unreadMessages,
                        double avgRating, int reviewCount, double ownerRating, double customerRating,
                        int returnsCompleted, int returnsOnTime) {

    /** Share of returns made on time, 100 when the user has not returned anything yet. */
    public int reliabilityPercent() {
        if (returnsCompleted == 0) {
            return 100;
        }
        return (int) Math.round(returnsOnTime * 100.0 / returnsCompleted);
    }

    public int completedDeals() {
        return dealsAsOwner + dealsAsCustomer;
    }
}
