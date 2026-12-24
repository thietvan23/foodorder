package com.haui.FoodApp.payment.service;

import com.haui.FoodApp.enums.OrderStatus;
import com.haui.FoodApp.enums.PaymentGateway;
import com.haui.FoodApp.enums.PaymentStatus;
import com.haui.FoodApp.exception.NotFoundException;
import com.haui.FoodApp.order.entity.Order;
import com.haui.FoodApp.order.repository.OrderRepository;
import com.haui.FoodApp.payment.dto.PaymentResult;
import com.haui.FoodApp.payment.entity.Payment;
import com.haui.FoodApp.payment.repository.PaymentRepository;
import com.haui.FoodApp.response.Response;
import com.haui.FoodApp.security.CurrentUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.haui.FoodApp.exception.ConflictException;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@Profile("mock-payment")
@RequiredArgsConstructor
public class MockPaymentService implements PaymentService {
    private final OrderRepository orderRepository;
    private final PaymentRepository paymentRepository;
    private final CurrentUserService currentUserService;

    @Transactional
    @Override
    public Payment simulate(Long orderId, boolean success){
        Order order = orderRepository.findByIdForPayment(orderId, currentUserService.getCurrentUserId())
                .orElseThrow(() -> new NotFoundException("Không tìm thấy đơn hàng"));
        PaymentStatus result = success ? PaymentStatus.COMPLETED : PaymentStatus.FAILED;
        Optional<Payment> existingPayment = paymentRepository.findByOrder_Id(orderId);
        if (existingPayment.isPresent()) {
            Payment payment = existingPayment.get();
            // Gửi lại cùng kết quả chỉ trả giao dịch đã lưu, không thu tiền lần nữa.
            if (payment.getPaymentGateway() == PaymentGateway.MOCK
                    && payment.getPaymentStatus() == result && order.getPaymentStatus() == result) {
                return payment;
            }
            throw new ConflictException("Đơn hàng đã có bản ghi thanh toán");
        }
        if (order.getOrderStatus() == OrderStatus.CANCELLED || order.getOrderStatus() == OrderStatus.FAILED) {
            throw new ConflictException("Không thể thanh toán đơn đã hủy hoặc thất bại");
        }
        if (order.getPaymentStatus() != PaymentStatus.PENDING) {
            throw new ConflictException("Đơn hàng đã được thanh toán hoặc thất bại");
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
        Payment savedPayment = paymentRepository.save(payment);
        order.setPaymentStatus(result);
        order.setPayment(savedPayment);
        orderRepository.save(order);
        return savedPayment;
    }

    @Transactional(readOnly = true)
    @Override
    @PreAuthorize("hasAuthority('ADMIN')")
    public Response<List<PaymentResult>> getAllPayments(){
        List<Payment> payments = paymentRepository.findAll();
        List<PaymentResult> paymentResultList = new ArrayList<>();
        for(Payment payment : payments){
            paymentResultList.add(new PaymentResult(
                    payment.getOrder().getId(),
                    payment.getTransactionId(),
                    payment.getAmount(),
                    payment.getPaymentStatus())
            );
        }
        return Response.<List<PaymentResult>>builder().statusCode(HttpStatus.OK.value()).message("Lấy tất cả giao dịch thành công").data(paymentResultList).build();
    }
    @Transactional(readOnly = true)
    @Override
    public Response<PaymentResult> getPaymentById(Long id){
        var user = currentUserService.getCurrentUser();
        boolean admin = user.getRoles().stream().anyMatch(role -> "ADMIN".equals(role.getRole()));
        var result = admin ? paymentRepository.findById(id) : paymentRepository.findByIdAndUser_Id(id, user.getId());
        Payment payment = result.orElseThrow(() -> new NotFoundException("Không tìm thấy giao dịch"));
        PaymentResult paymentResult = new PaymentResult(
                payment.getOrder().getId(),
                payment.getTransactionId(),
                payment.getAmount(),
                payment.getPaymentStatus()
        );
        return Response.<PaymentResult>builder().statusCode(HttpStatus.OK.value()).message("Lấy giao dịch thành công").data(paymentResult).build();
    }
}
