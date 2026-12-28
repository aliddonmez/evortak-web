package com.evortak.web;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface InviteRepository extends JpaRepository<Invite, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Invite> findLockedByCode(String code);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Invite> findLockedByIdAndHouse(Long id, House house);

    List<Invite> findByHouseAndUsedFalseAndRevokedFalseAndExpiresAtAfterOrderByIdDesc(
            House house, Instant now);
}
