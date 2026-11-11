package com.montagegold.stock.service;

import com.montagegold.stock.config.Messages;
import com.montagegold.stock.dto.CategoryResponse;
import com.montagegold.stock.dto.LocationQuantity;
import com.montagegold.stock.dto.ProductImportRow;
import com.montagegold.stock.dto.ProductResponse;
import com.montagegold.stock.dto.ReportSummary;
import com.montagegold.stock.entity.PurchaseOrder;
import com.montagegold.stock.entity.PurchaseOrderLine;
import com.montagegold.stock.util.Currency;
import com.montagegold.stock.dto.StockMovementResponse;
import com.montagegold.stock.dto.StorageLocationResponse;
import com.montagegold.stock.dto.SupplierRequest;
import com.montagegold.stock.enums.MovementType;
import com.montagegold.stock.exception.BusinessException;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Lecture et génération des fichiers Excel (modèles d'import, imports, exports).
 * Les libellés suivent la langue de la requête ; les montants sont en MRU.
 * Les imports acceptent les en-têtes et valeurs Oui/Non dans les deux langues.
 */
@Service
@RequiredArgsConstructor
public class ExcelService {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final DateTimeFormatter DAY_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final String XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
    private static final Set<String> FALSE_VALUES = Set.of("non", "no", "false", "0", "inactif", "inactive");

    private final Messages messages;

    /** Ligne de fournisseur lue dans le fichier d'import. */
    public record SupplierImportRow(int row, SupplierRequest request) {
    }

    // ================================================================ produits

    public void exportProductTemplate(List<CategoryResponse> categories, List<StorageLocationResponse> locations,
                                      HttpServletResponse response) throws IOException {
        try (Workbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet(t("excel.sheet.products"));
            String[] headers = headers("excel.col.nameRequired", "excel.col.description",
                    "excel.col.categoryRequired", "excel.col.minThreshold", "excel.col.initialStock",
                    "excel.col.initialLocation", "excel.col.initialPrice");
            writeHeader(workbook, sheet, headers);

            Row example = sheet.createRow(1);
            example.createCell(0).setCellValue(t("excel.example.product"));
            example.createCell(1).setCellValue(t("excel.example.description"));
            example.createCell(2).setCellValue(categories.isEmpty() ? "INF" : categories.get(0).getCode());
            example.createCell(3).setCellValue(5);
            example.createCell(4).setCellValue(10);
            example.createCell(5).setCellValue(locations.isEmpty() ? "NKTT" : locations.get(0).getName());
            example.createCell(6).setCellValue(1000);
            autoSize(sheet, headers.length);

            // Feuille d'aide : valeurs acceptées pour les colonnes Catégorie et Lieu.
            Sheet help = workbook.createSheet(t("excel.sheet.allowedValues"));
            writeHeader(workbook, help, new String[]{t("excel.col.categoryCode"), t("excel.col.categoryName"), "",
                    t("excel.col.location")});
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
            write(workbook, response, t("excel.file.productTemplate"));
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
                Integer minThreshold = readInteger(row.getCell(3), t("excel.col.minThreshold"), errors);
                Integer quantity = readInteger(row.getCell(4), t("excel.col.initialStock"), errors);
                Double unitPrice = readDouble(row.getCell(6), t("excel.col.unitPrice"), errors);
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
            Sheet sheet = workbook.createSheet(t("excel.sheet.products"));
            List<String> headers = new ArrayList<>(Arrays.asList(headers("excel.col.reference",
                    "excel.col.legacyReference", "excel.col.name", "excel.col.description", "excel.col.category",
                    "excel.col.totalStock")));
            locations.forEach(l -> headers.add(t("excel.col.stockAt", l.getName())));
            headers.addAll(Arrays.asList(headers("excel.col.minThreshold", "excel.col.pmp",
                    "excel.col.stockValue", "excel.col.inAlert")));
            writeHeader(workbook, sheet, headers.toArray(String[]::new));

            CellStyle money = moneyStyle(workbook);
            String yes = t("excel.yes");
            String no = t("excel.no");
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
                row.createCell(c).setCellValue(p.isInAlert() ? yes : no);
            }
            autoSize(sheet, headers.size());
            write(workbook, response, t("excel.file.products"));
        }
    }

    // ============================================================= mouvements

    public void exportMovements(List<StockMovementResponse> movements, HttpServletResponse response)
            throws IOException {
        try (Workbook workbook = new XSSFWorkbook()) {
            writeMovementsSheet(workbook, movements);
            write(workbook, response, t("excel.file.movements"));
        }
    }

    private void writeMovementsSheet(Workbook workbook, List<StockMovementResponse> movements) {
        Sheet sheet = workbook.createSheet(t("excel.sheet.movements"));
        String[] headers = headers("excel.col.id", "excel.col.date", "excel.col.product", "excel.col.reference",
                "excel.col.type", "excel.col.quantity", "excel.col.location", "excel.col.permit",
                "excel.col.supplierRecipient", "excel.col.unitPrice", "excel.col.value", "excel.col.comment",
                "excel.col.externalReference", "excel.col.user", "excel.col.reverses", "excel.col.reversedBy",
                "excel.col.purchaseOrder");
        writeHeader(workbook, sheet, headers);

        CellStyle money = moneyStyle(workbook);
        String entry = t("excel.type.IN");
        String exit = t("excel.type.OUT");
        int rowIdx = 1;
        for (StockMovementResponse m : movements) {
            Row row = sheet.createRow(rowIdx++);
            row.createCell(0).setCellValue(m.getId());
            row.createCell(1).setCellValue(m.getMovementDate() != null ? m.getMovementDate().format(DATE_FMT) : "");
            row.createCell(2).setCellValue(m.getProductName());
            row.createCell(3).setCellValue(m.getProductReference());
            row.createCell(4).setCellValue(m.getType() == MovementType.IN ? entry : exit);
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
            row.createCell(16).setCellValue(nullToEmpty(m.getPurchaseOrderNumber()));
        }
        autoSize(sheet, headers.length);
    }

    // ============================================================== reporting

    /**
     * Rapport filtré (CDC 3.6) : feuille de totaux, mouvements, synthèses par
     * produit et par permit. Les identifiants (références, codes) restent tels quels.
     */
    public void exportReport(List<StockMovementResponse> movements, ReportSummary summary,
                             LocalDate from, LocalDate to, HttpServletResponse response) throws IOException {
        try (Workbook workbook = new XSSFWorkbook()) {
            CellStyle money = moneyStyle(workbook);
            CellStyle bold = workbook.createCellStyle();
            Font boldFont = workbook.createFont();
            boldFont.setBold(true);
            bold.setFont(boldFont);

            // Feuille 1 : en-tête du rapport et totaux
            Sheet sheet = workbook.createSheet(t("excel.sheet.report"));
            Row title = sheet.createRow(0);
            title.createCell(0).setCellValue(t("excel.report.title"));
            title.getCell(0).setCellStyle(bold);
            sheet.createRow(1).createCell(0).setCellValue(t("excel.report.period",
                    from != null ? from.format(DAY_FMT) : "…", to != null ? to.format(DAY_FMT) : "…"));
            sheet.createRow(2).createCell(0).setCellValue(t("excel.report.generated",
                    LocalDateTime.now().format(DATE_FMT)));

            Row header = sheet.createRow(4);
            String[] totalHeaders = headers("excel.col.indicator", "excel.col.quantity", "excel.col.value");
            for (int i = 0; i < totalHeaders.length; i++) {
                header.createCell(i).setCellValue(totalHeaders[i]);
                header.getCell(i).setCellStyle(bold);
            }
            ReportSummary.Totals totals = summary.totals();
            totalRow(sheet, 5, t("excel.report.entries"), totals.inQuantity(), totals.inValue(), money);
            totalRow(sheet, 6, t("excel.report.exits"), totals.outQuantity(), totals.outValue(), money);
            totalRow(sheet, 7, t("excel.report.net"), totals.netQuantity(), totals.netValue(), money);
            Row count = sheet.createRow(8);
            count.createCell(0).setCellValue(t("excel.report.movementCount"));
            count.createCell(1).setCellValue(totals.movementCount());
            autoSize(sheet, 3);

            // Feuille 2 : mouvements détaillés
            writeMovementsSheet(workbook, movements);

            // Feuilles 3 et 4 : synthèses
            writeSummarySheet(workbook, t("excel.sheet.byProduct"), money,
                    headers("excel.col.reference", "excel.col.product", "excel.col.category"), summary.byProduct());
            writeSummarySheet(workbook, t("excel.sheet.byPermit"), money,
                    headers("excel.col.permit", "excel.col.label"), summary.byPermit());
            writeSummarySheet(workbook, t("excel.sheet.byPurchaseOrder"), money,
                    headers("excel.col.purchaseOrder", "excel.col.supplier"), summary.byPurchaseOrder());

            write(workbook, response, t("excel.file.report"));
        }
    }

    private void totalRow(Sheet sheet, int index, String label, long quantity, double value, CellStyle money) {
        Row row = sheet.createRow(index);
        row.createCell(0).setCellValue(label);
        row.createCell(1).setCellValue(quantity);
        moneyCell(row, 2, value, money);
    }

    private void writeSummarySheet(Workbook workbook, String name, CellStyle money, String[] keyHeaders,
                                   List<ReportSummary.Line> lines) {
        Sheet sheet = workbook.createSheet(name);
        List<String> headers = new ArrayList<>(Arrays.asList(keyHeaders));
        headers.addAll(Arrays.asList(headers("excel.col.movementCount", "excel.col.inQuantity",
                "excel.col.inValue", "excel.col.outQuantity", "excel.col.outValue", "excel.col.netQuantity",
                "excel.col.netValue")));
        writeHeader(workbook, sheet, headers.toArray(String[]::new));
        int rowIdx = 1;
        for (ReportSummary.Line line : lines) {
            Row row = sheet.createRow(rowIdx++);
            int c = 0;
            row.createCell(c++).setCellValue(nullToEmpty(line.key()));
            row.createCell(c++).setCellValue(nullToEmpty(line.label()));
            if (keyHeaders.length > 2) {
                row.createCell(c++).setCellValue(nullToEmpty(line.detail()));
            }
            row.createCell(c++).setCellValue(line.movementCount());
            row.createCell(c++).setCellValue(line.inQuantity());
            moneyCell(row, c++, line.inValue(), money);
            row.createCell(c++).setCellValue(line.outQuantity());
            moneyCell(row, c++, line.outValue(), money);
            row.createCell(c++).setCellValue(line.netQuantity());
            moneyCell(row, c, line.netValue(), money);
        }
        autoSize(sheet, headers.size());
    }

    // ========================================================= bons de commande

    /** Export d'un bon de commande pour envoi au fournisseur (CDC 3.7). Montants en MRU. */
    public void exportPurchaseOrder(PurchaseOrder po, HttpServletResponse response) throws IOException {
        try (Workbook workbook = new XSSFWorkbook()) {
            CellStyle money = moneyStyle(workbook);
            CellStyle bold = workbook.createCellStyle();
            Font boldFont = workbook.createFont();
            boldFont.setBold(true);
            bold.setFont(boldFont);

            Sheet sheet = workbook.createSheet(po.getNumber());
            int r = 0;
            Row title = sheet.createRow(r++);
            title.createCell(0).setCellValue(t("excel.po.title", po.getNumber()));
            title.getCell(0).setCellStyle(bold);
            r++;
            r = info(sheet, r, t("excel.po.supplier"), po.getSupplier().getName()
                    + (po.getSupplier().getNif() != null ? " (NIF " + po.getSupplier().getNif() + ")" : ""));
            if (po.getSupplier().getAddress() != null) {
                r = info(sheet, r, t("excel.col.address"), po.getSupplier().getAddress());
            }
            r = info(sheet, r, t("excel.po.orderDate"), po.getOrderDate().format(DAY_FMT));
            if (po.getExpectedDate() != null) {
                r = info(sheet, r, t("excel.po.expectedDate"), po.getExpectedDate().format(DAY_FMT));
            }
            r = info(sheet, r, t("excel.po.deliveryLocation"), po.getDeliveryLocation().getName());
            if (po.getPermit() != null) {
                r = info(sheet, r, t("excel.col.permit"), po.getPermit().getCode());
            }
            if (po.getComment() != null) {
                r = info(sheet, r, t("excel.col.comment"), po.getComment());
            }
            r++;

            String[] headers = headers("excel.col.reference", "excel.col.product", "excel.col.quantity",
                    "excel.col.unitPrice", "excel.po.amount");
            Row header = sheet.createRow(r++);
            for (int i = 0; i < headers.length; i++) {
                header.createCell(i).setCellValue(headers[i]);
                header.getCell(i).setCellStyle(bold);
            }
            double total = 0;
            for (PurchaseOrderLine line : po.getLines()) {
                double price = Currency.toMru(line.getUnitPrice());
                double amount = price * line.getOrderedQuantity();
                total += amount;
                Row row = sheet.createRow(r++);
                row.createCell(0).setCellValue(line.getProduct().getReference());
                row.createCell(1).setCellValue(line.getProduct().getName());
                row.createCell(2).setCellValue(line.getOrderedQuantity());
                moneyCell(row, 3, price, money);
                moneyCell(row, 4, amount, money);
            }
            Row totalRow = sheet.createRow(r);
            totalRow.createCell(3).setCellValue(t("excel.po.total"));
            totalRow.getCell(3).setCellStyle(bold);
            moneyCell(totalRow, 4, total, money);
            autoSize(sheet, headers.length);
            write(workbook, response, t("excel.file.purchaseOrder", po.getNumber()));
        }
    }

    private int info(Sheet sheet, int rowIndex, String label, String value) {
        Row row = sheet.createRow(rowIndex);
        row.createCell(0).setCellValue(label);
        row.createCell(1).setCellValue(value);
        return rowIndex + 1;
    }

    // ============================================================ fournisseurs

    public void exportSupplierTemplate(HttpServletResponse response) throws IOException {
        try (Workbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet(t("excel.sheet.suppliers"));
            String[] headers = headers("excel.col.nifRequired", "excel.col.nameRequired", "excel.col.phone",
                    "excel.col.email", "excel.col.address");
            writeHeader(workbook, sheet, headers);
            Row example = sheet.createRow(1);
            example.createCell(0).setCellValue("FRS-001");
            example.createCell(1).setCellValue(t("excel.example.supplier"));
            example.createCell(2).setCellValue("+222 XX XX XX XX");
            example.createCell(3).setCellValue("contact@exemple.mr");
            example.createCell(4).setCellValue(t("excel.example.address"));
            autoSize(sheet, headers.length);
            write(workbook, response, t("excel.file.supplierTemplate"));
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
            Sheet sheet = workbook.createSheet(t("excel.sheet.permits"));
            String[] headers = headers("excel.col.permitIdRequired", "excel.col.label", "excel.col.activeYesNo");
            writeHeader(workbook, sheet, headers);
            Row example = sheet.createRow(1);
            example.createCell(0).setCellValue("PERMIT-001");
            example.createCell(1).setCellValue(t("excel.example.permitLabel"));
            example.createCell(2).setCellValue(t("excel.yes"));
            autoSize(sheet, headers.length);
            write(workbook, response, t("excel.file.permitTemplate"));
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
                boolean isActive = active == null || !FALSE_VALUES.contains(active.toLowerCase(Locale.ROOT));
                rows.add(new PermitService.PermitImportRow(i + 1, readString(row.getCell(0)),
                        readString(row.getCell(1)), isActive));
            }
        }
        return rows;
    }

    // ================================================================= outils

    private String t(String code, Object... args) {
        return messages.get(code, args);
    }

    private String[] headers(String... codes) {
        return Arrays.stream(codes).map(this::t).toArray(String[]::new);
    }

    private Workbook open(MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "error.excel.empty");
        }
        try {
            return WorkbookFactory.create(file.getInputStream());
        } catch (IOException | RuntimeException e) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "error.excel.unreadable");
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
        Double value = readNumber(cell, column, errors);
        if (value == null) {
            return null;
        }
        if (value != Math.rint(value)) {
            errors.add(t("error.import.integerExpected", column));
            return null;
        }
        return value.intValue();
    }

    private Double readDouble(Cell cell, String column, List<String> errors) {
        return readNumber(cell, column, errors);
    }

    private Double readNumber(Cell cell, String column, List<String> errors) {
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
            return Double.parseDouble(text.replace(" ", "").replace(",", "."));
        } catch (NumberFormatException e) {
            errors.add(t("error.import.numberExpected", column, text));
            return null;
        }
    }
}
