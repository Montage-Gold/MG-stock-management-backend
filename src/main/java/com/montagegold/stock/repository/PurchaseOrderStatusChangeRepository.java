package com.montagegold.stock.repository;

import com.montagegold.stock.entity.PurchaseOrderStatusChange;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PurchaseOrderStatusChangeRepository extends JpaRepository<PurchaseOrderStatusChange, Long> {

    @EntityGraph(attributePaths = "user")
    List<PurchaseOrderStatusChange> findByPurchaseOrderIdOrderByChangedAtAscIdAsc(Long purchaseOrderId);
}
