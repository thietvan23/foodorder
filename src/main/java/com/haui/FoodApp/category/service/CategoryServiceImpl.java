package com.haui.FoodApp.category.service;

import com.haui.FoodApp.category.dto.CategoryDTO;
import com.haui.FoodApp.category.entity.Category;
import com.haui.FoodApp.category.repository.CategoryRepository;
import com.haui.FoodApp.exception.BadRequestException;
import com.haui.FoodApp.exception.ConflictException;
import com.haui.FoodApp.exception.NotFoundException;
import com.haui.FoodApp.response.Response;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.modelmapper.ModelMapper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
public class CategoryServiceImpl implements CategoryService {

    private final CategoryRepository categoryRepository;
    private final ModelMapper modelMapper;

    @Override
    public Response<List<CategoryDTO>> getAllCategories() {
        List<CategoryDTO> categories = categoryRepository.findAll().stream()
                .map(category -> modelMapper.map(category, CategoryDTO.class))
                .toList();
        return Response.<List<CategoryDTO>>builder().statusCode(HttpStatus.OK.value())
                .message("Lấy danh sách danh mục thành công").data(categories).build();
    }

    @Override
    public Response<CategoryDTO> getCategoryById(Long id) {
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy danh mục"));
        return Response.<CategoryDTO>builder().statusCode(HttpStatus.OK.value())
                .message("Lấy danh mục thành công").data(modelMapper.map(category, CategoryDTO.class)).build();
    }

    @Override
    @Transactional
    public Response<CategoryDTO> createCategory(CategoryDTO request) {
        if (categoryRepository.existsByNameIgnoreCase(request.getName().strip())) {
            throw new ConflictException("Tên danh mục đã tồn tại");
        }
        Category category = Category.builder().name(request.getName().strip())
                .description(request.getDescription()).build();
        category = categoryRepository.save(category);
        return Response.<CategoryDTO>builder().statusCode(HttpStatus.OK.value())
                .message("Tạo danh mục thành công").data(modelMapper.map(category, CategoryDTO.class)).build();
    }

    @Override
    @Transactional
    public Response<CategoryDTO> updateCategory(CategoryDTO request) {
        if (request.getId() == null || request.getId() <= 0) {
            throw new BadRequestException("Mã danh mục không hợp lệ");
        }
        Category category = categoryRepository.findById(request.getId())
                .orElseThrow(() -> new NotFoundException("Không tìm thấy danh mục"));
        if (categoryRepository.existsByNameIgnoreCaseAndIdNot(request.getName().strip(), category.getId())) {
            throw new ConflictException("Tên danh mục đã tồn tại");
        }
        category.setName(request.getName().strip());
        category.setDescription(request.getDescription());
        return Response.<CategoryDTO>builder().statusCode(HttpStatus.OK.value())
                .message("Cập nhật danh mục thành công")
                .data(modelMapper.map(categoryRepository.save(category), CategoryDTO.class)).build();
    }

    @Override
    @Transactional
    public Response<Void> deleteCategory(Long id) {
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy danh mục"));
        if (category.getMenus() != null && !category.getMenus().isEmpty()) {
            throw new ConflictException("Không thể xóa danh mục đang có món ăn");
        }
        categoryRepository.delete(category);
        return Response.<Void>builder().statusCode(HttpStatus.OK.value())
                .message("Xóa danh mục thành công").build();
    }
}
