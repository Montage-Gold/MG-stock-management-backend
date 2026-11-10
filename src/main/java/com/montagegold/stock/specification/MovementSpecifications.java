package com.montagegold.stock.specification;

import com.montagegold.stock.entity.StockMovement;
import com.montagegold.stock.enums.MovementType;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDate;

/** Filtres de l'historique des mouvements (CDC 3.4). */
public final class MovementSpecifications {

    private MovementSpecifications() {
    }

    public static Specification<StockMovement> of(MovementFilter f) {
        return Specification.allOf(
                eq("product", f.productId()),
                f.type() == null ? null : (root, q, cb) -> cb.equal(root.get("type"), f.type()),
                eq("storageLocation", f.storageLocationId()),
                eq("permit", f.permitId()),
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

    /** Critères de filtre ; null = pas de filtre. Les deux bornes de dates sont incluses. */
    public record MovementFilter(Long productId, MovementType type, Long storageLocationId,
                                 Long permitId, Long userId, LocalDate from, LocalDate to) {
    }
}
