package com.lendloop.listing;

import com.lendloop.deal.Rental;
import com.lendloop.user.User;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Builds the database query for the Explore page from the chosen filters. */
final class ListingSearch {

    private ListingSearch() {
    }

    /** Live listings of other students that match the filters. */
    static Specification<Listing> matching(ListingDtos.Search s, Long viewerId) {
        return (root, query, cb) -> {
            List<Predicate> where = new ArrayList<>();
            Join<Listing, User> owner = root.join("owner");
            where.add(cb.equal(root.get("status"), Listing.Status.AVAILABLE));
            where.add(cb.equal(owner.get("status"), User.Status.ACTIVE));
            where.add(cb.or(cb.isNull(root.get("expiresAt")), cb.greaterThan(root.get("expiresAt"), LocalDateTime.now())));
            where.add(cb.notEqual(owner.get("id"), viewerId));

            if (s.q() != null && !s.q().isBlank()) {
                String pattern = "%" + s.q().trim().toLowerCase(Locale.ROOT)
                        .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
                where.add(cb.or(
                        cb.like(cb.lower(root.get("title")), pattern, '\\'),
                        cb.like(cb.lower(root.get("description")), pattern, '\\'),
                        cb.like(cb.lower(root.get("category").get("name")), pattern, '\\')));
            }
            if (s.categoryId() != null) {
                where.add(cb.equal(root.get("category").get("id"), s.categoryId()));
            }
            if (s.type() != null) {
                where.add(cb.equal(root.get("type"), s.type()));
            }
            if (s.locationId() != null) {
                where.add(cb.equal(root.get("pickupLocation").get("id"), s.locationId()));
            }
            if (s.condition() != null) {
                where.add(cb.equal(root.get("condition"), s.condition()));
            }
            if (s.maxPrice() != null) {
                where.add(cb.lessThanOrEqualTo(root.get("headlinePrice"), s.maxPrice()));
            }
            if (s.verifiedOnly()) {
                where.add(cb.equal(owner.get("verificationStatus"), User.Verification.VERIFIED));
            }
            if (s.negotiableOnly()) {
                where.add(cb.isTrue(root.get("negotiable")));
                where.add(cb.notEqual(root.get("type"), Listing.Type.FREE));
            }
            if (s.availableNow()) {
                // not rented out at the moment
                Subquery<Long> out = query.subquery(Long.class);
                var r = out.from(Rental.class);
                out.select(r.get("id")).where(
                        cb.equal(r.get("listing"), root),
                        cb.or(cb.equal(r.get("status"), Rental.Status.ACTIVE),
                                cb.and(cb.equal(r.get("status"), Rental.Status.AWAITING_PICKUP),
                                        cb.lessThanOrEqualTo(r.get("startDate"), LocalDate.now()))));
                where.add(cb.not(cb.exists(out)));
            }
            return cb.and(where.toArray(Predicate[]::new));
        };
    }
}
