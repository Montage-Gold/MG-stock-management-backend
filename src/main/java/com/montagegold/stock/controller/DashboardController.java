package com.montagegold.stock.controller;

import com.montagegold.stock.dto.DashboardStats;
import com.montagegold.stock.dto.RestockItem;
import com.montagegold.stock.service.DashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private final DashboardService dashboardService;

    @GetMapping("/stats")
    public ResponseEntity<DashboardStats> getStats() {
        return ResponseEntity.ok(dashboardService.getStats());
    }

    /**
     * Liste de réapprovisionnement : produits en alerte (stock <= seuil) triés par
     * criticité, avec le fournisseur habituel si disponible.
     */
    @GetMapping("/alerts")
    public ResponseEntity<List<RestockItem>> restockList() {
        return ResponseEntity.ok(dashboardService.getRestockList());
    }
}
