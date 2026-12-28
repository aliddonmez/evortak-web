package com.evortak.web;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class HouseUxIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired AppUserRepository users;
    @Autowired HouseService houses;
    @Autowired ShoppingItemRepository shopping;
    @Autowired TaskItemRepository tasks;
    @Autowired ExpenseRepository expenses;
    @Autowired ExpenseService ledger;
    @Autowired PasswordEncoder encoder;
    private AppUser admin, member, other;
    private House home;
    private String remove;

    private AppUser account(String name) {
        return users.save(new AppUser(UUID.randomUUID() + "@ev.test", "unused", name));
    }

    private MockHttpServletRequestBuilder send(AppUser actor, String path) {
        return post(path).with(user(actor.getEmail())).with(csrf());
    }

    @BeforeEach
    void setup() {
        String email = account("Ada").getEmail();
        houses.create(email, "Ev A");
        admin = houses.current(email);
        home = admin.getHouse();
        member = account("Bora");
        houses.issue(email);
        houses.join(member.getEmail(), houses.activeInvites(email).get(0).getCode());
        other = account("Can");
        houses.create(other.getEmail(), "Ev B");
        remove = "/house/members/" + member.getId() + "/remove";
    }

    private Expense bill() {
        return expenses.save(new Expense(admin, "Doğalgaz", Expense.money("50"),
                houses.members(home), List.of()));
    }

    private Long pending(Expense e) {
        ledger.report(member.getEmail(), e.getId(), "25");
        return ledger.ledger(admin.getEmail(), e.getId()).entries().get(0).getReports().get(0).getId();
    }

    @Test
    void nextRoundIsCreatedOnlyOnce() throws Exception {
        LocalDate today = LocalDate.now();
        String path = "/tasks/" + tasks.save(new TaskItem(home, "Çöp", today, admin, 0)).getId();
        String tomorrow = today.plusDays(1).toString();
        mvc.perform(send(admin, path + "/next").param("dueDate", tomorrow)).andExpect(status().isBadRequest());
        mvc.perform(send(member, path + "/complete")).andExpect(redirectedUrl("/tasks"));
        mvc.perform(send(other, path + "/next").param("dueDate", tomorrow)).andExpect(status().isForbidden());
        for (AppUser actor : List.of(member, admin)) {
            mvc.perform(send(actor, path + "/next").param("dueDate", tomorrow))
                    .andExpect(redirectedUrl("/tasks"));
        }
        var open = tasks.findByHouseAndCompletedFalseOrderByDueDateAscIdAsc(home);
        assertEquals(1, open.size());
        assertEquals(member.getId(), open.get(0).getPlannedAssignee().getId());
        assertEquals(today.plusDays(1), open.get(0).getDueDate());
        mvc.perform(get(path).with(user(admin.getEmail())))
                .andExpect(content().string(not(containsString("Sonraki turu ekle"))));
    }

    @Test
    void removalTransfersOpenTasksAndPreservesHistoryUntilUndo() throws Exception {
        Long open = tasks.save(new TaskItem(home, "Çöp", LocalDate.now(), member, 1)).getId();
        Long done = tasks.save(new TaskItem(home, "Cam", LocalDate.now(), member, 1)).getId();
        mvc.perform(send(member, "/tasks/" + done + "/complete")).andExpect(redirectedUrl("/tasks"));
        mvc.perform(send(admin, remove)).andExpect(redirectedUrl("/house"));
        TaskItem transferred = tasks.findById(open).orElseThrow();
        assertEquals(admin.getId(), transferred.getPlannedAssignee().getId());
        assertEquals(0, transferred.getRotationOrder());
        TaskItem history = tasks.findById(done).orElseThrow();
        assertEquals(member.getId(), history.getPlannedAssignee().getId());
        assertEquals(member.getId(), history.getCompletedBy().getId());
        mvc.perform(send(admin, "/tasks/" + done + "/undo")).andExpect(redirectedUrl("/tasks"));
        assertEquals(admin.getId(), tasks.findById(done).orElseThrow().getPlannedAssignee().getId());
    }

    @Test
    void leavingTransfersOpenTaskUntilLastMemberLeaves() throws Exception {
        Long id = tasks.save(new TaskItem(home, "Çöp", LocalDate.now(), admin, 0)).getId();
        mvc.perform(send(admin, "/house/leave")).andExpect(redirectedUrl("/house"));
        assertEquals(member.getId(), tasks.findById(id).orElseThrow().getPlannedAssignee().getId());
        mvc.perform(send(member, "/house/leave")).andExpect(redirectedUrl("/house"));
        assertNull(tasks.findById(id).orElseThrow().getPlannedAssignee());
    }

    @Test
    void noHouseRedirectsOnlyListPages() throws Exception {
        AppUser guest = account("Deniz");
        String warning = "Önce bir ev oluşturmalı veya davet koduyla bir eve katılmalısınız.";
        for (String path : List.of("/shopping", "/tasks", "/expenses")) {
            var result = mvc.perform(get(path).with(user(guest.getEmail())))
                    .andExpect(redirectedUrl("/house")).andExpect(flash().attribute("warning", warning))
                    .andReturn();
            mvc.perform(get("/house").with(user(guest.getEmail())).flashAttrs(result.getFlashMap()))
                    .andExpect(content().string(containsString(warning)));
            mvc.perform(send(guest, path + "/1/delete")).andExpect(status().isForbidden());
        }
        mvc.perform(get("/tasks/1").with(user(guest.getEmail()))).andExpect(status().isForbidden());
        mvc.perform(get("/")).andExpect(status().isOk()).andExpect(content().string(containsString("Giriş yap")));
    }

    @Test
    void houseAdministrationIsScoped() throws Exception {
        mvc.perform(get("/house").with(user(member.getEmail())))
                .andExpect(content().string(containsString("Yönetici")))
                .andExpect(content().string(not(containsString("Evden çıkar"))));
        mvc.perform(send(member, "/house/settings").param("name", "Yeni")).andExpect(status().isForbidden());
        mvc.perform(send(member, "/house/members/" + admin.getId() + "/remove")).andExpect(status().isForbidden());
        mvc.perform(send(other, remove)).andExpect(status().isForbidden());
        mvc.perform(send(admin, "/house/settings").param("name", "Yeni")).andExpect(redirectedUrl("/house"));
        assertEquals("Yeni", houses.current(member.getEmail()).getHouse().getName());
        mvc.perform(send(admin, remove)).andExpect(redirectedUrl("/house"));
        assertNull(houses.current(member.getEmail()).getHouse());
    }

    @Test
    void debtBlocksRemovalAndPaymentProtectsExpense() throws Exception {
        Expense e = bill();
        String delete = "/expenses/" + e.getId() + "/delete";
        Long id = pending(e);
        mvc.perform(send(admin, remove)).andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("Ödenmemiş borcu")));
        assertNotNull(houses.current(member.getEmail()).getHouse());
        mvc.perform(send(admin, delete)).andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("gider silinemez")));
        mvc.perform(send(admin, "/expenses/payments/" + id + "/approve")).andExpect(redirectedUrl("/expenses"));
        mvc.perform(send(admin, delete)).andExpect(status().isBadRequest());
        assertTrue(expenses.existsById(e.getId()));
        mvc.perform(send(admin, remove)).andExpect(redirectedUrl("/house"));
    }

    @Test
    void creditorCanLeaveOnlyAfterSettlement() throws Exception {
        mvc.perform(send(admin, "/expenses").param("description", "Su").param("totalAmount", "50"))
                .andExpect(redirectedUrl("/expenses"));
        Expense bill = expenses.findByHouseOrderByIdDesc(home).get(0);
        mvc.perform(send(member, "/expenses/" + bill.getId() + "/report").param("amount", "25"))
                .andExpect(redirectedUrl("/expenses"));
        mvc.perform(send(admin, "/house/leave")).andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("onay bekleyen ödeme")));
        assertEquals(home.getId(), houses.current(admin.getEmail()).getHouse().getId());
        assertTrue(houses.current(admin.getEmail()).isAdmin());

        Long id = ledger.ledger(admin.getEmail(), bill.getId()).entries().get(0).getReports().get(0).getId();
        mvc.perform(send(admin, "/expenses/payments/" + id + "/approve"))
                .andExpect(redirectedUrl("/expenses"));
        mvc.perform(send(admin, "/house/leave")).andExpect(redirectedUrl("/house"));
        assertNull(houses.current(admin.getEmail()).getHouse());
        assertTrue(houses.current(member.getEmail()).isAdmin());
    }

    @Test
    void creditorRemovalRequiresFullSettlement() throws Exception {
        ledger.save(member.getEmail(), null, "Su", "50", Map.of());
        Long id = expenses.findByHouseOrderByIdDesc(home).get(0).getId();
        ledger.report(admin.getEmail(), id, "25");
        mvc.perform(send(admin, remove)).andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("onay bekleyen ödeme")));

        resolveLatest(id, PaymentStatus.REJECTED);
        mvc.perform(send(admin, remove)).andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("kapanmamış alacağı")));

        ledger.report(admin.getEmail(), id, "24.99");
        resolveLatest(id, PaymentStatus.APPROVED);
        mvc.perform(send(admin, remove)).andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("kapanmamış alacağı")));

        ledger.report(admin.getEmail(), id, "0.01");
        resolveLatest(id, PaymentStatus.APPROVED);
        mvc.perform(send(admin, remove)).andExpect(redirectedUrl("/house"));
        assertNull(houses.current(member.getEmail()).getHouse());
    }

    private void resolveLatest(Long expenseId, PaymentStatus decision) {
        Expense bill = ledger.ledger(member.getEmail(), expenseId).entries().get(0);
        ledger.resolve(member.getEmail(), bill.getReports().get(0).getId(), decision);
    }

    @Test
    void onlyPayerCanDeleteUnprotectedExpense() throws Exception {
        Expense e = bill();
        String path = "/expenses/" + e.getId();
        mvc.perform(send(member, path + "/delete")).andExpect(status().isForbidden());
        mvc.perform(send(other, path + "/delete")).andExpect(status().isForbidden());
        ledger.resolve(admin.getEmail(), pending(e), PaymentStatus.REJECTED);
        mvc.perform(get(path).with(user(admin.getEmail()))).andExpect(content().string(containsString("Reddedildi")));
        mvc.perform(send(admin, path + "/delete")).andExpect(redirectedUrl("/expenses"));
        assertFalse(expenses.existsById(e.getId()));
    }

    @Test
    void scopedEditAndDelete() throws Exception {
        var t = tasks.save(new TaskItem(home, "Cam", LocalDate.now(), admin, 0));
        var s = shopping.save(new ShoppingItem(home, "Su", "1", admin));
        String task = "/tasks/" + t.getId();
        String item = "/shopping/" + s.getId();
        for (String path : List.of(task, item)) {
            mvc.perform(send(other, path + "/delete")).andExpect(status().isForbidden());
            mvc.perform(send(other, path + "/edit").param("title", "X").param("name", "X").param("quantity", "2"))
                    .andExpect(status().isForbidden());
        }
        mvc.perform(send(member, task + "/edit").param("title", "Cam sil")).andExpect(redirectedUrl("/tasks"));
        mvc.perform(send(member, item + "/edit").param("name", "Süt").param("quantity", "3 L"))
                .andExpect(redirectedUrl("/shopping"));
        assertEquals("Cam sil", tasks.findById(t.getId()).orElseThrow().getTitle());
        var edited = shopping.findById(s.getId()).orElseThrow();
        assertEquals("Süt", edited.getName());
        assertEquals("3 L", edited.getQuantity());
        mvc.perform(send(admin, task + "/delete")).andExpect(redirectedUrl("/tasks"));
        mvc.perform(send(admin, item + "/delete")).andExpect(redirectedUrl("/shopping"));
        assertFalse(tasks.existsById(t.getId()));
        assertFalse(shopping.existsById(s.getId()));
    }

    @Test
    void dashboardReadsCurrentHouseOnly() throws Exception {
        pending(bill());
        tasks.save(new TaskItem(home, "Çamaşır", LocalDate.now(), admin, 0));
        shopping.save(new ShoppingItem(home, "Su", "1", admin));
        var bought = new ShoppingItem(home, "Çay", "1", admin);
        bought.setPurchased(true);
        shopping.save(bought);
        mvc.perform(get("/").with(user(admin.getEmail())))
                .andExpect(model().attribute("shoppingCount", 1L))
                .andExpect(model().attribute("openTasks", hasSize(1)))
                .andExpect(model().attribute("pending", hasSize(1)))
                .andExpect(content().string(containsString("Onayınızı bekliyor")))
                .andExpect(content().string(containsString("Çamaşır")))
                .andExpect(content().string(containsString("Doğalgaz")));
        mvc.perform(get("/").with(user(other.getEmail())))
                .andExpect(model().attribute("shoppingCount", 0L))
                .andExpect(model().attribute("pending", hasSize(0)))
                .andExpect(content().string(not(containsString("Doğalgaz"))))
                .andExpect(content().string(not(containsString("Çamaşır"))));
    }

    @Test
    void settingsVerifyCurrentPasswordAndChangeOnlyOwnAccount() throws Exception {
        String email = UUID.randomUUID() + "@ev.test";
        var me = users.save(new AppUser(email, encoder.encode("Old-1234"), "Ali"));
        mvc.perform(send(me, "/settings/profile").param("displayName", "Ece").param("id", admin.getId().toString()))
                .andExpect(redirectedUrl("/settings"));
        assertEquals("Ece", houses.current(email).getDisplayName());
        assertEquals("Ada", houses.current(admin.getEmail()).getDisplayName());
        mvc.perform(send(me, "/settings/password").param("currentPassword", "Bad-1234")
                .param("newPassword", "New-1234")).andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("Mevcut şifre hatalı")));
        assertEquals(me.getPasswordHash(), houses.current(email).getPasswordHash());
        mvc.perform(send(me, "/settings/password").param("currentPassword", "Old-1234")
                .param("newPassword", "New-1234")).andExpect(redirectedUrl("/settings"));
        assertTrue(encoder.matches("New-1234", houses.current(email).getPasswordHash()));
        mvc.perform(formLogin().user(email).password("Old-1234")).andExpect(unauthenticated());
        mvc.perform(formLogin().user(email).password("New-1234")).andExpect(authenticated());
    }

    @Test
    void invalidShoppingFormsKeepTheListAndDoNotWrite() throws Exception {
        var item = shopping.save(new ShoppingItem(home, "Süt", "2 litre", admin));
        String edit = "/shopping/" + item.getId() + "/edit";
        for (var request : List.of(
                send(member, "/shopping").param("name", " ").param("quantity", "1"),
                send(member, "/shopping").param("name", "Su"),
                send(member, edit).param("name", "Su").param("quantity", " "),
                send(member, edit).param("name", "x".repeat(101)).param("quantity", "2"),
                send(member, "/shopping/abc/delete"))) {
            mvc.perform(request).andExpect(status().isBadRequest()).andExpect(view().name("shopping"))
                    .andExpect(header().doesNotExist("Location"))
                    .andExpect(model().attribute("formError", not(emptyOrNullString())))
                    .andExpect(content().string(containsString("alert alert-danger")))
                    .andExpect(content().string(containsString("2 litre Süt")));
        }
        assertEquals(1, shopping.findByHouseOrderByPurchasedAscUpdatedAtDesc(home).size());
    }
}
