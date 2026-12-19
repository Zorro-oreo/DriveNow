package com.drivenow.service;

import com.drivenow.data.AuditLog;
import com.drivenow.data.DataStore;
import com.drivenow.model.Customer;
import com.drivenow.model.User;
import com.drivenow.util.PasswordHasher;
import com.drivenow.util.Validator;

public class AuthService {

    private final DataStore store;
    private User currentUser;

    public AuthService(DataStore store) {
        this.store = store;
    }

    public Customer register(String name, String phone, String email, String password, String licenseNumber) {
        if (isBlank(name) || isBlank(phone) || isBlank(email) || isBlank(licenseNumber)) {
            throw new IllegalArgumentException("Please fill in every field.");
        }
        if (!Validator.isValidPhone(phone)) {
            throw new IllegalArgumentException("Phone must be 11 digits starting with 01.");
        }
        if (!email.contains("@")) {
            throw new IllegalArgumentException("Please enter a valid email.");
        }
        if (password == null || password.length() < 6) {
            throw new IllegalArgumentException("Password must be at least 6 characters.");
        }
        if (store.findUserByEmail(email.trim()) != null) {
            throw new IllegalArgumentException("An account with this email already exists.");
        }

        String salt = PasswordHasher.newSalt();
        Customer customer = new Customer(store.nextUserId(), name.trim(), phone.trim(), email.trim(),
                PasswordHasher.hash(password, salt), salt, licenseNumber.trim());
        store.addUser(customer);
        AuditLog.getInstance().log(customer, "Registered account");
        store.save();
        return customer;
    }

    public User login(String email, String password) {
        User user = isBlank(email) ? null : store.findUserByEmail(email.trim());
        if (user == null || !user.checkPassword(password)) {
            throw new IllegalArgumentException("Wrong email or password.");
        }
        currentUser = user;
        return user;
    }

    public void logout() {
        currentUser = null;
    }

    public User getCurrentUser() {
        return currentUser;
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}