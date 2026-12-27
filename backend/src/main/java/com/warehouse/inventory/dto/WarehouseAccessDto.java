package com.warehouse.inventory.dto;

public class WarehouseAccessDto {
    private Long warehouseId;
    private String warehouseName;
    private String location;
    private Integer capacity;
    private String accessType; // MANAGE or VIEW_ONLY

    public WarehouseAccessDto() {
    }

    public WarehouseAccessDto(Long warehouseId, String warehouseName, String location, Integer capacity, String accessType) {
        this.warehouseId = warehouseId;
        this.warehouseName = warehouseName;
        this.location = location;
        this.capacity = capacity;
        this.accessType = accessType;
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

    public String getLocation() {
        return location;
    }

    public void setLocation(String location) {
        this.location = location;
    }

    public Integer getCapacity() {
        return capacity;
    }

    public void setCapacity(Integer capacity) {
        this.capacity = capacity;
    }

    public String getAccessType() {
        return accessType;
    }

    public void setAccessType(String accessType) {
        this.accessType = accessType;
    }
}
