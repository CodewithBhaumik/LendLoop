package com.lendloop.catalog;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CampusLocationRepository extends JpaRepository<CampusLocation, Long> {

    List<CampusLocation> findAllByOrderBySortOrder();
}
