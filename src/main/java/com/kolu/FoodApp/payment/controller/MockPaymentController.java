package com.kolu.FoodApp.payment.controller;

import com.kolu.FoodApp.payment.dto.PaymentRequest;
import com.kolu.FoodApp.payment.dto.PaymentResult;
import com.kolu.FoodApp.payment.entity.Payment;
import com.kolu.FoodApp.payment.service.MockPaymentService;
import com.kolu.FoodApp.response.Response;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;


@RestController
@Profile("mock-payment")
@RequiredArgsConstructor
@RequestMapping("/api/payment")
public class MockPaymentController {
    private final MockPaymentService mockPaymentService;

    @PostMapping("/mock")
    public Response<PaymentResult> simulate(@Valid @RequestBody PaymentRequest paymentRequest){
        Payment payment = mockPaymentService.simulate(1L,
                paymentRequest.orderId(),
                paymentRequest.success()
        );
        return Response.<PaymentResult>builder()
                .statusCode(200)
                .message("Đã ghi nhận kết quả thanh toán giả lập")
                .data(new PaymentResult(
                        paymentRequest.orderId(),
                        payment.getTransactionId(),
                        payment.getAmount(),
                        payment.getPaymentStatus()))
                .build();
    }

}
