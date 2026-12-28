package com.evortak.web;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TaskExpenseTest {
    private final House home = new House("Ev");
    private final AppUser a = new AppUser("a@ev.test", "hash", "A");
    private final AppUser b = new AppUser("b@ev.test", "hash", "B");
    private final AppUser c = new AppUser("c@ev.test", "hash", "C");
    private final List<AppUser> members = List.of(a, b, c);

    @Test
    void rotationFollowsPlan() {
        LocalDate date = LocalDate.now();
        TaskItem task = new TaskItem(home, "Çöp", date, a, 0);
        task.postpone(date.plusDays(1));
        assertEquals(date.plusDays(1), task.getDueDate());
        assertSame(a, task.getPlannedAssignee());
        task.complete(b, members);
        task.complete(c, members);
        assertSame(a, task.getPlannedAssignee());
        assertSame(b, task.getCompletedBy());
        assertSame(b, task.next(members));
        assertEquals(1, task.getRotationOrder());
        task.undo(0);
        assertNull(task.getCompletedBy());
        assertSame(a, task.getPlannedAssignee());
        assertFalse(task.isCompleted());
        assertEquals(0, task.getRotationOrder());
    }

    @Test
    void exactShares() {
        assertEquals(List.of("33.34", "33.33", "33.33"),
                Expense.split(Expense.money("100"), 3, List.of()).stream().map(Object::toString).toList());
        for (String raw : List.of("0.01", "1", "100", "9999999999999999.99")) {
            BigDecimal total = Expense.money(raw);
            for (int n = 1; n <= 50; n++) {
                var parts = Expense.split(total, n, List.of());
                assertEquals(total, parts.stream().reduce(BigDecimal.ZERO, BigDecimal::add));
                assertTrue(Collections.max(parts).subtract(Collections.min(parts))
                        .compareTo(Expense.money("0.01")) <= 0);
            }
        }
        assertThrows(IllegalArgumentException.class, () -> Expense.money("1.001"));
        assertThrows(IllegalArgumentException.class, () ->
                Expense.split(Expense.money("10"), 2, List.of(Expense.money("4"), Expense.money("5"))));
    }

    @Test
    void onlyApprovedPaymentsCount() {
        a.join(home, Role.ADMIN);
        Expense e = new Expense(a, "Su", Expense.money("30"), members, List.of());
        var amount = Expense.money("4");
        e.report(b, amount).resolve(a, PaymentStatus.REJECTED);
        e.report(b, amount).resolve(b, PaymentStatus.WITHDRAWN);
        assertEquals(Expense.money("10"), e.balance(b));
        PaymentReport report = e.report(b, amount);
        assertEquals(PaymentStatus.PENDING, report.getStatus());
        assertEquals(Expense.money("10"), e.balance(b));
        report.resolve(a, PaymentStatus.APPROVED);
        assertEquals(Expense.money("6"), e.balance(b));
        assertThrows(IllegalArgumentException.class, () -> report.resolve(a, PaymentStatus.APPROVED));
        assertThrows(IllegalArgumentException.class, () -> e.report(b, Expense.money("7")));
    }

    @Test
    void cannotCreatePastTask() {
        var error = assertThrows(IllegalArgumentException.class,
                () -> new TaskItem(home, "Cam", LocalDate.now().minusDays(1), a, 0));
        assertEquals("Görev tarihi bugünden önce olamaz.", error.getMessage());
    }

    @Test
    void invalidEditAndPostponementAreAtomic() {
        LocalDate today = LocalDate.now();
        var task = new TaskItem(home, "Cam", today, a, 0);
        var error = assertThrows(IllegalArgumentException.class, () -> task.postpone(today.minusDays(1)));
        assertEquals("Görev tarihi bugünden önce olamaz.", error.getMessage());
        assertThrows(IllegalArgumentException.class, () -> task.edit("Yeni", today.minusDays(1)));
        assertEquals("Cam", task.getTitle());
        assertEquals(today, task.getDueDate());
        assertThrows(IllegalArgumentException.class, () -> task.postpone(today));
        task.postpone(today.plusDays(1));
        task.edit("Yeni", today);
        assertEquals(today, task.getDueDate());
        assertSame(a, task.getPlannedAssignee());
    }
}
