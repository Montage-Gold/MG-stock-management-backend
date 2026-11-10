package com.montagegold.stock.repository;

import com.montagegold.stock.entity.StockBalance;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface StockBalanceRepository extends JpaRepository<StockBalance, Long> {

    Optional<StockBalance> findByProductIdAndStorageLocationId(Long productId, Long storageLocationId);

    boolean existsByStorageLocationIdAndQuantityGreaterThan(Long storageLocationId, Integer quantity);

    void deleteByProductId(Long productId);

    @Query("SELECT b FROM StockBalance b JOIN FETCH b.storageLocation "
            + "WHERE b.product.id IN :productIds ORDER BY b.storageLocation.name")
    List<StockBalance> findByProductIds(@Param("productIds") Collection<Long> productIds);
}
