package com.montagegold.stock.controller;

import com.montagegold.stock.dto.ImportReport;
import com.montagegold.stock.dto.PermitRequest;
import com.montagegold.stock.dto.PermitResponse;
import com.montagegold.stock.service.ExcelService;
import com.montagegold.stock.service.PermitService;
import com.montagegold.stock.util.PageableFactory;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.Set;

/** Permits : lecture pour tous, écriture et import ADMIN (CDC 5). */
@RestController
@RequestMapping("/api/permits")
@RequiredArgsConstructor
public class PermitController {

    private final PermitService permitService;
    private final ExcelService excelService;

    @GetMapping
    public ResponseEntity<Page<PermitResponse>> findAll(
            @RequestParam(defaultValue = "") String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "code") String sortBy,
            @RequestParam(defaultValue = "asc") String sortDir) {
        return ResponseEntity.ok(permitService.findAll(search,
                PageableFactory.of(page, size, sortBy, sortDir, "code", Set.of("code", "label", "createdDate"))));
    }

    /** Liste simple pour les listes déroulantes. */
    @GetMapping("/list")
    public ResponseEntity<List<PermitResponse>> findList(@RequestParam(defaultValue = "true") boolean activeOnly) {
        return ResponseEntity.ok(permitService.findList(activeOnly));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<PermitResponse> create(@Valid @RequestBody PermitRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(permitService.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<PermitResponse> update(@PathVariable Long id, @Valid @RequestBody PermitRequest request) {
        return ResponseEntity.ok(permitService.update(id, request));
    }

    @PatchMapping("/{id}/toggle-active")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<PermitResponse> toggleActive(@PathVariable Long id) {
        return ResponseEntity.ok(permitService.toggleActive(id));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        permitService.delete(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/import")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ImportReport> importExcel(@RequestParam("file") MultipartFile file) throws IOException {
        return ResponseEntity.ok(permitService.importPermits(excelService.parsePermitImport(file)));
    }

    @GetMapping("/export/template")
    @PreAuthorize("hasRole('ADMIN')")
    public void exportTemplate(HttpServletResponse response) throws IOException {
        excelService.exportPermitTemplate(response);
    }
}
