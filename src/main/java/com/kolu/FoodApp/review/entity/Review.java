package com.kolu.FoodApp.review.entity;

import java.time.LocalDateTime;

import com.kolu.FoodApp.auth_users.entity.User;
import com.kolu.FoodApp.menu.entity.Menu;
import com.kolu.FoodApp.order.entity.Order;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(name="reviews")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Review {

    @Id
    @GeneratedValue
    private Long id;

    @ManyToOne
    @JoinColumn(name="user_id", nullable=false)
    private User user;

    private Integer rating;

    @Column(columnDefinition="TEXT")
    private String comment;

    private LocalDateTime createdAt;

    @Column(name="order_id")
    private Long orderId;

    @ManyToOne
    @JoinColumn(name="menu_id")
    private Menu menu;

}
