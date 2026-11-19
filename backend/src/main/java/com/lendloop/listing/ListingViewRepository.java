package com.lendloop.listing;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.List;

public interface ListingViewRepository extends JpaRepository<ListingView, Long> {

    @Query("select count(v) > 0 from ListingView v where v.user.id = :userId and v.listing.id = :listingId "
            + "and v.viewedAt > :since")
    boolean viewedSince(Long userId, Long listingId, LocalDateTime since);

    /** Listings the student opened, most recent first. */
    @Query("select v.listing.id from ListingView v where v.user.id = :userId group by v.listing.id order by max(v.viewedAt) desc")
    List<Long> recentlyViewedIds(Long userId, Pageable limit);
}
