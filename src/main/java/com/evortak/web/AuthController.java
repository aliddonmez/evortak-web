package com.evortak.web;

import java.util.Locale;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
public class AuthController {
    private final AppUserRepository users;
    private final PasswordEncoder encoder;

    public AuthController(AppUserRepository users, PasswordEncoder encoder) {
        this.users = users;
        this.encoder = encoder;
    }

    static String normalize(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }

    @GetMapping("/login")
    String login() {
        return "login";
    }

    @GetMapping("/register")
    String register() {
        return "register";
    }

    @PostMapping("/register")
    String register(@RequestParam String email, @RequestParam String password,
                    @RequestParam String displayName, Model model) {
        email = normalize(email);
        displayName = displayName.strip();
        if (email.length() > 254 || !email.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")
                || displayName.isEmpty() || displayName.length() > 80
                || !SettingsService.validPassword(password)) {
            model.addAttribute("error", "Adınızı, e-postanızı ve şifre uzunluğunu kontrol edin.");
            return "register";
        }
        try {
            users.save(new AppUser(email, encoder.encode(password), displayName));
        } catch (DataIntegrityViolationException duplicate) {
            model.addAttribute("error", "Bu e-posta adresi zaten kayıtlı.");
            return "register";
        }
        return "redirect:/login?registered";
    }
}
