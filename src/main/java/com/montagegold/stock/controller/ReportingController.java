package com.montagegold.stock.controller;

import com.montagegold.stock.dto.ReportSummary;
import com.montagegold.stock.enums.MovementType;
import com.montagegold.stock.service.ExcelService;
import com.montagegold.stock.service.ReportService;
import com.montagegold.stock.specification.MovementSpecifications.MovementFilter;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.time.LocalDate;
import java.util.List;

/**
 * Reporting (CDC 3.6), ADMIN et MANAGEMENT. Filtres : période, un ou plusieurs
 * permits, un ou plusieurs PO, produit, catégorie, lieu, type. La liste détaillée des mouvements
 * se lit via GET /api/movements avec les mêmes paramètres (mêmes totaux).
 */
@RestController
@RequestMapping("/api/reporting")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN') or hasRole('MANAGEMENT')")
public class ReportingController {

    private final ReportService reportService;
    private final ExcelService excelService;

    @GetMapping("/summary")
    public ResponseEntity<ReportSummary> summary(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) List<Long> permitId,
            @RequestParam(required = false) List<Long> purchaseOrderId,
            @RequestParam(required = false) Long productId,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) Long storageLocationId,
            @RequestParam(required = false) MovementType type) {
        return ResponseEntity.ok(reportService.summary(
                filter(from, to, permitId, purchaseOrderId, productId, categoryId, storageLocationId, type)));
    }

    /** Export Excel du rapport filtré : mouvements, totaux et synthèses. */
    @GetMapping("/export")
    public void export(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) List<Long> permitId,
            @RequestParam(required = false) List<Long> purchaseOrderId,
            @RequestParam(required = false) Long productId,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) Long storageLocationId,
            @RequestParam(required = false) MovementType type,
            HttpServletResponse response) throws IOException {
        MovementFilter filter = filter(from, to, permitId, purchaseOrderId, productId, categoryId, storageLocationId, type);
        var movements = reportService.movements(filter);
        excelService.exportReport(movements, ReportService.summarize(movements), from, to, response);
    }

    private static MovementFilter filter(LocalDate from, LocalDate to, List<Long> permitIds,
                                         List<Long> purchaseOrderIds, Long productId,
                                         Long categoryId, Long storageLocationId, MovementType type) {
        return new MovementFilter(productId, type, storageLocationId, permitIds, purchaseOrderIds, categoryId,
                null, from, to);
    }
}
