package com.warehouse.inventory.dto;

import com.warehouse.inventory.entity.Role;
import java.util.List;

public class WarehouseAccessContextResponse {
    private Role role;
    private WarehouseAccessDto assignedWarehouse;
    private List<WarehouseAccessDto> viewOnlyWarehouses;
    private List<WarehouseAccessDto> accessibleWarehouses;

    public Role getRole() {
        return role;
    }

    public void setRole(Role role) {
        this.role = role;
    }

    public WarehouseAccessDto getAssignedWarehouse() {
        return assignedWarehouse;
    }

    public void setAssignedWarehouse(WarehouseAccessDto assignedWarehouse) {
        this.assignedWarehouse = assignedWarehouse;
    }

    public List<WarehouseAccessDto> getViewOnlyWarehouses() {
        return viewOnlyWarehouses;
    }

    public void setViewOnlyWarehouses(List<WarehouseAccessDto> viewOnlyWarehouses) {
        this.viewOnlyWarehouses = viewOnlyWarehouses;
    }

    public List<WarehouseAccessDto> getAccessibleWarehouses() {
        return accessibleWarehouses;
    }

    public void setAccessibleWarehouses(List<WarehouseAccessDto> accessibleWarehouses) {
        this.accessibleWarehouses = accessibleWarehouses;
    }
}
