package com.montagegold.stock.service;

import com.montagegold.stock.dto.ImportReport;
import com.montagegold.stock.dto.PermitRequest;
import com.montagegold.stock.dto.PermitResponse;
import com.montagegold.stock.entity.Permit;
import com.montagegold.stock.exception.BusinessException;
import com.montagegold.stock.repository.PermitRepository;
import com.montagegold.stock.repository.StockMovementRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Permits (CDC 3.8) : liste fournie par Montage Gold, alimentée par un ADMIN
 * (saisie ou import Excel). Un permit utilisé n'est jamais supprimé, seulement désactivé.
 */
@Service
@RequiredArgsConstructor
public class PermitService {

    private final PermitRepository permitRepository;
    private final StockMovementRepository stockMovementRepository;

    public Page<PermitResponse> findAll(String search, Pageable pageable) {
        Page<Permit> page = search != null && !search.isBlank()
                ? permitRepository.findByCodeContainingIgnoreCaseOrLabelContainingIgnoreCase(
                        search.trim(), search.trim(), pageable)
                : permitRepository.findAll(pageable);
        return page.map(this::toResponse);
    }

    /** Liste simple pour les listes déroulantes (permits actifs par défaut). */
    public List<PermitResponse> findList(boolean activeOnly) {
        List<Permit> permits = activeOnly
                ? permitRepository.findByActiveTrueOrderByCodeAsc()
                : permitRepository.findAllByOrderByCodeAsc();
        return permits.stream().map(this::toResponse).toList();
    }

    public Permit getById(Long id) {
        return permitRepository.findById(id)
                .orElseThrow(() -> new BusinessException("Permit introuvable (id=" + id + ")", HttpStatus.NOT_FOUND));
    }

    /** Permit utilisable pour une nouvelle sortie. */
    public Permit getActive(Long id) {
        Permit permit = getById(id);
        if (!permit.isActive()) {
            throw new BusinessException("Le permit « " + permit.getCode() + " » est désactivé",
                    HttpStatus.BAD_REQUEST);
        }
        return permit;
    }

    @Transactional
    public PermitResponse create(PermitRequest request) {
        String code = request.getCode().trim();
        if (permitRepository.existsByCodeIgnoreCase(code)) {
            throw new BusinessException("Ce permit existe déjà : " + code, HttpStatus.CONFLICT);
        }
        Permit permit = Permit.builder()
                .code(code)
                .label(blankToNull(request.getLabel()))
                .active(request.isActive())
                .build();
        return toResponse(permitRepository.save(permit));
    }

    @Transactional
    public PermitResponse update(Long id, PermitRequest request) {
        Permit permit = getById(id);
        String code = request.getCode().trim();
        permitRepository.findByCodeIgnoreCaseAndIdNot(code, id).ifPresent(p -> {
            throw new BusinessException("Ce permit existe déjà : " + code, HttpStatus.CONFLICT);
        });
        permit.setCode(code);
        permit.setLabel(blankToNull(request.getLabel()));
        permit.setActive(request.isActive());
        return toResponse(permitRepository.save(permit));
    }

    @Transactional
    public PermitResponse toggleActive(Long id) {
        Permit permit = getById(id);
        permit.setActive(!permit.isActive());
        return toResponse(permitRepository.save(permit));
    }

    @Transactional
    public void delete(Long id) {
        Permit permit = getById(id);
        if (stockMovementRepository.existsByPermitId(id)) {
            throw new BusinessException(
                    "Le permit « " + permit.getCode() + " » est utilisé par des mouvements : "
                            + "il ne peut pas être supprimé, seulement désactivé",
                    HttpStatus.CONFLICT);
        }
        permitRepository.delete(permit);
    }

    /**
     * Import Excel : crée les nouveaux permits et met à jour libellé / statut des
     * permits existants (même identifiant). Les lignes invalides sont rapportées.
     */
    @Transactional
    public ImportReport importPermits(List<PermitImportRow> rows) {
        int created = 0;
        int updated = 0;
        List<ImportReport.RowError> errors = new ArrayList<>();
        Set<String> seen = new HashSet<>();

        for (PermitImportRow row : rows) {
            if (row.code() == null || row.code().isBlank()) {
                errors.add(new ImportReport.RowError(row.row(), "Identifiant du permit manquant"));
                continue;
            }
            String code = row.code().trim();
            if (code.length() > 50) {
                errors.add(new ImportReport.RowError(row.row(), "Identifiant trop long (50 caractères max.)"));
                continue;
            }
            if (!seen.add(code.toLowerCase())) {
                errors.add(new ImportReport.RowError(row.row(), "Permit en double dans le fichier : " + code));
                continue;
            }
            String label = blankToNull(row.label());
            if (label != null && label.length() > 150) {
                errors.add(new ImportReport.RowError(row.row(), "Libellé trop long (150 caractères max.)"));
                continue;
            }
            Permit permit = permitRepository.findByCodeIgnoreCase(code).orElse(null);
            if (permit == null) {
                permitRepository.save(Permit.builder().code(code).label(label).active(row.active()).build());
                created++;
            } else {
                permit.setLabel(label);
                permit.setActive(row.active());
                updated++;
            }
        }
        return new ImportReport(rows.size(), created, updated, errors.size(), errors);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private PermitResponse toResponse(Permit p) {
        return PermitResponse.builder()
                .id(p.getId())
                .code(p.getCode())
                .label(p.getLabel())
                .active(p.isActive())
                .used(stockMovementRepository.existsByPermitId(p.getId()))
                .createdDate(p.getCreatedDate())
                .build();
    }

    /** Ligne lue dans le fichier d'import (numéro de ligne Excel). */
    public record PermitImportRow(int row, String code, String label, boolean active) {
    }
}
