package com.haui.FoodApp.payment.controller;

import com.haui.FoodApp.payment.dto.PaymentRequest;
import com.haui.FoodApp.payment.dto.PaymentResult;
import com.haui.FoodApp.payment.service.MockPaymentService;
import com.haui.FoodApp.response.Response;
import com.haui.FoodApp.security.CurrentUserService;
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
    private final CurrentUserService currentUserService;

    @PostMapping("/mock")
    public Response<PaymentResult> simulate(@Valid @RequestBody PaymentRequest paymentRequest){
        var payment = mockPaymentService.simulate(currentUserService.getCurrentUserId(),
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
