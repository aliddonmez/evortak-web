package com.evortak.web;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.*;

public interface TaskItemRepository extends JpaRepository<TaskItem, Long> {
    List<TaskItem> findByHouseOrderByCompletedAscDueDateAsc(House house);
    Optional<TaskItem> findByIdAndHouse(Long id, House house);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<TaskItem> findLockedByIdAndHouse(Long id, House house);
    List<TaskItem> findByHouseAndCompletedFalseOrderByDueDateAscIdAsc(House house);
    List<TaskItem> findByHouseAndPlannedAssigneeAndCompletedFalse(House house, AppUser assignee);
    List<TaskItem> findTop3ByHouseOrderByIdDesc(House house);
}
