package com.montagegold.stock.service;

import com.montagegold.stock.dto.DashboardStats;
import com.montagegold.stock.dto.LocationQuantity;
import com.montagegold.stock.dto.RestockItem;
import com.montagegold.stock.entity.Product;
import com.montagegold.stock.enums.MovementType;
import com.montagegold.stock.repository.ProductRepository;
import com.montagegold.stock.repository.StockMovementRepository;
import com.montagegold.stock.util.Currency;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class DashboardService {

    private final ProductRepository productRepository;
    private final StockMovementRepository movementRepository;
    private final ProductService productService;

    public DashboardStats getStats() {
        LocalDateTime startOfMonth = LocalDateTime.now().withDayOfMonth(1).truncatedTo(ChronoUnit.DAYS);

        return DashboardStats.builder()
                .totalProducts(productRepository.count())
                .productsInAlert(productRepository.countProductsInAlert())
                .totalQuantity((int) productRepository.sumStockQuantity())
                // Valeur du stock = somme (quantité x PMP), affichée en MRU.
                .stockValue(Currency.toMru(productRepository.sumStockValue()))
                .monthlyEntries(movementRepository.countByTypeSince(MovementType.IN, startOfMonth))
                .monthlyExits(movementRepository.countByTypeSince(MovementType.OUT, startOfMonth))
                .build();
    }

    /**
     * Liste de réapprovisionnement (CDC 3.5) : produits en alerte, du plus critique
     * au moins critique (stock rapporté au seuil, puis quantité manquante), avec le
     * fournisseur habituel (le plus fréquent dans les entrées) si disponible.
     */
    public List<RestockItem> getRestockList() {
        List<Product> products = productRepository.findProductsInAlert();
        if (products.isEmpty()) {
            return List.of();
        }
        List<Long> ids = products.stream().map(Product::getId).toList();
        Map<Long, List<LocationQuantity>> balances = productService.balancesOf(ids);

        // Résultats triés par fréquence décroissante : la première ligne d'un produit est son fournisseur habituel.
        Map<Long, Object[]> usualSupplier = new HashMap<>();
        for (Object[] row : movementRepository.findSupplierUsage(ids)) {
            usualSupplier.putIfAbsent((Long) row[0], row);
        }

        return products.stream()
                .sorted(Comparator.comparingDouble(DashboardService::criticality)
                        .thenComparing(p -> -(p.getMinThreshold() - p.getStockQuantity()))
                        .thenComparing(Product::getName, String.CASE_INSENSITIVE_ORDER))
                .map(p -> {
                    Object[] supplier = usualSupplier.get(p.getId());
                    return RestockItem.builder()
                            .productId(p.getId())
                            .reference(p.getReference())
                            .name(p.getName())
                            .category(p.getCategory().getName())
                            .stockQuantity(p.getStockQuantity())
                            .minThreshold(p.getMinThreshold())
                            .missingQuantity(p.getMinThreshold() - p.getStockQuantity() + 1)
                            .stockByLocation(balances.getOrDefault(p.getId(), List.of()))
                            .usualSupplierId(supplier != null ? (Long) supplier[1] : null)
                            .usualSupplierName(supplier != null ? (String) supplier[2] : null)
                            .averageUnitCost(Currency.toMru(p.getAverageUnitCost()))
                            .build();
                })
                .toList();
    }

    /** 0 = rupture totale ; plus la valeur est faible, plus le produit est critique. */
    static double criticality(Product p) {
        if (p.getStockQuantity() <= 0) {
            return 0.0;
        }
        return p.getMinThreshold() == 0 ? 1.0 : (double) p.getStockQuantity() / p.getMinThreshold();
    }
}
