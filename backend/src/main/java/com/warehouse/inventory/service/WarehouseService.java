package com.warehouse.inventory.service;

import com.warehouse.inventory.dto.WarehouseDto;
import com.warehouse.inventory.entity.Role;
import com.warehouse.inventory.entity.User;
import com.warehouse.inventory.entity.Warehouse;
import com.warehouse.inventory.exception.DuplicateResourceException;
import com.warehouse.inventory.exception.ReferentialIntegrityException;
import com.warehouse.inventory.exception.ResourceNotFoundException;
import com.warehouse.inventory.repository.StockAggregationProjection;
import com.warehouse.inventory.repository.StockIssueRepository;
import com.warehouse.inventory.repository.StockMovementRepository;
import com.warehouse.inventory.repository.StockReceiptRepository;
import com.warehouse.inventory.repository.UserRepository;
import com.warehouse.inventory.repository.WarehouseRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class WarehouseService {

    private final WarehouseRepository warehouseRepository;
    private final StockMovementRepository stockMovementRepository;
    private final StockReceiptRepository stockReceiptRepository;
    private final StockIssueRepository stockIssueRepository;
    private final UserRepository userRepository;
    private final WarehouseAccessService warehouseAccessService;

    public WarehouseService(
            WarehouseRepository warehouseRepository,
            StockMovementRepository stockMovementRepository,
            StockReceiptRepository stockReceiptRepository,
            StockIssueRepository stockIssueRepository,
            UserRepository userRepository,
            WarehouseAccessService warehouseAccessService
    ) {
        this.warehouseRepository = warehouseRepository;
        this.stockMovementRepository = stockMovementRepository;
        this.stockReceiptRepository = stockReceiptRepository;
        this.stockIssueRepository = stockIssueRepository;
        this.userRepository = userRepository;
        this.warehouseAccessService = warehouseAccessService;
    }

    @Transactional(readOnly = true)
    public List<WarehouseDto> getAll() {
        User currentUser = warehouseAccessService.getCurrentUser();
        Set<Long> authorizedIds = warehouseAccessService.getAuthorizedViewWarehouseIds(currentUser);
        Long assignedId = currentUser.getAssignedWarehouse() != null
                ? currentUser.getAssignedWarehouse().getWarehouseId()
                : null;
        Map<Long, Long> stockByWarehouse = computeStockByWarehouse();

        return warehouseRepository.findAllByOrderByWarehouseNameAsc().stream()
                .filter(w -> authorizedIds == null || authorizedIds.contains(w.getWarehouseId()))
                .map(w -> {
                    String accessType = (currentUser.getRole() == Role.ADMIN || w.getWarehouseId().equals(assignedId))
                            ? "MANAGE"
                            : "VIEW_ONLY";
                    return toDto(w, stockByWarehouse.getOrDefault(w.getWarehouseId(), 0L), accessType);
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public WarehouseDto getById(Long id) {
        Warehouse warehouse = findEntity(id);
        warehouseAccessService.assertCanViewWarehouse(id);
        User currentUser = warehouseAccessService.getCurrentUser();
        boolean canManage = warehouseAccessService.canManageWarehouse(currentUser.getUserId(), id);
        long units = computeStockByWarehouse().getOrDefault(id, 0L);
        return toDto(warehouse, units, canManage ? "MANAGE" : "VIEW_ONLY");
    }

    @Transactional
    public WarehouseDto create(WarehouseDto dto) {
        String name = dto.getWarehouseName().trim();
        if (warehouseRepository.existsByWarehouseNameIgnoreCase(name)) {
            throw new DuplicateResourceException("Warehouse '" + name + "' already exists.");
        }
        Warehouse warehouse = new Warehouse();
        warehouse.setWarehouseName(name);
        warehouse.setLocation(dto.getLocation().trim());
        warehouse.setCapacity(dto.getCapacity());
        return toDto(warehouseRepository.save(warehouse), 0L, "MANAGE");
    }

    @Transactional
    public WarehouseDto update(Long id, WarehouseDto dto) {
        Warehouse warehouse = findEntity(id);
        String name = dto.getWarehouseName().trim();
        if (warehouseRepository.existsByWarehouseNameIgnoreCaseAndWarehouseIdNot(name, id)) {
            throw new DuplicateResourceException("Warehouse '" + name + "' already exists.");
        }
        warehouse.setWarehouseName(name);
        warehouse.setLocation(dto.getLocation().trim());
        warehouse.setCapacity(dto.getCapacity());
        long units = computeStockByWarehouse().getOrDefault(id, 0L);
        return toDto(warehouseRepository.save(warehouse), units, "MANAGE");
    }

    @Transactional
    public void delete(Long id) {
        Warehouse warehouse = findEntity(id);
        if (userRepository.existsByAssignedWarehouseWarehouseId(id)) {
            throw new ReferentialIntegrityException("Cannot delete warehouse '" + warehouse.getWarehouseName() + "' because it is assigned to existing storekeepers.");
        }
        if (stockReceiptRepository.existsByWarehouseWarehouseId(id)
                || stockIssueRepository.existsByWarehouseWarehouseId(id)
                || stockMovementRepository.existsByWarehouseWarehouseId(id)) {
            throw new ReferentialIntegrityException("Cannot delete warehouse '" + warehouse.getWarehouseName() + "' because it has existing stock movements or transactions.");
        }
        warehouseRepository.delete(warehouse);
    }

    private Warehouse findEntity(Long id) {
        return warehouseRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Warehouse not found with id: " + id));
    }

    private Map<Long, Long> computeStockByWarehouse() {
        Map<Long, Long> totals = new HashMap<>();
        for (StockAggregationProjection row : stockMovementRepository.aggregateStockByItemAndWarehouse()) {
            long available = row.getTotalReceipts() - row.getTotalIssues();
            totals.merge(row.getWarehouseId(), available, Long::sum);
        }
        return totals;
    }

    private WarehouseDto toDto(Warehouse warehouse, long currentUnits, String accessType) {
        WarehouseDto dto = new WarehouseDto();
        dto.setWarehouseId(warehouse.getWarehouseId());
        dto.setWarehouseName(warehouse.getWarehouseName());
        dto.setLocation(warehouse.getLocation());
        dto.setCapacity(warehouse.getCapacity());
        dto.setCurrentStockUnits(currentUnits);
        dto.setAccessType(accessType);
        return dto;
    }
}
