package com.montagegold.stock.service;

import com.montagegold.stock.dto.StorageLocationRequest;
import com.montagegold.stock.dto.StorageLocationResponse;
import com.montagegold.stock.entity.StorageLocation;
import com.montagegold.stock.exception.BusinessException;
import com.montagegold.stock.repository.StockBalanceRepository;
import com.montagegold.stock.repository.StorageLocationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Lieux de stockage (CDC 3.8) : lecture pour tous, administration par un ADMIN. */
@Service
@RequiredArgsConstructor
public class StorageLocationService {

    private final StorageLocationRepository storageLocationRepository;
    private final StockBalanceRepository stockBalanceRepository;

    public List<StorageLocationResponse> findAll(boolean activeOnly) {
        List<StorageLocation> locations = activeOnly
                ? storageLocationRepository.findByActiveTrueOrderByNameAsc()
                : storageLocationRepository.findAllByOrderByNameAsc();
        return locations.stream().map(this::toResponse).toList();
    }

    public StorageLocation getById(Long id) {
        return storageLocationRepository.findById(id)
                .orElseThrow(() -> new BusinessException(
                        "Lieu de stockage introuvable (id=" + id + ")", HttpStatus.NOT_FOUND));
    }

    /** Lieu utilisable pour un nouveau mouvement. */
    public StorageLocation getActive(Long id) {
        StorageLocation location = getById(id);
        if (!location.isActive()) {
            throw new BusinessException(
                    "Le lieu de stockage « " + location.getName() + " » est désactivé", HttpStatus.BAD_REQUEST);
        }
        return location;
    }

    /** Résolution par nom (import Excel), insensible à la casse. */
    public StorageLocation getActiveByName(String name) {
        StorageLocation location = storageLocationRepository.findByNameIgnoreCase(name.trim())
                .orElseThrow(() -> new BusinessException(
                        "Lieu de stockage inconnu : « " + name.trim() + " »", HttpStatus.BAD_REQUEST));
        return getActive(location.getId());
    }

    @Transactional
    public StorageLocationResponse create(StorageLocationRequest request) {
        String name = request.getName().trim();
        if (storageLocationRepository.existsByNameIgnoreCase(name)) {
            throw new BusinessException("Ce lieu de stockage existe déjà", HttpStatus.CONFLICT);
        }
        return toResponse(storageLocationRepository.save(StorageLocation.builder().name(name).build()));
    }

    @Transactional
    public StorageLocationResponse update(Long id, StorageLocationRequest request) {
        StorageLocation location = getById(id);
        String name = request.getName().trim();
        storageLocationRepository.findByNameIgnoreCaseAndIdNot(name, id).ifPresent(l -> {
            throw new BusinessException("Ce lieu de stockage existe déjà", HttpStatus.CONFLICT);
        });
        location.setName(name);
        return toResponse(storageLocationRepository.save(location));
    }

    /**
     * Active / désactive un lieu. Un lieu qui contient encore du stock ne peut pas
     * être désactivé : ce stock ne pourrait plus sortir.
     */
    @Transactional
    public StorageLocationResponse toggleActive(Long id) {
        StorageLocation location = getById(id);
        if (location.isActive()
                && stockBalanceRepository.existsByStorageLocationIdAndQuantityGreaterThan(id, 0)) {
            throw new BusinessException(
                    "Impossible de désactiver « " + location.getName() + " » : ce lieu contient encore du stock",
                    HttpStatus.CONFLICT);
        }
        location.setActive(!location.isActive());
        return toResponse(storageLocationRepository.save(location));
    }

    private StorageLocationResponse toResponse(StorageLocation l) {
        return StorageLocationResponse.builder()
                .id(l.getId())
                .name(l.getName())
                .active(l.isActive())
                .createdDate(l.getCreatedDate())
                .build();
    }
}
