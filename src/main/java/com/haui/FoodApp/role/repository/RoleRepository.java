package com.haui.FoodApp.role.repository;

import com.haui.FoodApp.role.entity.Role;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.util.Optional;

public interface RoleRepository extends JpaRepository<Role, Long> {

    Optional<Role> findByRole(String role);

    boolean existsByRole(String role);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Role> findForUpdateByRole(String role);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Role> findForUpdateById(Long id);
}
