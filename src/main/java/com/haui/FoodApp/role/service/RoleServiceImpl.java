package com.haui.FoodApp.role.service;

import com.haui.FoodApp.auth_users.repository.UserRepository;
import com.haui.FoodApp.exception.BadRequestException;
import com.haui.FoodApp.exception.ConflictException;
import com.haui.FoodApp.exception.NotFoundException;
import com.haui.FoodApp.response.Response;
import com.haui.FoodApp.role.dto.RoleDTO;
import com.haui.FoodApp.role.entity.Role;
import com.haui.FoodApp.role.repository.RoleRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.modelmapper.ModelMapper;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
@Slf4j
@PreAuthorize("hasAuthority('ADMIN')")
public class RoleServiceImpl implements RoleService {

    private final RoleRepository roleRepository;
    private final UserRepository userRepository;
    private final ModelMapper modelMapper;

    @Override
    @Transactional(readOnly = true)
    public Response<List<RoleDTO>> getAllRoles() {
        List<Role> roles = roleRepository.findAll(Sort.by("id"));

        List<RoleDTO> roleDTOs = new ArrayList<>();
        for (Role role : roles) {
            RoleDTO roleDTO = modelMapper.map(role, RoleDTO.class);
            roleDTOs.add(roleDTO);
        }

        return Response.<List<RoleDTO>>builder()
                .statusCode(HttpStatus.OK.value())
                .message("Lấy danh sách vai trò thành công")
                .data(roleDTOs)
                .build();
    }

    @Override
    @Transactional
    public Response<RoleDTO> createRole(RoleDTO roleDTO) {
        String roleName = normalizeRole(roleDTO.getRole());

        if (roleRepository.existsByRole(roleName)) {
            throw new ConflictException("Vai trò đã tồn tại");
        }

        // PostgreSQL tự sinh ID. Tạo vai trò không cấp quyền cho tài khoản nào.
        Role role = Role.builder()
                .role(roleName)
                .build();

        Role savedRole = roleRepository.saveAndFlush(role);
        RoleDTO result = modelMapper.map(savedRole, RoleDTO.class);
        log.info("Thêm vai trò thành công, roleId={}", savedRole.getId());

        return Response.<RoleDTO>builder()
                .statusCode(HttpStatus.CREATED.value())
                .message("Thêm vai trò thành công")
                .data(result)
                .build();
    }

    @Override
    @Transactional
    public Response<RoleDTO> updateRole(RoleDTO roleDTO) {
        Role role = getEditableRole(roleDTO.getId());
        String roleName = normalizeRole(roleDTO.getRole());

        if (!roleName.equals(role.getRole()) && roleRepository.existsByRole(roleName)) {
            throw new ConflictException("Vai trò đã tồn tại");
        }

        role.setRole(roleName);
        Role savedRole = roleRepository.saveAndFlush(role);
        RoleDTO result = modelMapper.map(savedRole, RoleDTO.class);
        log.info("Cập nhật vai trò thành công, roleId={}", savedRole.getId());

        return Response.<RoleDTO>builder()
                .statusCode(HttpStatus.OK.value())
                .message("Cập nhật vai trò thành công")
                .data(result)
                .build();
    }

    @Override
    @Transactional
    public Response<Void> deleteRole(Long id) {
        Role role = getEditableRole(id);

        // Kiểm tra cả các tài khoản đã bị vô hiệu hóa, không tự gỡ liên kết.
        if (userRepository.existsByRoles_Id(id)) {
            throw new ConflictException("Vai trò đang được sử dụng");
        }

        roleRepository.delete(role);
        roleRepository.flush();
        log.info("Xóa vai trò thành công, roleId={}", id);

        return Response.<Void>builder()
                .statusCode(HttpStatus.OK.value())
                .message("Xóa vai trò thành công")
                .build();
    }

    private Role getEditableRole(Long id) {
        if (id == null || id <= 0) {
            throw new BadRequestException("ID vai trò không hợp lệ");
        }

        Role role = roleRepository.findForUpdateById(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy vai trò"));

        if ("USER".equals(role.getRole()) || "ADMIN".equals(role.getRole())) {
            throw new ConflictException("Không được sửa hoặc xóa vai trò mặc định");
        }
        return role;
    }

    private String normalizeRole(String name) {
        if (name == null || name.isBlank()) {
            throw new BadRequestException("Tên vai trò không được để trống");
        }

        String normalizedName = name.strip().toUpperCase(Locale.ROOT);
        if (normalizedName.length() > 255) {
            throw new BadRequestException("Tên vai trò không được vượt quá 255 ký tự");
        }
        return normalizedName;
    }
}
