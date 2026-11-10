package com.montagegold.stock.specification;

import com.montagegold.stock.entity.Category;
import com.montagegold.stock.entity.Product;
import com.montagegold.stock.entity.StockBalance;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;

/** Filtres de la liste produits (CDC 3.2 : recherche, catégorie, lieu, alerte). */
public final class ProductSpecifications {

    private ProductSpecifications() {
    }

    public static Specification<Product> of(String search, Long categoryId, Long storageLocationId,
                                            Boolean inAlert) {
        return Specification.allOf(search(search), category(categoryId),
                location(storageLocationId), inAlert(inAlert));
    }

    /** Recherche sur la référence (actuelle ou ancienne), le nom, la description et la catégorie. */
    public static Specification<Product> search(String term) {
        if (term == null || term.isBlank()) {
            return null;
        }
        String like = "%" + term.trim().toLowerCase() + "%";
        return (root, query, cb) -> {
            Join<Product, Category> category = root.join("category", JoinType.LEFT);
            return cb.or(
                    cb.like(cb.lower(root.get("reference")), like),
                    cb.like(cb.lower(cb.coalesce(root.get("legacyReference"), "")), like),
                    cb.like(cb.lower(root.get("name")), like),
                    cb.like(cb.lower(cb.coalesce(root.get("description"), "")), like),
                    cb.like(cb.lower(category.get("name")), like),
                    cb.like(cb.lower(category.get("code")), like));
        };
    }

    public static Specification<Product> category(Long categoryId) {
        if (categoryId == null) {
            return null;
        }
        return (root, query, cb) -> cb.equal(root.get("category").get("id"), categoryId);
    }

    /** Produits disposant de stock dans le lieu donné. */
    public static Specification<Product> location(Long storageLocationId) {
        if (storageLocationId == null) {
            return null;
        }
        return (root, query, cb) -> {
            Subquery<Long> sub = query.subquery(Long.class);
            Root<StockBalance> balance = sub.from(StockBalance.class);
            sub.select(balance.get("product").get("id")).where(
                    cb.equal(balance.get("storageLocation").get("id"), storageLocationId),
                    cb.greaterThan(balance.get("quantity"), 0));
            return root.get("id").in(sub);
        };
    }

    public static Specification<Product> inAlert(Boolean inAlert) {
        if (inAlert == null) {
            return null;
        }
        return (root, query, cb) -> inAlert
                ? cb.lessThanOrEqualTo(root.get("stockQuantity"), root.get("minThreshold"))
                : cb.greaterThan(root.get("stockQuantity"), root.get("minThreshold"));
    }
}
