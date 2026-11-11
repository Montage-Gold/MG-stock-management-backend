package com.montagegold.stock.controller;

import com.montagegold.stock.dto.CancelMovementRequest;
import com.montagegold.stock.dto.StockMovementRequest;
import com.montagegold.stock.dto.StockMovementResponse;
import com.montagegold.stock.dto.UserLiteResponse;
import com.montagegold.stock.enums.MovementType;
import com.montagegold.stock.service.ExcelService;
import com.montagegold.stock.service.StockMovementService;
import com.montagegold.stock.specification.MovementSpecifications.MovementFilter;
import com.montagegold.stock.util.PageableFactory;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/movements")
@RequiredArgsConstructor
public class StockMovementController {

    private final StockMovementService stockMovementService;
    private final ExcelService excelService;

    /** Historique filtré (produit, type, lieu, permit, utilisateur, période), du plus récent au plus ancien. */
    @GetMapping
    public ResponseEntity<Page<StockMovementResponse>> findAll(
            @RequestParam(required = false) Long productId,
            @RequestParam(required = false) MovementType type,
            @RequestParam(required = false) Long storageLocationId,
            @RequestParam(required = false) List<Long> permitId,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) List<Long> purchaseOrderId,
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        Pageable safe = PageableFactory.of(page, size, "movementDate", Sort.Direction.DESC);
        Pageable pageable = PageRequest.of(safe.getPageNumber(), safe.getPageSize(),
                Sort.by(Sort.Direction.DESC, "movementDate", "id"));
        MovementFilter filter = new MovementFilter(productId, type, storageLocationId, permitId, purchaseOrderId,
                categoryId, userId,
                from, to);
        return ResponseEntity.ok(stockMovementService.findAll(filter, pageable));
    }

    /** Auteurs de mouvements pour le filtre « utilisateur » (accessible au MANAGEMENT, contrairement à /users). */
    @GetMapping("/authors")
    public ResponseEntity<List<UserLiteResponse>> authors() {
        return ResponseEntity.ok(stockMovementService.findAuthors());
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN') or hasRole('MANAGEMENT')")
    public ResponseEntity<StockMovementResponse> record(@Valid @RequestBody StockMovementRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(stockMovementService.record(request));
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasRole('ADMIN') or hasRole('MANAGEMENT')")
    public ResponseEntity<StockMovementResponse> cancel(
            @PathVariable Long id,
            @Valid @RequestBody(required = false) CancelMovementRequest request) {
        String reason = request != null ? request.getReason() : null;
        return ResponseEntity.ok(stockMovementService.cancel(id, reason));
    }

    @GetMapping("/export")
    @PreAuthorize("hasRole('ADMIN') or hasRole('MANAGEMENT')")
    public void exportExcel(
            @RequestParam(required = false) Long productId,
            @RequestParam(required = false) MovementType type,
            @RequestParam(required = false) Long storageLocationId,
            @RequestParam(required = false) List<Long> permitId,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) List<Long> purchaseOrderId,
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            HttpServletResponse response) throws IOException {

        MovementFilter filter = new MovementFilter(productId, type, storageLocationId, permitId, purchaseOrderId,
                categoryId, userId,
                from, to);
        excelService.exportMovements(stockMovementService.findAllForExport(filter), response);
    }
}
