package com.warehouse.inventory.controller;

import com.warehouse.inventory.dto.WarehouseAccessContextResponse;
import com.warehouse.inventory.dto.WarehouseDto;
import com.warehouse.inventory.service.WarehouseAccessService;
import com.warehouse.inventory.service.WarehouseService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/warehouses")
public class WarehouseController {

    private final WarehouseService warehouseService;
    private final WarehouseAccessService warehouseAccessService;

    public WarehouseController(WarehouseService warehouseService, WarehouseAccessService warehouseAccessService) {
        this.warehouseService = warehouseService;
        this.warehouseAccessService = warehouseAccessService;
    }

    @GetMapping("/my-access")
    public ResponseEntity<WarehouseAccessContextResponse> getMyWarehouseAccess() {
        return ResponseEntity.ok(warehouseAccessService.getAccessContextForCurrentUser());
    }

    @GetMapping
    public ResponseEntity<List<WarehouseDto>> getAll() {
        return ResponseEntity.ok(warehouseService.getAll());
    }

    @GetMapping("/{id}")
    public ResponseEntity<WarehouseDto> getById(@PathVariable Long id) {
        return ResponseEntity.ok(warehouseService.getById(id));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<WarehouseDto> create(@Valid @RequestBody WarehouseDto dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(warehouseService.create(dto));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<WarehouseDto> update(@PathVariable Long id, @Valid @RequestBody WarehouseDto dto) {
        return ResponseEntity.ok(warehouseService.update(id, dto));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        warehouseService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
