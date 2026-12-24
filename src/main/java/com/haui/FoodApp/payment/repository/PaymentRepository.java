package com.haui.FoodApp.payment.repository;

import com.haui.FoodApp.payment.entity.Payment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface PaymentRepository extends JpaRepository<Payment, Long> {
    Optional<Payment> findByIdAndUser_Id(Long id, Long userId);
    Optional<Payment> findByOrder_Id(Long orderId);
}
