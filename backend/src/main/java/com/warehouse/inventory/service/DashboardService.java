package com.warehouse.inventory.service;

import com.warehouse.inventory.dto.DashboardSummaryResponse;
import com.warehouse.inventory.dto.LowStockReportResponse;
import com.warehouse.inventory.dto.StockIssueResponse;
import com.warehouse.inventory.dto.StockLevelResponse;
import com.warehouse.inventory.dto.StockMovementResponse;
import com.warehouse.inventory.dto.StockReceiptResponse;
import com.warehouse.inventory.entity.Item;
import com.warehouse.inventory.entity.Role;
import com.warehouse.inventory.entity.User;
import com.warehouse.inventory.repository.ItemRepository;
import com.warehouse.inventory.repository.StockIssueRepository;
import com.warehouse.inventory.repository.StockMovementRepository;
import com.warehouse.inventory.repository.StockReceiptRepository;
import com.warehouse.inventory.repository.SupplierRepository;
import com.warehouse.inventory.repository.WarehouseRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class DashboardService {

    private final ItemRepository itemRepository;
    private final WarehouseRepository warehouseRepository;
    private final SupplierRepository supplierRepository;
    private final StockMovementRepository stockMovementRepository;
    private final StockReceiptRepository stockReceiptRepository;
    private final StockIssueRepository stockIssueRepository;
    private final StockCalculationService stockCalculationService;
    private final StockMovementService stockMovementService;
    private final StockReceiptService stockReceiptService;
    private final StockIssueService stockIssueService;
    private final WarehouseAccessService warehouseAccessService;

    public DashboardService(
            ItemRepository itemRepository,
            WarehouseRepository warehouseRepository,
            SupplierRepository supplierRepository,
            StockMovementRepository stockMovementRepository,
            StockReceiptRepository stockReceiptRepository,
            StockIssueRepository stockIssueRepository,
            StockCalculationService stockCalculationService,
            StockMovementService stockMovementService,
            StockReceiptService stockReceiptService,
            StockIssueService stockIssueService,
            WarehouseAccessService warehouseAccessService
    ) {
        this.itemRepository = itemRepository;
        this.warehouseRepository = warehouseRepository;
        this.supplierRepository = supplierRepository;
        this.stockMovementRepository = stockMovementRepository;
        this.stockReceiptRepository = stockReceiptRepository;
        this.stockIssueRepository = stockIssueRepository;
        this.stockCalculationService = stockCalculationService;
        this.stockMovementService = stockMovementService;
        this.stockReceiptService = stockReceiptService;
        this.stockIssueService = stockIssueService;
        this.warehouseAccessService = warehouseAccessService;
    }

    @Transactional(readOnly = true)
    public DashboardSummaryResponse getSummary() {
        return getSummary(null);
    }

    @Transactional(readOnly = true)
    public DashboardSummaryResponse getSummary(Long warehouseId) {
        User currentUser = warehouseAccessService.getCurrentUser();
        Long effectiveWarehouseId = resolveDashboardWarehouseId(warehouseId, currentUser);
        Set<Long> authorizedWarehouseIds = warehouseAccessService.getAuthorizedViewWarehouseIds(currentUser);

        List<Item> allItems = itemRepository.findAll();
        List<StockLevelResponse> stockLevels = stockCalculationService.getStockLevels(null, effectiveWarehouseId, null);
        List<LowStockReportResponse> lowStockItems = stockCalculationService.getLowStockItems(effectiveWarehouseId, null, null);

        long totalStockUnits = 0L;
        BigDecimal totalStockValue = BigDecimal.ZERO;
        Map<Long, Long> itemTotals = new HashMap<>();

        for (StockLevelResponse level : stockLevels) {
            totalStockUnits += level.getAvailableStock();
            totalStockValue = totalStockValue.add(level.getStockValue());
            itemTotals.merge(level.getItemId(), level.getAvailableStock(), Long::sum);
        }

        long inStockCount = 0L;
        long lowBreakdownCount = 0L;
        long outOfStockCount = 0L;

        for (Item item : allItems) {
            long totalForItem = itemTotals.getOrDefault(item.getItemId(), 0L);
            if (totalForItem <= 0) {
                outOfStockCount++;
            } else if (totalForItem < item.getReorderLevel()) {
                lowBreakdownCount++;
            } else {
                inStockCount++;
            }
        }

        long totalWarehouses = authorizedWarehouseIds != null
                ? authorizedWarehouseIds.size()
                : warehouseRepository.count();

        long movementsCount;
        long receiptsCount;
        long issuesCount;
        if (effectiveWarehouseId != null) {
            movementsCount = stockMovementService.getMovements(null, effectiveWarehouseId, null, null, null, null).size();
            receiptsCount = stockReceiptService.getAll(effectiveWarehouseId).size();
            issuesCount = stockIssueService.getAll(effectiveWarehouseId).size();
        } else {
            movementsCount = stockMovementRepository.count();
            receiptsCount = stockReceiptRepository.count();
            issuesCount = stockIssueRepository.count();
        }

        DashboardSummaryResponse summary = new DashboardSummaryResponse();
        summary.setTotalItems(allItems.size());
        summary.setTotalWarehouses(totalWarehouses);
        summary.setTotalSuppliers(supplierRepository.count());
        summary.setTotalStockUnits(totalStockUnits);
        summary.setTotalStockValue(totalStockValue);
        summary.setLowStockCount(lowStockItems.size());
        summary.setRecentMovementsCount(movementsCount);
        summary.setRecentReceiptsCount(receiptsCount);
        summary.setRecentIssuesCount(issuesCount);
        summary.setInStockCount(inStockCount);
        summary.setLowStockBreakdownCount(lowBreakdownCount);
        summary.setOutOfStockCount(outOfStockCount);
        return summary;
    }

    @Transactional(readOnly = true)
    public List<StockMovementResponse> getRecentMovements(int limit) {
        return getRecentMovements(limit, null);
    }

    @Transactional(readOnly = true)
    public List<StockMovementResponse> getRecentMovements(int limit, Long warehouseId) {
        Long effectiveWarehouseId = resolveDashboardWarehouseId(warehouseId, warehouseAccessService.getCurrentUser());
        return stockMovementService.getRecentMovements(limit, effectiveWarehouseId);
    }

    @Transactional(readOnly = true)
    public List<LowStockReportResponse> getLowStockAlerts() {
        return getLowStockAlerts(null);
    }

    @Transactional(readOnly = true)
    public List<LowStockReportResponse> getLowStockAlerts(Long warehouseId) {
        Long effectiveWarehouseId = resolveDashboardWarehouseId(warehouseId, warehouseAccessService.getCurrentUser());
        return stockCalculationService.getLowStockItems(effectiveWarehouseId, null, null);
    }

    @Transactional(readOnly = true)
    public List<StockReceiptResponse> getRecentReceipts(int limit, Long warehouseId) {
        int safeLimit = Math.max(1, Math.min(limit, 50));
        Long effectiveWarehouseId = resolveDashboardWarehouseId(warehouseId, warehouseAccessService.getCurrentUser());
        return stockReceiptService.getAll(effectiveWarehouseId).stream().limit(safeLimit).toList();
    }

    @Transactional(readOnly = true)
    public List<StockIssueResponse> getRecentIssues(int limit, Long warehouseId) {
        int safeLimit = Math.max(1, Math.min(limit, 50));
        Long effectiveWarehouseId = resolveDashboardWarehouseId(warehouseId, warehouseAccessService.getCurrentUser());
        return stockIssueService.getAll(effectiveWarehouseId).stream().limit(safeLimit).toList();
    }

    private Long resolveDashboardWarehouseId(Long requestedWarehouseId, User currentUser) {
        if (requestedWarehouseId != null) {
            warehouseAccessService.assertCanViewWarehouse(requestedWarehouseId);
            return requestedWarehouseId;
        }
        if (currentUser != null && currentUser.getRole() == Role.STOREKEEPER) {
            var assigned = warehouseAccessService.getAssignedWarehouse(currentUser.getUserId());
            return assigned != null ? assigned.getWarehouseId() : null;
        }
        return null;
    }
}
