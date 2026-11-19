package com.lendloop.listing;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface AvailabilityBlockRepository extends JpaRepository<AvailabilityBlock, Long> {

    List<AvailabilityBlock> findByListingIdAndEndDateGreaterThanEqualOrderByStartDate(Long listingId, LocalDate today);

    Optional<AvailabilityBlock> findByIdAndListingId(Long id, Long listingId);

    @Query("select count(b) > 0 from AvailabilityBlock b where b.listing.id = :listingId "
            + "and b.startDate <= :end and b.endDate >= :start")
    boolean overlaps(Long listingId, LocalDate start, LocalDate end);
}
