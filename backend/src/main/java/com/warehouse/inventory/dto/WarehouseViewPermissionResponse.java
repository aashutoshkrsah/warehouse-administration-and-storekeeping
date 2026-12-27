package com.warehouse.inventory.dto;

import java.time.LocalDateTime;

public class WarehouseViewPermissionResponse {
    private Long permissionId;
    private Long userId;
    private String username;
    private String userFullName;
    private Long assignedWarehouseId;
    private String assignedWarehouseName;
    private Long warehouseId;
    private String warehouseName;
    private String warehouseLocation;
    private String grantedByUsername;
    private LocalDateTime grantedAt;

    public Long getPermissionId() {
        return permissionId;
    }

    public void setPermissionId(Long permissionId) {
        this.permissionId = permissionId;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getUserFullName() {
        return userFullName;
    }

    public void setUserFullName(String userFullName) {
        this.userFullName = userFullName;
    }

    public Long getAssignedWarehouseId() {
        return assignedWarehouseId;
    }

    public void setAssignedWarehouseId(Long assignedWarehouseId) {
        this.assignedWarehouseId = assignedWarehouseId;
    }

    public String getAssignedWarehouseName() {
        return assignedWarehouseName;
    }

    public void setAssignedWarehouseName(String assignedWarehouseName) {
        this.assignedWarehouseName = assignedWarehouseName;
    }

    public Long getWarehouseId() {
        return warehouseId;
    }

    public void setWarehouseId(Long warehouseId) {
        this.warehouseId = warehouseId;
    }

    public String getWarehouseName() {
        return warehouseName;
    }

    public void setWarehouseName(String warehouseName) {
        this.warehouseName = warehouseName;
    }

    public String getWarehouseLocation() {
        return warehouseLocation;
    }

    public void setWarehouseLocation(String warehouseLocation) {
        this.warehouseLocation = warehouseLocation;
    }

    public String getGrantedByUsername() {
        return grantedByUsername;
    }

    public void setGrantedByUsername(String grantedByUsername) {
        this.grantedByUsername = grantedByUsername;
    }

    public LocalDateTime getGrantedAt() {
        return grantedAt;
    }

    public void setGrantedAt(LocalDateTime grantedAt) {
        this.grantedAt = grantedAt;
    }
}
