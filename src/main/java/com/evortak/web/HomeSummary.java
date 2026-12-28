package com.evortak.web;

import java.security.Principal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

@ControllerAdvice(assignableTypes = HomeController.class)
public class HomeSummary {
    private final HouseService houses;
    private final TaskItemRepository tasks;
    private final ShoppingItemRepository shopping;
    private final ExpenseRepository expenses;
    private final PaymentReportRepository payments;

    public HomeSummary(HouseService houses, TaskItemRepository tasks, ShoppingItemRepository shopping,
                       ExpenseRepository expenses, PaymentReportRepository payments) {
        this.houses = houses;
        this.tasks = tasks;
        this.shopping = shopping;
        this.expenses = expenses;
        this.payments = payments;
    }

    @ModelAttribute
    @Transactional(readOnly = true)
    public void summary(Principal principal, Model model) {
        if (principal == null) return;
        AppUser actor = houses.current(principal.getName());
        model.addAttribute("actor", actor);
        House home = actor.getHouse();
        if (home == null) return;
        model.addAttribute("openTasks", tasks.findByHouseAndCompletedFalseOrderByDueDateAscIdAsc(home));
        model.addAttribute("shoppingCount", shopping.countByHouseAndPurchasedFalse(home));
        model.addAttribute("pending", payments.findByExpenseHouseAndStatusOrderByIdDesc(home, PaymentStatus.PENDING));
        model.addAttribute("recentTasks", tasks.findTop3ByHouseOrderByIdDesc(home));
        model.addAttribute("recentExpenses", expenses.findTop3ByHouseOrderByIdDesc(home));
    }
}
