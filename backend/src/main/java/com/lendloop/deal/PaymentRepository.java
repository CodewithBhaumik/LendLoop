package com.lendloop.deal;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    @EntityGraph(attributePaths = {"payer", "payee"})
    List<Payment> findByRentalIdOrderById(Long rentalId);

    @EntityGraph(attributePaths = {"payer", "payee"})
    List<Payment> findBySaleIdOrderById(Long saleId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Payment p where p.id = :id")
    Optional<Payment> lockById(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Payment p where p.rental.id = :rentalId and p.status = :status")
    List<Payment> lockByRentalAndStatus(Long rentalId, Payment.Status status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Payment p where p.sale.id = :saleId and p.status = :status")
    List<Payment> lockBySaleAndStatus(Long saleId, Payment.Status status);

    /** Payment history of one student (as payer or payee), newest first. */
    @EntityGraph(attributePaths = {"payer", "payee", "rental", "rental.listing", "sale", "sale.listing"})
    @Query("select p from Payment p where (p.payer.id = :userId or p.payee.id = :userId) and p.status <> :cancelled "
            + "order by coalesce(p.paidAt, p.createdAt) desc, p.id desc")
    List<Payment> findForUser(Long userId, Payment.Status cancelled);

    @EntityGraph(attributePaths = {"payer", "payee", "rental", "rental.listing", "sale", "sale.listing"})
    List<Payment> findAllByOrderByCreatedAtDescIdDesc();

    /** [rental id, amount the payer still owes] for several rentals. */
    @Query("select p.rental.id, sum(p.amount) from Payment p where p.rental.id in :rentalIds and p.status = :status "
            + "group by p.rental.id")
    List<Object[]> sumByRental(java.util.Collection<Long> rentalIds, Payment.Status status);

    /** [sale id, status] of the sale-price payments of several sales. */
    @Query("select p.sale.id, p.status from Payment p where p.sale.id in :saleIds and p.purpose = :purpose")
    List<Object[]> statusBySale(java.util.Collection<Long> saleIds, Payment.Purpose purpose);
}
