package com.kolu.FoodApp.category.entity;

import java.util.List;

import com.kolu.FoodApp.menu.entity.Menu;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(name="categories")
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class Category {

    @Id
    @GeneratedValue
    private Long id;

    @Column(unique=true)
    private String name;

    private String description;

    @OneToMany(mappedBy="category", cascade=CascadeType.ALL)
    private List<Menu> menus;
}
