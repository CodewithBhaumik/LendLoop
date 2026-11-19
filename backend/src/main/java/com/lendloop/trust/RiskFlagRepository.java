package com.lendloop.trust;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface RiskFlagRepository extends JpaRepository<RiskFlag, Long> {

    @EntityGraph(attributePaths = {"user", "reviewedBy"})
    List<RiskFlag> findAllByOrderByPointsDesc();

    @EntityGraph(attributePaths = {"reviewedBy"})
    List<RiskFlag> findByUserIdOrderByPointsDesc(Long userId);

    /** All flags, locked while the scanner updates them. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select f from RiskFlag f")
    List<RiskFlag> lockAll();
}
