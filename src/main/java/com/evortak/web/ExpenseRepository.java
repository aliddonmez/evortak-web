package com.evortak.web;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ExpenseRepository extends JpaRepository<Expense, Long> {
    List<Expense> findByHouseOrderByIdDesc(House house);
    Optional<Expense> findByIdAndHouse(Long id, House house);
    List<Expense> findTop3ByHouseOrderByIdDesc(House house);
}
