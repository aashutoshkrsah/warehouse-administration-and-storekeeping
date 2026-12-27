package com.warehouse.inventory.repository;

import com.warehouse.inventory.entity.WarehouseViewPermission;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface WarehouseViewPermissionRepository extends JpaRepository<WarehouseViewPermission, Long> {

    boolean existsByUserUserIdAndWarehouseWarehouseId(Long userId, Long warehouseId);

    Optional<WarehouseViewPermission> findByUserUserIdAndWarehouseWarehouseId(Long userId, Long warehouseId);

    @Query("""
        SELECT p FROM WarehouseViewPermission p
        JOIN FETCH p.user u
        LEFT JOIN FETCH u.assignedWarehouse
        JOIN FETCH p.warehouse w
        LEFT JOIN FETCH p.grantedBy
        ORDER BY u.username ASC, w.warehouseName ASC
    """)
    List<WarehouseViewPermission> findAllWithDetails();

    @Query("""
        SELECT p FROM WarehouseViewPermission p
        JOIN FETCH p.user u
        LEFT JOIN FETCH u.assignedWarehouse
        JOIN FETCH p.warehouse w
        LEFT JOIN FETCH p.grantedBy
        WHERE u.userId = :userId
        ORDER BY w.warehouseName ASC
    """)
    List<WarehouseViewPermission> findByUserIdWithDetails(@Param("userId") Long userId);

    @Modifying
    @Query("DELETE FROM WarehouseViewPermission p WHERE p.user.userId = :userId AND p.warehouse.warehouseId = :warehouseId")
    void deleteByUserIdAndWarehouseId(@Param("userId") Long userId, @Param("warehouseId") Long warehouseId);

    @Modifying
    @Query("DELETE FROM WarehouseViewPermission p WHERE p.user.userId = :userId")
    void deleteAllByUserId(@Param("userId") Long userId);
}
