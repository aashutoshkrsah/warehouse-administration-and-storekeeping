package com.warehouse.inventory.dto;

import com.warehouse.inventory.entity.Role;
import java.time.LocalDateTime;
import java.util.List;

public class UserResponse {
    private Long userId;
    private String fullName;
    private String username;
    private String email;
    private Role role;
    private Long assignedWarehouseId;
    private String assignedWarehouseName;
    private List<WarehouseAccessDto> viewOnlyWarehouses;
    private boolean active;
    private LocalDateTime createdAt;

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public Role getRole() {
        return role;
    }

    public void setRole(Role role) {
        this.role = role;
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

    public List<WarehouseAccessDto> getViewOnlyWarehouses() {
        return viewOnlyWarehouses;
    }

    public void setViewOnlyWarehouses(List<WarehouseAccessDto> viewOnlyWarehouses) {
        this.viewOnlyWarehouses = viewOnlyWarehouses;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
