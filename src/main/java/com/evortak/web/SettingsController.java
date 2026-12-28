package com.evortak.web;

import java.security.Principal;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/settings")
public class SettingsController {
    private final SettingsService settings;
    private final HouseService houses;

    public SettingsController(SettingsService settings, HouseService houses) {
        this.settings = settings;
        this.houses = houses;
    }

    @GetMapping
    String page(Principal principal, Model model) {
        model.addAttribute("user", houses.current(principal.getName()));
        return "settings";
    }

    @PostMapping("/profile")
    String profile(Principal principal, @RequestParam String displayName, RedirectAttributes flash) {
        settings.rename(principal.getName(), displayName);
        flash.addFlashAttribute("success", "Görünen adınız güncellendi.");
        return "redirect:/settings";
    }

    @PostMapping("/password")
    String password(Principal principal, @RequestParam String currentPassword,
                    @RequestParam String newPassword, RedirectAttributes flash) {
        settings.changePassword(principal.getName(), currentPassword, newPassword);
        flash.addFlashAttribute("success", "Şifreniz değiştirildi.");
        return "redirect:/settings";
    }

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    String error(IllegalArgumentException error, Principal principal, Model model) {
        model.addAttribute("error", error.getMessage());
        return page(principal, model);
    }
}
