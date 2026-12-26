package com.haui.FoodApp.payment.service;

import com.haui.FoodApp.auth_users.entity.User;
import com.haui.FoodApp.security.CurrentUserService;
import com.haui.FoodApp.email_notification.dto.NotificationDTO;
import com.haui.FoodApp.email_notification.service.NotificationService;
import com.haui.FoodApp.enums.NotificationType;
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
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;
import com.haui.FoodApp.exception.ConflictException;
import com.haui.FoodApp.enums.OrderStatus;

import java.time.LocalDateTime;
import java.time.Year;
import java.time.format.DateTimeFormatter;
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
    private final CurrentUserService currentUserService;
    private final NotificationService notificationService;
    private final TemplateEngine templateEngine;


    @Transactional
    @Override
    public Payment simulate(Long orderId, boolean success){
        Long userId = currentUserService.getCurrentUserId();
        Order order = orderRepository.findByIdForPayment(orderId, userId)
                .orElseThrow(()-> new NotFoundException("Không tìm thấy đơn hàng"));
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
            throw new ConflictException("Đơn hàng đã có bản ghi thanh toán");
        }
        if(order.getOrderStatus() == OrderStatus.CANCELLED || order.getOrderStatus() == OrderStatus.FAILED){
            throw new ConflictException("Không thể thanh toán đơn đã hủy hoặc thất bại");
        }
        if(order.getPaymentStatus() != PaymentStatus.PENDING){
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
        order.setPaymentStatus(result);
        Payment savedPayment = paymentRepository.save(payment);

        sendPaymentNotification(order, savedPayment);

        return savedPayment;
    }

    private void sendPaymentNotification(Order order, Payment payment) {
        boolean success = payment.getPaymentStatus() == PaymentStatus.COMPLETED;

        Context context = new Context();
        context.setVariable("customerName", order.getUser().getName());
        context.setVariable("orderId", order.getId());
        context.setVariable("amount", payment.getAmount());
        context.setVariable("transactionId", payment.getTransactionId());
        context.setVariable("paymentDate",
                payment.getPaymentDate().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")));
        context.setVariable("failureReason", payment.getFailureReason());
        context.setVariable("currentYear", Year.now().getValue());

        String template = success ? "payment-success" : "payment-failed";
        String subject = success ? "Thanh toán thành công đơn hàng #" : "Thanh toán thất bại đơn hàng #";
        String htmlContent = templateEngine.process(template, context);

        notificationService.sendNotification(
                NotificationDTO.builder()
                        .recipient(order.getUser().getEmail())
                        .subject(subject + order.getId())
                        .body(htmlContent)
                        .isHtml(true)
                        .type(NotificationType.EMAIL)
                        .build());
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
                    payment.getPaymentStatus(), payment.getId())
            );
        }
        return Response.<List<PaymentResult>>builder().statusCode(HttpStatus.OK.value()).message("Lấy tất cả giao dịch thành công").data(paymentResultList).build();
    }
    @Transactional(readOnly = true)
    @Override
    public Response<PaymentResult> getPaymentById(Long id){
        User currentUser = currentUserService.getCurrentUser();
        boolean admin = currentUser.getRoles().stream().anyMatch(role -> "ADMIN".equals(role.getRole()));
        Payment payment = (admin ? paymentRepository.findById(id) : paymentRepository.findByIdAndUser_Id(id, currentUser.getId()))
                .orElseThrow(() -> new NotFoundException("Không tìm thấy giao dịch"));
        PaymentResult paymentResult = new PaymentResult(
                payment.getOrder().getId(),
                payment.getTransactionId(),
                payment.getAmount(),
                payment.getPaymentStatus(), payment.getId()
        );
        return Response.<PaymentResult>builder().statusCode(HttpStatus.OK.value()).message("Lấy giao dịch thành công").data(paymentResult).build();
    }
}
