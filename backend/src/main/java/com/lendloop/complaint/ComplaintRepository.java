package com.lendloop.complaint;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ComplaintRepository extends JpaRepository<Complaint, Long> {

    @EntityGraph(attributePaths = {"complainant", "reportedUser", "listing", "assignedAdmin"})
    Optional<Complaint> findWithDetailsById(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Complaint c where c.id = :id")
    Optional<Complaint> lockById(Long id);

    @EntityGraph(attributePaths = {"complainant", "reportedUser", "listing", "assignedAdmin"})
    List<Complaint> findByComplainantIdOrderByCreatedAtDesc(Long complainantId);

    /** Cases about a student: as the reported user or as owner of a reported listing. */
    @EntityGraph(attributePaths = {"complainant", "reportedUser", "listing", "assignedAdmin"})
    @Query("select c from Complaint c left join c.listing l where c.reportedUser.id = :userId or l.owner.id = :userId "
            + "order by c.createdAt desc")
    List<Complaint> findAgainst(Long userId);

    @EntityGraph(attributePaths = {"complainant", "reportedUser", "listing", "assignedAdmin"})
    List<Complaint> findAllByOrderByCreatedAtDesc();

    List<Complaint> findByComplainantIdAndStatusIn(Long complainantId, Collection<Complaint.Status> statuses);

    long countByStatusIn(Collection<Complaint.Status> statuses);
}
