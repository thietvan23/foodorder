package com.haui.FoodApp.menu.Repository;

import com.haui.FoodApp.menu.entity.Menu;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MenuRepository extends JpaRepository<Menu,Long> {
}
