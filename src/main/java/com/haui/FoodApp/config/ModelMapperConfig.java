package com.haui.FoodApp.config;

import com.haui.FoodApp.auth_users.dto.UserDTO;
import com.haui.FoodApp.auth_users.entity.User;
import com.haui.FoodApp.carts.dto.CartItemDTO;
import com.haui.FoodApp.carts.entity.CartItem;
import com.haui.FoodApp.order.dto.OrderItemDTO;
import com.haui.FoodApp.order.entity.OrderItem;
import com.haui.FoodApp.review.dto.ReviewDTO;
import com.haui.FoodApp.review.entity.Review;
import com.haui.FoodApp.role.entity.Role;
import org.modelmapper.Converter;
import org.modelmapper.ModelMapper;
import org.modelmapper.config.Configuration.AccessLevel;
import org.modelmapper.convention.MatchingStrategies;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.ArrayList;
import java.util.List;

@Configuration
public class ModelMapperConfig {

    @Bean
    ModelMapper modelMapper() {
        ModelMapper modelMapper = new ModelMapper();

        modelMapper.getConfiguration()
                .setFieldMatchingEnabled(true)
                .setFieldAccessLevel(AccessLevel.PRIVATE)
                .setMatchingStrategy(MatchingStrategies.STANDARD);

        // Áp dụng cùng quy tắc cho cả hồ sơ và thông tin người dùng trong đơn hàng.
        Converter<List<Role>, List<String>> roleNames = context -> {
            List<String> names = new ArrayList<>();
            if (context.getSource() != null) {
                for (Role role : context.getSource()) {
                    names.add(role.getRole());
                }
            }
            return names;
        };

        modelMapper.typeMap(User.class, UserDTO.class)
                .addMappings(mapping -> {
                    mapping.skip(UserDTO::setPassword);
                    mapping.using(roleNames).map(User::getRoles, UserDTO::setRoles);
                });

        modelMapper.typeMap(CartItem.class, CartItemDTO.class)
                .addMapping(CartItem::getSubTotal, CartItemDTO::setSubtotal);

        modelMapper.typeMap(OrderItem.class, OrderItemDTO.class)
                .addMapping(item -> item.getMenu().getId(), OrderItemDTO::setMenuId)
                .setPostConverter(context -> {
                    // Giữ giá tại thời điểm đặt hàng cả trong MenuDTO lồng bên trong.
                    OrderItemDTO item = context.getDestination();
                    if (item.getMenu() != null) {
                        item.getMenu().setPrice(item.getPricePerUnit());
                    }
                    return item;
                });

        // Đánh giá công khai chỉ hiện tên người gửi, không kèm email hoặc hồ sơ.
        modelMapper.typeMap(Review.class, ReviewDTO.class)
                .addMappings(mapping -> {
                    mapping.map(review -> review.getUser().getName(), ReviewDTO::setUsername);
                    mapping.map(review -> review.getMenu().getId(), ReviewDTO::setMenuId);
                    mapping.map(review -> review.getMenu().getName(), ReviewDTO::setMenuName);
                    mapping.map(review -> review.getOrder().getId(), ReviewDTO::setOrderId);
                });

        return modelMapper;
    }
}
