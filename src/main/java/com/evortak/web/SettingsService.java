package com.evortak.web;

import java.nio.charset.StandardCharsets;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class SettingsService {
    private final AppUserRepository users;
    private final PasswordEncoder encoder;

    public SettingsService(AppUserRepository users, PasswordEncoder encoder) {
        this.users = users;
        this.encoder = encoder;
    }

    static boolean validPassword(String password) {
        return !password.isBlank() && password.length() >= 8
                && password.getBytes(StandardCharsets.UTF_8).length <= 72;
    }

    public void rename(String email, String name) {
        users.findLockedByEmail(email).orElseThrow(HouseService::denied).rename(name);
    }

    public void changePassword(String email, String currentPassword, String newPassword) {
        AppUser user = users.findLockedByEmail(email).orElseThrow(HouseService::denied);
        if (!validPassword(currentPassword) || !encoder.matches(currentPassword, user.getPasswordHash())) {
            throw new IllegalArgumentException("Mevcut şifre hatalı.");
        }
        if (!validPassword(newPassword)) {
            throw new IllegalArgumentException("Yeni şifre en az 8 karakter, en fazla 72 bayt olmalıdır.");
        }
        user.changePasswordHash(encoder.encode(newPassword));
    }
}
