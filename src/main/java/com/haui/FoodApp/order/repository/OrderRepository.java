package com.haui.FoodApp.order.repository;

import com.haui.FoodApp.auth_users.entity.User;
import com.haui.FoodApp.enums.OrderStatus;
import com.haui.FoodApp.order.entity.Order;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface OrderRepository extends JpaRepository<Order, Long> {
    Optional<Order> findByIdAndUser_Id(Long id, Long userId);
    Page<Order> findByOrderStatus(OrderStatus orderStatus, Pageable pageable);
    List<Order> findByUserOrderByOrderDateDesc(User user);

    @Query(value = "SELECT COUNT(DISTINCT o.user_id) FROM orders o", nativeQuery = true)
    long countDistinctUsers();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from Order o where o.id = :id")
    Optional<Order> findByIdForUpdate(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from Order o where o.id = :orderId and o.user.id = :userId")
    Optional<Order> findByIdForPayment(@Param("orderId") Long orderId, @Param("userId") Long userId);
}
