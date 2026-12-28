package com.evortak.web;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface AppUserRepository extends JpaRepository<AppUser, Long> {
    java.util.List<AppUser> findByHouseOrderByIdAsc(House house);

    Optional<AppUser> findByEmail(String email);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<AppUser> findLockedByEmail(String email);
    Optional<AppUser> findByIdAndHouse(Long id, House house);
}
