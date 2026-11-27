package com.bosskin.service.excel;

import com.bosskin.entity.account.User;
import com.bosskin.entity.excel.ExcelHistory;
import com.bosskin.entity.excel.ExcelHistory.HistoryType;
import com.bosskin.repository.company.DepartmentRepository;
import com.bosskin.repository.excel.ExcelHistoryRepository;
import com.bosskin.util.*;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Universal export/import kiểu Matrixify:
 * - Export: 1 file Excel, mỗi entity = 1 sheet, có cột Command để hướng dẫn user
 * - Preview: đọc file → trả về diff JSON per sheet
 * - Import: đọc cột Command → xử lý → trả về file Excel kết quả có cột Status/Message
 *           + header X-Import-Summary: {"ok":N,"error":M,"skip":K}
 */
@Service
@RequiredArgsConstructor
public class UniversalExcelService {

    private final List<ExcelEntityDescriptor<?>> descriptors;
    private final org.springframework.beans.factory.ObjectProvider<DynamicExcelTypes> dynamicTypes;
    private final ExcelI18n excelI18n;
    private final DepartmentRepository deptRepo;
    private final ExcelHistoryRepository historyRepo;
    private final ExcelHistoryHelper historyHelper;
    private final com.bosskin.core.AccountDirectory accountDirectory;

    // ─── EXPORT ──────────────────────────────────────────────────────────────

    public ResponseEntity<byte[]> exportAll(Long companyId, Long userId,
                                             java.util.Locale locale,
                                             ExportRequest req,
                                             Set<String> allowedTypes) {
        List<String> types = req != null ? req.types() : null;
        if (types != null && types.stream().anyMatch(t -> !allowedTypes.contains(t))) {
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.FORBIDDEN, "error.permission.denied");
        }
        List<ExcelEntityDescriptor<?>> targets = filterDescriptors(companyId, types).stream()
            .filter(d -> allowedTypes.contains(d.type()))
            .toList();
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            CellStyle headerStyle   = buildHeaderStyle(wb);
            CellStyle roHeaderStyle = buildReadOnlyHeaderStyle(wb);
            CellStyle cmdStyle      = buildCommandStyle(wb);
            CellStyle dataStyle     = buildDataStyle(wb);
            CellStyle roDataStyle   = buildReadOnlyDataStyle(wb);
            CellStyle wrapStyle     = buildWrapStyle(wb, false);
            CellStyle roWrapStyle   = buildWrapStyle(wb, true);

            for (ExcelEntityDescriptor<?> desc : targets) {
                List<String> selCols  = req != null ? req.columnsFor(desc.type())   : null;
                Map<String, String> filters = req != null ? req.filtersFor(desc.type()) : Map.of();
                writeSheet(wb, desc, companyId, userId, locale,
                           selCols, filters, headerStyle, roHeaderStyle, cmdStyle, dataStyle, roDataStyle, wrapStyle, roWrapStyle);
            }

