package com.evortak.web;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
public class Invite {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String code;

    @ManyToOne(optional = false)
    private House house;

    @ManyToOne(optional = false)
    private AppUser createdBy;

    @Column(nullable = false)
    private Instant expiresAt;

    @Column(nullable = false)
    private boolean used;

    @ManyToOne(optional = true)
    private AppUser usedBy;

    @Column(nullable = false)
    private boolean revoked;

    protected Invite() {}

    public Invite(House house, AppUser createdBy, Instant expiresAt) {
        this.house = house;
        this.createdBy = createdBy;
        this.expiresAt = expiresAt;
        this.code = UUID.randomUUID().toString();
    }

    public boolean validAt(Instant now) {
        return !used && !revoked && now.isBefore(expiresAt);
    }

    void redeem(AppUser user, Instant now) {
        requireValid(now);
        used = true;
        usedBy = user;
    }

    void revoke(Instant now) {
        requireValid(now);
        revoked = true;
    }

    private void requireValid(Instant now) {
        if (!validAt(now)) {
            throw new IllegalArgumentException("Davet kullanılmış, iptal edilmiş veya süresi dolmuş.");
        }
    }

    public Long getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public House getHouse() {
        return house;
    }

    public AppUser getCreatedBy() {
        return createdBy;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public boolean isUsed() {
        return used;
    }

    public AppUser getUsedBy() {
        return usedBy;
    }

    public boolean isRevoked() {
        return revoked;
    }
}
