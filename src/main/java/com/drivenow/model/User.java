package com.drivenow.model;

import com.drivenow.util.PasswordHasher;

/**
 * Shared identity and login data for every human role (single-table inheritance
 * in the database, see NFR-03).
 */
public abstract class User {

    private final int id;
    private String name;
    private String phone;
    private String email;
    private String passwordHash;
    private String salt;

    protected User(int id, String name, String phone, String email,
                   String passwordHash, String salt) {
        this.id = id;
        this.name = name;
        this.phone = phone;
        this.email = email;
        this.passwordHash = passwordHash;
        this.salt = salt;
    }

    /**
     * Checks a raw password against the stored SHA-256 hash and salt.
     */
    public boolean checkPassword(String rawPassword) {
        if (rawPassword == null || passwordHash == null || salt == null) {
            return false;
        }
        return passwordHash.equals(PasswordHasher.hash(rawPassword, salt));
    }

    /**
     * UC-02: updates the editable profile fields.
     */
    public void updateProfile(String newName, String newPhone, String newEmail) {
        if (newName == null || newName.isBlank()) {
            throw new IllegalArgumentException("Name cannot be blank.");
        }
        if (newPhone == null || newPhone.isBlank()) {
            throw new IllegalArgumentException("Phone cannot be blank.");
        }
        if (newEmail == null || newEmail.isBlank()) {
            throw new IllegalArgumentException("Email cannot be blank.");
        }
        this.name = newName.trim();
        this.phone = newPhone.trim();
        this.email = newEmail.trim();
    }

    /**
     * Role used by the UI to open the customer, staff or admin window and by
     * the database to fill the users.role column.
     */
    public abstract Role getRole();

    public int getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getPhone() {
        return phone;
    }

    public String getEmail() {
        return email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public String getSalt() {
        return salt;
    }

    protected void setPasswordCredentials(String passwordHash, String salt) {
        this.passwordHash = passwordHash;
        this.salt = salt;
    }
}
