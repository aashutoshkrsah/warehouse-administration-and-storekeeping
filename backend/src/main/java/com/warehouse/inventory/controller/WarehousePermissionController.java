package com.warehouse.inventory.controller;

import com.warehouse.inventory.dto.WarehouseViewPermissionRequest;
import com.warehouse.inventory.dto.WarehouseViewPermissionResponse;
import com.warehouse.inventory.service.WarehouseAccessService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/warehouse-permissions")
@PreAuthorize("hasRole('ADMIN')")
public class WarehousePermissionController {

    private final WarehouseAccessService warehouseAccessService;

    public WarehousePermissionController(WarehouseAccessService warehouseAccessService) {
        this.warehouseAccessService = warehouseAccessService;
    }

    @GetMapping
    public ResponseEntity<List<WarehouseViewPermissionResponse>> getPermissions(
            @RequestParam(required = false) Long userId
    ) {
        return ResponseEntity.ok(warehouseAccessService.getPermissions(userId));
    }

    @PostMapping
    public ResponseEntity<WarehouseViewPermissionResponse> grantPermission(
            @Valid @RequestBody WarehouseViewPermissionRequest request,
            Authentication authentication
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(warehouseAccessService.grantViewPermission(
                        request.getUserId(),
                        request.getWarehouseId(),
                        authentication.getName()
                ));
    }

    @DeleteMapping("/{permissionId}")
    public ResponseEntity<Void> revokeById(@PathVariable Long permissionId) {
        warehouseAccessService.revokeViewPermissionById(permissionId);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping
    public ResponseEntity<Void> revokeByUserAndWarehouse(
            @RequestParam Long userId,
            @RequestParam Long warehouseId
    ) {
        warehouseAccessService.revokeViewPermission(userId, warehouseId);
        return ResponseEntity.noContent().build();
    }
}
