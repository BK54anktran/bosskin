package com.bosskin.service.customtable;

import com.bosskin.dto.company.DepartmentDTO;
import com.bosskin.dto.customtable.CustomTableDTO;
import com.bosskin.entity.account.User;
import com.bosskin.entity.company.Department;
import com.bosskin.entity.customtable.CustomTableColumn;
import com.bosskin.entity.customtable.CustomTableRecord;
import com.bosskin.entity.employee.Employee;
import com.bosskin.repository.company.DepartmentRepository;
import com.bosskin.repository.customtable.CustomTableRecordRepository;
import com.bosskin.repository.employee.EmployeeRepository;
import com.bosskin.service.customtable.CustomTableService.Loaded;
import com.bosskin.util.ExcelI18n;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.interceptor.TransactionAspectSupport;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

import static com.bosskin.service.customtable.CustomTableService.*;

/**
 * Xuất / nhập Excel của một bảng dữ liệu tuỳ biến. Cột của file = cột đang dùng của bảng (tên cột làm tiêu đề) + cột ID.
 * Nhân viên / phòng ban ghi bằng MÃ. Xem trước = chạy đúng luồng nhập thật trong giao dịch rồi huỷ, nên quyền, phạm vi,
 * kiểm dữ liệu giống hệt nhập thật (qua {@link CustomRecordService#createRecord} / {@link CustomRecordService#updateRecord}).
 */
@Service
@RequiredArgsConstructor
public class CustomRecordExcelService {

    static final int MAX_ROWS = 5000;
    private static final int EXPORT_LIMIT = 10_000;
    private static final long MAX_BYTES = 5L * 1024 * 1024;
    private static final DateTimeFormatter[] DATE_FORMATS = {
        DateTimeFormatter.ISO_LOCAL_DATE,
        DateTimeFormatter.ofPattern("d/M/uuuu"),
        DateTimeFormatter.ofPattern("d-M-uuuu"),
        DateTimeFormatter.ofPattern("d.M.uuuu")
    };

    private final CustomTableService tables;
    private final CustomRecordService records;
    private final CustomTableRecordRepository recordRepo;
    private final EmployeeRepository employeeRepo;
    private final DepartmentRepository departmentRepo;
    private final ExcelI18n i18n;

