package com.foodexpress.model;

import java.time.LocalDateTime;
import java.util.Objects;

import com.foodexpress.model.enums.Role;
import com.foodexpress.model.enums.UserStatus;

/**
 * A person who can sign in.
 *
 * <p>Only the BCrypt hash of the password is held; the plain password never leaves the login
 * screen. Customers, restaurant managers and riders extend this class with their own profile
 * data, while an administrator is a plain {@code User} with {@link Role#ADMIN}.</p>
 */
public class User {

    private final long id;
    private String fullName;
    private String email;
    private String passwordHash;
    private String phone;
    private final Role role;
    private UserStatus status;
    private final LocalDateTime createdAt;

    public User(long id, String fullName, String email, String passwordHash,
                String phone, Role role) {
        this.id = id;
        this.fullName = fullName;
        this.email = email == null ? null : email.toLowerCase();
        this.passwordHash = passwordHash;
        this.phone = phone;
        this.role = role;
        this.status = UserStatus.ACTIVE;
        this.createdAt = LocalDateTime.now();
    }

    public long getId() {
        return id;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email == null ? null : email.toLowerCase();
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public Role getRole() {
        return role;
    }

    public UserStatus getStatus() {
        return status;
    }

    public void setStatus(UserStatus status) {
        this.status = status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public boolean isBlocked() {
        return status == UserStatus.BLOCKED;
    }

    /** Two-letter monogram shown in the avatar, e.g. {@code "AR"} for "Ayesha Rahman". */
    public String getInitials() {
        if (fullName == null || fullName.isBlank()) {
            return "?";
        }
        String[] parts = fullName.trim().split("\\s+");
        if (parts.length == 1) {
            return parts[0].substring(0, 1).toUpperCase();
        }
        return (parts[0].charAt(0) + "" + parts[parts.length - 1].charAt(0)).toUpperCase();
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        return other instanceof User user && user.id == this.id;
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return fullName + " <" + email + "> (" + role + ")";
    }
}
