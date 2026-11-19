package com.lendloop.user;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface StudentVerificationRepository extends JpaRepository<StudentVerification, Long> {

    Optional<StudentVerification> findByUserId(Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select v from StudentVerification v where v.user.id = :userId")
    Optional<StudentVerification> lockByUserId(Long userId);
}
