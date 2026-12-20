package com.haui.FoodApp.category.service;

import com.haui.FoodApp.category.dto.CategoryDTO;
import com.haui.FoodApp.response.Response;

import java.util.List;

public interface CategoryService {

    Response<List<CategoryDTO>> getAllCategories();

    Response<CategoryDTO> getCategoryById(Long id);

    Response<CategoryDTO> createCategory(CategoryDTO request);

    Response<CategoryDTO> updateCategory(CategoryDTO request);

    Response<Void> deleteCategory(Long id);
}
