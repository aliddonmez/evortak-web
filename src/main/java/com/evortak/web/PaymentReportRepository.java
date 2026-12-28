package com.evortak.web;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PaymentReportRepository extends JpaRepository<PaymentReport, Long> {
    Optional<PaymentReport> findByIdAndExpenseHouse(Long id, House house);
    List<PaymentReport> findByExpenseHouseAndStatusOrderByIdDesc(House house, PaymentStatus status);
}
