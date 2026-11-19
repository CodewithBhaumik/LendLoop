package com.lendloop.user;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface OutboxEmailRepository extends JpaRepository<OutboxEmail, Long> {

    List<OutboxEmail> findTop20ByToAddressOrderByCreatedAtDescIdDesc(String toAddress);
}
