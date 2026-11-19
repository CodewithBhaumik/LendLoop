package com.lendloop.deal;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface SaleRepository extends JpaRepository<Sale, Long> {

    @EntityGraph(attributePaths = {"listing", "listing.owner", "listing.category", "buyer"})
    Optional<Sale> findWithDetailsById(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Sale s where s.id = :id")
    Optional<Sale> lockById(Long id);

    @EntityGraph(attributePaths = {"listing", "listing.owner", "listing.category", "buyer"})
    @Query("select s from Sale s where s.buyer.id = :userId or s.listing.owner.id = :userId order by s.createdAt desc, s.id desc")
    List<Sale> findForUser(Long userId);

    @EntityGraph(attributePaths = {"listing", "listing.owner", "listing.category", "buyer"})
    List<Sale> findByNegotiationIdOrderByCreatedAtDesc(Long negotiationId);

    @EntityGraph(attributePaths = {"listing", "listing.owner", "listing.category", "buyer"})
    List<Sale> findAllByOrderByCreatedAtDesc();

    /** The non-cancelled sale of a listing, if any. */
    @Query("select s from Sale s where s.listing.id = :listingId and s.status <> :cancelled")
    Optional<Sale> findOpenForListing(Long listingId, Sale.Status cancelled);
}
