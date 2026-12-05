package com.kolu.FoodApp.payment.service;

import com.kolu.FoodApp.enums.PaymentGateway;
import com.kolu.FoodApp.enums.PaymentStatus;
import com.kolu.FoodApp.order.entity.Order;
import com.kolu.FoodApp.order.repository.OrderRepository;
import com.kolu.FoodApp.payment.entity.Payment;
import com.kolu.FoodApp.payment.repository.PaymentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

@Service
@Profile("mock-payment")
@RequiredArgsConstructor
public class MockPaymentService {
    private final OrderRepository orderRepository;
    private final PaymentRepository paymentRepository;


    @Transactional
    public Payment simulate(Long userId, Long orderId, boolean success){
        Order order = orderRepository.findByIdForPayment(orderId).filter(found -> found.getUser().getId().equals(userId)).orElseThrow(()-> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy đơn hàng"));
        PaymentStatus result;
        if(success){
            result = PaymentStatus.COMPLETED;
        }else {
            result = PaymentStatus.FAILED;
        }
        Optional<Payment> existingPayment  = paymentRepository.findByOrder_Id(orderId);
        if(existingPayment.isPresent()){
            Payment payment = existingPayment.get();
            if(payment.getPaymentGateway() == PaymentGateway.MOCK && payment.getPaymentStatus() == result && order.getPaymentStatus()== result) {
                return payment;
            }
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Đơn hàng đã có bản ghi thanh toán");
        }
        if(order.getPaymentStatus() != PaymentStatus.PENDING){
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Đơn hàng đã được thanh toán hoặc thất bại");
        }
        Payment payment = Payment.builder()
                .order(order)
                .user(order.getUser())
                .paymentGateway(PaymentGateway.MOCK)
                .paymentStatus(result)
                .transactionId("MOCK-" + UUID.randomUUID())
                .paymentDate(LocalDateTime.now())
                .amount(order.getTotalAmount())
                .failureReason(result == PaymentStatus.FAILED ? "Thanh toán thất bại" : null)
                .build();
        order.setPaymentStatus(result);
        return paymentRepository.save(payment);
    }

}
