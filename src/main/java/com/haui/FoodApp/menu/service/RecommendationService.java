package com.haui.FoodApp.menu.service;

import com.haui.FoodApp.menu.dto.MenuDTO;
import com.haui.FoodApp.menu.dto.RecommendationRequest;
import com.haui.FoodApp.response.Response;

import java.util.List;

public interface RecommendationService {
    Response<List<MenuDTO>> recommend(RecommendationRequest request);
}
