package com.haui.FoodApp.payment.service;

import com.haui.FoodApp.auth_users.entity.User;
import com.haui.FoodApp.auth_users.repository.UserRepository;
import com.haui.FoodApp.enums.PaymentGateway;
import com.haui.FoodApp.enums.PaymentStatus;
import com.haui.FoodApp.exception.NotFoundException;
import com.haui.FoodApp.order.entity.Order;
import com.haui.FoodApp.order.repository.OrderRepository;
import com.haui.FoodApp.payment.dto.PaymentResult;
import com.haui.FoodApp.payment.entity.Payment;
import com.haui.FoodApp.payment.repository.PaymentRepository;
import com.haui.FoodApp.response.Response;
import lombok.RequiredArgsConstructor;
import org.modelmapper.ModelMapper;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@Profile("mock-payment")
@RequiredArgsConstructor
public class MockPaymentService implements  PaymentService {
    private final OrderRepository orderRepository;
    private final PaymentRepository paymentRepository;
    private final UserRepository userRepository;
    private final ModelMapper modelMapper;


    @Transactional
    @Override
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

    @Transactional(readOnly = true)
    @Override
    public Response<List<PaymentResult>> getAllPayments(){
        User currentUser = userRepository.findById(1L).orElseThrow(()->new NotFoundException("không tim thấy tài khoản"));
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
    @Transactional
    @Override
    public Response<PaymentResult> getPaymentById(Long id){
        User currentUser = userRepository.findById(1L).orElseThrow(()->new NotFoundException("không tim thấy tài khoản"));
        Payment payment = paymentRepository.findById(id).orElseThrow(() -> new NotFoundException("Không tìm thấy giao dịch"));
        PaymentResult paymentResult = new PaymentResult(
                payment.getOrder().getId(),
                payment.getTransactionId(),
                payment.getAmount(),
                payment.getPaymentStatus()
        );
        return Response.<PaymentResult>builder().statusCode(HttpStatus.OK.value()).message("Lấy giao dịch thành công").data(paymentResult).build();
    }
}
