package com.lendloop.catalog;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** A hostel, academic block or common area, used for pickup places and the "near me" filter. */
@Entity
@Table(name = "campus_locations")
public class CampusLocation {

    public enum Zone { HOSTEL, ACADEMIC, COMMON }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String name;
    @Enumerated(EnumType.STRING)
    private Zone zone;
    private int sortOrder;

    public Long getId() { return id; }
    public String getName() { return name; }
    public Zone getZone() { return zone; }
    public int getSortOrder() { return sortOrder; }
}
