package com.lendloop.negotiation;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface NegotiationRepository extends JpaRepository<Negotiation, Long> {

    Optional<Negotiation> findByListingIdAndBuyerId(Long listingId, Long buyerId);

    /** Id lookups that do not load the entity, so a following lock query loads it fresh. */
    @Query("select n.id from Negotiation n where n.listing.id = :listingId and n.buyer.id = :buyerId")
    Optional<Long> findIdByListingAndBuyer(Long listingId, Long buyerId);

    @Query("select n.listing.id from Negotiation n where n.id = :id")
    Optional<Long> findListingId(Long id);

    @EntityGraph(attributePaths = {"listing", "listing.owner", "listing.category", "buyer"})
    Optional<Negotiation> findWithDetailsById(Long id);

    /** Every conversation the user takes part in, as buyer or as owner, most recent first. */
    @EntityGraph(attributePaths = {"listing", "listing.owner", "listing.category", "buyer"})
    @Query("select n from Negotiation n where n.buyer.id = :userId or n.listing.owner.id = :userId "
            + "order by n.lastActivityAt desc, n.id desc")
    List<Negotiation> findForUser(Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select n from Negotiation n where n.id = :id")
    Optional<Negotiation> lockById(Long id);

    /** Closes the other conversations about a listing that has just been sold. */
    @Modifying
    @Query("update Negotiation n set n.status = :closed where n.listing.id = :listingId and n.id <> :keepId and n.status = :open")
    int closeOthers(Long listingId, Long keepId, Negotiation.Status open, Negotiation.Status closed);
}
