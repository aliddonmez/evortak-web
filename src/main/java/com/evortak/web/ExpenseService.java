package com.evortak.web;

import java.math.BigDecimal;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class ExpenseService {
    private final HouseService houses;
    private final ExpenseRepository expenses;
    private final PaymentReportRepository reports;

    public ExpenseService(HouseService houses, ExpenseRepository expenses, PaymentReportRepository reports) {
        this.houses = houses;
        this.expenses = expenses;
        this.reports = reports;
    }

    public record Ledger(AppUser actor, List<AppUser> members, List<Expense> entries) {}

    private Expense find(House house, Long id) {
        return expenses.findByIdAndHouse(id, house).orElseThrow(HouseService::denied);
    }

    @Transactional(readOnly = true)
    public Ledger ledger(String email, Long id) {
        AppUser actor = houses.member(email);
        House house = actor.getHouse();
        List<Expense> entries = id == null ? expenses.findByHouseOrderByIdDesc(house)
                : List.of(find(house, id));
        // Materialize both collections before rendering with open-in-view disabled.
        for (Expense entry : entries) {
            entry.getShares().size();
            entry.getReports().size();
        }
        return new Ledger(actor, houses.members(house), entries);
    }

    private List<BigDecimal> amounts(List<AppUser> members, Map<String, String> form) {
        Map<String, String> shares = new HashMap<>();
        form.forEach((key, value) -> {
            if (key.startsWith("share_") && !value.isBlank()) shares.put(key, value);
        });
        if (shares.isEmpty()) return List.of();
        List<BigDecimal> result = new ArrayList<>();
        for (AppUser user : members) {
            String amount = shares.remove("share_" + user.getId());
            if (amount == null) throw new IllegalArgumentException("Her üyenin özel payını girin.");
            result.add(Expense.money(amount));
        }
        if (!shares.isEmpty()) throw HouseService.denied();
        return result;
    }

    public void save(String email, Long id, String description, String total, Map<String, String> form) {
        AppUser actor = houses.lockMember(email);
        House house = actor.getHouse();
        List<AppUser> members = houses.members(house);
        if (id == null) {
            expenses.save(new Expense(actor, description, Expense.money(total), members, amounts(members, form)));
            return;
        }
        Expense entry = find(house, id);
        if (!entry.getPaidBy().equals(actor)) throw HouseService.denied();
        List<AppUser> original = entry.getShares().stream().map(ExpenseShare::getDebtor).toList();
        entry.edit(description, Expense.money(total), original, amounts(original, form));
        for (AppUser user : original) {
            if (!members.contains(user) && entry.balance(user).signum() > 0) {
                throw new IllegalArgumentException("Evden ayrılmış üyeye yeni borç eklenemez.");
            }
        }
    }

    public void report(String email, Long id, String amount) {
        AppUser actor = houses.lockMember(email);
        find(actor.getHouse(), id).report(actor, Expense.money(amount));
    }

    public void resolve(String email, Long id, PaymentStatus decision) {
        AppUser actor = houses.lockMember(email);
        reports.findByIdAndExpenseHouse(id, actor.getHouse()).orElseThrow(HouseService::denied)
                .resolve(actor, decision);
    }

    public void delete(String email, Long id) {
        AppUser actor = houses.lockMember(email);
        Expense entry = find(actor.getHouse(), id);
        if (!entry.getPaidBy().equals(actor)) throw HouseService.denied();
        if (entry.isDeletionBlocked()) {
            throw new IllegalArgumentException("Bekleyen veya onaylanmış ödemesi olan gider silinemez.");
        }
        expenses.delete(entry);
    }
}
