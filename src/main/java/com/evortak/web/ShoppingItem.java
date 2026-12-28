package com.evortak.web;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
public class ShoppingItem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    private House house;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String quantity;

    @Column(nullable = false)
    private boolean purchased;

    @ManyToOne(optional = false)
    private AppUser addedBy;

    @Column(nullable = false)
    private Instant updatedAt;

    protected ShoppingItem() {}

    public ShoppingItem(House house, String name, String quantity, AppUser addedBy) {
        this.house = house;
        this.name = name;
        this.quantity = quantity;
        this.addedBy = addedBy;
        this.updatedAt = Instant.now();
    }

    void setPurchased(boolean purchased) {
        this.purchased = purchased;
        this.updatedAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public House getHouse() {
        return house;
    }

    public String getName() {
        return name;
    }

    public String getQuantity() {
        return quantity;
    }

    public boolean isPurchased() {
        return purchased;
    }

    public AppUser getAddedBy() {
        return addedBy;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    void edit(String name, String quantity) {
        this.name = HouseService.required(name);
        this.quantity = HouseService.required(quantity);
        updatedAt = Instant.now();
    }
}
