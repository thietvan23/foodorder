package com.haui.FoodApp.menu.Repository;

import com.haui.FoodApp.menu.entity.Menu;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MenuRepository extends JpaRepository<Menu, Long> {

    List<Menu> findByCategory_Id(Long categoryId);

    List<Menu> findByNameContainingIgnoreCase(String search);

    List<Menu> findByCategory_IdAndNameContainingIgnoreCase(Long categoryId, String search);
}
