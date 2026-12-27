package com.warehouse.inventory.dto;

import jakarta.validation.constraints.NotNull;

public class WarehouseViewPermissionRequest {

    @NotNull(message = "Storekeeper userId is required")
    private Long userId;

    @NotNull(message = "Warehouse ID is required")
    private Long warehouseId;

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public Long getWarehouseId() {
        return warehouseId;
    }

    public void setWarehouseId(Long warehouseId) {
        this.warehouseId = warehouseId;
    }
}
