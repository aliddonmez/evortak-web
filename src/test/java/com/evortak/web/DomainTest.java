package com.evortak.web;

import java.time.Instant;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DomainTest {
    private final House house = new House("Ev");
    private final AppUser user = new AppUser("a@example.org", "hash", "Ada");
    private final Instant now = Instant.parse("2026-01-01T00:00:00Z");
    private final Invite invite = new Invite(house, user, now.plusSeconds(60));

    @Test
    void singleUse() {
        assertTrue(invite.validAt(now));
        invite.redeem(user, now);
        assertSame(user, invite.getUsedBy());
        assertThrows(IllegalArgumentException.class, () -> invite.redeem(user, now));
    }

    @Test
    void expiresAtDeadline() {
        assertTrue(invite.validAt(now.plusSeconds(59)));
        assertFalse(invite.validAt(now.plusSeconds(60)));
    }

    @Test
    void revokedCodeIsInvalid() {
        invite.revoke(now);
        assertFalse(invite.validAt(now));
    }

    @Test
    void restoreKeepsQuantity() {
        ShoppingItem item = new ShoppingItem(house, "süt", "2 litre", user);
        assertFalse(item.isPurchased());
        item.setPurchased(true);
        assertTrue(item.isPurchased());
        item.setPurchased(false);
        assertFalse(item.isPurchased());
        assertEquals("2 litre", item.getQuantity());
    }
}
