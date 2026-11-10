package com.montagegold.stock.service;

import com.montagegold.stock.dto.CategoryResponse;
import com.montagegold.stock.dto.LocationQuantity;
import com.montagegold.stock.dto.ProductImportRow;
import com.montagegold.stock.dto.ProductResponse;
import com.montagegold.stock.dto.StockMovementResponse;
import com.montagegold.stock.dto.StorageLocationResponse;
import com.montagegold.stock.dto.SupplierRequest;
import com.montagegold.stock.enums.MovementType;
import com.montagegold.stock.exception.BusinessException;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

/**
 * Lecture et génération des fichiers Excel (modèles d'import, imports, exports).
 * Les montants sont exprimés en MRU.
 */
@Service
public class ExcelService {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final String XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    /** Ligne de fournisseur lue dans le fichier d'import. */
    public record SupplierImportRow(int row, SupplierRequest request) {
    }

    // ================================================================ produits

    public void exportProductTemplate(List<CategoryResponse> categories, List<StorageLocationResponse> locations,
                                      HttpServletResponse response) throws IOException {
        try (Workbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("Produits");
            String[] headers = {"Nom *", "Description", "Catégorie * (code ou nom)", "Seuil minimum",
                    "Stock initial", "Lieu de stockage (si stock initial)", "Prix unitaire MRU (si stock initial)"};
            writeHeader(workbook, sheet, headers);

            Row example = sheet.createRow(1);
            example.createCell(0).setCellValue("Produit Exemple");
            example.createCell(1).setCellValue("Description selon la nomenclature Montage Gold");
            example.createCell(2).setCellValue(categories.isEmpty() ? "INF" : categories.get(0).getCode());
            example.createCell(3).setCellValue(5);
            example.createCell(4).setCellValue(10);
            example.createCell(5).setCellValue(locations.isEmpty() ? "NKTT" : locations.get(0).getName());
            example.createCell(6).setCellValue(1000);
            autoSize(sheet, headers.length);

            // Feuille d'aide : valeurs acceptées pour les colonnes Catégorie et Lieu.
            Sheet help = workbook.createSheet("Valeurs autorisées");
            writeHeader(workbook, help, new String[]{"Code catégorie", "Nom catégorie", "", "Lieu de stockage"});
            int max = Math.max(categories.size(), locations.size());
            for (int i = 0; i < max; i++) {
                Row row = help.createRow(i + 1);
                if (i < categories.size()) {
                    row.createCell(0).setCellValue(categories.get(i).getCode());
                    row.createCell(1).setCellValue(categories.get(i).getName());
                }
                if (i < locations.size()) {
                    row.createCell(3).setCellValue(locations.get(i).getName());
                }
            }
            autoSize(help, 4);
            write(workbook, response, "modele_produits.xlsx");
        }
    }

    public List<ProductImportRow> parseProductImport(MultipartFile file) throws IOException {
        List<ProductImportRow> rows = new ArrayList<>();
        try (Workbook workbook = open(file)) {
            Sheet sheet = workbook.getSheetAt(0);
            for (int i = 1; i <= sheet.getLastRowNum(); i++) {
                Row row = sheet.getRow(i);
                if (isEmpty(row, 7)) {
                    continue;
                }
                List<String> errors = new ArrayList<>();
                Integer minThreshold = readInteger(row.getCell(3), "Seuil minimum", errors);
                Integer quantity = readInteger(row.getCell(4), "Stock initial", errors);
                Double unitPrice = readDouble(row.getCell(6), "Prix unitaire", errors);
                rows.add(new ProductImportRow(i + 1,
                        readString(row.getCell(0)),
                        readString(row.getCell(1)),
                        readString(row.getCell(2)),
                        minThreshold,
                        quantity,
                        readString(row.getCell(5)),
                        unitPrice,
                        errors.isEmpty() ? null : String.join(" ; ", errors)));
            }
        }
        return rows;
    }

    public void exportProducts(List<ProductResponse> products, List<StorageLocationResponse> locations,
                               HttpServletResponse response) throws IOException {
        try (Workbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("Produits");
            List<String> headers = new ArrayList<>(List.of("Référence", "Ancienne référence", "Nom", "Description",
                    "Catégorie", "Stock total"));
            locations.forEach(l -> headers.add("Stock " + l.getName()));
            headers.addAll(List.of("Seuil minimum", "PMP (MRU)", "Valeur du stock (MRU)", "En alerte"));
            writeHeader(workbook, sheet, headers.toArray(String[]::new));

            CellStyle money = moneyStyle(workbook);
            int rowIdx = 1;
            for (ProductResponse p : products) {
                Row row = sheet.createRow(rowIdx++);
                int c = 0;
                row.createCell(c++).setCellValue(p.getReference());
                row.createCell(c++).setCellValue(nullToEmpty(p.getLegacyReference()));
                row.createCell(c++).setCellValue(p.getName());
                row.createCell(c++).setCellValue(nullToEmpty(p.getDescription()));
                row.createCell(c++).setCellValue(nullToEmpty(p.getCategory()));
                row.createCell(c++).setCellValue(p.getStockQuantity());
                for (StorageLocationResponse location : locations) {
                    row.createCell(c++).setCellValue(p.getStockByLocation().stream()
                            .filter(q -> q.storageLocationId().equals(location.getId()))
                            .mapToInt(LocationQuantity::quantity).sum());
                }
                row.createCell(c++).setCellValue(p.getMinThreshold());
                moneyCell(row, c++, p.getAverageUnitCost(), money);
                moneyCell(row, c++, p.getStockValue(), money);
                row.createCell(c).setCellValue(p.isInAlert() ? "Oui" : "Non");
            }
            autoSize(sheet, headers.size());
            write(workbook, response, "produits.xlsx");
        }
    }

