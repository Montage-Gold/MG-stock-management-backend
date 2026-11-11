package com.montagegold.stock.repository;

import com.montagegold.stock.entity.StockMovement;
import com.montagegold.stock.enums.MovementType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

public interface StockMovementRepository
        extends JpaRepository<StockMovement, Long>, JpaSpecificationExecutor<StockMovement> {

    @Override
    @EntityGraph(attributePaths = {"product", "product.category", "storageLocation", "permit", "purchaseOrder", "purchaseOrder", "supplier", "user", "reverses"})
    Page<StockMovement> findAll(Specification<StockMovement> spec, Pageable pageable);

    @Override
    @EntityGraph(attributePaths = {"product", "product.category", "storageLocation", "permit", "supplier", "user", "reverses"})
    List<StockMovement> findAll(Specification<StockMovement> spec, Sort sort);

    /** Historique chronologique d'un produit : base du recalcul du PMP. */
    List<StockMovement> findByProductIdOrderByMovementDateAscIdAsc(Long productId);

    boolean existsByUserId(Long userId);

    boolean existsBySupplierId(Long supplierId);

    boolean existsByProductId(Long productId);

    boolean existsByPermitId(Long permitId);

    boolean existsByReversesId(Long movementId);

    /** Annulations des mouvements donnés : [id du mouvement annulé, id du contre-mouvement]. */
    @Query("SELECT m.reverses.id, m.id FROM StockMovement m WHERE m.reverses.id IN :ids")
    List<Object[]> findReversals(@Param("ids") Collection<Long> ids);

    @Query("SELECT COUNT(m) FROM StockMovement m WHERE m.type = :type AND m.movementDate >= :start")
    long countByTypeSince(@Param("type") MovementType type, @Param("start") LocalDateTime start);

    /**
     * Fournisseurs des entrées par produit, du plus fréquent au moins fréquent :
     * [productId, supplierId, supplierName, nombre d'entrées].
     */
    @Query("SELECT m.product.id, s.id, s.name, COUNT(m) FROM StockMovement m JOIN m.supplier s "
            + "WHERE m.type = com.montagegold.stock.enums.MovementType.IN AND m.reverses IS NULL "
            + "AND m.product.id IN :productIds "
            + "GROUP BY m.product.id, s.id, s.name ORDER BY COUNT(m) DESC, MAX(m.movementDate) DESC")
    List<Object[]> findSupplierUsage(@Param("productIds") Collection<Long> productIds);

    /** Auteurs de mouvements (filtre « utilisateur » de l'historique) : [id, username, fullName]. */
    @Query("SELECT DISTINCT u.id, u.username, u.fullName FROM StockMovement m JOIN m.user u")
    List<Object[]> findAuthors();
}
