package com.montagegold.stock.repository;

import com.montagegold.stock.entity.PurchaseOrder;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface PurchaseOrderRepository
        extends JpaRepository<PurchaseOrder, Long>, JpaSpecificationExecutor<PurchaseOrder> {

    @Override
    @EntityGraph(attributePaths = {"supplier", "permit", "deliveryLocation", "createdBy", "approvedBy"})
    Page<PurchaseOrder> findAll(Specification<PurchaseOrder> spec, Pageable pageable);

    /** Verrou : les réceptions et changements de statut d'un même PO sont sérialisés. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT po FROM PurchaseOrder po WHERE po.id = :id")
    Optional<PurchaseOrder> findByIdForUpdate(@Param("id") Long id);

    /** Liste légère pour les filtres : [id, number, supplierName, status]. */
    @Query("SELECT po.id, po.number, s.name, po.status FROM PurchaseOrder po JOIN po.supplier s ORDER BY po.number DESC")
    List<Object[]> findLite();

    boolean existsByPermitId(Long permitId);

    boolean existsBySupplierId(Long supplierId);
}