    // ============================================================= mouvements

    public void exportMovements(List<StockMovementResponse> movements, HttpServletResponse response)
            throws IOException {
        try (Workbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("Mouvements");
            String[] headers = {"ID", "Date", "Produit", "Référence", "Type", "Quantité", "Lieu de stockage",
                    "Permit", "Fournisseur / Destinataire", "Prix unitaire (MRU)", "Valeur (MRU)", "Commentaire",
                    "Réf. externe", "Utilisateur", "Annule le mouvement", "Annulé par"};
            writeHeader(workbook, sheet, headers);

            CellStyle money = moneyStyle(workbook);
            int rowIdx = 1;
            for (StockMovementResponse m : movements) {
                Row row = sheet.createRow(rowIdx++);
                row.createCell(0).setCellValue(m.getId());
                row.createCell(1).setCellValue(m.getMovementDate() != null ? m.getMovementDate().format(DATE_FMT) : "");
                row.createCell(2).setCellValue(m.getProductName());
                row.createCell(3).setCellValue(m.getProductReference());
                row.createCell(4).setCellValue(m.getType() == MovementType.IN ? "Entrée" : "Sortie");
                row.createCell(5).setCellValue(m.getQuantity());
                row.createCell(6).setCellValue(nullToEmpty(m.getStorageLocationName()));
                row.createCell(7).setCellValue(nullToEmpty(m.getPermitCode()));
                row.createCell(8).setCellValue(nullToEmpty(m.getType() == MovementType.IN
                        ? m.getSupplierName() : m.getRecipient()));
                moneyCell(row, 9, m.getUnitPrice(), money);
                moneyCell(row, 10, m.getTotalValue(), money);
                row.createCell(11).setCellValue(nullToEmpty(m.getReason()));
                row.createCell(12).setCellValue(nullToEmpty(m.getExternalReference()));
                row.createCell(13).setCellValue(nullToEmpty(m.getUserName()));
                row.createCell(14).setCellValue(m.getReversesId() != null ? "#" + m.getReversesId() : "");
                row.createCell(15).setCellValue(m.getReversedById() != null ? "#" + m.getReversedById() : "");
            }
            autoSize(sheet, headers.length);
            write(workbook, response, "mouvements_stock.xlsx");
        }
    }

    // ============================================================ fournisseurs

    public void exportSupplierTemplate(HttpServletResponse response) throws IOException {
        try (Workbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("Fournisseurs");
            String[] headers = {"NIF *", "Nom *", "Téléphone", "E-mail", "Adresse"};
            writeHeader(workbook, sheet, headers);
            Row example = sheet.createRow(1);
            example.createCell(0).setCellValue("FRS-001");
            example.createCell(1).setCellValue("Fournisseur Exemple");
            example.createCell(2).setCellValue("+222 XX XX XX XX");
            example.createCell(3).setCellValue("contact@exemple.mr");
            example.createCell(4).setCellValue("Adresse du fournisseur");
            autoSize(sheet, headers.length);
            write(workbook, response, "modele_fournisseurs.xlsx");
        }
    }

    public List<SupplierImportRow> parseSupplierImport(MultipartFile file) throws IOException {
        List<SupplierImportRow> rows = new ArrayList<>();
        try (Workbook workbook = open(file)) {
            Sheet sheet = workbook.getSheetAt(0);
            for (int i = 1; i <= sheet.getLastRowNum(); i++) {
                Row row = sheet.getRow(i);
                if (isEmpty(row, 5)) {
                    continue;
                }
                SupplierRequest request = new SupplierRequest();
                request.setNif(readString(row.getCell(0)));
                request.setName(readString(row.getCell(1)));
                request.setPhone(readString(row.getCell(2)));
                request.setEmail(readString(row.getCell(3)));
                request.setAddress(readString(row.getCell(4)));
                rows.add(new SupplierImportRow(i + 1, request));
            }
        }
        return rows;
    }

    // ================================================================ permits

    public void exportPermitTemplate(HttpServletResponse response) throws IOException {
        try (Workbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("Permits");
            String[] headers = {"ID permit *", "Libellé", "Actif (Oui/Non)"};
            writeHeader(workbook, sheet, headers);
            Row example = sheet.createRow(1);
            example.createCell(0).setCellValue("PERMIT-001");
            example.createCell(1).setCellValue("Libellé du permit");
            example.createCell(2).setCellValue("Oui");
            autoSize(sheet, headers.length);
            write(workbook, response, "modele_permits.xlsx");
        }
    }

