package com.montagegold.stock.repository;

import com.montagegold.stock.entity.PurchaseOrderLine;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PurchaseOrderLineRepository extends JpaRepository<PurchaseOrderLine, Long> {

    Optional<PurchaseOrderLine> findByPurchaseOrderIdAndProductId(Long purchaseOrderId, Long productId);

    boolean existsByProductId(Long productId);

    /** Totaux par PO : [purchaseOrderId, quantité commandée, quantité reçue, montant MRO]. */
    @Query("SELECT l.purchaseOrder.id, SUM(l.orderedQuantity), SUM(l.receivedQuantity), "
            + "SUM(l.orderedQuantity * l.unitPrice) FROM PurchaseOrderLine l "
            + "WHERE l.purchaseOrder.id IN :ids GROUP BY l.purchaseOrder.id")
    List<Object[]> totalsByOrder(@Param("ids") Collection<Long> ids);
}
