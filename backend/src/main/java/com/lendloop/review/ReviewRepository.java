package com.lendloop.review;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;

public interface ReviewRepository extends JpaRepository<Review, Long> {

    boolean existsByRentalIdAndReviewerId(Long rentalId, Long reviewerId);

    boolean existsBySaleIdAndReviewerId(Long saleId, Long reviewerId);

    @EntityGraph(attributePaths = {"reviewer", "rental", "rental.listing", "sale", "sale.listing"})
    List<Review> findByRevieweeIdOrderByCreatedAtDesc(Long revieweeId);

    /** [user id, average rating, review count] for several users at once. */
    @Query("select r.reviewee.id, avg(r.rating), count(r) from Review r where r.reviewee.id in :userIds group by r.reviewee.id")
    List<Object[]> summarize(Collection<Long> userIds);

    @Query("select r.rental.id from Review r where r.reviewer.id = :userId and r.rental.id in :rentalIds")
    List<Long> findReviewedRentals(Long userId, Collection<Long> rentalIds);

    @Query("select r.sale.id from Review r where r.reviewer.id = :userId and r.sale.id in :saleIds")
    List<Long> findReviewedSales(Long userId, Collection<Long> saleIds);
}