    public List<PermitService.PermitImportRow> parsePermitImport(MultipartFile file) throws IOException {
        List<PermitService.PermitImportRow> rows = new ArrayList<>();
        try (Workbook workbook = open(file)) {
            Sheet sheet = workbook.getSheetAt(0);
            for (int i = 1; i <= sheet.getLastRowNum(); i++) {
                Row row = sheet.getRow(i);
                if (isEmpty(row, 3)) {
                    continue;
                }
                String active = readString(row.getCell(2));
                boolean isActive = active == null
                        || !List.of("non", "no", "false", "0", "inactif").contains(active.toLowerCase(Locale.ROOT));
                rows.add(new PermitService.PermitImportRow(i + 1, readString(row.getCell(0)),
                        readString(row.getCell(1)), isActive));
            }
        }
        return rows;
    }

    // ================================================================= outils

    private Workbook open(MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("Le fichier est vide", HttpStatus.BAD_REQUEST);
        }
        try {
            return WorkbookFactory.create(file.getInputStream());
        } catch (IOException | RuntimeException e) {
            throw new BusinessException("Fichier Excel illisible (format .xlsx attendu)", HttpStatus.BAD_REQUEST);
        }
    }

    private void write(Workbook workbook, HttpServletResponse response, String filename) throws IOException {
        response.setContentType(XLSX);
        response.setHeader("Content-Disposition", "attachment; filename=" + filename);
        workbook.write(response.getOutputStream());
    }

    private void writeHeader(Workbook workbook, Sheet sheet, String[] headers) {
        CellStyle style = workbook.createCellStyle();
        Font font = workbook.createFont();
        font.setBold(true);
        style.setFont(font);
        style.setFillForegroundColor(IndexedColors.LIGHT_GREEN.getIndex());
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        Row headerRow = sheet.createRow(0);
        for (int i = 0; i < headers.length; i++) {
            Cell cell = headerRow.createCell(i);
            cell.setCellValue(headers[i]);
            cell.setCellStyle(style);
        }
        sheet.createFreezePane(0, 1);
    }

    private CellStyle moneyStyle(Workbook workbook) {
        CellStyle style = workbook.createCellStyle();
        style.setDataFormat(workbook.createDataFormat().getFormat("#,##0.00"));
        return style;
    }

    private void moneyCell(Row row, int column, Double value, CellStyle style) {
        Cell cell = row.createCell(column);
        cell.setCellValue(value != null ? value : 0);
        cell.setCellStyle(style);
    }

    private void autoSize(Sheet sheet, int columns) {
        for (int i = 0; i < columns; i++) {
            sheet.autoSizeColumn(i);
        }
    }

    private boolean isEmpty(Row row, int columns) {
        if (row == null) {
            return true;
        }
        for (int i = 0; i < columns; i++) {
            if (readString(row.getCell(i)) != null) {
                return false;
            }
        }
        return true;
    }

    private static String nullToEmpty(String value) {
        return value != null ? value : "";
    }

    /** Texte d'une cellule, rogné ; null si vide. */
    private String readString(Cell cell) {
        if (cell == null) {
            return null;
        }
        String value = switch (cell.getCellType()) {
            case STRING -> cell.getStringCellValue();
            case NUMERIC -> {
                double d = cell.getNumericCellValue();
                yield d == Math.rint(d) ? String.valueOf((long) d) : String.valueOf(d);
            }
            case BOOLEAN -> String.valueOf(cell.getBooleanCellValue());
            case FORMULA -> {
                try {
                    yield cell.getStringCellValue();
                } catch (IllegalStateException e) {
                    yield String.valueOf(cell.getNumericCellValue());
                }
            }
            default -> null;
        };
        return value != null && !value.isBlank() ? value.trim() : null;
    }

    private Integer readInteger(Cell cell, String column, List<String> errors) {
        Double value = readNumber(cell, column, errors, Double::parseDouble);
        if (value == null) {
            return null;
        }
        if (value != Math.rint(value)) {
            errors.add(column + " : nombre entier attendu");
            return null;
        }
        return value.intValue();
    }

    private Double readDouble(Cell cell, String column, List<String> errors) {
        return readNumber(cell, column, errors, Double::parseDouble);
    }

    private Double readNumber(Cell cell, String column, List<String> errors, Function<String, Double> parser) {
        if (cell == null) {
            return null;
        }
        if (cell.getCellType() == CellType.NUMERIC
                || (cell.getCellType() == CellType.FORMULA && cell.getCachedFormulaResultType() == CellType.NUMERIC)) {
            return cell.getNumericCellValue();
        }
        String text = readString(cell);
        if (text == null) {
            return null;
        }
        try {
            return parser.apply(text.replace(" ", "").replace(",", "."));
        } catch (NumberFormatException e) {
            errors.add(column + " : nombre attendu (valeur lue : « " + text + " »)");
            return null;
        }
    }
}