    // ── Xuất / mẫu ──────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public byte[] export(User user, String code, Locale locale) {
        Loaded l = tables.requireUsable(user, code);
        List<CustomTableDTO.RecordResponse> rows = new ArrayList<>();
        for (int page = 0; rows.size() < EXPORT_LIMIT; page++) {
            CustomTableDTO.RecordPage p = records.list(user, code, null, null, null, null, null, Map.of(), page, 200);
            rows.addAll(p.getItems());
            if (p.getItems().size() < 200) break;
        }
        return write(l, locale, true, rows, lookups(rows, l));
    }

    @Transactional(readOnly = true)
    public byte[] template(User user, String code, Locale locale) {
        Loaded l = tables.requireUsable(user, code);
        requireEnter(user, l);
        return write(l, locale, false, List.of(), null);
    }

    private byte[] write(Loaded l, Locale locale, boolean withData, List<CustomTableDTO.RecordResponse> rows, Lookups lk) {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            Sheet sh = wb.createSheet(sheetName(l.table().getName()));
            CellStyle head = wb.createCellStyle();
            Font bold = wb.createFont();
            bold.setBold(true);
            head.setFont(bold);
            CellStyle dateStyle = wb.createCellStyle();
            dateStyle.setDataFormat(wb.getCreationHelper().createDataFormat().getFormat("dd/mm/yyyy"));

            List<CustomTableColumn> cols = l.active();
            String idHeader = i18n.resolve("excel.customTable.id", locale);
            String suffix = " " + i18n.resolve("excel.customTable.nameSuffix", locale);
            List<String> headers = new ArrayList<>();
            headers.add(idHeader);
            for (CustomTableColumn c : cols) {
                headers.add(c.getLabel());
                if (withData && isLink(c)) headers.add(c.getLabel() + suffix);
            }
            Row hr = sh.createRow(0);
            for (int i = 0; i < headers.size(); i++) {
                Cell cell = hr.createCell(i);
                cell.setCellValue(headers.get(i));
                cell.setCellStyle(head);
            }
            sh.createFreezePane(0, 1);

            int rn = 1;
            for (CustomTableDTO.RecordResponse r : rows) {
                Row row = sh.createRow(rn++);
                int ci = 0;
                row.createCell(ci++).setCellValue(r.getId());
                for (CustomTableColumn c : cols) {
                    Object v = r.getValues().get(c.getColKey());
                    Cell cell = row.createCell(ci++);
                    switch (c.getType()) {
                        case "NUMBER", "MONEY" -> { if (v instanceof Number n) cell.setCellValue(n.doubleValue()); }
                        case "DATE" -> {
                            if (v instanceof String s) {
                                cell.setCellValue(LocalDate.parse(s));
                                cell.setCellStyle(dateStyle);
                            }
                        }
                        case "BOOL" -> { if (v instanceof Boolean b) cell.setCellValue(i18n.resolve(b ? "excel.customTable.yes" : "excel.customTable.no", locale)); }
                        case "EMPLOYEE" -> {
                            Employee e = v instanceof Number n ? lk.employeesById.get(n.longValue()) : null;
                            if (e != null) cell.setCellValue(e.getEmployeeCode());
                            Cell nameCell = row.createCell(ci++);
                            if (e != null) nameCell.setCellValue(e.getFullName());
                        }
                        case "DEPARTMENT" -> {
                            Department d = v instanceof Number n ? lk.departmentsById.get(n.longValue()) : null;
                            if (d != null) cell.setCellValue(d.getCode());
                            Cell nameCell = row.createCell(ci++);
                            if (d != null) nameCell.setCellValue(d.getName());
                        }
                        default -> { if (v != null) cell.setCellValue(String.valueOf(v)); }
                    }
                }
            }
            for (int i = 0; i < headers.size(); i++) sh.setColumnWidth(i, Math.min(60, Math.max(12, headers.get(i).length() + 4)) * 256);

            if (!withData) {
                Sheet g = wb.createSheet(i18n.resolve("excel.customTable.guideSheet", locale));
                for (int i = 1; i <= 4; i++) g.createRow(i - 1).createCell(0).setCellValue(i18n.resolve("excel.customTable.guide." + i, locale));
                g.setColumnWidth(0, 120 * 256);
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            wb.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw bad("error.excel.invalid_format");
        }
    }

    // ── Nhập ────────────────────────────────────────────────────────────────

    @Transactional
    public List<CustomTableDTO.ImportDiff> preview(User user, String code, MultipartFile file) {
        List<CustomTableDTO.ImportDiff> diffs = run(user, code, file);
        TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
        return diffs;
    }

    @Transactional
    public Map<String, Integer> importFile(User user, String code, MultipartFile file) {
        List<CustomTableDTO.ImportDiff> diffs = run(user, code, file);
        if (diffs.stream().anyMatch(d -> !d.getWarnings().isEmpty())) {
            throw bad("error.customtable.import_has_errors");
        }
        Map<String, Integer> out = new LinkedHashMap<>();
        for (String a : List.of("CREATE", "UPDATE", "NO_CHANGE")) out.put(a, (int) diffs.stream().filter(d -> a.equals(d.getAction())).count());
        return out;
    }

    private List<CustomTableDTO.ImportDiff> run(User user, String code, MultipartFile file) {
        Loaded l = tables.requireUsable(user, code);
        requireEnter(user, l);
        List<CustomTableColumn> cols = l.active();
        Map<Integer, CustomTableColumn> byIndex = new LinkedHashMap<>();
        int idIndex = -1;
        List<ParsedRow> parsed;
        try (InputStream is = checkFile(file).getInputStream(); XSSFWorkbook wb = new XSSFWorkbook(is)) {
            Sheet sh = wb.getSheetAt(0);
            Row hr = sh.getRow(0);
            if (hr == null) throw bad("error.customtable.import_no_columns");
            DataFormatter fmt = new DataFormatter();
            Set<String> idNames = new HashSet<>(i18n.allValues("excel.customTable.id"));
            idNames.add("ID");
            Map<String, CustomTableColumn> byLabel = new HashMap<>();
            for (CustomTableColumn c : cols) byLabel.put(c.getLabel().trim().toLowerCase(Locale.ROOT), c);
            for (Cell cell : hr) {
                String h = fmt.formatCellValue(cell).trim();
                if (h.isEmpty()) continue;
                if (idIndex < 0 && idNames.stream().anyMatch(h::equalsIgnoreCase)) { idIndex = cell.getColumnIndex(); continue; }
                CustomTableColumn c = byLabel.get(h.toLowerCase(Locale.ROOT));
                if (c != null && !byIndex.containsValue(c)) byIndex.put(cell.getColumnIndex(), c);
            }
            if (byIndex.isEmpty()) throw bad("error.customtable.import_no_columns");
            Lookups lk = codeLookups(user);
            parsed = new ArrayList<>();
            int last = sh.getLastRowNum();
            for (int r = 1; r <= last; r++) {
                Row row = sh.getRow(r);
                if (row == null || blank(row, fmt, idIndex, byIndex.keySet())) continue;
                if (parsed.size() >= MAX_ROWS) throw bad("error.customtable.import_too_many");
                parsed.add(readRow(r + 1, row, fmt, idIndex, byIndex, lk));
            }
        } catch (IOException | RuntimeException e) {
            if (e instanceof ResponseStatusException rse) throw rse;
            throw bad("error.excel.invalid_format");
        }

        List<CustomTableDTO.ImportDiff> diffs = new ArrayList<>();
        for (ParsedRow pr : parsed) diffs.add(apply(user, l, pr));
        return diffs;
    }

    private CustomTableDTO.ImportDiff apply(User user, Loaded l, ParsedRow pr) {
        CustomTableDTO.ImportDiff d = new CustomTableDTO.ImportDiff();
        d.setCode(String.valueOf(pr.rowNum));
        d.setName("");
        d.setChanges(new ArrayList<>());
        d.setWarnings(new ArrayList<>());
        if (pr.error != null) {
            d.setAction(pr.id == null ? "CREATE" : "UPDATE");
            d.getWarnings().add(pr.error);
            return d;
        }
        try {
            if (pr.id == null) {
                CustomTableRecord r = records.createRecord(user, l, pr.values);
                d.setAction("CREATE");
                Map<String, Object> after = CustomRecordService.parse(r.getData());
                for (CustomTableColumn c : l.active()) {
                    if (after.get(c.getColKey()) != null) d.getChanges().add(change(c.getLabel(), "", shown(c, after.get(c.getColKey()))));
                }
            } else {
                CustomTableRecord old = recordRepo.findByIdAndTableIdAndCompanyId(pr.id, l.table().getId(), user.getCompanyId()).orElse(null);
                Map<String, Object> before = old == null ? Map.of() : CustomRecordService.parse(old.getData());
                CustomTableRecord r = records.updateRecord(user, l, pr.id, pr.values);
                Map<String, Object> after = CustomRecordService.parse(r.getData());
                d.setCode(String.valueOf(pr.id));
                for (CustomTableColumn c : l.active()) {
                    Object b = before.get(c.getColKey()), a = after.get(c.getColKey());
                    String bs = shown(c, b), as = shown(c, a);
                    if (!bs.equals(as)) d.getChanges().add(change(c.getLabel(), bs, as));
                }
                d.setAction(d.getChanges().isEmpty() ? "NO_CHANGE" : "UPDATE");
            }
        } catch (ResponseStatusException e) {
            d.setAction(pr.id == null ? "CREATE" : "UPDATE");
            d.getWarnings().add(e.getReason() == null ? "error.excel.invalid_format" : e.getReason());
        }
        return d;
    }

    private static DepartmentDTO.FieldChange change(String field, String oldV, String newV) {
        return DepartmentDTO.FieldChange.builder().field(field).oldValue(oldV).newValue(newV).build();
    }

    private String shown(CustomTableColumn c, Object v) {
        if (v == null) return "";
        if (isLink(c) && v instanceof Number n) {
            if ("EMPLOYEE".equals(c.getType())) return employeeRepo.findById(n.longValue()).map(Employee::getEmployeeCode).orElse(String.valueOf(v));
            return departmentRepo.findById(n.longValue()).map(Department::getCode).orElse(String.valueOf(v));
        }
        if (v instanceof Number n && ("NUMBER".equals(c.getType()) || "MONEY".equals(c.getType()))) return new BigDecimal(n.toString()).toPlainString();
        return String.valueOf(v);
    }

    // ── Đọc file ────────────────────────────────────────────────────────────

    private static final class ParsedRow {
        int rowNum;
        Long id;
        Map<String, Object> values = new LinkedHashMap<>();
        String error;
    }

    private ParsedRow readRow(int rowNum, Row row, DataFormatter fmt, int idIndex, Map<Integer, CustomTableColumn> byIndex, Lookups lk) {
        ParsedRow pr = new ParsedRow();
        pr.rowNum = rowNum;
        if (idIndex >= 0) {
            Cell idCell = row.getCell(idIndex);
            String s = idCell == null ? "" : fmt.formatCellValue(idCell).trim();
            if (!s.isEmpty()) {
                try { pr.id = new BigDecimal(s).longValueExact(); }
                catch (ArithmeticException | NumberFormatException e) { pr.error = "error.customtable.import_id_invalid"; }
            }
        }
        for (Map.Entry<Integer, CustomTableColumn> e : byIndex.entrySet()) {
            CustomTableColumn c = e.getValue();
            Cell cell = row.getCell(e.getKey());
            try {
                Object v = cellValue(c, cell, fmt, lk);
                pr.values.put(c.getColKey(), v);
            } catch (ResponseStatusException ex) {
                if (pr.error == null) pr.error = ex.getReason();
            }
        }
        return pr;
    }

    private Object cellValue(CustomTableColumn c, Cell cell, DataFormatter fmt, Lookups lk) {
        if (cell == null || cell.getCellType() == CellType.BLANK) return null;
        String text = fmt.formatCellValue(cell).trim();
        if (text.isEmpty()) return null;
        String label = c.getLabel();
        switch (c.getType()) {
            case "NUMBER", "MONEY":
                if (cell.getCellType() == CellType.NUMERIC) return BigDecimal.valueOf(cell.getNumericCellValue());
                return text.replace(" ", "").replace(" ", "");
            case "DATE": {
                if (cell.getCellType() == CellType.NUMERIC && DateUtil.isCellDateFormatted(cell)) {
                    return cell.getLocalDateTimeCellValue().toLocalDate().toString();
                }
                for (DateTimeFormatter f : DATE_FORMATS) {
                    try { return LocalDate.parse(text, f).toString(); } catch (RuntimeException ignored) { /* thử kiểu khác */ }
                }
                throw bad("error.customtable.invalid_date|" + label);
            }
            case "TIME":
                if (cell.getCellType() == CellType.NUMERIC && DateUtil.isCellDateFormatted(cell)) {
                    LocalTime t = cell.getLocalDateTimeCellValue().toLocalTime();
                    return String.format("%02d:%02d", t.getHour(), t.getMinute());
                }
                return text;
            case "BOOL": {
                String s = text.toLowerCase(Locale.ROOT);
                if (Set.of("true", "1", "x", "yes", "y", "có", "co").contains(s)) return true;
                if (Set.of("false", "0", "no", "n", "không", "khong").contains(s)) return false;
                throw bad("error.customtable.invalid_bool|" + label);
            }
            case "EMPLOYEE": {
                Long id = lk.employeeIdByCode.get(text.toUpperCase(Locale.ROOT));
                if (id == null) throw bad("error.customtable.invalid_employee|" + label);
                return id;
            }
            case "DEPARTMENT": {
                Long id = lk.departmentIdByCode.get(text.toUpperCase(Locale.ROOT));
                if (id == null) throw bad("error.customtable.invalid_department|" + label);
                return id;
            }
            default:
                return text;
        }
    }

    private static boolean blank(Row row, DataFormatter fmt, int idIndex, Set<Integer> cols) {
        if (idIndex >= 0 && !fmt.formatCellValue(row.getCell(idIndex)).isBlank()) return false;
        for (int i : cols) if (!fmt.formatCellValue(row.getCell(i)).isBlank()) return false;
        return true;
    }

    private static MultipartFile checkFile(MultipartFile file) {
        if (file == null || file.isEmpty()) throw bad("error.excel.invalid_format");
        String name = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase(Locale.ROOT);
        if (!name.endsWith(".xlsx") || file.getSize() > MAX_BYTES) throw bad("error.excel.invalid_format");
        return file;
    }

    private void requireEnter(User user, Loaded l) {
        boolean owner = hasOwner(l.columns());
        if (!canEditRows(user, l.table()) && !canSelfEnter(user, l.table(), owner)) throw forbidden();
    }

    // ── Tra cứu ─────────────────────────────────────────────────────────────

    private static boolean isLink(CustomTableColumn c) { return "EMPLOYEE".equals(c.getType()) || "DEPARTMENT".equals(c.getType()); }

    private static String sheetName(String name) {
        String s = name.replaceAll("[\\\\/?*\\[\\]:]", "-").trim();
        return s.isEmpty() ? "Data" : s.substring(0, Math.min(31, s.length()));
    }

    private static final class Lookups {
        final Map<Long, Employee> employeesById = new HashMap<>();
        final Map<Long, Department> departmentsById = new HashMap<>();
        final Map<String, Long> employeeIdByCode = new HashMap<>();
        final Map<String, Long> departmentIdByCode = new HashMap<>();
    }

    /** Tra id → nhân viên / phòng ban cho các ô liên kết của dòng xuất. */
    private Lookups lookups(List<CustomTableDTO.RecordResponse> rows, Loaded l) {
        Lookups lk = new Lookups();
        Set<Long> empIds = new HashSet<>(), deptIds = new HashSet<>();
        for (CustomTableColumn c : l.active()) {
            if (!isLink(c)) continue;
            for (CustomTableDTO.RecordResponse r : rows) {
                if (r.getValues().get(c.getColKey()) instanceof Number n) ("EMPLOYEE".equals(c.getType()) ? empIds : deptIds).add(n.longValue());
            }
        }
        if (!empIds.isEmpty()) employeeRepo.findAllById(empIds).forEach(e -> lk.employeesById.put(e.getId(), e));
        if (!deptIds.isEmpty()) departmentRepo.findAllById(deptIds).forEach(d -> lk.departmentsById.put(d.getId(), d));
        return lk;
    }

    private Lookups codeLookups(User user) {
        Lookups lk = new Lookups();
        for (Employee e : employeeRepo.findByCompanyId(user.getCompanyId())) {
            if (e.getEmployeeCode() != null) lk.employeeIdByCode.put(e.getEmployeeCode().toUpperCase(Locale.ROOT), e.getId());
        }
        for (Department d : departmentRepo.findByCompanyIdOrderByLevelAscNameAsc(user.getCompanyId())) {
            if (d.getCode() != null) lk.departmentIdByCode.put(d.getCode().toUpperCase(Locale.ROOT), d.getId());
        }
        return lk;
    }
}
