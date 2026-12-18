package com.drivenow.model;

/**
 * Admin user: staff privileges plus management of cars, branches, staff,
 * pricing rules and service intervals.
 */
public class Admin extends Staff {

    public Admin(int id, String name, String phone, String email,
                 String passwordHash, String salt, String employeeId, Branch branch) {
        super(id, name, phone, email, passwordHash, salt, employeeId, branch);
    }

    @Override
    public String getRole() {
        return "ADMIN";
    }
}
