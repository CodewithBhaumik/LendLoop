package com.lendloop.dao;

import com.lendloop.model.CampusLocation;

import java.util.List;

/** Read-only access to {@code campus_locations} (hostels, blocks and common areas). */
public class CampusLocationDao extends BaseDao {

    public List<CampusLocation> findAll() {
        return query("SELECT location_id, name, zone FROM campus_locations ORDER BY sort_order, name",
                rs -> new CampusLocation(rs.getInt("location_id"), rs.getString("name"),
                        enumOf(CampusLocation.Zone.class, rs.getString("zone"))));
    }
}
