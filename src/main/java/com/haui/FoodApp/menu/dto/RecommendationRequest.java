package com.haui.FoodApp.menu.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RecommendationRequest(
        @Schema(example = "Muốn ăn gì nhẹ, ít cay")
        @NotBlank @Size(max = 300) String prompt) {
}
