package com.lendloop.listing;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface WishlistItemRepository extends JpaRepository<WishlistItem, Long> {

    Optional<WishlistItem> findByUserIdAndListingId(Long userId, Long listingId);

    @Query("select w.listing.id from WishlistItem w where w.user.id = :userId order by w.createdAt desc")
    List<Long> findListingIds(Long userId);

    @Query("select w.listing.id from WishlistItem w where w.user.id = :userId and w.listing.id in :listingIds")
    Set<Long> findSavedAmong(Long userId, Collection<Long> listingIds);

    /** Students who saved the listing (for price-drop alerts). */
    @Query("select w.user.id from WishlistItem w where w.listing.id = :listingId")
    List<Long> findUserIds(Long listingId);

    long countByUserId(Long userId);
}
