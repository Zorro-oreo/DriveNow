package com.drivenow.model;

public class Admin extends Staff {

    public Admin(int id, String name, String phone, String email, String passwordHash, String salt, String employeeId, Branch branch) {

        super(id, name, phone, email, passwordHash, salt, employeeId, branch);

    }

    @Override
    public Role getRole() {

        return Role.ADMIN;

    }

}
