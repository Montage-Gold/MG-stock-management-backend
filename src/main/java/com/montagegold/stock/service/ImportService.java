package com.montagegold.stock.service;

import com.montagegold.stock.config.Messages;
import com.montagegold.stock.dto.ImportReport;
import com.montagegold.stock.dto.ProductImportRow;
import com.montagegold.stock.dto.SupplierRequest;
import com.montagegold.stock.exception.BusinessException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Imports Excel ligne par ligne : chaque ligne est enregistrée dans sa propre
 * transaction (une ligne en erreur n'annule pas les autres) et chaque rejet est
 * rapporté avec son numéro de ligne et son motif (CDC 3.2).
 *
 * Volontairement non transactionnel : les appels aux services ouvrent une
 * transaction par ligne.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImportService {

    private final ProductService productService;
    private final SupplierService supplierService;
    private final Validator validator;
    private final Messages messages;

    public ImportReport importProducts(List<ProductImportRow> rows) {
        int created = 0;
        List<ImportReport.RowError> errors = new ArrayList<>();
        for (ProductImportRow row : rows) {
            try {
                productService.createFromImport(row);
                created++;
            } catch (BusinessException e) {
                errors.add(new ImportReport.RowError(row.row(), messages.get(e)));
            } catch (RuntimeException e) {
                log.warn("Product import failed on row {}", row.row(), e);
                errors.add(new ImportReport.RowError(row.row(), messages.get("error.unexpectedRow")));
            }
        }
        return new ImportReport(rows.size(), created, 0, errors.size(), errors);
    }

    public ImportReport importSuppliers(List<ExcelService.SupplierImportRow> rows) {
        int created = 0;
        List<ImportReport.RowError> errors = new ArrayList<>();
        for (ExcelService.SupplierImportRow row : rows) {
            SupplierRequest request = row.request();
            String violations = validator.validate(request).stream()
                    .sorted(Comparator.comparing(v -> v.getPropertyPath().toString()))
                    .map(ConstraintViolation::getMessage)
                    .collect(Collectors.joining(" ; "));
            if (!violations.isEmpty()) {
                errors.add(new ImportReport.RowError(row.row(), violations));
                continue;
            }
            try {
                supplierService.create(request);
                created++;
            } catch (BusinessException e) {
                errors.add(new ImportReport.RowError(row.row(), messages.get(e)));
            } catch (RuntimeException e) {
                log.warn("Supplier import failed on row {}", row.row(), e);
                errors.add(new ImportReport.RowError(row.row(), messages.get("error.unexpectedRow")));
            }
        }
        return new ImportReport(rows.size(), created, 0, errors.size(), errors);
    }
}
