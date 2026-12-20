package com.haui.FoodApp.menu.service;

import com.haui.FoodApp.menu.dto.MenuDTO;
import com.haui.FoodApp.response.Response;

import java.util.List;

public interface MenuService {

    Response<List<MenuDTO>> getMenus(Long categoryId, String search);

    Response<MenuDTO> getMenuById(Long id);

    Response<MenuDTO> createMenu(MenuDTO request);

    Response<MenuDTO> updateMenu(Long id, MenuDTO request);

    Response<Void> deleteMenu(Long id);
}
