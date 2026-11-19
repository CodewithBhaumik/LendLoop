package com.lendloop.negotiation;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface OfferRepository extends JpaRepository<Offer, Long> {

    /** The full offer history of a conversation, oldest first. */
    @EntityGraph(attributePaths = {"madeBy"})
    List<Offer> findByNegotiationIdOrderByCreatedAtAscIdAsc(Long negotiationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from Offer o where o.id = :id")
    Optional<Offer> lockById(Long id);

    @Query("select o.negotiation.id from Offer o where o.id = :id")
    Optional<Long> findNegotiationId(Long id);

    @Query("select count(o) > 0 from Offer o where o.negotiation.listing.id = :listingId and o.status = :status")
    boolean existsForListing(Long listingId, Offer.Status status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from Offer o where o.negotiation.id = :negotiationId and o.status = :status")
    List<Offer> lockByNegotiationAndStatus(Long negotiationId, Offer.Status status);

    /** Pending offers on a listing in other conversations (call while holding the listing lock). */
    @Query("select o from Offer o join fetch o.negotiation n join fetch n.buyer "
            + "where n.listing.id = :listingId and o.status = :status and n.id <> :exceptNegotiationId")
    List<Offer> findByListingAndStatus(Long listingId, Offer.Status status, Long exceptNegotiationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from Offer o where o.status = :status and o.expiresAt <= :now")
    List<Offer> lockExpired(Offer.Status status, LocalDateTime now);

    @Query("select o from Offer o where o.negotiation.id in :negotiationIds and o.status = :status")
    List<Offer> findByNegotiationsAndStatus(Collection<Long> negotiationIds, Offer.Status status);

    /** Pending offers waiting for this user to answer. */
    @Query("select count(o) from Offer o where o.status = :status and o.expiresAt > :now and o.madeBy.id <> :userId "
            + "and (o.negotiation.buyer.id = :userId or o.negotiation.listing.owner.id = :userId)")
    long countToAnswer(Long userId, Offer.Status status, LocalDateTime now);
}
