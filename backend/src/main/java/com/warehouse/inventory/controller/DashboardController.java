package com.warehouse.inventory.controller;

import com.warehouse.inventory.dto.DashboardSummaryResponse;
import com.warehouse.inventory.dto.LowStockReportResponse;
import com.warehouse.inventory.dto.StockIssueResponse;
import com.warehouse.inventory.dto.StockMovementResponse;
import com.warehouse.inventory.dto.StockReceiptResponse;
import com.warehouse.inventory.service.DashboardService;
import com.warehouse.inventory.service.StockIssueService;
import com.warehouse.inventory.service.StockReceiptService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final DashboardService dashboardService;
    private final StockReceiptService stockReceiptService;
    private final StockIssueService stockIssueService;

    public DashboardController(
            DashboardService dashboardService,
            StockReceiptService stockReceiptService,
            StockIssueService stockIssueService
    ) {
        this.dashboardService = dashboardService;
        this.stockReceiptService = stockReceiptService;
        this.stockIssueService = stockIssueService;
    }

    @GetMapping("/summary")
    public ResponseEntity<DashboardSummaryResponse> getSummary(
            @RequestParam(required = false) Long warehouseId
    ) {
        return ResponseEntity.ok(dashboardService.getSummary(warehouseId));
    }

    @GetMapping("/recent-movements")
    public ResponseEntity<List<StockMovementResponse>> getRecentMovements(
            @RequestParam(defaultValue = "10") int limit,
            @RequestParam(required = false) Long warehouseId
    ) {
        return ResponseEntity.ok(dashboardService.getRecentMovements(limit, warehouseId));
    }

    @GetMapping("/low-stock")
    public ResponseEntity<List<LowStockReportResponse>> getLowStock(
            @RequestParam(required = false) Long warehouseId
    ) {
        return ResponseEntity.ok(dashboardService.getLowStockAlerts(warehouseId));
    }

    @GetMapping("/recent-receipts")
    public ResponseEntity<List<StockReceiptResponse>> getRecentReceipts(
            @RequestParam(defaultValue = "5") int limit,
            @RequestParam(required = false) Long warehouseId
    ) {
        return ResponseEntity.ok(dashboardService.getRecentReceipts(limit, warehouseId));
    }

    @GetMapping("/recent-issues")
    public ResponseEntity<List<StockIssueResponse>> getRecentIssues(
            @RequestParam(defaultValue = "5") int limit,
            @RequestParam(required = false) Long warehouseId
    ) {
        return ResponseEntity.ok(dashboardService.getRecentIssues(limit, warehouseId));
    }
}
