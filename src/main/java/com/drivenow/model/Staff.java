package com.drivenow.model;

/**
 * Staff user: handles pickups, returns and service records at a home branch.
 */
public class Staff extends User {

    private final String employeeId;
    private Branch branch;

    public Staff(int id, String name, String phone, String email,
                 String passwordHash, String salt, String employeeId, Branch branch) {
        super(id, name, phone, email, passwordHash, salt);
        this.employeeId = employeeId;
        this.branch = branch;
    }

    @Override
    public Role getRole() {
        return Role.STAFF;
    }

    public String getEmployeeId() {
        return employeeId;
    }

    public Branch getBranch() {
        return branch;
    }

    public void setBranch(Branch branch) {
        this.branch = branch;
    }
}
