package com.evortak.web;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
public class PaymentReport {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(optional = false)
    private Expense expense;
    @ManyToOne(optional = false)
    private AppUser fromUser;
    @ManyToOne(optional = false)
    private AppUser toUser;
    @Column(nullable = false, precision = 18, scale = 2)
    private BigDecimal amount;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PaymentStatus status;
    private Instant createdAt;
    private Instant resolvedAt;

    protected PaymentReport() {}

    PaymentReport(Expense expense, AppUser user, BigDecimal amount) {
        this.expense = expense;
        fromUser = user;
        toUser = expense.getPaidBy();
        this.amount = amount;
        status = PaymentStatus.PENDING;
        createdAt = Instant.now();
    }

    void resolve(AppUser actor, PaymentStatus decision) {
        AppUser authorized = decision == PaymentStatus.WITHDRAWN ? fromUser : toUser;
        if (!authorized.equals(actor)) throw HouseService.denied();
        if (!isPending() || decision == PaymentStatus.PENDING) {
            throw new IllegalArgumentException("Bu ödeme geçişi yapılamaz.");
        }
        status = decision;
        resolvedAt = Instant.now();
    }

    public Long getId() { return id; }
    public Expense getExpense() { return expense; }
    public AppUser getFromUser() { return fromUser; }
    public AppUser getToUser() { return toUser; }
    public BigDecimal getAmount() { return amount; }
    public PaymentStatus getStatus() { return status; }
    public boolean isPending() { return status == PaymentStatus.PENDING; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getResolvedAt() { return resolvedAt; }
}
