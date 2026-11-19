package com.lendloop.complaint;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface EvidenceRepository extends JpaRepository<Evidence, Long> {

    @EntityGraph(attributePaths = {"uploadedBy"})
    List<Evidence> findByComplaintIdOrderByCreatedAtAscIdAsc(Long complaintId);

    Optional<Evidence> findByIdAndComplaintId(Long id, Long complaintId);

    long countByComplaintId(Long complaintId);
}
