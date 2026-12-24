package com.haui.FoodApp.payment.controller;

import com.haui.FoodApp.payment.dto.PaymentRequest;
import com.haui.FoodApp.payment.dto.PaymentResult;
import com.haui.FoodApp.payment.service.PaymentService;
import com.haui.FoodApp.response.Response;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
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
    private final PaymentService paymentService;

    @GetMapping("/all")
    public Response<List<PaymentResult>> all() {
        return paymentService.getAllPayments();
    }

    @GetMapping("/{paymentId}")
    public Response<PaymentResult> findById(@PathVariable Long paymentId) {
        return paymentService.getPaymentById(paymentId);
    }

    @PostMapping("/mock")
    public Response<PaymentResult> simulate(@Valid @RequestBody PaymentRequest paymentRequest){
        var payment = paymentService.simulate(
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
