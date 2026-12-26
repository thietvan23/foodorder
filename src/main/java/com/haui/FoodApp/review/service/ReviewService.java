package com.haui.FoodApp.review.service;

import com.haui.FoodApp.response.Response;
import com.haui.FoodApp.review.dto.ReviewDTO;

import java.util.List;

public interface ReviewService {
    Response<ReviewDTO> createReview(ReviewDTO reviewDTO);

    Response<List<ReviewDTO>> getReviewsForMenu(Long menuId);

    Response<Double> getAverageRatingForMenu(Long menuId);
}
