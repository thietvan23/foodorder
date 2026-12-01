package com.kolu.FoodApp.menu.entity;

import java.math.BigDecimal;
import java.util.List;

import com.kolu.FoodApp.category.entity.Category;
import com.kolu.FoodApp.order.entity.OrderItem;
import com.kolu.FoodApp.review.entity.Review;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(name="menus")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Menu {
    @Id
    @GeneratedValue
    private Long id;

    private String name;
    private String description;
    private BigDecimal price;
    private String imageUrl;

    @ManyToOne
    @JoinColumn(name="category_id")
    private Category category;

    @OneToMany(mappedBy="menu", cascade=CascadeType.ALL)
    private List<OrderItem> orderItems;

    @OneToMany(mappedBy="menu", cascade=CascadeType.ALL, orphanRemoval=true)
    private List<Review> reviews;

}
