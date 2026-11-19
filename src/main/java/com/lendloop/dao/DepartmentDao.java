package com.lendloop.dao;

import com.lendloop.model.Department;

import java.util.List;

/** Read-only access to the {@code departments} table. */
public class DepartmentDao extends BaseDao {

    /** Academic departments a student can belong to (the admin office is excluded). */
    public List<Department> findAll() {
        return query("SELECT department_id, code, name FROM departments WHERE code <> 'SA' ORDER BY name",
                rs -> new Department(rs.getInt("department_id"), rs.getString("code"), rs.getString("name")));
    }
}
