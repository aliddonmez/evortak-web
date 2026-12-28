package com.evortak.web;

import java.security.Principal;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
@RequestMapping("/house")
public class HouseController implements FormErrors {
    private final HouseService houses;

    public HouseController(HouseService houses) {
        this.houses = houses;
    }

    @GetMapping
    @Override
    public String formPage(Principal principal, Model model) {
        AppUser user = houses.current(principal.getName());
        model.addAttribute("user", user);
        if (user.getHouse() != null) {
            model.addAttribute("members", houses.members(user.getHouse()));
        }
        if (user.isAdmin()) {
            model.addAttribute("invites", houses.activeInvites(principal.getName()));
        }
        return "house";
    }

    @PostMapping
    String create(Principal principal, @RequestParam String name) {
        houses.create(principal.getName(), name);
        return "redirect:/house";
    }

    @PostMapping("/leave")
    String leave(Principal principal) {
        houses.leave(principal.getName());
        return "redirect:/house";
    }

    @PostMapping("/join")
    String join(Principal principal, @RequestParam String code) {
        houses.join(principal.getName(), code);
        return "redirect:/shopping";
    }

    @PostMapping("/invites")
    String issue(Principal principal) {
        houses.issue(principal.getName());
        return "redirect:/house";
    }

    @PostMapping("/invites/{id}/revoke")
    String revoke(Principal principal, @PathVariable Long id) {
        houses.revoke(principal.getName(), id);
        return "redirect:/house";
    }

    @PostMapping("/settings")
    String settings(Principal principal, @RequestParam String name) {
        houses.rename(principal.getName(), name);
        return "redirect:/house";
    }

    @PostMapping("/members/{id}/remove")
    String remove(Principal principal, @PathVariable Long id) {
        houses.remove(principal.getName(), id);
        return "redirect:/house";
    }
}
