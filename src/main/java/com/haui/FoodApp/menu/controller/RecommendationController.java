package com.haui.FoodApp.menu.controller;

import com.haui.FoodApp.menu.dto.MenuDTO;
import com.haui.FoodApp.menu.dto.RecommendationRequest;
import com.haui.FoodApp.menu.service.RecommendationService;
import com.haui.FoodApp.response.Response;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
@RequestMapping("/api/menu/recommendations")
public class RecommendationController {
    private final RecommendationService recommendationService;

    @PostMapping
    @Operation(summary = "Gợi ý tối đa 3 món theo khẩu vị, dự phòng bằng món bán chạy")
    public ResponseEntity<Response<List<MenuDTO>>> recommend(@Valid @RequestBody RecommendationRequest request) {
        return ResponseEntity.ok(recommendationService.recommend(request));
    }
}
