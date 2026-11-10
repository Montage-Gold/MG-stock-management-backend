package com.montagegold.stock.controller;

import com.montagegold.stock.dto.StorageLocationRequest;
import com.montagegold.stock.dto.StorageLocationResponse;
import com.montagegold.stock.service.StorageLocationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Lieux de stockage : lecture pour tous, écriture ADMIN (CDC 5). */
@RestController
@RequestMapping("/api/storage-locations")
@RequiredArgsConstructor
public class StorageLocationController {

    private final StorageLocationService storageLocationService;

    @GetMapping
    public ResponseEntity<List<StorageLocationResponse>> findAll(
            @RequestParam(defaultValue = "false") boolean activeOnly) {
        return ResponseEntity.ok(storageLocationService.findAll(activeOnly));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<StorageLocationResponse> create(@Valid @RequestBody StorageLocationRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(storageLocationService.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<StorageLocationResponse> update(@PathVariable Long id,
                                                          @Valid @RequestBody StorageLocationRequest request) {
        return ResponseEntity.ok(storageLocationService.update(id, request));
    }

    @PatchMapping("/{id}/toggle-active")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<StorageLocationResponse> toggleActive(@PathVariable Long id) {
        return ResponseEntity.ok(storageLocationService.toggleActive(id));
    }
}
