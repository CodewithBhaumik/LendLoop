package com.lendloop.listing;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ListingRepository extends JpaRepository<Listing, Long>, JpaSpecificationExecutor<Listing> {

    @Override
    @EntityGraph(attributePaths = {"owner", "owner.department", "category", "pickupLocation"})
    Page<Listing> findAll(Specification<Listing> spec, Pageable pageable);

    @EntityGraph(attributePaths = {"owner", "owner.department", "category", "pickupLocation"})
    List<Listing> findByIdIn(Collection<Long> ids);

    @EntityGraph(attributePaths = {"owner", "owner.department", "category", "pickupLocation"})
    Optional<Listing> findWithDetailsById(Long id);

    @EntityGraph(attributePaths = {"owner", "owner.department", "category", "pickupLocation"})
    List<Listing> findByOwnerIdAndStatusNotOrderByCreatedAtDesc(Long ownerId, Listing.Status excluded);

    @EntityGraph(attributePaths = {"owner", "owner.department", "category", "pickupLocation"})
    List<Listing> findByOwnerIdAndStatusOrderByCreatedAtDesc(Long ownerId, Listing.Status status);

    @EntityGraph(attributePaths = {"owner", "owner.department", "category", "pickupLocation"})
    List<Listing> findByStatusInOrderByCreatedAtDesc(Collection<Listing.Status> statuses);

    @EntityGraph(attributePaths = {"owner", "owner.department", "category", "pickupLocation"})
    List<Listing> findAllByOrderByCreatedAtDesc();

    /** Row lock until the transaction ends: two people accepting or booking at once are serialised. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select l from Listing l where l.id = :id")
    Optional<Listing> lockById(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select l from Listing l where l.status in :statuses and l.expiresAt <= :now")
    List<Listing> lockExpired(Collection<Listing.Status> statuses, LocalDateTime now);

    /** Live or recently sold listings of the same category and type, for the price insight. */
    @Query("select l from Listing l where l.category.id = :categoryId and l.type = :type and l.id <> :excludeId "
            + "and (l.status in :live or (l.status = :sold and l.updatedAt > :soldSince))")
    List<Listing> findComparable(Long categoryId, Listing.Type type, Long excludeId, Collection<Listing.Status> live,
                                 Listing.Status sold, LocalDateTime soldSince);

    @EntityGraph(attributePaths = {"owner", "owner.department", "category", "pickupLocation"})
    @Query("select l from Listing l where l.type = :type and l.status = :status and l.category.id = :categoryId "
            + "and lower(l.title) like :pattern and l.owner.id <> :ownerId order by l.salePrice asc")
    List<Listing> findSimilar(Listing.Type type, Listing.Status status, Long categoryId, String pattern, Long ownerId,
                              Pageable limit);

    long countByOwnerIdAndStatusIn(Long ownerId, Collection<Listing.Status> statuses);

    /** Most viewed, saved and negotiated live listings of the last days. */
    @Query(nativeQuery = true, value = """
            SELECT l.id FROM listings l JOIN users u ON u.id = l.owner_id
            LEFT JOIN (SELECT listing_id, COUNT(*) AS n FROM listing_views
                       WHERE viewed_at > LOCALTIMESTAMP - INTERVAL '7 days' GROUP BY listing_id) v ON v.listing_id = l.id
            LEFT JOIN (SELECT listing_id, COUNT(*) AS n FROM wishlist_items
                       WHERE created_at > LOCALTIMESTAMP - INTERVAL '14 days' GROUP BY listing_id) w ON w.listing_id = l.id
            LEFT JOIN (SELECT listing_id, COUNT(*) AS n FROM negotiations
                       WHERE created_at > LOCALTIMESTAMP - INTERVAL '7 days' GROUP BY listing_id) n ON n.listing_id = l.id
            WHERE l.status = 'AVAILABLE' AND u.status = 'ACTIVE' AND l.owner_id <> :viewerId
              AND (l.expires_at IS NULL OR l.expires_at > LOCALTIMESTAMP)
              AND COALESCE(v.n, 0) + COALESCE(w.n, 0) + COALESCE(n.n, 0) > 0
            ORDER BY COALESCE(v.n, 0) + 3 * COALESCE(w.n, 0) + 5 * COALESCE(n.n, 0) DESC, l.created_at DESC
            LIMIT :limit""")
    List<Long> trendingIds(Long viewerId, int limit);

    /**
     * "Picked for you": categories the student viewed (weight 1), saved (3) or negotiated in (4)
     * come first, then listings from the same department, then the newest.
     */
    @Query(nativeQuery = true, value = """
            SELECT l.id FROM listings l JOIN users u ON u.id = l.owner_id
            LEFT JOIN (SELECT l2.category_id, SUM(x.w) AS w FROM (
                           SELECT listing_id, 1 AS w FROM listing_views
                           WHERE user_id = :userId AND viewed_at > LOCALTIMESTAMP - INTERVAL '30 days'
                           UNION ALL SELECT listing_id, 3 FROM wishlist_items WHERE user_id = :userId
                           UNION ALL SELECT listing_id, 4 FROM negotiations WHERE buyer_id = :userId) x
                       JOIN listings l2 ON l2.id = x.listing_id GROUP BY l2.category_id) pref ON pref.category_id = l.category_id
            WHERE l.status = 'AVAILABLE' AND u.status = 'ACTIVE' AND l.owner_id <> :userId
              AND (l.expires_at IS NULL OR l.expires_at > LOCALTIMESTAMP)
              AND NOT EXISTS (SELECT 1 FROM negotiations n2 WHERE n2.listing_id = l.id AND n2.buyer_id = :userId)
            ORDER BY COALESCE(pref.w, 0) DESC, (u.department_id IS NOT DISTINCT FROM :departmentId) DESC, l.created_at DESC
            LIMIT :limit""")
    List<Long> recommendedIds(Long userId, Long departmentId, int limit);
}
