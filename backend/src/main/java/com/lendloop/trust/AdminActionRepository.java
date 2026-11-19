package com.lendloop.trust;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

/** The audit log. Only inserts happen: the entity is immutable and a database trigger forbids changes. */
public interface AdminActionRepository extends JpaRepository<AdminAction, Long> {

    @EntityGraph(attributePaths = {"admin", "targetUser", "listing", "complaint"})
    List<AdminAction> findTop500ByOrderByCreatedAtDescIdDesc();

    @EntityGraph(attributePaths = {"admin", "targetUser", "listing", "complaint"})
    List<AdminAction> findByTargetUserIdOrderByCreatedAtDescIdDesc(Long userId);

    @EntityGraph(attributePaths = {"admin", "targetUser", "listing", "complaint"})
    List<AdminAction> findByComplaintIdOrderByCreatedAtAscIdAsc(Long complaintId);

    /** Latest decision per student, for the Trust & Safety queue. */
    @EntityGraph(attributePaths = {"admin", "targetUser"})
    @Query("select a from AdminAction a where a.id in "
            + "(select max(a2.id) from AdminAction a2 where a2.targetUser is not null group by a2.targetUser.id)")
    List<AdminAction> findLatestPerUser();
}
