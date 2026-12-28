package com.evortak.web;

import java.security.Principal;
import java.util.Map;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
@RequestMapping("/expenses")
public class ExpenseController implements FormErrors {
    private final ExpenseService expenses;

    public ExpenseController(ExpenseService expenses) { this.expenses = expenses; }

    @Override
    public String formPage(Principal principal, Model model) {
        return ledger(principal, null, model);
    }

    @GetMapping({"", "/{id}"})
    String ledger(Principal principal, @PathVariable(required = false) Long id, Model model) {
        model.addAttribute("ledger", expenses.ledger(principal.getName(), id));
        model.addAttribute("detail", id != null);
        return "expenses";
    }

    @PostMapping({"", "/{id}/edit"})
    String save(Principal principal, @PathVariable(required = false) Long id,
                @RequestParam String description, @RequestParam String totalAmount,
                @RequestParam Map<String, String> form) {
        expenses.save(principal.getName(), id, description, totalAmount, form);
        return "redirect:/expenses";
    }

    @PostMapping("/{id}/report")
    String report(Principal principal, @PathVariable Long id, @RequestParam String amount) {
        expenses.report(principal.getName(), id, amount);
        return "redirect:/expenses";
    }

    @PostMapping("/payments/{id}/{action}")
    String resolve(Principal principal, @PathVariable Long id, @PathVariable String action) {
        PaymentStatus decision = switch (action) {
            case "approve" -> PaymentStatus.APPROVED;
            case "reject" -> PaymentStatus.REJECTED;
            case "withdraw" -> PaymentStatus.WITHDRAWN;
            default -> throw new IllegalArgumentException("Geçersiz ödeme işlemi.");
        };
        expenses.resolve(principal.getName(), id, decision);
        return "redirect:/expenses";
    }

    @PostMapping("/{id}/delete")
    String delete(Principal principal, @PathVariable Long id) {
        expenses.delete(principal.getName(), id);
        return "redirect:/expenses";
    }
}
