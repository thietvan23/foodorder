package com.haui.FoodApp.order.repository;

import com.haui.FoodApp.order.entity.OrderItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface OrderItemRepository extends JpaRepository<OrderItem, Long> {
    Optional<OrderItem> findByIdAndOrder_User_Id(Long id, Long userId);

    @Query("SELECT CASE WHEN COUNT(oi)>0 THEN true ELSE false END FROM OrderItem oi WHERE oi.order.id = :orderId AND oi.menu.id = :menuId")
    boolean existsByOrderIdAndMenuId(@Param("orderId") Long orderId, @Param("menuId") Long menuId);
}
