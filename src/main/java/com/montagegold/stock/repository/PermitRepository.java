package com.montagegold.stock.repository;

import com.montagegold.stock.entity.Permit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PermitRepository extends JpaRepository<Permit, Long> {

    Page<Permit> findByCodeContainingIgnoreCaseOrLabelContainingIgnoreCase(
            String code, String label, Pageable pageable);

    List<Permit> findAllByOrderByCodeAsc();

    List<Permit> findByActiveTrueOrderByCodeAsc();

    boolean existsByCodeIgnoreCase(String code);

    Optional<Permit> findByCodeIgnoreCase(String code);

    Optional<Permit> findByCodeIgnoreCaseAndIdNot(String code, Long id);
}
