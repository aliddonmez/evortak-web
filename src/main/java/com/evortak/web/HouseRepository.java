package com.evortak.web;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.*;

public interface HouseRepository extends JpaRepository<House, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select h from House h where h.id = (select u.house.id from AppUser u where u.email = :email)")
    Optional<House> lockForMember(String email);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select h from House h where h.id = (select i.house.id from Invite i where i.code = :code)")
    Optional<House> lockForInvite(String code);
}
