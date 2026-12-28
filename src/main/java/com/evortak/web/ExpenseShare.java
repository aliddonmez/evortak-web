package com.evortak.web;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
public class ExpenseShare {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(optional = false)
    private Expense expense;
    @ManyToOne(optional = false)
    private AppUser debtor;
    @Column(nullable = false, precision = 18, scale = 2)
    private BigDecimal amount;

    protected ExpenseShare() {}

    ExpenseShare(Expense expense, AppUser debtor, BigDecimal amount) {
        this.expense = expense;
        this.debtor = debtor;
        this.amount = amount;
    }

    public Long getId() { return id; }
    public Expense getExpense() { return expense; }
    public AppUser getDebtor() { return debtor; }
    public BigDecimal getAmount() { return amount; }
}
