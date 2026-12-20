package com.haui.FoodApp.role.service;

import com.haui.FoodApp.response.Response;
import com.haui.FoodApp.role.dto.RoleDTO;

import java.util.List;

public interface RoleService {

    Response<List<RoleDTO>> getAllRoles();

    Response<RoleDTO> createRole(RoleDTO roleDTO);

    Response<RoleDTO> updateRole(RoleDTO roleDTO);

    Response<Void> deleteRole(Long id);
}
