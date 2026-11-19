package com.lendloop.negotiation;

import com.lendloop.common.ApiException;
import com.lendloop.common.AppProperties;
import com.lendloop.deal.DealService;
import com.lendloop.deal.RentalRepository;
import com.lendloop.deal.SaleRepository;
import com.lendloop.listing.AvailabilityBlockRepository;
import com.lendloop.listing.Listing;
import com.lendloop.listing.ListingRepository;
import com.lendloop.notification.NotificationService;
import com.lendloop.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;

/** The rules every offer and counter-offer must follow (no database needed). */
@ExtendWith(MockitoExtension.class)
class OfferRulesTest {

    @Mock private NegotiationRepository negotiations;
    @Mock private OfferRepository offers;
    @Mock private ChatMessageRepository messages;
    @Mock private ListingRepository listings;
    @Mock private RentalRepository rentals;
    @Mock private SaleRepository sales;
    @Mock private AvailabilityBlockRepository blocks;
    @Mock private UserRepository users;
    @Mock private DealService deals;
    @Mock private NotificationService notifications;

    private OfferService service;
    private final LocalDate today = LocalDate.now();

    @BeforeEach
    void setUp() {
        AppProperties props = new AppProperties(null, null, "uploads", "", "x", false, new AppProperties.Rules(48, 60, 10, 60, 7), 1);
        service = new OfferService(negotiations, offers, messages, listings, rentals, sales, blocks, users, deals, notifications, props);
    }

    private static Listing listing(Listing.Type type, boolean negotiable) {
        Listing l = new Listing();
        l.setType(type);
        l.setNegotiable(negotiable);
        l.setSalePrice(new BigDecimal("1500.00"));
        l.setRentDaily(new BigDecimal("100.00"));
        l.setRentWeekly(new BigDecimal("500.00"));
        l.setMinDays(2);
        l.setMaxDays(14);
        return l;
    }

    @Test
    void saleOffersMustBeWithinTheAskingPrice() {
        Listing l = listing(Listing.Type.SALE, true);
        assertThat(service.validateTerms(l, new BigDecimal("1000"), null, null)).isEqualByComparingTo("1000");
        assertThatThrownBy(() -> service.validateTerms(l, new BigDecimal("1600"), null, null)).hasMessageContaining("higher than");
        assertThatThrownBy(() -> service.validateTerms(l, new BigDecimal("300"), null, null)).hasMessageContaining("too low");
        Listing fixed = listing(Listing.Type.SALE, false);
        assertThatThrownBy(() -> service.validateTerms(fixed, new BigDecimal("1400"), null, null)).hasMessageContaining("fixed");
    }

    @Test
    void rentOffersAreCheckedAgainstTheCalculatedRent() {
        when(rentals.overlaps(any(), any(), any(), any())).thenReturn(false);
        when(blocks.overlaps(any(), any(), any())).thenReturn(false);
        Listing l = listing(Listing.Type.RENT, true);
        // 3 days at ₹100/day = ₹300; no amount means "the calculated rent"
        assertThat(service.validateTerms(l, null, today, today.plusDays(2))).isEqualByComparingTo("300");
        assertThat(service.validateTerms(l, new BigDecimal("250"), today, today.plusDays(2))).isEqualByComparingTo("250");
        assertThatThrownBy(() -> service.validateTerms(l, new BigDecimal("400"), today, today.plusDays(2)))
                .hasMessageContaining("can't offer more");
    }

    @Test
    void bookingDatesMustFitTheListing() {
        Listing l = listing(Listing.Type.FREE, false);
        assertThatThrownBy(() -> service.validateTerms(l, null, today.minusDays(1), today.plusDays(2)))
                .hasMessageContaining("past");
        assertThatThrownBy(() -> service.validateTerms(l, null, today, today)).hasMessageContaining("minimum");
        assertThatThrownBy(() -> service.validateTerms(l, null, today, today.plusDays(20))).hasMessageContaining("at most");
        assertThatThrownBy(() -> service.validateTerms(l, null, today.plusDays(90), today.plusDays(92))).hasMessageContaining("ahead");
    }

    @Test
    void bookedOrBlockedDatesAreRefused() {
        Listing l = listing(Listing.Type.FREE, false);
        when(rentals.overlaps(any(), any(), any(), any())).thenReturn(true);
        assertThatThrownBy(() -> service.validateTerms(l, null, today, today.plusDays(2)))
                .isInstanceOf(ApiException.class).hasMessageContaining("already booked");
    }

    @Test
    void listingsThatAreNotAvailableTakeNoOffers() {
        Listing l = listing(Listing.Type.SALE, true);
        l.setStatus(Listing.Status.RESERVED);
        assertThatThrownBy(() -> service.validateTerms(l, new BigDecimal("1000"), null, null))
                .hasMessageContaining("promised to someone else");
    }
}
