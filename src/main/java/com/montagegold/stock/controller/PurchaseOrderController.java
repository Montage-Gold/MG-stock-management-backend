package com.montagegold.stock.controller;

import com.montagegold.stock.dto.po.PurchaseOrderLite;
import com.montagegold.stock.dto.po.PurchaseOrderRequest;
import com.montagegold.stock.dto.po.PurchaseOrderResponse;
import com.montagegold.stock.dto.po.ReceptionRequest;
import com.montagegold.stock.dto.po.StatusReasonRequest;
import com.montagegold.stock.enums.PurchaseOrderStatus;
import com.montagegold.stock.service.ExcelService;
import com.montagegold.stock.service.PurchaseOrderService;
import com.montagegold.stock.specification.PurchaseOrderSpecifications;
import com.montagegold.stock.util.PageableFactory;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.time.LocalDate;
import java.util.List;

/**
 * Bons de commande (CDC 3.7) : ADMIN et MANAGEMENT ; approbation et rejet
 * réservés à l'ADMIN.
 */
@RestController
@RequestMapping("/api/purchase-orders")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN') or hasRole('MANAGEMENT')")
public class PurchaseOrderController {

    private final PurchaseOrderService purchaseOrderService;
    private final ExcelService excelService;

    /** Liste filtrée (recherche, statut, fournisseur, permit, période), du plus récent au plus ancien. */
    @GetMapping
    public ResponseEntity<Page<PurchaseOrderResponse>> findAll(
            @RequestParam(defaultValue = "") String search,
            @RequestParam(required = false) PurchaseOrderStatus status,
            @RequestParam(required = false) Long supplierId,
            @RequestParam(required = false) Long permitId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        var pageable = PageableFactory.of(page, size, "number", Sort.Direction.DESC);
        var filter = new PurchaseOrderSpecifications.Filter(search, status, supplierId, permitId, from, to);
        return ResponseEntity.ok(purchaseOrderService.findAll(filter, pageable));
    }

    /** Liste légère (filtres PO de l'historique et du reporting). */
    @GetMapping("/lite")
    public ResponseEntity<List<PurchaseOrderLite>> lite() {
        return ResponseEntity.ok(purchaseOrderService.findLite());
    }

    @GetMapping("/{id}")
    public ResponseEntity<PurchaseOrderResponse> findById(@PathVariable Long id) {
        return ResponseEntity.ok(purchaseOrderService.findById(id));
    }

    @PostMapping
    public ResponseEntity<PurchaseOrderResponse> create(@Valid @RequestBody PurchaseOrderRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(purchaseOrderService.create(request));
    }

    @PutMapping("/{id}")
    public ResponseEntity<PurchaseOrderResponse> update(@PathVariable Long id,
                                                        @Valid @RequestBody PurchaseOrderRequest request) {
        return ResponseEntity.ok(purchaseOrderService.update(id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        purchaseOrderService.delete(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/submit")
    public ResponseEntity<PurchaseOrderResponse> submit(@PathVariable Long id) {
        return ResponseEntity.ok(purchaseOrderService.submit(id));
    }

    @PostMapping("/{id}/approve")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<PurchaseOrderResponse> approve(@PathVariable Long id) {
        return ResponseEntity.ok(purchaseOrderService.approve(id));
    }

    @PostMapping("/{id}/reject")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<PurchaseOrderResponse> reject(@PathVariable Long id,
                                                        @Valid @RequestBody StatusReasonRequest request) {
        return ResponseEntity.ok(purchaseOrderService.reject(id, request.getReason()));
    }

    @PostMapping("/{id}/send")
    public ResponseEntity<PurchaseOrderResponse> send(@PathVariable Long id) {
        return ResponseEntity.ok(purchaseOrderService.markSent(id));
    }

    @PostMapping("/{id}/receive")
    public ResponseEntity<PurchaseOrderResponse> receive(@PathVariable Long id,
                                                         @Valid @RequestBody ReceptionRequest request) {
        return ResponseEntity.ok(purchaseOrderService.receive(id, request));
    }

    @PostMapping("/{id}/close")
    public ResponseEntity<PurchaseOrderResponse> close(@PathVariable Long id,
                                                       @Valid @RequestBody(required = false) StatusReasonRequest request) {
        return ResponseEntity.ok(purchaseOrderService.close(id, request != null ? request.getReason() : null));
    }

    @PostMapping("/{id}/cancel")
    public ResponseEntity<PurchaseOrderResponse> cancel(@PathVariable Long id,
                                                        @Valid @RequestBody StatusReasonRequest request) {
        return ResponseEntity.ok(purchaseOrderService.cancel(id, request.getReason()));
    }

    /** Export Excel du PO (envoi au fournisseur), à partir de l'approbation. */
    @GetMapping("/{id}/export")
    public void export(@PathVariable Long id, HttpServletResponse response) throws IOException {
        excelService.exportPurchaseOrder(purchaseOrderService.getForExport(id), response);
    }
}
