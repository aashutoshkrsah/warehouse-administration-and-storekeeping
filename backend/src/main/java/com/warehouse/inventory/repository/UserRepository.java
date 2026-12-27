package com.warehouse.inventory.repository;

import com.warehouse.inventory.entity.Role;
import com.warehouse.inventory.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByUsernameIgnoreCase(String username);

    @Query("SELECT u FROM User u LEFT JOIN FETCH u.assignedWarehouse WHERE LOWER(u.username) = LOWER(:username)")
    Optional<User> findByUsernameIgnoreCaseWithWarehouse(@Param("username") String username);

    @Query("SELECT u FROM User u LEFT JOIN FETCH u.assignedWarehouse WHERE LOWER(u.username) = LOWER(:username) OR LOWER(u.email) = LOWER(:email)")
    Optional<User> findByUsernameIgnoreCaseOrEmailIgnoreCase(@Param("username") String username, @Param("email") String email);

    @Query("SELECT u FROM User u LEFT JOIN FETCH u.assignedWarehouse WHERE u.userId = :userId")
    Optional<User> findByIdWithWarehouse(@Param("userId") Long userId);

    @Query("SELECT u FROM User u LEFT JOIN FETCH u.assignedWarehouse ORDER BY u.userId ASC")
    List<User> findAllWithWarehouseOrderByUserIdAsc();

    boolean existsByUsernameIgnoreCase(String username);
    boolean existsByUsernameIgnoreCaseAndUserIdNot(String username, Long userId);
    boolean existsByEmailIgnoreCase(String email);
    boolean existsByEmailIgnoreCaseAndUserIdNot(String email, Long userId);
    boolean existsByAssignedWarehouseWarehouseId(Long warehouseId);
    long countByRoleAndActiveTrue(Role role);
    List<User> findAllByOrderByUserIdAsc();
}
