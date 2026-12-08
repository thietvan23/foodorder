package com.haui.FoodApp.payment.controller;

import com.haui.FoodApp.payment.dto.PaymentRequest;
import com.haui.FoodApp.payment.dto.PaymentResult;
import com.haui.FoodApp.payment.entity.Payment;
import com.haui.FoodApp.payment.service.MockPaymentService;
import com.haui.FoodApp.payment.service.PaymentService;
import com.haui.FoodApp.response.Response;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;


@RestController
@Profile("mock-payment")
@RequiredArgsConstructor
@RequestMapping("/api/payment")
public class MockPaymentController {
    private final PaymentService paymentService;

    @PostMapping("/mock")
    public Response<PaymentResult> simulate(@Valid @RequestBody PaymentRequest paymentRequest){
        Payment payment = paymentService.simulate(1L,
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
    @GetMapping("/all")
    public ResponseEntity<List<PaymentResult>> all(){
        return ResponseEntity.ok(paymentService.getAllPayments());
    }
    @GetMapping("/{paymentId}")
    public ResponseEntity<Response<PaymentResult>> findById(@PathVariable("paymentId") Long paymentId){
        Payment payment = paymentService.getPaymentById(paymentId);
        PaymentResult paymentResult = new PaymentResult(
                payment.getOrder().getId(),
                payment.getTransactionId(),
                payment.getAmount(),
                payment.getPaymentStatus()
        );
        Response<PaymentResult> response = Response.<PaymentResult>builder()
                .statusCode(200)
                .message("Lấy thông tin thanh toán thành công")
                .data(paymentResult)
                .build();
        return ResponseEntity.ok(response);
    }


}
