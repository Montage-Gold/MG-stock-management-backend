package com.montagegold.stock.repository;

import com.montagegold.stock.entity.PurchaseOrderSequence;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface PurchaseOrderSequenceRepository extends JpaRepository<PurchaseOrderSequence, Integer> {

    /** Crée le compteur de l'année s'il n'existe pas (sans erreur en cas de création concurrente). */
    @Modifying
    @Query(value = "INSERT INTO purchase_order_sequences (year, last_value) VALUES (:year, 0) ON CONFLICT DO NOTHING",
            nativeQuery = true)
    void ensureYear(@Param("year") Integer year);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM PurchaseOrderSequence s WHERE s.year = :year")
    Optional<PurchaseOrderSequence> findForUpdate(@Param("year") Integer year);
}
