package com.drivenow.model;

import com.drivenow.util.PasswordHasher;
import com.drivenow.util.Validator;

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

    public boolean checkPassword(String rawPassword) {

        if (rawPassword == null || passwordHash == null || salt == null) {

            return false;

        }
        return passwordHash.equals(PasswordHasher.hash(rawPassword, salt));

    }

    public void updateProfile(String newName, String newPhone, String newEmail) {

        if (newName == null || newName.isBlank()) {

            throw new IllegalArgumentException("Name cannot be blank.");

        }
        if (newPhone == null || newPhone.isBlank()) {

            throw new IllegalArgumentException("Phone cannot be blank.");

        }
        if (!Validator.isValidPhone(newPhone)) {

            throw new IllegalArgumentException("Phone must be 11 digits starting with 01.");

        }
        if (newEmail == null || newEmail.isBlank()) {

            throw new IllegalArgumentException("Email cannot be blank.");

        }
        this.name = newName.trim();
        this.phone = newPhone.trim();
        this.email = newEmail.trim();

    }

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
