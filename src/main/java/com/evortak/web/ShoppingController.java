package com.evortak.web;

import java.security.Principal;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
@RequestMapping("/shopping")
public class ShoppingController implements FormErrors {
    private final ShoppingService shopping;
    private final HouseService houses;

    public ShoppingController(ShoppingService shopping, HouseService houses) {
        this.shopping = shopping;
        this.houses = houses;
    }

    @GetMapping
    @Override
    public String formPage(Principal principal, Model model) {
        AppUser user = houses.current(principal.getName());
        model.addAttribute("user", user);
        model.addAttribute("items", shopping.list(principal.getName()));
        return "shopping";
    }

    @PostMapping
    String add(Principal principal, @RequestParam String name, @RequestParam String quantity) {
        shopping.add(principal.getName(), name, quantity);
        return "redirect:/shopping";
    }

    @PostMapping("/{id}/purchase")
    String purchase(Principal principal, @PathVariable Long id) {
        shopping.mark(principal.getName(), id, true);
        return "redirect:/shopping";
    }

    @PostMapping("/{id}/restore")
    String restore(Principal principal, @PathVariable Long id) {
        shopping.mark(principal.getName(), id, false);
        return "redirect:/shopping";
    }

    @PostMapping("/{id}/edit")
    String edit(Principal principal, @PathVariable Long id, @RequestParam String name, @RequestParam String quantity) {
        shopping.edit(principal.getName(), id, name, quantity);
        return "redirect:/shopping";
    }

    @PostMapping("/{id}/delete")
    String delete(Principal principal, @PathVariable Long id) {
        shopping.delete(principal.getName(), id);
        return "redirect:/shopping";
    }
}
