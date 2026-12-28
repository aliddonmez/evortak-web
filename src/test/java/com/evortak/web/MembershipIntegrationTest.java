package com.evortak.web;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class MembershipIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired AppUserRepository users;
    @Autowired InviteRepository invites;
    @Autowired ShoppingItemRepository items;
    @Autowired HouseService houses;
    private String owner, guest, other;
    private House home;

    private String account() {
        String email = UUID.randomUUID() + "@example.org";
        return users.save(new AppUser(email, "unused", "Ada")).getEmail();
    }

    private MockHttpServletRequestBuilder submit(String email, String path) {
        return post(path).with(user(email)).with(csrf());
    }

    @BeforeEach
    void setup() {
        owner = account();
        guest = account();
        other = account();
        houses.create(owner, "Ev A");
        home = houses.current(owner).getHouse();
    }

    private Invite issue() throws Exception {
        mvc.perform(submit(owner, "/house/invites")).andExpect(status().is3xxRedirection());
        return houses.activeInvites(owner).get(0);
    }

    private MockHttpServletRequestBuilder join(String email, Invite invite) {
        return submit(email, "/house/join").param("code", invite.getCode());
    }

    @Test
    void singleUseAndMemberRestrictions() throws Exception {
        Invite invite = issue();
        mvc.perform(join(guest, invite)).andExpect(redirectedUrl("/shopping"));
        mvc.perform(join(other, invite)).andExpect(status().isBadRequest());
        assertNull(houses.current(other).getHouse());
        assertEquals(guest, invites.findById(invite.getId()).orElseThrow().getUsedBy().getEmail());
        assertEquals(Role.MEMBER, houses.current(guest).getRole());
        mvc.perform(submit(guest, "/house/invites")).andExpect(status().isForbidden());
        mvc.perform(submit(guest, "/house/invites/" + issue().getId() + "/revoke"))
                .andExpect(status().isForbidden());
    }

    @Test
    void concurrentRedemptionHasOneWinner() throws Exception {
        Invite invite = issue();
        var start = new CyclicBarrier(2);
        var pool = Executors.newFixedThreadPool(2);
        try {
            var first = pool.submit(() -> attempt(start, guest, invite));
            var second = pool.submit(() -> attempt(start, other, invite));
            int a = first.get(10, TimeUnit.SECONDS);
            int b = second.get(10, TimeUnit.SECONDS);
            assertTrue((a == 302 && b == 400) || (a == 400 && b == 302));
            assertEquals(home.getId(), houses.current(a == 302 ? guest : other).getHouse().getId());
            assertNull(houses.current(a == 400 ? guest : other).getHouse());
        } finally {
            pool.shutdownNow();
        }
    }

    private int attempt(CyclicBarrier start, String email, Invite invite) throws Exception {
        start.await(5, TimeUnit.SECONDS);
        return mvc.perform(join(email, invite)).andReturn().getResponse().getStatus();
    }

    @Test
    void rejectsExpiredAndRevokedCodes() throws Exception {
        Invite expired = invites.save(new Invite(home, houses.current(owner), Instant.EPOCH));
        mvc.perform(join(guest, expired)).andExpect(status().isBadRequest());
        Invite invite = issue();
        mvc.perform(submit(owner, "/house/invites/" + invite.getId() + "/revoke"))
                .andExpect(redirectedUrl("/house"));
        mvc.perform(join(guest, invite)).andExpect(status().isBadRequest());
        assertNull(houses.current(guest).getHouse());
    }

    @Test
    void otherAdminCannotSeeOrChangeRecords() throws Exception {
        houses.create(other, "Ev B");
        Invite invite = issue();
        ShoppingItem item = items.save(new ShoppingItem(home, "Kahve", "1 kg", houses.current(owner)));
        mvc.perform(get("/shopping").with(user(other)))
                .andExpect(status().isOk()).andExpect(content().string(not(containsString("Kahve"))));
        mvc.perform(submit(other, "/shopping/" + item.getId() + "/purchase"))
                .andExpect(status().isForbidden());
        mvc.perform(submit(other, "/shopping/" + item.getId() + "/restore"))
                .andExpect(status().isForbidden());
        mvc.perform(submit(other, "/house/invites/" + invite.getId() + "/revoke"))
                .andExpect(status().isForbidden());
        assertFalse(invites.findById(invite.getId()).orElseThrow().isRevoked());
        assertFalse(items.findById(item.getId()).orElseThrow().isPurchased());
    }

    @Test
    void memberRestoresSameItem() throws Exception {
        mvc.perform(join(guest, issue())).andExpect(redirectedUrl("/shopping"));
        mvc.perform(submit(owner, "/shopping").param("name", "süt").param("quantity", "2 litre"))
                .andExpect(redirectedUrl("/shopping"));
        Long id = items.findByHouseOrderByPurchasedAscUpdatedAtDesc(home).get(0).getId();
        mvc.perform(submit(guest, "/shopping/" + id + "/purchase")).andExpect(redirectedUrl("/shopping"));
        assertTrue(items.findById(id).orElseThrow().isPurchased());
        mvc.perform(submit(guest, "/shopping/" + id + "/restore")).andExpect(redirectedUrl("/shopping"));
        ShoppingItem restored = items.findById(id).orElseThrow();
        assertFalse(restored.isPurchased());
        assertEquals("2 litre", restored.getQuantity());
    }

    @Test
    void protectsPagesApiAndForms() throws Exception {
        mvc.perform(get("/shopping")).andExpect(redirectedUrlPattern("**/login"));
        mvc.perform(get("/api/private")).andExpect(status().isUnauthorized());
        mvc.perform(post("/house/invites").with(user(owner))).andExpect(status().isForbidden());
    }
}
