package com.lendloop.model;

/** A hostel, academic block or common area used for pickup locations and "near me" filters. */
public class CampusLocation {

    /** Kind of place. */
    public enum Zone { HOSTEL, ACADEMIC, COMMON }

    private int id;
    private String name;
    private Zone zone;

    public CampusLocation() {
    }

    public CampusLocation(int id, String name, Zone zone) {
        this.id = id;
        this.name = name;
        this.zone = zone;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public Zone getZone() {
        return zone;
    }

    public void setZone(Zone zone) {
        this.zone = zone;
    }

    @Override
    public String toString() {
        return name;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof CampusLocation && ((CampusLocation) o).id == id;
    }

    @Override
    public int hashCode() {
        return Integer.hashCode(id);
    }
}
