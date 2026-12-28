package com.evortak.web;

import jakarta.persistence.*;

@Entity
public class AppUser {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(nullable = false)
    private String passwordHash;

    @Column(nullable = false)
    private String displayName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Role role;

    @ManyToOne(optional = true)
    private House house;

    protected AppUser() {}

    public AppUser(String email, String passwordHash, String displayName) {
        this.email = email;
        this.passwordHash = passwordHash;
        this.displayName = displayName;
        this.role = Role.MEMBER;
    }

    void join(House house, Role role) {
        this.house = house;
        this.role = role;
    }

    public boolean isAdmin() {
        return role == Role.ADMIN;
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

    public String getDisplayName() {
        return displayName;
    }

    public Role getRole() {
        return role;
    }

    public House getHouse() {
        return house;
    }

    void rename(String name) {
        displayName = name.strip();
        if (displayName.isEmpty() || displayName.length() > 80) {
            throw new IllegalArgumentException("Görünen ad 1 ile 80 karakter arasında olmalıdır.");
        }
    }

    void changePasswordHash(String hash) {
        passwordHash = hash;
    }
}