            String filenameKey = excelI18n.resolve("excel.file.universal", locale);
            byte[] bytes = toBytes(wb);
            ResponseEntity<byte[]> response = ExcelUtils.buildFileResponse(filenameKey, bytes);
            String moduleStr = targets.stream().map(ExcelEntityDescriptor::type)
                    .collect(java.util.stream.Collectors.joining(","));
            historyHelper.save(companyId, userId, HistoryType.EXPORT, moduleStr,
                    filenameKey + ".xlsx", bytes, null, null, null);
            return response;
        } catch (IOException e) {
            throw new RuntimeException("error.excel.export_failed", e);
        }
    }

    /** File mẫu Excel chung: sheet các module nhập được (chỉ tiêu đề, cột Lệnh) + sheet hướng dẫn. */
    public ResponseEntity<byte[]> template(Long companyId, java.util.Locale locale, List<String> types, Set<String> allowedTypes) {
        if (types != null && types.stream().anyMatch(t -> !allowedTypes.contains(t))) {
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.FORBIDDEN, "error.permission.denied");
        }
        List<ExcelTemplate.SheetSpec> specs = filterDescriptors(companyId, types).stream()
            .filter(d -> allowedTypes.contains(d.type()) && d.importable())
            .map(d -> new ExcelTemplate.SheetSpec(excelI18n.resolve(d.sheetKey(), locale),
                ExcelTemplate.importable(columnsOf(d)), true))
            .toList();
        byte[] bytes = ExcelTemplate.build(specs, List.of("excel.template.step.universal1", "excel.template.step.universal2",
            "excel.template.step.universal3", "excel.template.step.universal4"), excelI18n, locale);
        return ExcelUtils.buildFileResponse(ExcelTemplate.filename("excel.file.universal", excelI18n, locale), bytes);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static List<com.bosskin.util.ExcelColumn<Object>> columnsOf(ExcelEntityDescriptor<?> d) {
        return (List) d.columns();
    }

    @SuppressWarnings("unchecked")
    private <T> void writeSheet(XSSFWorkbook wb, ExcelEntityDescriptor<T> desc,
                                 Long companyId, Long userId, java.util.Locale locale,
                                 List<String> selectedColumnKeys,
                                 Map<String, String> filters,
                                 CellStyle headerStyle, CellStyle roHeaderStyle,
                                 CellStyle cmdStyle, CellStyle dataStyle, CellStyle roDataStyle,
                                 CellStyle wrapStyle, CellStyle roWrapStyle) {
        String sheetName = sanitize(excelI18n.resolve(desc.sheetKey(), locale));
        Sheet sheet = wb.createSheet(sheetName);

        CellStyle moneyStyle   = buildMoneyStyle(wb);
        CellStyle decimalStyle = buildDecimalStyle(wb);
        CellStyle integerStyle = buildIntegerStyle(wb);

        List<ExcelColumn<T>> cols = selectColumns(desc, selectedColumnKeys, true);

        String cmdHeader = excelI18n.resolve("excel.col.command", locale);

        boolean tiered = ExcelHeaderTiers.any(cols);
        int dataStart = tiered ? ExcelHeaderTiers.ROWS : 1;

        if (tiered) {
            // Tiêu đề 2 tầng (nhóm gộp ngang, cột lẻ gộp dọc), dữ liệu từ dòng thứ 3
            ExcelHeaderTiers.write(sheet, true, cmdHeader, cols,
                col -> col.isI18n() ? excelI18n.resolve(col.getHeaderKey(), locale) : (col.getHeader() != null ? col.getHeader() : ""), headerStyle);
            sheet.setColumnWidth(0, 14 * 256);
            for (int c = 0; c < cols.size(); c++) {
                ExcelColumn<T> col = cols.get(c);
                sheet.setColumnWidth(c + 1, 22 * 256);
                sheet.setDefaultColumnStyle(c + 1, defaultColumnStyle(col, dataStyle, moneyStyle, decimalStyle, integerStyle));
            }
        } else {
            Row hRow = sheet.createRow(0);
            hRow.setHeight((short) 500);
            Cell cmdCell = hRow.createCell(0);
            cmdCell.setCellValue(cmdHeader);
            cmdCell.setCellStyle(headerStyle);
            sheet.setColumnWidth(0, 14 * 256);

            for (int c = 0; c < cols.size(); c++) {
                Cell cell = hRow.createCell(c + 1);
                ExcelColumn<T> col = cols.get(c);
                cell.setCellValue(col.isI18n()
                    ? excelI18n.resolve(col.getHeaderKey(), locale)
                    : (col.getHeader() != null ? col.getHeader() : ""));
                cell.setCellStyle(col.isImportable() ? headerStyle : roHeaderStyle);
                sheet.setColumnWidth(c + 1, 22 * 256);
                // D9: ô gõ thêm ở cột chữ giữ định dạng Text (không mất số 0 đầu); mọi cột đều có viền ở vùng ô trống
                sheet.setDefaultColumnStyle(c + 1, defaultColumnStyle(col, dataStyle, moneyStyle, decimalStyle, integerStyle));
            }
        }

        // Load data với filters
        List<T> rows = desc.loadForExport(companyId, userId, filters);
        for (int r = 0; r < rows.size(); r++) {
            Row row = sheet.createRow(r + dataStart);
            Cell c0 = row.createCell(0);
            c0.setCellValue("MERGE");
            c0.setCellStyle(cmdStyle);

            T data = rows.get(r);
            for (int c = 0; c < cols.size(); c++) {
                Cell cell = row.createCell(c + 1);
                ExcelColumn<T> col = cols.get(c);
                Object val = col.getValue(data);
                ExcelColumn.ColType colType = col.getColType();
                if (val != null && !val.toString().isBlank()
                        && colType != ExcelColumn.ColType.TEXT) {
                    try {
                        double num = Double.parseDouble(val.toString().replace(",", ""));
                        cell.setCellValue(num);
                        cell.setCellStyle(switch (colType) {
                            case MONEY   -> moneyStyle;
                            case DECIMAL -> decimalStyle;
                            case INTEGER -> integerStyle;
                            default      -> dataStyle;
                        });
                        continue;
                    } catch (NumberFormatException ignored) {}
                }
                String strVal = val != null ? val.toString() : "";
                if (!strVal.isEmpty()) cell.setCellValue(strVal);
                boolean multiline = strVal.contains("\n");
                if (col.isImportable()) {
                    cell.setCellStyle(multiline ? wrapStyle : dataStyle);
                } else {
                    cell.setCellStyle(multiline ? roWrapStyle : roDataStyle);
                }
            }
        }

        sheet.createFreezePane(1, dataStart);
        addCommandDropdown(wb, sheet, rows.size(), dataStart);
    }

    /**
     * Kiểu mặc định của cột (áp cho mọi ô chưa có giá trị, kể cả hàng gõ thêm bên dưới): cột chữ / chỉ đọc dùng kiểu có viền (cột chỉ đọc
     * không tô nền xám ở vùng ô trống), cột số dùng đúng kiểu số của nó — để mọi cột cùng viền, không cột nào trống trơn.
     */
    private static CellStyle defaultColumnStyle(ExcelColumn<?> col, CellStyle dataStyle, CellStyle moneyStyle,
                                                CellStyle decimalStyle, CellStyle integerStyle) {
        if (!col.isImportable()) return dataStyle;
        return switch (col.getColType()) {
            case MONEY -> moneyStyle;
            case DECIMAL -> decimalStyle;
            case INTEGER -> integerStyle;
            default -> dataStyle;
        };
    }

    /**
     * Cột xuất của một loại: theo {@code selectedColumnKeys} (null / rỗng = cột hiện mặc định); cột ẩn (mã nội bộ để nhập lại) đứng
     * đầu khi {@code withHidden}. Dùng chung cho file Excel xuất và gói cho AI để hai nơi luôn cùng bộ cột.
     */
    private <T> List<ExcelColumn<T>> selectColumns(ExcelEntityDescriptor<T> desc, List<String> selectedColumnKeys, boolean withHidden) {
        List<ExcelColumn<T>> allCols = desc.columns();
        List<ExcelColumn<T>> visibleCols;
        if (selectedColumnKeys != null && !selectedColumnKeys.isEmpty()) {
            Set<String> selected = new HashSet<>(selectedColumnKeys);
            visibleCols = allCols.stream()
                .filter(c -> !c.isHidden() && selected.contains(c.getColumnKey()))
                .collect(Collectors.toList());
            if (visibleCols.isEmpty()) visibleCols = allCols.stream()
                .filter(c -> !c.isHidden() && c.isDefaultVisible())
                .collect(Collectors.toList());
        } else {
            visibleCols = allCols.stream()
                .filter(c -> !c.isHidden() && c.isDefaultVisible())
                .collect(Collectors.toList());
        }
        List<ExcelColumn<T>> cols = new ArrayList<>();
        if (withHidden) cols.addAll(allCols.stream().filter(ExcelColumn::isHidden).toList());
        cols.addAll(visibleCols);
        return cols;
    }

    /** Một cột của bảng xuất (cho gói AI). */
    public record TableColumn(String key, String label, boolean importable, boolean money, String example, String note) {}

    /** Bảng xuất của một loại: cột + dòng (khoá cột → chữ; ô trống bỏ qua). */
    public record ExportTable(List<TableColumn> columns, List<Map<String, String>> rows, int total) {}

    /**
     * Xuất một loại dưới dạng bảng chữ đúng như file Excel (cùng cột mặc định, cùng bộ lọc và phạm vi quyền của descriptor, cùng cách
     * chuyển giá trị thành chữ) — gói cho AI dùng hàm này nên không có đường dữ liệu riêng. Cột ẩn (mã nội bộ) không đưa vào.
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public ExportTable exportTable(String type, Long companyId, Long userId, Map<String, String> filters,
                                   java.util.Locale locale, boolean withRows, boolean includeMoney, int maxRows) {
        ExcelEntityDescriptor<Object> desc = (ExcelEntityDescriptor<Object>) all(companyId).stream()
            .filter(d -> d.type().equals(type)).findFirst().orElseThrow();
        List<ExcelColumn<Object>> cols = selectColumns(desc, null, false);
        List<TableColumn> meta = new ArrayList<>();
        for (ExcelColumn<Object> c : cols) {
            String label = c.isI18n() ? excelI18n.resolve(c.getHeaderKey(), locale) : (c.getHeader() == null ? "" : c.getHeader());
            String ex = "", note = "";
            if (c.isI18n() && c.getHeaderKey().startsWith("excel.col.")) {
                String tail = c.getHeaderKey().substring("excel.col.".length());
                String k1 = "excel.example." + tail, k2 = "excel.note." + tail;
                String v1 = excelI18n.resolve(k1, locale), v2 = excelI18n.resolve(k2, locale);
                ex = v1.equals(k1) ? "" : v1;
                note = v2.equals(k2) ? "" : v2;
            }
            meta.add(new TableColumn(c.getColumnKey(), label, c.isImportable(), c.getColType() == ExcelColumn.ColType.MONEY, ex, note));
        }
        List<Map<String, String>> out = new ArrayList<>();
        int total = 0;
        if (withRows) {
            List<Object> rows = (List<Object>) desc.loadForExport(companyId, userId, filters == null ? Map.of() : filters);
            total = rows.size();
            for (Object row : rows.subList(0, Math.min(rows.size(), maxRows))) {
                Map<String, String> m = new LinkedHashMap<>();
                for (ExcelColumn<Object> c : cols) {
                    if (!includeMoney && c.getColType() == ExcelColumn.ColType.MONEY) continue;
                    Object v = c.getValue(row);
                    if (v != null && !v.toString().isBlank()) m.put(c.getColumnKey(), v.toString());
                }
                out.add(m);
            }
        }
        return new ExportTable(meta, out, total);
    }

    // ─── SEARCH FOR PICK ─────────────────────────────────────────────────────

    public List<ExcelEntityDescriptor.PickItem> searchForPick(
            Long companyId, Long userId, String module, String q, Set<String> allowedTypes) {
        return all(companyId).stream()
            .filter(d -> d.type().equals(module) && allowedTypes.contains(d.type()))
            .findFirst()
            .map(d -> d.searchForPick(companyId, userId, q))
            .orElse(List.of());
    }

    // ─── META (column defs + filters cho UI) ────────────────────────────────

    /**
     * Trả về metadata để frontend render UI chọn cột + filter.
     * Response: { "employee": { columns: [...], filters: [...] }, ... }
     */
    public Map<String, ExportMeta> getExportMeta(Long companyId, java.util.Locale locale, Set<String> allowedTypes) {
        List<DeptItem> departments = deptRepo.findByCompanyIdOrderByLevelAscNameAsc(companyId)
            .stream()
            .map(d -> new DeptItem(d.getId(), d.getName(), d.getCode(),
                d.getParent() != null ? d.getParent().getId() : null, d.getLevel()))
            .collect(Collectors.toList());

        Map<String, ExportMeta> result = new LinkedHashMap<>();
        for (ExcelEntityDescriptor<?> desc : all(companyId)) {
            if (!allowedTypes.contains(desc.type())) continue;
            // Hidden columns không hiện trong dialog chọn cột
            List<ColumnMeta> cols = desc.columns().stream()
                .filter(col -> !col.isHidden())
                .map(col -> new ColumnMeta(
                    col.getColumnKey(),
                    col.isI18n() ? excelI18n.resolve(col.getHeaderKey(), locale) : col.getHeader(),
                    col.getGroup(),
                    col.isDefaultVisible(),
                    col.isImportable(),
                    col.isRequired()
                )).collect(Collectors.toList());
            List<FilterDefinition> filters = desc.filterDefinitions(companyId);
            result.put(desc.type(), new ExportMeta(cols, filters, departments, excelI18n.resolve(desc.sheetKey(), locale)));
        }
        return result;
    }

    public record ColumnMeta(String key, String label, String group,
                              boolean defaultVisible, boolean importable, boolean required) {}
    public record DeptItem(Long id, String name, String code, Long parentId, int level) {}
    /** {@code label}: tên hiển thị của loại (tên sheet; với loại động là tên do công ty đặt, vd. tên bảng dữ liệu). */
    public record ExportMeta(List<ColumnMeta> columns, List<FilterDefinition> filters,
                              List<DeptItem> departments, String label) {}

    // ─── QUICK SETUP: dòng nhập tại chỗ → file Excel trong bộ nhớ ────────────

    public static final int MAX_QUICK_ROWS = 500;

    /**
     * Thiết lập nhanh: dựng file Excel (một sheet, cột Lệnh = MERGE) từ các dòng người dùng nhập trực tiếp (khoá cột → giá trị),
     * để xem trước / nhập đi qua ĐÚNG đường của nhập file — cùng kiểm tra mã trùng, phạm vi quyền, tạo tài khoản.
     * Chỉ nhận cột nhập được của module; dòng trống hoàn toàn bị bỏ qua.
     */
    public byte[] workbookFromRows(String type, List<Map<String, String>> rows, java.util.Locale locale, Set<String> allowedTypes) {
        Map<String, List<Map<String, String>>> one = new LinkedHashMap<>();
        one.put(type, rows);
        return workbookFromMultiRows(one, locale, allowedTypes);
    }

    /**
     * Như {@link #workbookFromRows} nhưng nhiều loại trong cùng một file (mỗi loại một sheet) — gói AI trả về nhiều loại một lúc;
     * xem trước / nhập sau đó đi qua đúng đường nhập file (thứ tự theo {@code @Order} của descriptor, mã do sheet trước tạo coi là có).
     */
    public byte[] workbookFromMultiRows(Map<String, List<Map<String, String>>> rowsByType, java.util.Locale locale, Set<String> allowedTypes) {
        if (rowsByType == null || rowsByType.isEmpty()) {
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.BAD_REQUEST, "error.excel.file_empty");
        }
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            for (Map.Entry<String, List<Map<String, String>>> e : rowsByType.entrySet()) {
                addRowsSheet(wb, e.getKey(), e.getValue(), locale, allowedTypes);
            }
            return toBytes(wb);
        } catch (IOException e) {
            throw new RuntimeException("error.excel.import_failed", e);
        }
    }

    private void addRowsSheet(XSSFWorkbook wb, String type, List<Map<String, String>> rows, java.util.Locale locale, Set<String> allowedTypes) {
        if (type == null || !allowedTypes.contains(type)) {
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.FORBIDDEN, "error.permission.denied");
        }
        ExcelEntityDescriptor<?> desc = descriptors.stream()
            .filter(d -> d.type().equals(type) && d.importable()).findFirst()
            .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.FORBIDDEN, "error.permission.denied"));
        if (rows == null || rows.isEmpty()) {
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.BAD_REQUEST, "error.excel.file_empty");
        }
        if (rows.size() > MAX_QUICK_ROWS) {
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.BAD_REQUEST, "error.excel.too_many_rows|" + MAX_QUICK_ROWS);
        }
        // Chỉ ghi tiêu đề cho cột CÓ dữ liệu ở ít nhất một dòng: nhập có cột "có mặt" mà ô trống = xoá giá trị đang lưu
        // (đúng cho vòng xuất → sửa → nhập), nên bảng nhập tại chỗ không được đưa cả cột chưa gõ vào — nếu không, gõ trùng mã
        // một nhân viên đã có chỉ kèm tên sẽ xoá điện thoại, ngày sinh, địa chỉ… của người đó.
        Set<String> usedKeys = new HashSet<>();
        for (Map<String, String> row : rows) {
            if (row == null) continue;
            row.forEach((k, v) -> { if (v != null && !v.isBlank()) usedKeys.add(k); });
        }
        List<com.bosskin.util.ExcelColumn<Object>> cols = columnsOf(desc).stream()
            .filter(c -> c.isImportable() && !c.isHidden() && usedKeys.contains(c.getColumnKey())).toList();
        Sheet sheet = wb.createSheet(sanitize(excelI18n.resolve(desc.sheetKey(), locale)));
        Row header = sheet.createRow(0);
        header.createCell(0).setCellValue(excelI18n.resolve("excel.col.command", locale));
        for (int i = 0; i < cols.size(); i++) {
            com.bosskin.util.ExcelColumn<Object> c = cols.get(i);
            header.createCell(i + 1).setCellValue(c.isI18n() ? excelI18n.resolve(c.getHeaderKey(), locale) : c.getHeader());
        }
        int r = 1;
        for (Map<String, String> row : rows) {
            if (row == null || row.values().stream().allMatch(v -> v == null || v.isBlank())) continue;
            Row out = sheet.createRow(r++);
            out.createCell(0).setCellValue("MERGE");
            for (int i = 0; i < cols.size(); i++) {
                String v = row.get(cols.get(i).getColumnKey());
                if (v != null && !v.isBlank()) out.createCell(i + 1).setCellValue(v.trim());
            }
        }
        if (r == 1) {
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.BAD_REQUEST, "error.excel.file_empty");
        }
    }

    // ─── PREVIEW ─────────────────────────────────────────────────────────────

    public Map<String, List<UniversalImportDiff>> previewImport(
            Long companyId, Long userId, byte[] fileBytes, Set<String> allowedTypes) {
        Map<String, List<UniversalImportDiff>> result = new LinkedHashMap<>();
        try (InputStream is = new ByteArrayInputStream(fileBytes);
             XSSFWorkbook wb = new XSSFWorkbook(is)) {
            Map<String, Set<String>> pending = pendingCodes(wb);
            // Công thức trong file có thể dùng biến Global mà sheet Biến số của CÙNG file sẽ tạo
            com.bosskin.util.ImportContext.setPending(pending);

            for (ExcelEntityDescriptor<?> desc : all(companyId)) {
                if (!desc.importable()) continue;
                String sheetName = findSheet(wb, desc.sheetKey());
                if (sheetName == null) continue;
                requireImportAllowed(desc, allowedTypes);
                Sheet sheet = wb.getSheet(sheetName);
                List<UniversalImportDiff> diffs = previewSheet(sheet, desc, companyId, userId);
                result.put(desc.type(), resolvePending(diffs, pending));
            }
        } catch (IOException e) {
            throw new RuntimeException("error.excel.import_failed", e);
        } finally {
            com.bosskin.util.ImportContext.clear();
        }
        return result;
    }

    @SuppressWarnings("unchecked")
    private <T> List<UniversalImportDiff> previewSheet(Sheet sheet,
                                                         ExcelEntityDescriptor<T> desc,
                                                         Long companyId, Long userId) {
        List<ExcelEntityDescriptor.RowWithCommand<T>> rows = readRows(sheet, desc);
        List<SheetImportResult.RowResult> results = desc.importRows(companyId, userId, rows, true);
        List<UniversalImportDiff> diffs = new ArrayList<>();
        for (int i = 0; i < results.size(); i++) {
            SheetImportResult.RowResult r = results.get(i);
            ExcelEntityDescriptor.RowWithCommand<T> rw = i < rows.size() ? rows.get(i) : null;
            String id = rw != null ? desc.getIdentifier(rw.data()) : "";
            String action = rw != null && rw.command() != null ? rw.command().name() : r.status();
            boolean isError = r.status().equals("ERROR");
            boolean isWarn  = r.status().equals("WARN");
            String msg = r.message();
            if (!isError && !isWarn && "preview.noChange".equals(msg)) continue;
            if ("SKIP".equals(r.status())) continue;
            String summary  = (!isError && !isWarn && msg != null && !msg.isBlank()) ? msg : null;
            String errorMsg = (isError || isWarn) ? msg : null;
            String diffAction = isWarn ? "WARN" : action;
            diffs.add(new UniversalImportDiff(r.rowNum(), diffAction, id, summary, errorMsg));
        }
        return diffs;
    }

    // Xem trước chạy từng sheet trên dữ liệu hiện có, còn nhập thật đi theo @Order (phòng ban → … → nhân viên → phân ca):
    // dòng tham chiếu mã mà sheet trước CÙNG FILE sẽ tạo (CREATE / MERGE) thì không phải lỗi — vd. file mẫu điền cả phòng ban
    // lẫn nhân viên. Bảng: tiền tố mã lỗi → (sheet tạo mã, cột mã).
    private static final Map<String, String[]> CORE_PENDING_REFS = Map.ofEntries(
        Map.entry("error.import.department_missing|", new String[]{"excel.sheet.department.list", "excel.col.department.code"}),
        Map.entry("error.import.parent_department_missing|", new String[]{"excel.sheet.department.list", "excel.col.department.code"}),
        Map.entry("error.import.position_department_missing|", new String[]{"excel.sheet.department.list", "excel.col.department.code"}),
        Map.entry("error.import.position_missing|", new String[]{"excel.sheet.position.list", "excel.col.position.code"}));

    /** Bảng của lõi + bảng do các module khai báo ({@code FeatureModule.excelPendingRefs()}). */
    private static Map<String, String[]> pendingRefs() {
        Map<String, String[]> all = new LinkedHashMap<>(CORE_PENDING_REFS);
        all.putAll(com.bosskin.core.CompanyFeatures.excelPendingRefs());
        return all;
    }

    /** Sheet key → mã (viết hoa) mà file sẽ tạo / cập nhật bằng CREATE hoặc MERGE. */
    private Map<String, Set<String>> pendingCodes(XSSFWorkbook wb) {
        Map<String, Set<String>> out = new HashMap<>();
        for (String[] ref : pendingRefs().values()) {
            if (out.containsKey(ref[0])) continue;
            Set<String> codes = new HashSet<>();
            out.put(ref[0], codes);
            Sheet sh = findSheetInWb(wb, ref[0]);
            if (sh == null || sh.getRow(0) == null) continue;
            FormulaEvaluator ev = wb.getCreationHelper().createFormulaEvaluator();
            int cmdCol = -1, codeCol = -1;
            for (Cell c : sh.getRow(0)) {
                String h = readCell(ev, c).trim();
                if (excelI18n.allValues("excel.col.command").contains(h)) cmdCol = c.getColumnIndex();
                if (excelI18n.allValues(ref[1]).contains(h)) codeCol = c.getColumnIndex();
            }
            if (cmdCol < 0 || codeCol < 0) continue;
            for (int r = 1; r <= sh.getLastRowNum(); r++) {
                Row row = sh.getRow(r);
                if (row == null) continue;
                ImportCommand cmd = ImportCommand.parse(readCell(ev, row.getCell(cmdCol)));
                String code = readCell(ev, row.getCell(codeCol)).trim();
                if ((cmd == ImportCommand.CREATE || cmd == ImportCommand.MERGE) && !code.isEmpty())
                    codes.add(code.toUpperCase());
            }
        }
        return out;
    }

    private static List<UniversalImportDiff> resolvePending(List<UniversalImportDiff> diffs, Map<String, Set<String>> pending) {
        List<UniversalImportDiff> out = new ArrayList<>(diffs.size());
        for (UniversalImportDiff d : diffs) {
            String err = d.error();
            UniversalImportDiff fixed = d;
            if (err != null) {
                for (var e : pendingRefs().entrySet()) {
                    if (!err.startsWith(e.getKey())) continue;
                    String rest = err.substring(e.getKey().length());
                    String code = (rest.contains("|") ? rest.substring(0, rest.indexOf('|')) : rest).trim().toUpperCase();
                    if (pending.getOrDefault(e.getValue()[0], Set.of()).contains(code))
                        fixed = new UniversalImportDiff(d.rowNum(), d.action(), d.identifier(), null, null);
                    break;
                }
            }
            out.add(fixed);
        }
        return out;
    }

    // ─── IMPORT ──────────────────────────────────────────────────────────────

    public ResponseEntity<byte[]> importAll(Long companyId, Long userId,
                                             byte[] fileBytes, java.util.Locale locale,
                                             Set<String> allowedTypes) {
        Map<String, SheetImportResult> allResults = new LinkedHashMap<>();

        try (InputStream is = new ByteArrayInputStream(fileBytes);
             XSSFWorkbook sourceWb = new XSSFWorkbook(is)) {

            // Kiểm quyền TẤT CẢ sheet trước khi ghi bất kỳ sheet nào (không áp một phần rồi mới trả 403)
            Map<ExcelEntityDescriptor<?>, String> toImport = new LinkedHashMap<>();
            for (ExcelEntityDescriptor<?> desc : all(companyId)) {
                if (!desc.importable()) continue;
                String sheetName = findSheet(sourceWb, desc.sheetKey());
                if (sheetName == null) continue;
                requireImportAllowed(desc, allowedTypes);
                toImport.put(desc, sheetName);
            }
            for (Map.Entry<ExcelEntityDescriptor<?>, String> e : toImport.entrySet()) {
                ExcelEntityDescriptor<?> desc = e.getKey();
                Sheet sheet = sourceWb.getSheet(e.getValue());
                SheetImportResult sheetResult = importSheet(sheet, desc, companyId, userId);
                allResults.put(desc.type(), sheetResult);
            }
        } catch (IOException e) {
            throw new RuntimeException("error.excel.import_failed", e);
        }

        // Build result Excel file — copy input + thêm 2 cột Status/Message
        byte[] resultBytes = buildResultFile(fileBytes, allResults, locale);

        // Summary header
        long totalOk    = allResults.values().stream().mapToLong(SheetImportResult::okCount).sum();
        long totalError = allResults.values().stream().mapToLong(SheetImportResult::errorCount).sum();
        long totalSkip  = allResults.values().stream().mapToLong(SheetImportResult::skipCount).sum();
        String summary = String.format("{\"ok\":%d,\"error\":%d,\"skip\":%d}", totalOk, totalError, totalSkip);

        String ts = com.bosskin.core.CompanyZone.now()
                .format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd-HHmm"));
        // Nhiều loại cùng lúc: tên file chỉ ghi tối đa 3 loại (cột filename dài hữu hạn), đầy đủ vẫn nằm ở cột module của lịch sử
        String moduleSlug = allResults.size() > 3 ? "nhieu-loai" : allResults.keySet().stream()
                .collect(java.util.stream.Collectors.joining("-"));
        String filenameKey = excelI18n.resolve("excel.file.universal.result", locale)
                + "-" + moduleSlug + "-" + ts;
        String importModuleStr = String.join(",", allResults.keySet());
        historyHelper.save(companyId, userId, HistoryType.IMPORT, importModuleStr,
                filenameKey + ".xlsx", resultBytes,
                (int) totalOk, (int) totalError, (int) totalSkip);

        ResponseEntity<byte[]> base = ExcelUtils.buildFileResponse(filenameKey, resultBytes);
        return ResponseEntity.status(base.getStatusCode())
            .headers(base.getHeaders())
            .header("X-Import-Summary", summary)
            .header("Access-Control-Expose-Headers", "X-Import-Summary")
            .body(base.getBody());
    }

    // ─── HISTORY ─────────────────────────────────────────────────────────────

    public record HistoryWithPerformer(ExcelHistory history, String performedBy) {}

    public List<HistoryWithPerformer> getHistory(Long companyId) {
        return withPerformers(historyRepo.findWithPerformerByCompanyId(companyId, PageRequest.of(0, 20)));
    }

    /** Người thực hiện = họ tên người gắn với tài khoản (do module nhân sự cung cấp), không có thì email, không có nữa thì "System". */
    private List<HistoryWithPerformer> withPerformers(List<Object[]> rows) {
        Map<Long, String> names = accountDirectory.displayNamesOf(rows.stream()
            .map(r -> ((ExcelHistory) r[0]).getUserId()).filter(java.util.Objects::nonNull).collect(Collectors.toSet()));
        return rows.stream().map(r -> {
            ExcelHistory h = (ExcelHistory) r[0];
            return new HistoryWithPerformer(h, h.getUserId() != null && names.containsKey(h.getUserId()) ? names.get(h.getUserId()) : (String) r[1]);
        }).toList();
    }

    public record HistoryPage(List<HistoryWithPerformer> items, long total) {}

    /** Chỉ lịch sử do chính {@code userId} xuất / nhập: tệp xuất có thể chứa dữ liệu mà người khác không có quyền xem (lương...). */
    public HistoryPage getHistoryPaged(Long companyId, Long userId, String type, String module,
                                       java.time.LocalDate dateFrom, java.time.LocalDate dateTo,
                                       int page, int size,
                                       java.util.function.Predicate<ExcelHistory> canSeeOthers) {
        HistoryType historyType = null;
        if (type != null && !type.isBlank()) {
            try { historyType = HistoryType.valueOf(type.toUpperCase()); } catch (Exception ignored) {}
        }
        String moduleFilter = (module != null && !module.isBlank()) ? module : null;
        if (canSeeOthers != null) {
            // Của mình + file xuất của người khác mà người này đủ quyền tải. Quét từng lô 200 dòng (mới → cũ) tới hết trong khoảng ngày lọc
            // (tối đa 5000 dòng) nên không bỏ sót file cũ; tổng số là số file thật sự hiện cho người này.
            List<HistoryWithPerformer> all = new java.util.ArrayList<>();
            final int batch = 200, maxRows = 5000;
            for (int pg = 0; pg * batch < maxRows; pg++) {
                List<Object[]> rows = historyRepo.findOwnOrExports(companyId, userId, historyType, moduleFilter, dateFrom, dateTo, PageRequest.of(pg, batch));
                List<Object[]> visible = new java.util.ArrayList<>();
                for (Object[] r : rows) {
                    ExcelHistory h = (ExcelHistory) r[0];
                    if ((userId != null && userId.equals(h.getUserId())) || canSeeOthers.test(h)) visible.add(r);
                }
                all.addAll(withPerformers(visible));
                if (rows.size() < batch) break;
            }
            int from = Math.min(all.size(), page * size);
            return new HistoryPage(new java.util.ArrayList<>(all.subList(from, Math.min(all.size(), from + size))), all.size());
        }
        Page<Object[]> pageResult = historyRepo.findWithFilters(
            companyId, userId, historyType, moduleFilter, dateFrom, dateTo,
            PageRequest.of(page, size));
        List<HistoryWithPerformer> items = withPerformers(pageResult.getContent());
        return new HistoryPage(items, pageResult.getTotalElements());
    }

    @SuppressWarnings("unchecked")
    private <T> SheetImportResult importSheet(Sheet sheet, ExcelEntityDescriptor<T> desc,
                                               Long companyId, Long userId) {
        List<ExcelEntityDescriptor.RowWithCommand<T>> rows = readRows(sheet, desc);
        List<SheetImportResult.RowResult> results = desc.importRows(companyId, userId, rows, false);
        return new SheetImportResult(desc.sheetKey(), results);
    }

    // ─── BUILD RESULT FILE ───────────────────────────────────────────────────

    private byte[] buildResultFile(byte[] original, Map<String, SheetImportResult> allResults,
                                    java.util.Locale locale) {
        try (InputStream is = new ByteArrayInputStream(original);
             XSSFWorkbook wb = new XSSFWorkbook(is)) {

            String statusHeader  = excelI18n.resolve("excel.col.status",  locale);
            String messageHeader = excelI18n.resolve("excel.col.message", locale);

            CellStyle okStyle   = buildResultStyle(wb, new byte[]{(byte)0xD1,(byte)0xFA,(byte)0xE8});
            CellStyle errStyle  = buildResultStyle(wb, new byte[]{(byte)0xFE,(byte)0xE2,(byte)0xE2});
            CellStyle warnStyle = buildResultStyle(wb, new byte[]{(byte)0xFF,(byte)0xF3,(byte)0xCD});
            CellStyle skipStyle = buildResultStyle(wb, new byte[]{(byte)0xF3,(byte)0xF4,(byte)0xF6});
            CellStyle hdrStyle = buildHeaderStyle(wb);

            for (SheetImportResult sheetResult : allResults.values()) {
                // Tìm sheet trong workbook (bất kỳ locale nào)
                Sheet sheet = findSheetInWb(wb, sheetResult.sheetKey());
                if (sheet == null) continue;

                // Xác định index cột Status/Message — ghi đè nếu đã tồn tại
                Row headerRow = sheet.getRow(0);
                if (headerRow == null) continue;
                int statusCol  = -1;
                int messageCol = -1;
                for (int ci = 0; ci < headerRow.getLastCellNum(); ci++) {
                    Cell c = headerRow.getCell(ci);
                    if (c == null) continue;
                    // Ô tiêu đề có thể là số / công thức: không dùng getStringCellValue trần (sẽ ném lỗi sau khi dữ liệu đã nhập xong)
                    String v = new org.apache.poi.ss.usermodel.DataFormatter().formatCellValue(c);
                    if (statusHeader.equalsIgnoreCase(v)  || "Result".equalsIgnoreCase(v) || "Kết quả".equalsIgnoreCase(v)) statusCol  = ci;
                    if (messageHeader.equalsIgnoreCase(v) || "Note".equalsIgnoreCase(v)   || "Ghi chú".equalsIgnoreCase(v))   messageCol = ci;
                }
                if (statusCol  < 0) statusCol  = headerRow.getLastCellNum();
                if (messageCol < 0) messageCol = statusCol + 1;

                // Thêm/ghi đè header
                Cell sc = headerRow.createCell(statusCol);
                sc.setCellValue(statusHeader);
                sc.setCellStyle(hdrStyle);
                Cell mc = headerRow.createCell(messageCol);
                mc.setCellValue(messageHeader);
                mc.setCellStyle(hdrStyle);
                sheet.setColumnWidth(statusCol,  14 * 256);
                sheet.setColumnWidth(messageCol, 36 * 256);

                // Điền kết quả từng dòng
                for (SheetImportResult.RowResult r : sheetResult.rows()) {
                    Row row = sheet.getRow(r.rowNum() - 1); // rowNum 1-based từ data row
                    if (row == null) row = sheet.createRow(r.rowNum() - 1);
                    CellStyle cs = switch (r.status()) {
                        case "OK"    -> okStyle;
                        case "ERROR" -> errStyle;
                        case "WARN"  -> warnStyle;
                        default      -> skipStyle;
                    };
                    Cell statusCell = row.createCell(statusCol);
                    statusCell.setCellValue(r.status());
                    statusCell.setCellStyle(cs);
                    Cell msgCell = row.createCell(messageCol);
                    msgCell.setCellValue(resolveMessage(r.message(), locale));
                    msgCell.setCellStyle(cs);
                }
            }

            return toBytes(wb);
        } catch (IOException e) {
            throw new RuntimeException("error.excel.export_failed", e);
        }
    }

    // ─── HELPERS ─────────────────────────────────────────────────────────────

    @SuppressWarnings("unchecked")
    private <T> List<ExcelEntityDescriptor.RowWithCommand<T>> readRows(
            Sheet sheet, ExcelEntityDescriptor<T> desc) {
        if (sheet == null) return List.of();
        Row headerRow = sheet.getRow(0);
        if (headerRow == null) return List.of();

        FormulaEvaluator ev = sheet.getWorkbook().getCreationHelper().createFormulaEvaluator();
        // Build header map
        Map<String, Integer> headerMap = new HashMap<>();
        for (int c = 0; c < headerRow.getLastCellNum(); c++) {
            Cell cell = headerRow.getCell(c);
            if (cell != null) headerMap.put(readCell(ev, cell).trim().toLowerCase(), c);
        }
        // Tiêu đề 2 tầng (loại có nhóm tiêu đề, vd. bảng dữ liệu tuỳ biến): đọc tên cột hiệu lực từ cả hai dòng, dữ liệu từ dòng thứ 3
        boolean tiered = false;
        if (ExcelHeaderTiers.any(desc.columns())) {
            int cmdAt = -1;
            for (String cmdName : excelI18n.allValues("excel.col.command")) {
                Integer idx = headerMap.get(cmdName.trim().toLowerCase());
                if (idx != null) { cmdAt = idx; break; }
            }
            Set<String> subs = desc.columns().stream().map(ExcelColumn::getSubHeader).filter(Objects::nonNull)
                .map(x -> x.trim().toLowerCase()).collect(Collectors.toSet());
            if (ExcelHeaderTiers.looksTiered(sheet, cmdAt, subs, cell -> readCell(ev, cell))) {
                tiered = true;
                headerMap = ExcelHeaderTiers.readHeaderMap(sheet, cell -> readCell(ev, cell));
            }
        }
        final int firstDataRow = tiered ? ExcelHeaderTiers.ROWS : 1;

        // Tìm cột Command (thử tất cả locale)
        int cmdCol = -1;
        for (String cmdName : excelI18n.allValues("excel.col.command")) {
            Integer idx = headerMap.get(cmdName.trim().toLowerCase());
            if (idx != null) { cmdCol = idx; break; }
        }

        // Map cột data
        List<ExcelColumn<T>> cols = desc.columns();
        int[] colIndices = new int[cols.size()];
        for (int c = 0; c < cols.size(); c++) {
            ExcelColumn<T> col = cols.get(c);
            colIndices[c] = -1;
            if (col.isI18n()) {
                for (String name : excelI18n.allValues(col.getHeaderKey())) {
                    Integer idx = headerMap.get(name.trim().toLowerCase());
                    if (idx != null) { colIndices[c] = idx; break; }
                }
            } else if (col.getHeader() != null) {
                colIndices[c] = headerMap.getOrDefault(col.getHeader().trim().toLowerCase(), -1);
            }
        }

        // Build presentColumns: các columnKey có header trong file (importable, colIndex >= 0)
        Set<String> presentColumns = new HashSet<>();
        for (int c = 0; c < cols.size(); c++) {
            if (colIndices[c] >= 0 && cols.get(c).isImportable()) {
                presentColumns.add(cols.get(c).getColumnKey());
            }
        }

        List<ExcelEntityDescriptor.RowWithCommand<T>> result = new ArrayList<>();
        for (int r = firstDataRow; r <= sheet.getLastRowNum(); r++) {
            Row row = sheet.getRow(r);
            if (row == null) continue;

            // Đọc command
            String cmdRaw = cmdCol >= 0
                ? readCell(ev, row.getCell(cmdCol, Row.MissingCellPolicy.RETURN_BLANK_AS_NULL))
                : "";
            ImportCommand cmd = ImportCommand.parse(cmdRaw);

            // Đọc data
            T obj = desc.newRow();
            boolean hasData = false;
            for (int c = 0; c < cols.size(); c++) {
                if (colIndices[c] < 0) continue;
                if (!cols.get(c).isImportable()) continue;
                String val = readCell(ev, row.getCell(colIndices[c], Row.MissingCellPolicy.RETURN_BLANK_AS_NULL));
                cols.get(c).applyValue(obj, val);
                if (!val.isBlank()) hasData = true;
            }
            if (!hasData && cmd == null) continue;

            result.add(new ExcelEntityDescriptor.RowWithCommand<>(obj, cmd, r + 1, presentColumns));
        }
        return result;
    }

    private String readCell(FormulaEvaluator ev, Cell cell) {
        if (cell == null) return "";
        CellType type = cell.getCellType() == CellType.FORMULA
            ? ev.evaluateInCell(cell).getCellType() : cell.getCellType();
        return switch (type) {
            case STRING  -> cell.getStringCellValue().trim();
            case NUMERIC -> com.bosskin.util.ExcelText.numeric(cell);
            case BOOLEAN -> String.valueOf(cell.getBooleanCellValue());
            default      -> "";
        };
    }

    /** Resolve message key sang text theo locale; nếu không phải key thì trả nguyên. */
    private String resolveMessage(String msg, java.util.Locale locale) {
        if (msg == null || msg.isBlank()) return "";
        String resolved = excelI18n.resolve(msg, locale);
        return resolved.equals(msg) ? msg : resolved;
    }

    /** Tìm tên sheet trong workbook bằng cách thử tất cả locale của key. */
    private String findSheet(XSSFWorkbook wb, String sheetKey) {
        for (String name : excelI18n.allValues(sheetKey)) {
            if (wb.getSheet(name) != null) return name;
        }
        return null;
    }

    private Sheet findSheetInWb(XSSFWorkbook wb, String sheetKey) {
        for (String name : excelI18n.allValues(sheetKey)) {
            Sheet s = wb.getSheet(name);
            if (s != null) return s;
        }
        return null;
    }

    /** File có sheet của module mà người dùng không có quyền nhập → từ chối cả file (S8). */
    private static void requireImportAllowed(ExcelEntityDescriptor<?> desc, Set<String> allowedTypes) {
        if (!allowedTypes.contains(desc.type())) {
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.FORBIDDEN, "error.excel.module_not_permitted");
        }
    }

    /** Descriptor tĩnh + loại động của công ty (nối sau, theo thứ tự bean). */
    private List<ExcelEntityDescriptor<?>> all(Long companyId) {
        if (companyId == null) return descriptors;
        List<ExcelEntityDescriptor<?>> out = new ArrayList<>(descriptors);
        dynamicTypes.orderedStream().forEach(d -> out.addAll(d.descriptors(companyId)));
        return out;
    }

    private List<ExcelEntityDescriptor<?>> filterDescriptors(Long companyId, List<String> types) {
        List<ExcelEntityDescriptor<?>> all = all(companyId);
        if (types == null || types.isEmpty()) return all;
        return all.stream()
            .filter(d -> types.contains(d.type()))
            .collect(Collectors.toList());
    }

    /** Loại dữ liệu người này xuất được: loại tĩnh + loại động của công ty (đủ quyền chung và quyền theo đối tượng). */
    public Set<String> exportableTypes(User user) { return typesFor(user, true); }

    /** Loại dữ liệu người này nhập được (xem {@link #exportableTypes}). */
    public Set<String> importableTypes(User user) { return typesFor(user, false); }

    private Set<String> typesFor(User user, boolean export) {
        Set<String> out = new HashSet<>(export ? ExcelModulePermissions.exportableTypes(user) : ExcelModulePermissions.importableTypes(user));
        if (user.getCompanyId() == null) return out;
        dynamicTypes.orderedStream().forEach(dyn -> {
            for (ExcelEntityDescriptor<?> d : dyn.descriptors(user.getCompanyId())) {
                boolean ok = export ? ExcelModulePermissions.canExport(user, d.type()) : (d.importable() && ExcelModulePermissions.canImport(user, d.type()));
                if (ok && dyn.accessible(user, d.type())) out.add(d.type());
            }
        });
        return out;
    }

    private void addCommandDropdown(XSSFWorkbook wb, Sheet sheet, int rowCount, int firstRow) {
        if (rowCount == 0) return;
        org.apache.poi.ss.util.CellRangeAddressList range =
            new org.apache.poi.ss.util.CellRangeAddressList(firstRow, firstRow + rowCount - 1, 0, 0);
        XSSFDataValidationHelper dvHelper = new XSSFDataValidationHelper((XSSFSheet) sheet);
        XSSFDataValidationConstraint constraint = (XSSFDataValidationConstraint)
            dvHelper.createExplicitListConstraint(new String[]{"MERGE", "CREATE", "UPDATE", "DELETE"});
        XSSFDataValidation validation = (XSSFDataValidation) dvHelper.createValidation(constraint, range);
        validation.setShowErrorBox(false);
        validation.setShowPromptBox(false);
        sheet.addValidationData(validation);
    }

    private static String sanitize(String raw) {
        if (raw == null) return "Sheet";
        String s = raw.replaceAll("[\\\\/?*\\[\\]:]", "-").trim();
        return s.length() > 31 ? s.substring(0, 31) : s;
    }

    private static byte[] toBytes(XSSFWorkbook wb) throws IOException {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            wb.write(out);
            return out.toByteArray();
        }
    }

    // ─── STYLES ──────────────────────────────────────────────────────────────

    private static CellStyle buildHeaderStyle(XSSFWorkbook wb) {
        XSSFCellStyle style = wb.createCellStyle();
        XSSFFont font = wb.createFont();
        font.setBold(true);
        font.setColor(new XSSFColor(new byte[]{(byte)0xFF,(byte)0xFF,(byte)0xFF}, null));
        style.setFont(font);
        style.setFillForegroundColor(new XSSFColor(new byte[]{(byte)0x21,(byte)0x5C,(byte)0x98}, null));
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        style.setAlignment(HorizontalAlignment.CENTER);
        style.setVerticalAlignment(VerticalAlignment.CENTER);
        style.setBorderBottom(BorderStyle.MEDIUM);
        return style;
    }

    private static CellStyle buildCommandStyle(XSSFWorkbook wb) {
        XSSFCellStyle style = wb.createCellStyle();
        style.setFillForegroundColor(new XSSFColor(new byte[]{(byte)0xFFF,(byte)0xF9,(byte)0xC2}, null));
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        style.setAlignment(HorizontalAlignment.CENTER);
        style.setBorderRight(BorderStyle.THIN);
        style.setBorderBottom(BorderStyle.HAIR);
        return style;
    }

    private static CellStyle buildDataStyle(XSSFWorkbook wb) {
        CellStyle style = wb.createCellStyle();
        // Chỉ dùng cho ô chữ (ô số có style riêng) — định dạng Text giữ số 0 đầu (D9)
        style.setDataFormat(wb.createDataFormat().getFormat(com.bosskin.util.ExcelText.TEXT_FORMAT));
        style.setBorderRight(BorderStyle.HAIR);
        style.setBorderBottom(BorderStyle.HAIR);
        return style;
    }

    private static CellStyle buildReadOnlyHeaderStyle(XSSFWorkbook wb) {
        XSSFCellStyle style = wb.createCellStyle();
        XSSFFont font = wb.createFont();
        font.setBold(true);
        font.setColor(new XSSFColor(new byte[]{(byte)0xFF,(byte)0xFF,(byte)0xFF}, null));
        style.setFont(font);
        style.setFillForegroundColor(new XSSFColor(new byte[]{(byte)0x78,(byte)0x8A,(byte)0x9B}, null));
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        style.setAlignment(HorizontalAlignment.CENTER);
        style.setVerticalAlignment(VerticalAlignment.CENTER);
        style.setBorderBottom(BorderStyle.MEDIUM);
        return style;
    }

    private static CellStyle buildReadOnlyDataStyle(XSSFWorkbook wb) {
        XSSFCellStyle style = wb.createCellStyle();
        style.setFillForegroundColor(new XSSFColor(new byte[]{(byte)0xF2,(byte)0xF3,(byte)0xF4}, null));
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        style.setBorderRight(BorderStyle.HAIR);
        style.setBorderBottom(BorderStyle.HAIR);
        return style;
    }

    private static CellStyle buildWrapStyle(XSSFWorkbook wb, boolean readOnly) {
        XSSFCellStyle style = wb.createCellStyle();
        if (readOnly) {
            style.setFillForegroundColor(new XSSFColor(new byte[]{(byte)0xF2,(byte)0xF3,(byte)0xF4}, null));
            style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        }
        style.setWrapText(true);
        style.setVerticalAlignment(VerticalAlignment.TOP);
        style.setBorderRight(BorderStyle.HAIR);
        style.setBorderBottom(BorderStyle.HAIR);
        return style;
    }

    private static CellStyle buildMoneyStyle(XSSFWorkbook wb) {
        CellStyle style = wb.createCellStyle();
        style.setDataFormat(wb.getCreationHelper().createDataFormat().getFormat("#,##0"));
        style.setAlignment(HorizontalAlignment.RIGHT);
        style.setBorderRight(BorderStyle.HAIR);
        style.setBorderBottom(BorderStyle.HAIR);
        return style;
    }

    private static CellStyle buildDecimalStyle(XSSFWorkbook wb) {
        CellStyle style = wb.createCellStyle();
        style.setDataFormat(wb.getCreationHelper().createDataFormat().getFormat("#,##0.0#"));
        style.setAlignment(HorizontalAlignment.RIGHT);
        style.setBorderRight(BorderStyle.HAIR);
        style.setBorderBottom(BorderStyle.HAIR);
        return style;
    }

    private static CellStyle buildIntegerStyle(XSSFWorkbook wb) {
        CellStyle style = wb.createCellStyle();
        style.setDataFormat(wb.getCreationHelper().createDataFormat().getFormat("0"));
        style.setAlignment(HorizontalAlignment.CENTER);
        style.setBorderRight(BorderStyle.HAIR);
        style.setBorderBottom(BorderStyle.HAIR);
        return style;
    }

    private static CellStyle buildResultStyle(XSSFWorkbook wb, byte[] rgb) {
        XSSFCellStyle style = wb.createCellStyle();
        style.setFillForegroundColor(new XSSFColor(rgb, null));
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        style.setAlignment(HorizontalAlignment.CENTER);
        style.setBorderBottom(BorderStyle.HAIR);
        return style;
    }
}
