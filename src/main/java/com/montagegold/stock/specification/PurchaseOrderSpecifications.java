package com.montagegold.stock.specification;

import com.montagegold.stock.entity.PurchaseOrder;
import com.montagegold.stock.enums.PurchaseOrderStatus;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDate;

/** Filtres de la liste des PO (CDC 3.7) : recherche, statut, fournisseur, permit, période. */
public final class PurchaseOrderSpecifications {

    private PurchaseOrderSpecifications() {
    }

    public static Specification<PurchaseOrder> of(Filter f) {
        String like = f.search() == null || f.search().isBlank() ? null : "%" + f.search().trim().toLowerCase() + "%";
        return Specification.allOf(
                like == null ? null : (root, q, cb) -> cb.or(
                        cb.like(cb.lower(root.get("number")), like),
                        cb.like(cb.lower(root.get("supplier").get("name")), like)),
                f.status() == null ? null : (root, q, cb) -> cb.equal(root.get("status"), f.status()),
                f.supplierId() == null ? null
                        : (root, q, cb) -> cb.equal(root.get("supplier").get("id"), f.supplierId()),
                f.permitId() == null ? null
                        : (root, q, cb) -> cb.equal(root.get("permit").get("id"), f.permitId()),
                f.from() == null ? null
                        : (root, q, cb) -> cb.greaterThanOrEqualTo(root.get("orderDate"), f.from()),
                f.to() == null ? null
                        : (root, q, cb) -> cb.lessThanOrEqualTo(root.get("orderDate"), f.to()));
    }

    /** Critères ; null = pas de filtre. Période sur la date de commande, bornes incluses. */
    public record Filter(String search, PurchaseOrderStatus status, Long supplierId, Long permitId,
                         LocalDate from, LocalDate to) {
    }
}
