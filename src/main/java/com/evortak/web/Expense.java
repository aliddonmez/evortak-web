package com.evortak.web;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

@Entity
public class Expense {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(optional = false)
    private House house;
    @Column(nullable = false)
    private String description;
    @Column(nullable = false, precision = 18, scale = 2)
    private BigDecimal totalAmount;
    @ManyToOne(optional = false)
    private AppUser paidBy;
    private Instant createdAt;
    @OneToMany(mappedBy = "expense", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id asc")
    private List<ExpenseShare> shares = new ArrayList<>();
    @OneToMany(mappedBy = "expense", cascade = CascadeType.ALL)
    @OrderBy("id desc")
    private List<PaymentReport> reports = new ArrayList<>();

    protected Expense() {}

    Expense(AppUser payer, String description, BigDecimal total, List<AppUser> members,
            List<BigDecimal> custom) {
        house = payer.getHouse();
        paidBy = payer;
        createdAt = Instant.now();
        edit(description, total, members, custom);
    }

    static BigDecimal money(String raw) {
        if (!raw.strip().matches("[0-9]{1,16}([.,][0-9]{1,2})?")) {
            throw new IllegalArgumentException("Tutarı en fazla iki ondalık basamakla girin.");
        }
        return new BigDecimal(raw.strip().replace(',', '.')).setScale(2);
    }

    static List<BigDecimal> split(BigDecimal total, int count, List<BigDecimal> custom) {
        if (total.signum() <= 0 || count < 1) throw new IllegalArgumentException("Gider pozitif olmalı.");
        if (!custom.isEmpty()) {
            if (custom.size() != count || custom.stream().anyMatch(a -> a.signum() < 0 || a.scale() > 2)
                    || custom.stream().reduce(BigDecimal.ZERO, BigDecimal::add).compareTo(total) != 0) {
                throw new IllegalArgumentException("Özel payların toplamı gider tutarına eşit olmalı.");
            }
            return custom;
        }
        long cents = total.movePointRight(2).longValueExact();
        List<BigDecimal> result = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            result.add(BigDecimal.valueOf(cents / count + (i < cents % count ? 1 : 0), 2));
        }
        return result;
    }

    void edit(String text, BigDecimal total, List<AppUser> members, List<BigDecimal> custom) {
        if (isPending()) throw new IllegalArgumentException("Bekleyen ödeme varken gider düzenlenemez.");
        List<BigDecimal> amounts = split(total, members.size(), custom);
        for (PaymentReport report : reports) {
            if (report.getStatus() == PaymentStatus.APPROVED) {
                int i = members.indexOf(report.getFromUser());
                if (i < 0 || amounts.get(i).compareTo(approved(report.getFromUser())) < 0) {
                    throw new IllegalArgumentException("Pay, onaylanan ödemelerin altına düşemez.");
                }
            }
        }
        description = HouseService.required(text);
        totalAmount = total;
        shares.clear();
        for (int i = 0; i < members.size(); i++) {
            shares.add(new ExpenseShare(this, members.get(i), amounts.get(i)));
        }
    }

    private BigDecimal approved(AppUser user) {
        return reports.stream().filter(r -> r.getFromUser().equals(user)
                        && r.getStatus() == PaymentStatus.APPROVED)
                .map(PaymentReport::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public BigDecimal balance(AppUser user) {
        if (paidBy.equals(user)) return BigDecimal.ZERO.setScale(2);
        return shares.stream().filter(s -> s.getDebtor().equals(user)).map(ExpenseShare::getAmount)
                .findFirst().orElse(BigDecimal.ZERO.setScale(2)).subtract(approved(user));
    }

    public boolean waiting(AppUser user) {
        return reports.stream().anyMatch(r -> r.isPending() && r.getFromUser().equals(user));
    }

    PaymentReport report(AppUser user, BigDecimal amount) {
        BigDecimal due = balance(user);
        if (due.signum() <= 0) throw HouseService.denied();
        if (amount.signum() <= 0) throw new IllegalArgumentException("Ödeme tutarı sıfırdan büyük olmalıdır.");
        if (amount.compareTo(due) > 0) throw new IllegalArgumentException("Ödeme tutarı kalan borcu aşamaz.");
        if (waiting(user)) throw new IllegalArgumentException("Bu gider için zaten bekleyen bir ödemeniz var.");
        PaymentReport report = new PaymentReport(this, user, amount);
        reports.add(report);
        return report;
    }

    public boolean isPending() { return reports.stream().anyMatch(PaymentReport::isPending); }
    public Long getId() { return id; }
    public House getHouse() { return house; }
    public String getDescription() { return description; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public AppUser getPaidBy() { return paidBy; }
    public Instant getCreatedAt() { return createdAt; }
    public List<ExpenseShare> getShares() { return shares; }
    public List<PaymentReport> getReports() { return reports; }
    public boolean isDeletionBlocked() {
        return reports.stream().anyMatch(r -> r.isPending() || r.getStatus() == PaymentStatus.APPROVED);
    }
}
