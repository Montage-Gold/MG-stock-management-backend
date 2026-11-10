package com.montagegold.stock.repository;

import com.montagegold.stock.entity.Product;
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

public interface ProductRepository extends JpaRepository<Product, Long>, JpaSpecificationExecutor<Product> {

    @Override
    @EntityGraph(attributePaths = "category")
    Page<Product> findAll(Specification<Product> spec, Pageable pageable);

    @Override
    @EntityGraph(attributePaths = "category")
    List<Product> findAll(Specification<Product> spec);

    boolean existsByReference(String reference);

    boolean existsByCategoryId(Long categoryId);

    List<Product> findByCategoryId(Long categoryId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Product p WHERE p.id = :id")
    Optional<Product> findByIdForUpdate(@Param("id") Long id);

    @EntityGraph(attributePaths = "category")
    @Query("SELECT p FROM Product p WHERE p.stockQuantity <= p.minThreshold")
    List<Product> findProductsInAlert();

    @Query("SELECT COUNT(p) FROM Product p WHERE p.stockQuantity <= p.minThreshold")
    long countProductsInAlert();

    @Query("SELECT COALESCE(SUM(p.stockQuantity), 0) FROM Product p")
    long sumStockQuantity();

    /** Valeur du stock en MRO : somme (quantité x PMP). */
    @Query("SELECT COALESCE(SUM(p.stockQuantity * p.averageUnitCost), 0) FROM Product p")
    double sumStockValue();
}
