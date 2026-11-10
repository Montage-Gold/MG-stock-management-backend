package com.montagegold.stock.repository;

import com.montagegold.stock.entity.StorageLocation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface StorageLocationRepository extends JpaRepository<StorageLocation, Long> {

    List<StorageLocation> findAllByOrderByNameAsc();

    List<StorageLocation> findByActiveTrueOrderByNameAsc();

    boolean existsByNameIgnoreCase(String name);

    Optional<StorageLocation> findByNameIgnoreCase(String name);

    Optional<StorageLocation> findByNameIgnoreCaseAndIdNot(String name, Long id);
}
