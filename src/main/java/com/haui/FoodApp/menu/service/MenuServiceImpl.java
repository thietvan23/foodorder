package com.haui.FoodApp.menu.service;

import com.haui.FoodApp.category.entity.Category;
import com.haui.FoodApp.category.repository.CategoryRepository;
import com.haui.FoodApp.exception.ConflictException;
import com.haui.FoodApp.exception.NotFoundException;
import com.haui.FoodApp.menu.Repository.MenuRepository;
import com.haui.FoodApp.menu.dto.MenuDTO;
import com.haui.FoodApp.menu.entity.Menu;
import com.haui.FoodApp.response.Response;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.modelmapper.ModelMapper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import com.haui.FoodApp.service.CloudinaryService;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
public class MenuServiceImpl implements MenuService {

    private final MenuRepository menuRepository;
    private final CategoryRepository categoryRepository;
    private final ModelMapper modelMapper;
    private final CloudinaryService cloudinaryService;

    @Override
    public Response<List<MenuDTO>> getMenus(Long categoryId, String search) {
        String keyword = search == null ? "" : search.strip();
        List<Menu> menus;
        if (categoryId != null && !keyword.isEmpty()) {
            menus = menuRepository.findByCategory_IdAndNameContainingIgnoreCase(categoryId, keyword);
        } else if (categoryId != null) {
            menus = menuRepository.findByCategory_Id(categoryId);
        } else if (!keyword.isEmpty()) {
            menus = menuRepository.findByNameContainingIgnoreCase(keyword);
        } else {
            menus = menuRepository.findAll();
        }
        List<MenuDTO> results = menus.stream().map(this::toDto).toList();
        return Response.<List<MenuDTO>>builder().statusCode(HttpStatus.OK.value())
                .message("Lấy danh sách món ăn thành công").data(results).build();
    }

    @Override
    public Response<MenuDTO> getMenuById(Long id) {
        Menu menu = menuRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy món ăn"));
        return Response.<MenuDTO>builder().statusCode(HttpStatus.OK.value())
                .message("Lấy món ăn thành công").data(toDto(menu)).build();
    }

    @Override
    @Transactional
    public Response<MenuDTO> createMenu(MenuDTO request) {
        Category category = categoryRepository.findById(request.getCategoryId())
                .orElseThrow(() -> new NotFoundException("Không tìm thấy danh mục"));
        Menu menu = Menu.builder().name(request.getName().strip())
                .imageUrl(request.getImageUrl())
                .description(request.getDescription()).price(request.getPrice()).category(category).build();
        menu = menuRepository.save(menu);
        return Response.<MenuDTO>builder().statusCode(HttpStatus.OK.value())
                .message("Tạo món ăn thành công").data(toDto(menu)).build();
    }

    @Override
    @Transactional
    public Response<MenuDTO> updateMenu(Long id, MenuDTO request) {
        Menu menu = menuRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy món ăn"));
        Category category = categoryRepository.findById(request.getCategoryId())
                .orElseThrow(() -> new NotFoundException("Không tìm thấy danh mục"));
        menu.setName(request.getName().strip());
        if (request.getImageUrl() != null) {
            String previousUrl = menu.getImageUrl();
            String newUrl = request.getImageUrl().strip();
            menu.setImageUrl(newUrl);
            if (!newUrl.equals(previousUrl)) {
                TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                    @Override
                    public void afterCompletion(int status) {
                        if (status == STATUS_COMMITTED) cloudinaryService.delete(previousUrl);
                    }
                });
            }
        }
        menu.setDescription(request.getDescription());
        menu.setPrice(request.getPrice());
        menu.setCategory(category);
        return Response.<MenuDTO>builder().statusCode(HttpStatus.OK.value())
                .message("Cập nhật món ăn thành công")
                .data(toDto(menuRepository.save(menu))).build();
    }

    @Override
    @Transactional
    public Response<Void> deleteMenu(Long id) {
        Menu menu = menuRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy món ăn"));
        if ((menu.getOrderItems() != null && !menu.getOrderItems().isEmpty())
                || (menu.getReviews() != null && !menu.getReviews().isEmpty())) {
            throw new ConflictException("Không thể xóa món ăn đang được đơn hàng hoặc đánh giá tham chiếu");
        }
        menuRepository.delete(menu);
        String imageUrl = menu.getImageUrl();
        if (imageUrl != null) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    if (status == STATUS_COMMITTED) cloudinaryService.delete(imageUrl);
                }
            });
        }
        return Response.<Void>builder().statusCode(HttpStatus.OK.value())
                .message("Xóa món ăn thành công").build();
    }

    private MenuDTO toDto(Menu menu) {
        MenuDTO dto = modelMapper.map(menu, MenuDTO.class);
        dto.setCategoryId(menu.getCategory().getId());
        return dto;
    }
}
