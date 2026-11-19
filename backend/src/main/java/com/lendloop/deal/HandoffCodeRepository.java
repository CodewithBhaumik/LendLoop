package com.lendloop.deal;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface HandoffCodeRepository extends JpaRepository<HandoffCode, Long> {

    Optional<HandoffCode> findByToken(String token);

    boolean existsByToken(String token);

    /** Locks the code so the same code can never be accepted twice at the same moment. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from HandoffCode c where c.token = :token")
    Optional<HandoffCode> lockByToken(String token);

    Optional<HandoffCode> findByRentalIdAndPurpose(Long rentalId, HandoffCode.Purpose purpose);

    Optional<HandoffCode> findBySaleId(Long saleId);

    List<HandoffCode> findByRentalIdAndStatus(Long rentalId, HandoffCode.Status status);

    List<HandoffCode> findBySaleIdAndStatus(Long saleId, HandoffCode.Status status);

    @EntityGraph(attributePaths = {"rental", "rental.listing", "rental.renter", "sale", "sale.listing", "sale.buyer"})
    @Query("select c from HandoffCode c where c.verifiedBy.id = :userId and c.status = :verified order by c.verifiedAt desc")
    List<HandoffCode> findRecentVerifiedBy(Long userId, HandoffCode.Status verified, Pageable limit);
}
