package com.montagegold.stock.specification;

import com.montagegold.stock.entity.StockMovement;
import com.montagegold.stock.enums.MovementType;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDate;
import java.util.List;

/**
 * Filtres des mouvements, communs à l'historique (CDC 3.4) et au reporting
 * (CDC 3.6) : les deux écrans donnent donc les mêmes totaux pour les mêmes filtres.
 */
public final class MovementSpecifications {

    private MovementSpecifications() {
    }

    public static Specification<StockMovement> of(MovementFilter f) {
        return Specification.allOf(
                eq("product", f.productId()),
                f.type() == null ? null : (root, q, cb) -> cb.equal(root.get("type"), f.type()),
                eq("storageLocation", f.storageLocationId()),
                f.permitIds() == null || f.permitIds().isEmpty() ? null
                        : (root, q, cb) -> root.get("permit").get("id").in(f.permitIds()),
                f.purchaseOrderIds() == null || f.purchaseOrderIds().isEmpty() ? null
                        : (root, q, cb) -> root.get("purchaseOrder").get("id").in(f.purchaseOrderIds()),
                f.categoryId() == null ? null
                        : (root, q, cb) -> cb.equal(root.get("product").get("category").get("id"), f.categoryId()),
                eq("user", f.userId()),
                f.from() == null ? null
                        : (root, q, cb) -> cb.greaterThanOrEqualTo(
                                root.get("movementDate"), f.from().atStartOfDay()),
                f.to() == null ? null
                        : (root, q, cb) -> cb.lessThan(
                                root.get("movementDate"), f.to().plusDays(1).atStartOfDay()));
    }

    private static Specification<StockMovement> eq(String relation, Long id) {
        if (id == null) {
            return null;
        }
        return (root, q, cb) -> cb.equal(root.get(relation).get("id"), id);
    }

    /**
     * Critères de filtre ; null (ou liste vide) = pas de filtre. Les deux bornes
     * de dates sont incluses. Plusieurs permits = l'un ou l'autre.
     */
    public record MovementFilter(Long productId, MovementType type, Long storageLocationId,
                                 List<Long> permitIds, List<Long> purchaseOrderIds, Long categoryId,
                                 Long userId, LocalDate from, LocalDate to) {
    }
}
