package com.lendloop.deal;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface RentalRepository extends JpaRepository<Rental, Long> {

    @EntityGraph(attributePaths = {"listing", "listing.owner", "listing.category", "renter"})
    Optional<Rental> findWithDetailsById(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Rental r where r.id = :id")
    Optional<Rental> lockById(Long id);

    /** Rentals and loans where the user is renter or owner, newest first. */
    @EntityGraph(attributePaths = {"listing", "listing.owner", "listing.category", "renter"})
    @Query("select r from Rental r where r.renter.id = :userId or r.listing.owner.id = :userId order by r.createdAt desc, r.id desc")
    List<Rental> findForUser(Long userId);

    @EntityGraph(attributePaths = {"listing", "listing.owner", "listing.category", "renter"})
    List<Rental> findByNegotiationIdOrderByCreatedAtDesc(Long negotiationId);

    @EntityGraph(attributePaths = {"listing", "listing.owner", "listing.category", "renter"})
    List<Rental> findAllByOrderByCreatedAtDesc();

    /** True when the dates clash with an open booking (call while holding the listing lock). */
    @Query("select count(r) > 0 from Rental r where r.listing.id = :listingId and r.status in :open "
            + "and r.startDate <= :end and r.endDate >= :start")
    boolean overlaps(Long listingId, Collection<Rental.Status> open, LocalDate start, LocalDate end);

    @Query("select r from Rental r where r.listing.id = :listingId and r.status in :open and r.endDate >= :today order by r.startDate")
    List<Rental> findBooked(Long listingId, Collection<Rental.Status> open, LocalDate today);

    boolean existsByListingIdAndStatus(Long listingId, Rental.Status status);

    List<Rental> findByListingIdAndStatusIn(Long listingId, Collection<Rental.Status> statuses);

    // ---- background job ----

    @EntityGraph(attributePaths = {"listing", "listing.owner", "renter"})
    @Query("select r from Rental r where r.status = :active and r.endDate between :today and :tomorrow and r.reminderSentAt is null")
    List<Rental> findDueSoon(Rental.Status active, LocalDate today, LocalDate tomorrow);

    @EntityGraph(attributePaths = {"listing", "listing.owner", "renter"})
    @Query("select r from Rental r where r.status = :active and r.endDate < :today and r.overdueNotifiedAt is null")
    List<Rental> findNewlyOverdue(Rental.Status active, LocalDate today);

    @EntityGraph(attributePaths = {"listing", "listing.owner", "renter"})
    @Query("select r from Rental r where r.status = :awaiting and r.endDate < :today")
    List<Rental> findMissedPickups(Rental.Status awaiting, LocalDate today);

    @EntityGraph(attributePaths = {"listing", "listing.owner", "renter"})
    @Query("select r from Rental r where r.status = :returned and r.depositStatus = :held and r.returnedAt < :cutoff")
    List<Rental> findUnsettledDeposits(Rental.Status returned, Rental.DepositStatus held, LocalDateTime cutoff);
}
