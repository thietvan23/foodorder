package com.haui.FoodApp.review.controller;

import com.haui.FoodApp.response.Response;
import com.haui.FoodApp.review.dto.ReviewDTO;
import com.haui.FoodApp.review.service.ReviewService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/reviews")
@Tag(name = "Review Management", description = "API đánh giá và xếp hạng món ăn")
public class ReviewController {

    private final ReviewService reviewService;

    @Operation(summary = "Gửi đánh giá món ăn trong đơn đã giao của mình")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "Gửi đánh giá thành công"),
            @ApiResponse(responseCode = "400", description = "Dữ liệu sai, đơn chưa giao hoặc món không có trong đơn"),
            @ApiResponse(responseCode = "401", description = "Chưa đăng nhập hoặc token không hợp lệ"),
            @ApiResponse(responseCode = "404", description = "Không tìm thấy món ăn hoặc đơn hàng"),
            @ApiResponse(responseCode = "409", description = "Đã đánh giá món này trong đơn hàng")
    })
    @SecurityRequirement(name = "bearerAuth")
    @PostMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Response<ReviewDTO>> createReview(@RequestBody @Valid ReviewDTO reviewDTO) {
        Response<ReviewDTO> response = reviewService.createReview(reviewDTO);
        return ResponseEntity.status(response.getStatusCode()).body(response);
    }

    @Operation(summary = "Xem các đánh giá của món ăn (công khai)")
    @GetMapping("/menu-item/{menuId}")
    public ResponseEntity<Response<List<ReviewDTO>>> getReviewsForMenu(@PathVariable Long menuId) {
        return ResponseEntity.ok(reviewService.getReviewsForMenu(menuId));
    }

    @Operation(summary = "Xem điểm trung bình của món ăn (công khai)")
    @GetMapping("/menu-item/rating/{menuId}")
    public ResponseEntity<Response<Double>> getAverageRatingForMenu(@PathVariable Long menuId) {
        return ResponseEntity.ok(reviewService.getAverageRatingForMenu(menuId));
    }
}
