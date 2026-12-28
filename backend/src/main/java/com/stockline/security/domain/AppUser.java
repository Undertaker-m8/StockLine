package com.stockline.security.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "app_user")
public class AppUser {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(nullable = false)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Role role;

    /** Null only for an ADMIN. */
    private Long locationId;

    private boolean active = true;

    protected AppUser() {
    }

    public AppUser(String email, String passwordHash, Role role, Long locationId) {
        this.email = email;
        this.passwordHash = passwordHash;
        assign(role, locationId);
    }

    /** An ADMIN is never attached to a location; the other roles always are. */
    public void assign(Role role, Long locationId) {
        if (role != Role.ADMIN && locationId == null) {
            throw new IllegalArgumentException("A " + role + " needs a location");
        }
        this.role = role;
        this.locationId = role == Role.ADMIN ? null : locationId;
    }

    public void changePassword(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public Long getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public Role getRole() {
        return role;
    }

    public Long getLocationId() {
        return locationId;
    }

    public boolean isActive() {
        return active;
    }
}
