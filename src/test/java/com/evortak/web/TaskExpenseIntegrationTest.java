package com.evortak.web;

import java.time.LocalDate;
import org.springframework.jdbc.core.JdbcTemplate;
import static org.hamcrest.Matchers.containsString;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class TaskExpenseIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired HouseService houses;
    @Autowired AppUserRepository users;
    @Autowired TaskItemRepository tasks;
    @Autowired ExpenseService expenses;
    private AppUser a, b, c, outsider;
    private Long taskId, expenseId;
    private String task, expense;

    private AppUser account(String name, House house) {
        AppUser u = new AppUser(UUID.randomUUID() + "@ev.test", "hash", name);
        u.join(house, Role.MEMBER);
        return users.save(u);
    }

    private MockHttpServletRequestBuilder send(AppUser u, String path) {
        return post(path).with(user(u.getEmail())).with(csrf());
    }

    private Expense entry() {
        return expenses.ledger(a.getEmail(), expenseId).entries().get(0);
    }

    @BeforeEach
    void setup() throws Exception {
        a = account("A", null);
        houses.create(a.getEmail(), "Ev");
        a = houses.current(a.getEmail());
        b = account("B", a.getHouse());
        c = account("C", a.getHouse());
        outsider = account("D", null);
        houses.create(outsider.getEmail(), "Diğer");
        taskId = tasks.save(new TaskItem(a.getHouse(), "Çöp", LocalDate.now(), a, 0)).getId();
        task = "/tasks/" + taskId;
        mvc.perform(send(a, "/expenses").param("description", "Su").param("totalAmount", "100,00"))
                .andExpect(redirectedUrl("/expenses"));
        expenseId = entry().getId();
        expense = "/expenses/" + expenseId;
    }

    @Test
    void concurrentCompletionAdvancesOnce() throws Exception {
        var start = new CyclicBarrier(2);
        var pool = Executors.newFixedThreadPool(2);
        Callable<Integer> complete = () -> {
            start.await(5, TimeUnit.SECONDS);
            return mvc.perform(send(b, task + "/complete")).andReturn().getResponse().getStatus();
        };
        try {
            var first = pool.submit(complete);
            var second = pool.submit(complete);
            assertEquals(302, first.get(10, TimeUnit.SECONDS));
            assertEquals(302, second.get(10, TimeUnit.SECONDS));
        } finally {
            pool.shutdownNow();
        }
        var saved = tasks.findById(taskId).orElseThrow();
        assertEquals(1, saved.getRotationOrder());
        assertEquals(1, saved.getVersion());
        assertEquals(a.getId(), saved.getPlannedAssignee().getId());
        assertEquals(b.getId(), saved.getCompletedBy().getId());
        mvc.perform(get(task).with(user(b.getEmail()))).andExpect(status().isOk());
        mvc.perform(send(b, task + "/undo")).andExpect(redirectedUrl("/tasks"));
        assertNull(tasks.findById(taskId).orElseThrow().getCompletedBy());
    }

    private String report() throws Exception {
        mvc.perform(send(b, expense + "/report").param("amount", "33.33"))
                .andExpect(redirectedUrl("/expenses"));
        return "/expenses/payments/" + entry().getReports().get(0).getId();
    }

    @Test
    void pendingLocksEditAndDebtBlocksDeparture() throws Exception {
        String payment = report();
        mvc.perform(get(expense).with(user(a.getEmail()))).andExpect(status().isOk());
        mvc.perform(send(a, expense + "/edit").param("description", "Yeni").param("totalAmount", "90"))
                .andExpect(status().isBadRequest());
        assertEquals("Su", entry().getDescription());
        for (String action : List.of("/approve", "/reject", "/withdraw")) {
            mvc.perform(send(c, payment + action)).andExpect(status().isForbidden());
        }
        mvc.perform(send(b, "/house/leave")).andExpect(status().isBadRequest());
        assertNotNull(houses.current(b.getEmail()).getHouse());
        mvc.perform(send(a, payment + "/approve")).andExpect(redirectedUrl("/expenses"));
        mvc.perform(send(b, "/house/leave")).andExpect(redirectedUrl("/house"));
        assertNull(houses.current(b.getEmail()).getHouse());
    }

    @Test
    void rejectionAndWithdrawalKeepDebt() throws Exception {
        mvc.perform(send(a, report() + "/reject")).andExpect(redirectedUrl("/expenses"));
        mvc.perform(send(b, report() + "/withdraw")).andExpect(redirectedUrl("/expenses"));
        mvc.perform(send(b, "/house/leave")).andExpect(status().isBadRequest());
        mvc.perform(send(a, expense + "/edit").param("description", "Su").param("totalAmount", "100")
                .param("share_" + a.getId(), "20").param("share_" + b.getId(), "40")
                .param("share_" + c.getId(), "40")).andExpect(redirectedUrl("/expenses"));
        assertEquals(Expense.money("40"), entry().getShares().get(1).getAmount());
    }

    @Test
    void partialApprovalStillBlocksDeparture() throws Exception {
        mvc.perform(send(b, expense + "/report").param("amount", "10"))
                .andExpect(redirectedUrl("/expenses"));
        Long id = entry().getReports().get(0).getId();
        mvc.perform(send(a, "/expenses/payments/" + id + "/approve")).andExpect(redirectedUrl("/expenses"));
        mvc.perform(send(b, "/house/leave")).andExpect(status().isBadRequest());
        mvc.perform(send(b, expense + "/report").param("amount", "23.34"))
                .andExpect(status().isBadRequest());
        mvc.perform(send(b, expense + "/report").param("amount", "23.33"))
                .andExpect(redirectedUrl("/expenses"));
    }

    @Test
    void crossHouseAccessIsForbidden() throws Exception {
        String payment = report();
        for (String path : List.of(task, expense)) {
            mvc.perform(get(path).with(user(outsider.getEmail()))).andExpect(status().isForbidden());
        }
        for (String path : List.of(task + "/complete", task + "/undo", task + "/postpone",
                expense + "/edit", expense + "/report", payment + "/approve")) {
            mvc.perform(send(outsider, path).param("dueDate", "2030-01-01").param("amount", "1")
                    .param("description", "Su").param("totalAmount", "10")).andExpect(status().isForbidden());
        }
    }

    private void rejected(MockHttpServletRequestBuilder request, String page, String reason) throws Exception {
        mvc.perform(request)
                .andExpect(status().isBadRequest())
                .andExpect(header().doesNotExist("Location"))
                .andExpect(view().name(page))
                .andExpect(content().string(containsString("alert alert-danger")))
                .andExpect(content().string(containsString(reason)))
                .andExpect(content().string(containsString("data-page=\"/" + page + "\"")));
    }

    @Test
    void createEditAndPostponeRejectPastDatesWithoutChangingTasks() throws Exception {
        String past = LocalDate.now().minusDays(1).toString();
        String message = "Görev tarihi bugünden önce olamaz.";
        rejected(send(a, "/tasks").param("title", "Yeni").param("assigneeId", a.getId().toString())
                .param("dueDate", past), "tasks", message);
        rejected(send(a, task + "/edit").param("title", "Yeni").param("dueDate", past), "tasks", message);
        rejected(send(a, task + "/postpone").param("dueDate", past), "tasks", message);
        var saved = tasks.findByHouseOrderByCompletedAscDueDateAsc(a.getHouse());
        assertEquals(1, saved.size());
        assertEquals("Çöp", saved.get(0).getTitle());
        assertEquals(LocalDate.now(), saved.get(0).getDueDate());
        assertEquals(0, saved.get(0).getVersion());
    }

    @Test
    void overdueTaskCannotBeMovedFromThreeDaysAgoToYesterday() throws Exception {
        LocalDate today = LocalDate.now();
        // Simulate a task that was valid when originally created.
        jdbc.update("update task_item set due_date = ? where id = ?", today.minusDays(3), taskId);
        rejected(send(b, task + "/postpone").param("dueDate", today.minusDays(1).toString()),
                "tasks", "Görev tarihi bugünden önce olamaz.");
        assertEquals(today.minusDays(3), tasks.findById(taskId).orElseThrow().getDueDate());
        mvc.perform(send(b, task + "/postpone").param("dueDate", today.toString()))
                .andExpect(redirectedUrl("/tasks"));
        assertEquals(today, tasks.findById(taskId).orElseThrow().getDueDate());
    }

    @Test
    void badTaskFieldsStayOnBoard() throws Exception {
        rejected(send(a, task + "/postpone").param("dueDate", "2026-02-31"),
                "tasks", "Geçerli bir görev tarihi girin.");
        rejected(send(a, task + "/postpone"), "tasks", "Görev tarihi gereklidir.");
        rejected(send(a, task + "/postpone").param("dueDate", LocalDate.now().toString()),
                "tasks", "daha ileri bir tarih");
        rejected(send(a, task + "/edit").param("title", " "), "tasks", "Alanlar");
        rejected(send(a, "/tasks").param("title", "Cam").param("dueDate", LocalDate.now().toString())
                .param("assigneeId", "abc"), "tasks", "Geçerli bir kayıt");
    }

    @Test
    void invalidExpenseInputsStayOnLedger() throws Exception {
        rejected(send(a, "/expenses").param("description", "Su").param("totalAmount", "10")
                .param("share_" + a.getId(), "1").param("share_" + b.getId(), "1")
                .param("share_" + c.getId(), "1"), "expenses", "Özel payların toplamı");
        rejected(send(a, "/expenses").param("description", "Fatura").param("totalAmount", "0"),
                "expenses", "Gider pozitif olmalı.");
        rejected(send(a, expense + "/edit").param("description", "Yeni").param("totalAmount", "9.999"),
                "expenses", "iki ondalık");
        rejected(send(b, expense + "/report").param("amount", "33.34"), "expenses", "kalan borcu aşamaz");
        rejected(send(b, expense + "/report").param("amount", "0"), "expenses", "sıfırdan büyük");
        assertTrue(entry().getReports().isEmpty());
        assertEquals("Su", entry().getDescription());
    }

    @Test
    void blockedOperationsReturnLedgerAndPreservePayment() throws Exception {
        String payment = report();
        rejected(send(a, expense + "/edit").param("description", "Yeni").param("totalAmount", "90"),
                "expenses", "Bekleyen ödeme varken gider düzenlenemez.");
        rejected(send(a, expense + "/delete"), "expenses", "gider silinemez");
        rejected(send(b, expense + "/report").param("amount", "1"), "expenses", "zaten bekleyen");
        rejected(send(a, payment + "/unknown"), "expenses", "Geçersiz ödeme işlemi.");
        mvc.perform(send(a, payment + "/approve")).andExpect(redirectedUrl("/expenses"));
        rejected(send(a, payment + "/approve"), "expenses", "ödeme geçişi");
        rejected(send(a, expense + "/delete"), "expenses", "gider silinemez");
        assertEquals(PaymentStatus.APPROVED, entry().getReports().get(0).getStatus());
        assertEquals("Su", entry().getDescription());
    }
}
