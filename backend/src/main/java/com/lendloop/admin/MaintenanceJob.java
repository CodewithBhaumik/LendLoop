package com.lendloop.admin;

import com.lendloop.deal.DealService;
import com.lendloop.listing.ListingService;
import com.lendloop.negotiation.OfferService;
import com.lendloop.trust.TrustSafetyService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Background housekeeping (every few minutes): expires unanswered offers and old listings,
 * closes missed pickups, sends return reminders and overdue alerts, refunds deposits owners
 * forgot to settle and refreshes the Trust &amp; Safety signals. Every step records what it did,
 * so nothing is done twice.
 */
@Component
public class MaintenanceJob {

    private static final Logger log = LoggerFactory.getLogger(MaintenanceJob.class);

    /** How many changes one run made. */
    public record Summary(int expiredOffers, int expiredListings, int missedPickups, int reminders, int autoRefunds) {
        public int total() {
            return expiredOffers + expiredListings + missedPickups + reminders + autoRefunds;
        }
    }

    private final OfferService offers;
    private final ListingService listings;
    private final DealService deals;
    private final TrustSafetyService trust;

    public MaintenanceJob(OfferService offers, ListingService listings, DealService deals, TrustSafetyService trust) {
        this.offers = offers;
        this.listings = listings;
        this.deals = deals;
        this.trust = trust;
    }

    @Scheduled(initialDelayString = "${lendloop.maintenance-initial-delay-ms:10000}", fixedDelayString = "${lendloop.maintenance-interval-ms}")
    public void scheduled() {
        try {
            Summary s = run();
            if (s.total() > 0) {
                log.info("Maintenance: {}", s);
            }
        } catch (RuntimeException e) {
            log.warn("Maintenance run failed: {}", e.getMessage());
        }
    }

    /** One maintenance run; each step is its own transaction. */
    public Summary run() {
        Summary summary = new Summary(offers.expireOffers(), listings.expireListings(), deals.closeMissedPickups(),
                deals.sendReturnReminders(), deals.autoSettleDeposits());
        trust.scan();
        return summary;
    }
}
