package com.montagegold.stock.repository;

import com.montagegold.stock.entity.Category;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface CategoryRepository extends JpaRepository<Category, Long> {

    boolean existsByNameIgnoreCase(String name);

    boolean existsByCodeIgnoreCase(String code);

    Optional<Category> findByNameIgnoreCase(String name);

    Optional<Category> findByCodeIgnoreCase(String code);

    Optional<Category> findByNameIgnoreCaseAndIdNot(String name, Long id);

    Optional<Category> findByCodeIgnoreCaseAndIdNot(String code, Long id);

    Page<Category> findByNameContainingIgnoreCaseOrCodeContainingIgnoreCase(
            String name, String code, Pageable pageable);

    /** Verrou pour attribuer un numéro de séquence de référence sans doublon. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM Category c WHERE c.id = :id")
    Optional<Category> findByIdForUpdate(@Param("id") Long id);
}
