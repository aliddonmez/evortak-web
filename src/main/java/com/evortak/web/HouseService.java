package com.evortak.web;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class HouseService {
    private final AppUserRepository users;
    private final HouseRepository houses;
    private final InviteRepository invites;

    private final ExpenseRepository expenses;
    private final TaskItemRepository tasks;

    public HouseService(AppUserRepository users, HouseRepository houses, InviteRepository invites,
                        ExpenseRepository expenses, TaskItemRepository tasks) {
        this.tasks = tasks;
        this.expenses = expenses;
        this.users = users;
        this.houses = houses;
        this.invites = invites;
    }

    @Transactional(readOnly = true)
    public AppUser current(String email) {
        return users.findByEmail(email).orElseThrow(HouseService::denied);
    }

    private AppUser unaffiliated(String email) {
        AppUser user = users.findLockedByEmail(email).orElseThrow(HouseService::denied);
        if (user.getHouse() != null) {
            throw denied();
        }
        return user;
    }

    public AppUser member(String email) {
        AppUser user = current(email);
        if (user.getHouse() == null) {
            throw denied();
        }
        return user;
    }

    // Serialize membership changes and balance updates for the same house.
    public AppUser lockMember(String email) {
        House locked = houses.lockForMember(email).orElseThrow(HouseService::denied);
        AppUser actor = member(email);
        if (!locked.getId().equals(actor.getHouse().getId())) throw denied();
        return actor;
    }

    public List<AppUser> members(House house) {
        return users.findByHouseOrderByIdAsc(house);
    }

    private AppUser admin(String email) {
        AppUser user = member(email);
        if (!user.isAdmin()) {
            throw denied();
        }
        return user;
    }

    public void create(String email, String name) {
        AppUser creator = unaffiliated(email);
        creator.join(houses.save(new House(required(name))), Role.ADMIN);
    }

    public void issue(String email) {
        lockMember(email);
        AppUser creator = admin(email);
        invites.save(new Invite(creator.getHouse(), creator, Instant.now().plus(Duration.ofHours(24))));
    }

    @Transactional(readOnly = true)
    public List<Invite> activeInvites(String email) {
        return invites.findByHouseAndUsedFalseAndRevokedFalseAndExpiresAtAfterOrderByIdDesc(
                admin(email).getHouse(), Instant.now());
    }

    public void revoke(String email, Long id) {
        invites.findLockedByIdAndHouse(id, admin(email).getHouse())
                .orElseThrow(HouseService::denied).revoke(Instant.now());
    }

    public void join(String email, String code) {
        AppUser user = unaffiliated(email);
        houses.lockForInvite(required(code)).orElseThrow(() ->
                new IllegalArgumentException("Davet kodu geçersiz."));
        Invite invite = invites.findLockedByCode(code.strip())
                .orElseThrow(() -> new IllegalArgumentException("Davet kodu geçersiz."));
        invite.redeem(user, Instant.now());
        user.join(invite.getHouse(), Role.MEMBER);
    }

    public void rename(String email, String name) {
        lockMember(email);
        admin(email).getHouse().rename(name);
    }

    public void remove(String email, Long id) {
        lockMember(email);
        AppUser manager = admin(email);
        AppUser target = users.findByIdAndHouse(id, manager.getHouse()).orElseThrow(HouseService::denied);
        if (target.equals(manager)) throw denied();
        depart(target);
    }

    public void leave(String email) {
        depart(lockMember(email));
    }

    private void depart(AppUser actor) {
        House home = actor.getHouse();
        for (Expense expense : expenses.findByHouseOrderByIdDesc(home)) {
            if (expense.balance(actor).signum() > 0) {
                throw new IllegalArgumentException("Ödenmemiş borcu olan üye evden ayrılamaz veya çıkarılamaz.");
            }
            if (!expense.getPaidBy().equals(actor)) continue;
            if (expense.isPending()) {
                throw new IllegalArgumentException(
                        "Üyenin onay bekleyen ödeme bildirimi var. Önce bildirim sonuçlandırılmalıdır.");
            }
            if (expense.getShares().stream().anyMatch(share -> expense.balance(share.getDebtor()).signum() > 0)) {
                throw new IllegalArgumentException(
                        "Üyenin kapanmamış alacağı var. Alacak kapanmadan üye evden ayrılamaz veya çıkarılamaz.");
            }
        }
        List<AppUser> remaining = members(home).stream().filter(u -> !actor.equals(u)).toList();
        tasks.findByHouseAndPlannedAssigneeAndCompletedFalse(home, actor)
                .forEach(task -> task.transferToSuccessor(remaining));
        if (actor.isAdmin()) {
            remaining.stream().findFirst()
                    .ifPresentOrElse(next -> next.join(home, Role.ADMIN), () -> {
                        Instant now = Instant.now();
                        invites.findByHouseAndUsedFalseAndRevokedFalseAndExpiresAtAfterOrderByIdDesc(home, now)
                                .forEach(invite -> invite.revoke(now));
                    });
        }
        actor.join(null, Role.MEMBER);
    }

    static String required(String input) {
        String value = input.strip();
        if (value.isEmpty() || value.length() > 100) {
            throw new IllegalArgumentException("Alanlar 1 ile 100 karakter arasında olmalıdır.");
        }
        return value;
    }

    static AccessDeniedException denied() {
        return new AccessDeniedException("Bu işlem için yetkiniz yok.");
    }
}
