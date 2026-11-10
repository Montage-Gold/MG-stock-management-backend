package com.montagegold.stock.controller;

import com.montagegold.stock.dto.ImportReport;
import com.montagegold.stock.dto.ProductLiteResponse;
import com.montagegold.stock.dto.ProductRequest;
import com.montagegold.stock.dto.ProductResponse;
import com.montagegold.stock.service.CategoryService;
import com.montagegold.stock.service.ExcelService;
import com.montagegold.stock.service.ImportService;
import com.montagegold.stock.service.ProductService;
import com.montagegold.stock.service.StorageLocationService;
import com.montagegold.stock.util.PageableFactory;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping("/api/products")
@RequiredArgsConstructor
public class ProductController {

    private static final Set<String> SORTABLE = Set.of(
            "name", "reference", "averageUnitCost", "stockQuantity", "minThreshold", "createdDate");

    private final ProductService productService;
    private final ExcelService excelService;
    private final ImportService importService;
    private final CategoryService categoryService;
    private final StorageLocationService storageLocationService;

    /** Liste paginée : recherche, filtres catégorie / lieu / alerte, tri (liste blanche). */
    @GetMapping
    public ResponseEntity<Page<ProductResponse>> findAll(
            @RequestParam(defaultValue = "") String search,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) Long storageLocationId,
            @RequestParam(required = false) Boolean inAlert,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "name") String sortBy,
            @RequestParam(defaultValue = "asc") String sortDir) {

        Pageable pageable = PageableFactory.of(page, size, sortBy, sortDir, "name", SORTABLE);
        return ResponseEntity.ok(productService.findAll(search, categoryId, storageLocationId, inAlert, pageable));
    }

    /** Aperçu de la prochaine référence pour une catégorie (non réservée). */
    @GetMapping("/next-reference")
    public ResponseEntity<Map<String, String>> nextReference(@RequestParam Long categoryId) {
        return ResponseEntity.ok(Map.of("reference", productService.previewReference(categoryId)));
    }

    /** Recherche avec suggestions : référence, nom, description, catégorie. */
    @GetMapping("/suggest")
    public ResponseEntity<List<ProductLiteResponse>> suggest(@RequestParam(defaultValue = "") String q) {
        return ResponseEntity.ok(productService.suggest(q));
    }

    @GetMapping("/lite")
    public ResponseEntity<List<ProductLiteResponse>> findAllLite() {
        return ResponseEntity.ok(productService.findAllLite());
    }

    @GetMapping("/{id}")
    public ResponseEntity<ProductResponse> findById(@PathVariable Long id) {
        return ResponseEntity.ok(productService.findById(id));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN') or hasRole('MANAGEMENT')")
    public ResponseEntity<ProductResponse> create(@Valid @RequestBody ProductRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(productService.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN') or hasRole('MANAGEMENT')")
    public ResponseEntity<ProductResponse> update(@PathVariable Long id,
                                                  @Valid @RequestBody ProductRequest request) {
        return ResponseEntity.ok(productService.update(id, request));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        productService.delete(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/import")
    @PreAuthorize("hasRole('ADMIN') or hasRole('MANAGEMENT')")
    public ResponseEntity<ImportReport> importExcel(@RequestParam("file") MultipartFile file) throws IOException {
        return ResponseEntity.ok(importService.importProducts(excelService.parseProductImport(file)));
    }

    @GetMapping("/export/template")
    @PreAuthorize("hasRole('ADMIN') or hasRole('MANAGEMENT')")
    public void exportTemplate(HttpServletResponse response) throws IOException {
        excelService.exportProductTemplate(categoryService.findAllList(), storageLocationService.findAll(true),
                response);
    }

    /** Export Excel de la liste des produits (mêmes filtres que la liste). */
    @GetMapping("/export")
    @PreAuthorize("hasRole('ADMIN') or hasRole('MANAGEMENT')")
    public void export(
            @RequestParam(defaultValue = "") String search,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) Long storageLocationId,
            @RequestParam(required = false) Boolean inAlert,
            HttpServletResponse response) throws IOException {
        excelService.exportProducts(
                productService.findAllForExport(search, categoryId, storageLocationId, inAlert),
                storageLocationService.findAll(false), response);
    }
}
