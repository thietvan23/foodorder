package com.haui.FoodApp.review.service;

import com.haui.FoodApp.auth_users.entity.User;
import com.haui.FoodApp.enums.OrderStatus;
import com.haui.FoodApp.exception.BadRequestException;
import com.haui.FoodApp.exception.ConflictException;
import com.haui.FoodApp.exception.NotFoundException;
import com.haui.FoodApp.menu.Repository.MenuRepository;
import com.haui.FoodApp.menu.entity.Menu;
import com.haui.FoodApp.order.entity.Order;
import com.haui.FoodApp.order.repository.OrderItemRepository;
import com.haui.FoodApp.order.repository.OrderRepository;
import com.haui.FoodApp.response.Response;
import com.haui.FoodApp.review.dto.ReviewDTO;
import com.haui.FoodApp.review.entity.Review;
import com.haui.FoodApp.review.repository.ReviewRepository;
import com.haui.FoodApp.security.CurrentUserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.modelmapper.ModelMapper;
import org.modelmapper.TypeToken;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class ReviewServiceImpl implements ReviewService {

    private final ReviewRepository reviewRepository;
    private final MenuRepository menuRepository;
    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final ModelMapper modelMapper;
    private final CurrentUserService currentUserService;

    @Override
    @Transactional
    public Response<ReviewDTO> createReview(ReviewDTO reviewDTO) {
        log.info("Đã vào hàm gửi đánh giá món ăn");

        User user = currentUserService.getCurrentUser();

        if (reviewDTO.getOrderId() == null || reviewDTO.getMenuId() == null) {
            throw new BadRequestException("Phải cung cấp mã đơn hàng và mã món ăn");
        }

        Menu menu = menuRepository.findById(reviewDTO.getMenuId())
                .orElseThrow(() -> new NotFoundException("Không tìm thấy món ăn"));

        // Chỉ tìm trong đơn của tài khoản đăng nhập, không tiết lộ đơn của người khác.
        Order order = orderRepository.findByIdAndUser_Id(reviewDTO.getOrderId(), user.getId())
                .orElseThrow(() -> new NotFoundException("Không tìm thấy đơn hàng"));

        if (order.getOrderStatus() != OrderStatus.DELIVERED) {
            throw new BadRequestException("Chỉ được đánh giá đơn hàng đã giao");
        }

        boolean hasOrderedMenu = orderItemRepository.existsByOrderIdAndMenuId(order.getId(), menu.getId());
        if (!hasOrderedMenu) {
            throw new BadRequestException("Chỉ được đánh giá món có trong đơn hàng");
        }

        if (reviewRepository.existsByUserIdAndMenuIdAndOrderId(user.getId(), menu.getId(), order.getId())) {
            throw new ConflictException("Bạn đã đánh giá món này trong đơn hàng");
        }

        Review review = Review.builder()
                .user(user)
                .menu(menu)
                .order(order)
                .rating(reviewDTO.getRating())
                .comment(reviewDTO.getComment())
                .build();

        Review savedReview = reviewRepository.save(review);
        log.info("Gửi đánh giá thành công, reviewId={}", savedReview.getId());

        return Response.<ReviewDTO>builder()
                .statusCode(HttpStatus.CREATED.value())
                .message("Gửi đánh giá thành công")
                .data(modelMapper.map(savedReview, ReviewDTO.class))
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public Response<List<ReviewDTO>> getReviewsForMenu(Long menuId) {
        log.info("Đã vào hàm lấy đánh giá của món ăn");
        checkMenuExists(menuId);

        List<Review> reviews = reviewRepository.findByMenuIdOrderByIdDesc(menuId);

        List<ReviewDTO> reviewDTOs = modelMapper.map(reviews, new TypeToken<List<ReviewDTO>>() {
        }.getType());

        return Response.<List<ReviewDTO>>builder()
                .statusCode(HttpStatus.OK.value())
                .message("Lấy danh sách đánh giá thành công")
                .data(reviewDTOs)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public Response<Double> getAverageRatingForMenu(Long menuId) {
        log.info("Đã vào hàm tính điểm trung bình của món ăn");
        checkMenuExists(menuId);

        Double averageRating = reviewRepository.calculateAverageRatingByMenuId(menuId);

        return Response.<Double>builder()
                .statusCode(HttpStatus.OK.value())
                .message("Lấy điểm đánh giá trung bình thành công")
                .data(averageRating != null ? averageRating : 0.0)
                .build();
    }

    private void checkMenuExists(Long menuId) {
        if (!menuRepository.existsById(menuId)) {
            throw new NotFoundException("Không tìm thấy món ăn");
        }
    }
}
