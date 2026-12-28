package com.evortak.web;

import java.security.Principal;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
@RequestMapping("/tasks")
public class TaskController implements FormErrors {
    private final TaskService tasks;

    public TaskController(TaskService tasks) { this.tasks = tasks; }

    @Override
    public String formPage(Principal principal, Model model) {
        return board(principal, null, model);
    }

    @GetMapping({"", "/{id}"})
    String board(Principal principal, @PathVariable(required = false) Long id, Model model) {
        model.addAttribute("board", tasks.board(principal.getName(), id));
        model.addAttribute("today", LocalDate.now());
        return "tasks";
    }

    @PostMapping
    String create(Principal principal, @RequestParam String title,
                  @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dueDate,
                  @RequestParam Long assigneeId) {
        tasks.create(principal.getName(), title, dueDate, assigneeId);
        return "redirect:/tasks";
    }

    @PostMapping("/{id}/complete")
    String complete(Principal principal, @PathVariable Long id) {
        tasks.complete(principal.getName(), id);
        return "redirect:/tasks";
    }

    @PostMapping("/{id}/next")
    String nextRound(Principal principal, @PathVariable Long id,
                     @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dueDate) {
        tasks.nextRound(principal.getName(), id, dueDate);
        return "redirect:/tasks";
    }

    @PostMapping("/{id}/undo")
    String undo(Principal principal, @PathVariable Long id) {
        tasks.undo(principal.getName(), id);
        return "redirect:/tasks";
    }

    @PostMapping("/{id}/postpone")
    String postpone(Principal principal, @PathVariable Long id,
                    @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dueDate) {
        tasks.postpone(principal.getName(), id, dueDate);
        return "redirect:/tasks";
    }

    @PostMapping("/{id}/edit")
    String edit(Principal principal, @PathVariable Long id, @RequestParam String title,
                @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dueDate) {
        tasks.edit(principal.getName(), id, title, dueDate);
        return "redirect:/tasks";
    }

    @PostMapping("/{id}/delete")
    String delete(Principal principal, @PathVariable Long id) {
        tasks.delete(principal.getName(), id);
        return "redirect:/tasks";
    }
}
