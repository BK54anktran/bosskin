package com.bosskin.service.customtable;

import com.bosskin.entity.account.User;
import com.bosskin.entity.company.Department;
import com.bosskin.entity.customtable.CustomTable;
import com.bosskin.entity.customtable.CustomTableColumn;
import com.bosskin.entity.customtable.CustomTableRecord;
import com.bosskin.entity.employee.Employee;
import com.bosskin.repository.account.UserRepository;
import com.bosskin.repository.company.DepartmentRepository;
import com.bosskin.repository.customtable.CustomTableColumnRepository;
import com.bosskin.repository.customtable.CustomTableRecordRepository;
import com.bosskin.repository.customtable.CustomTableRepository;
import com.bosskin.repository.employee.EmployeeRepository;
import com.bosskin.service.customtable.CustomTableService.Loaded;
import com.bosskin.service.excel.DynamicExcelTypes;
import com.bosskin.util.ExcelColumn;
import com.bosskin.util.ExcelEntityDescriptor;
import com.bosskin.util.FilterDefinition;
import com.bosskin.util.ImportCommand;
import com.bosskin.util.SheetImportResult;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.bosskin.service.customtable.CustomTableService.*;

/**
 * Mỗi bảng dữ liệu tuỳ biến là một loại dữ liệu của khung Excel chung ({@code custom_table:<MÃ>}): xuất, file mẫu, xem trước,
 * nhập, lịch sử Excel, màn Xuất / Nhập đều dùng chung với các loại khác. Cột của sheet = cột đang dùng của bảng (tên cột làm tiêu đề)
 * + cột ID (ẩn khỏi hộp chọn cột, luôn xuất để nhập lại). Nhân viên / phòng ban ghi bằng MÃ, kèm cột tên chỉ để tham khảo.
 *
 * <p>Quyền: quyền chung theo tiền tố ({@code HrmFeatureModule.excelTypePrefixRules}: xuất = CUSTOM_TABLE_VIEW, nhập = CUSTOM_TABLE_EDIT)
 * cộng quyền theo từng bảng (vai trò được vào bảng / nhập dòng) ở {@link #accessible}. Mọi ghi dòng đi qua
 * {@link CustomRecordService#createRecord} / {@link CustomRecordService#updateRecord} nên phạm vi và kiểm dữ liệu giống nhập tay.
 */
@Component
@RequiredArgsConstructor
public class CustomTableExcelTypes implements DynamicExcelTypes {

    public static final String PREFIX = "custom_table:";
    static final int EXPORT_LIMIT = 10_000;
    private static final DateTimeFormatter[] DATE_FORMATS = {
        DateTimeFormatter.ISO_LOCAL_DATE,
        DateTimeFormatter.ofPattern("d/M/uuuu"),
        DateTimeFormatter.ofPattern("d-M-uuuu"),
        DateTimeFormatter.ofPattern("d.M.uuuu")
    };

    private final CustomTableRepository tableRepo;
    private final CustomTableColumnRepository columnRepo;
    private final CustomTableRecordRepository recordRepo;
    private final CustomTableService tables;
    private final CustomRecordService records;
    private final EmployeeRepository employeeRepo;
    private final DepartmentRepository departmentRepo;
    private final UserRepository userRepo;
    private final org.springframework.transaction.PlatformTransactionManager transactionManager;
    private final EntityManager em;

    @Override
    public List<ExcelEntityDescriptor<?>> descriptors(Long companyId) {
        List<CustomTable> list = tableRepo.findByCompanyIdOrderByMenuOrderAscNameAsc(companyId);
        if (list.isEmpty()) return List.of();
        Map<Long, List<CustomTableColumn>> cols = columnRepo.findByTableIdInOrderBySortOrderAscIdAsc(list.stream().map(CustomTable::getId).toList())
            .stream().collect(Collectors.groupingBy(CustomTableColumn::getTableId, LinkedHashMap::new, Collectors.toList()));
        Set<String> used = new HashSet<>();
        List<ExcelEntityDescriptor<?>> out = new ArrayList<>();
        for (CustomTable t : list) {
            String sheet = sheetName(t, used);
            out.add(new Desc(t, cols.getOrDefault(t.getId(), List.of()).stream().filter(c -> !c.isArchived()).toList(), sheet));
        }
        return out;
    }

    @Override
    public boolean accessible(User user, String type) {
        if (type == null || !type.startsWith(PREFIX)) return true;
        CustomTable t = tableRepo.findByCompanyIdAndCode(user.getCompanyId(), type.substring(PREFIX.length())).orElse(null);
        if (t == null) return false;
        List<CustomTableColumn> cols = columnRepo.findByTableIdOrderBySortOrderAscIdAsc(t.getId());
        return canUse(user, t, cols);
    }

    /** Tên sheet ≤ 31 ký tự, không ký tự cấm, duy nhất trong file (trùng tên bảng thì thêm mã). */
    private static String sheetName(CustomTable t, Set<String> used) {
        String base = t.getName().replaceAll("[\\\\/?*\\[\\]:]", "-").trim();
        if (base.isEmpty()) base = t.getCode();
        String name = base.substring(0, Math.min(31, base.length()));
        if (!used.add(name.toLowerCase(Locale.ROOT))) {
            String suffix = " " + t.getCode();
            name = base.substring(0, Math.min(base.length(), 31 - suffix.length())) + suffix;
            used.add(name.toLowerCase(Locale.ROOT));
        }
        return name;
    }

    // ── Dòng và mô tả ──────────────────────────────────────────────────────────

    /** Một dòng của sheet: ID + giá trị chữ của từng cột (khoá cột → chữ) + tên tham khảo của ô nhân viên / phòng ban. */
    public static final class Row {
        String id = "";
        final Map<String, String> cells = new LinkedHashMap<>();
        final Map<String, String> names = new HashMap<>();
    }

    /** Tiêu đề cột trong file Excel: "nhóm – tên cột" khi cột thuộc nhóm tiêu đề (khớp tên cột hiệu lực lúc đọc file 2 tầng). */
    static String header(CustomTableColumn c) { return headerOf(c, c.getLabel()); }

    static String headerOf(CustomTableColumn c, String sub) {
        String g = c.getGroupLabel();
        return g == null || g.isBlank() ? sub : g.trim() + ExcelColumn.GROUP_SEP + sub;
    }

    private static boolean isLink(CustomTableColumn c) { return "EMPLOYEE".equals(c.getType()) || "DEPARTMENT".equals(c.getType()); }

    private final class Desc implements ExcelEntityDescriptor<Row> {
        private final CustomTable table;
        private final List<CustomTableColumn> active;
        private final String sheet;

        Desc(CustomTable table, List<CustomTableColumn> active, String sheet) {
            this.table = table; this.active = active; this.sheet = sheet;
        }

        @Override public String sheetKey() { return sheet; } // tên bảng làm tên sheet (không dịch); khoá không có bản dịch → giữ nguyên chữ
        @Override public String type() { return PREFIX + table.getCode(); }
        @Override public Row newRow() { return new Row(); }
        @Override public String getIdentifier(Row r) { return r.id == null ? "" : r.id.trim(); }

        @Override
        public List<ExcelColumn<Row>> columns() {
            List<ExcelColumn<Row>> cols = new ArrayList<>();
            cols.add(ExcelColumn.hidden("ID", r -> r.id, (r, v) -> r.id = v == null ? "" : v.trim()));
            for (CustomTableColumn c : active) {
                String key = c.getColKey();
                ExcelColumn.ColType ct = switch (c.getType()) {
                    case "MONEY" -> ExcelColumn.ColType.MONEY;
                    case "NUMBER" -> c.getDecimals() > 0 ? ExcelColumn.ColType.DECIMAL : ExcelColumn.ColType.INTEGER;
                    default -> ExcelColumn.ColType.TEXT;
                };
                Function<Row, Object> get = r -> r.cells.get(key);
                java.util.function.BiConsumer<Row, String> set = (r, v) -> r.cells.put(key, v == null ? "" : v);
                ExcelColumn<Row> col = c.isRequired() ? ExcelColumn.required(header(c), ct, get, set) : ExcelColumn.of(header(c), ct, get, set);
                cols.add(grouped(col.withNote(c.getDescription()), c, c.getLabel()));
                if (isLink(c)) {
                    String sub = c.getLabel() + " (" + nameWord() + ")";
                    cols.add(grouped(ExcelColumn.readOnly(headerOf(c, sub), r -> r.names.get(key)), c, sub));
                }
            }
            return cols;
        }

        /** Cột thuộc nhóm tiêu đề thì file Excel có 2 tầng: ô nhóm gộp ngang + tiêu đề con. */
        private ExcelColumn<Row> grouped(ExcelColumn<Row> col, CustomTableColumn c, String sub) {
            return c.getGroupLabel() == null || c.getGroupLabel().isBlank() ? col : col.inGroup(c.getGroupLabel().trim(), sub);
        }

        private String nameWord() {
            return org.springframework.context.i18n.LocaleContextHolder.getLocale().getLanguage().equals("en") ? "name" : "tên";
        }

        private boolean hasType(String type) { return active.stream().anyMatch(c -> type.equals(c.getType())); }

        /**
         * Bộ lọc khi xuất, chỉ hiện cái bảng này dùng được: nhân viên (ô tìm chọn nhân viên), ngày (cột Ngày), phòng ban
         * (phòng ban của nhân viên ở dòng, hoặc cột Phòng ban). Khoá {@code keyword}, {@code departmentIds} và {@code col.<khoá cột>}
         * không hiện trong hộp xuất — dành cho nút Xuất ở màn bảng, truyền đúng bộ lọc đang chọn trên màn hình.
         */
        @Override
        public List<FilterDefinition> filterDefinitions(Long companyId) {
            List<FilterDefinition> out = new ArrayList<>();
            if (hasType("EMPLOYEE")) out.add(FilterDefinition.text("search", "filter.search"));
            if (hasType("DATE")) out.add(FilterDefinition.dateRange("date", "filter.date"));
            if (hasType("EMPLOYEE") || hasType("DEPARTMENT")) {
                List<FilterDefinition.Option> deptOptions = departmentRepo.findByCompanyIdOrderByLevelAscNameAsc(companyId).stream()
                    .filter(d -> d.getCode() != null && !d.getCode().isBlank())
                    .map(d -> FilterDefinition.opt(d.getCode(), d.getName() + " (" + d.getCode() + ")")).toList();
                out.add(FilterDefinition.select("departmentCodes", "filter.department", deptOptions));
            }
            return out;
        }

        /** Gợi ý nhân viên cho ô lọc "tìm kiếm" của hộp xuất: theo tên / mã, đúng phạm vi người xuất được xem. */
        @Override
        public List<PickItem> searchForPick(Long companyId, Long userId, String q) {
            if (!hasType("EMPLOYEE")) return List.of();
            return records.employeeOptions(currentUser(userId), q, 0, 20, null).getItems().stream()
                .map(e -> new PickItem(e.getCode(), e.getName() + " (" + e.getCode() + ")" + (e.getDepartment() == null ? "" : " — " + e.getDepartment())))
                .toList();
        }

        private LocalDate dateFilter(Map<String, String> f, String key) {
            String v = f.get(key);
            if (v == null || v.isBlank()) return null;
            try { return LocalDate.parse(v.trim()); } catch (java.time.format.DateTimeParseException e) { throw bad("error.bad_request"); }
        }

        private static List<String> csv(String v) {
            return v == null ? List.of() : Arrays.stream(v.split(",")).map(String::trim).filter(x -> !x.isEmpty()).toList();
        }

        @Override
        public List<Row> loadForExport(Long companyId, Long userId, Map<String, String> filters) {
            User user = currentUser(userId);
            Loaded l = tables.requireUsable(user, table.getCode());
            Map<String, String> f = filters == null ? Map.of() : filters;
            String keyword = f.getOrDefault("keyword", "");
            LocalDate from = dateFilter(f, "dateFrom"), to = dateFilter(f, "dateTo");
            // Phòng ban: mã (hộp xuất) hoặc id (màn bảng); đã chọn mà không khớp phòng ban nào = không có dòng nào
            Set<Long> filterDeptIds = null;
            if (!csv(f.get("departmentCodes")).isEmpty() || !csv(f.get("departmentIds")).isEmpty()) {
                Set<Long> ids = new HashSet<>();
                for (String c : csv(f.get("departmentCodes"))) departmentRepo.findByCodeAndCompanyId(c, companyId).ifPresent(d -> ids.add(d.getId()));
                for (String s : csv(f.get("departmentIds"))) {
                    try { departmentRepo.findByIdAndCompanyId(Long.parseLong(s), companyId).ifPresent(d -> ids.add(d.getId())); }
                    catch (NumberFormatException e) { throw bad("error.bad_request"); }
                }
                filterDeptIds = ids;
            }
            // Nhân viên: mã nhân viên chọn ở hộp xuất
            Set<Long> filterEmpIds = null;
            if (!csv(f.get("search")).isEmpty()) {
                Set<Long> ids = new HashSet<>();
                for (String c : csv(f.get("search"))) employeeRepo.findByEmployeeCodeAndCompanyId(c, companyId).ifPresent(e -> ids.add(e.getId()));
                filterEmpIds = ids;
            }
            Map<String, String> colFilters = new LinkedHashMap<>();
            f.forEach((k, v) -> { if (k.startsWith("col.") && v != null && !v.isBlank()) colFilters.put(k.substring(4), v); });
            List<com.bosskin.dto.customtable.CustomTableDTO.RecordResponse> rows = new ArrayList<>();
            for (int page = 0; rows.size() < EXPORT_LIMIT; page++) {
                var p = records.listFiltered(user, table.getCode(), from, to, filterEmpIds, filterDeptIds, keyword, colFilters, page, 200);
                rows.addAll(p.getItems());
                if (p.getItems().size() < 200) break;
            }
            Set<Long> empIds = new HashSet<>(), deptIds = new HashSet<>();
            for (CustomTableColumn c : l.active()) {
                if (!isLink(c)) continue;
                for (var r : rows) if (r.getValues().get(c.getColKey()) instanceof Number n) ("EMPLOYEE".equals(c.getType()) ? empIds : deptIds).add(n.longValue());
            }
            Map<Long, Employee> emps = empIds.isEmpty() ? Map.of() : employeeRepo.findAllById(empIds).stream().collect(Collectors.toMap(Employee::getId, e -> e));
            Map<Long, Department> depts = deptIds.isEmpty() ? Map.of() : departmentRepo.findAllById(deptIds).stream().collect(Collectors.toMap(Department::getId, d -> d));
            List<Row> out = new ArrayList<>();
            for (var r : rows) {
                Row row = new Row();
                row.id = String.valueOf(r.getId());
                for (CustomTableColumn c : l.active()) {
                    Object v = r.getValues().get(c.getColKey());
                    if (v == null) { row.cells.put(c.getColKey(), ""); continue; }
                    switch (c.getType()) {
                        case "EMPLOYEE" -> {
                            Employee e = v instanceof Number n ? emps.get(n.longValue()) : null;
                            row.cells.put(c.getColKey(), e == null ? "" : e.getEmployeeCode());
                            row.names.put(c.getColKey(), e == null ? "" : e.getFullName());
                        }
                        case "DEPARTMENT" -> {
                            Department d = v instanceof Number n ? depts.get(n.longValue()) : null;
                            row.cells.put(c.getColKey(), d == null ? "" : d.getCode());
                            row.names.put(c.getColKey(), d == null ? "" : d.getName());
                        }
                        case "BOOL" -> row.cells.put(c.getColKey(), Boolean.TRUE.equals(v) ? "true" : "false");
                        case "NUMBER", "MONEY" -> row.cells.put(c.getColKey(), new BigDecimal(v.toString()).toPlainString());
                        default -> row.cells.put(c.getColKey(), String.valueOf(v));
                    }
                }
                out.add(row);
            }
            return out;
        }

        @Override
        public List<SheetImportResult.RowResult> importRows(Long companyId, Long userId, List<RowWithCommand<Row>> rows, boolean dryRun) {
            User user = currentUser(userId);
            return new TransactionTemplate(transactionManager).execute(status -> {
                List<SheetImportResult.RowResult> results = new ArrayList<>();
                Loaded l;
                try {
                    l = tables.requireUsable(user, table.getCode());
                } catch (ResponseStatusException e) {
                    rows.forEach(rw -> results.add(SheetImportResult.RowResult.error(rw.rowNum(), e.getReason())));
                    return results;
                }
                Lookup lk = lookup(user.getCompanyId());
                for (RowWithCommand<Row> rw : rows) {
                    int n = rw.rowNum();
                    em.flush();
                    try {
                        if (rw.command() == null) { results.add(SheetImportResult.RowResult.skip(n)); continue; }
                        results.add(applyRow(user, l, rw, lk, n));
                    } catch (ResponseStatusException e) {
                        em.clear(); // bỏ thay đổi dở dang của dòng lỗi (các dòng trước đã flush)
                        results.add(SheetImportResult.RowResult.error(n, e.getReason()));
                    }
                }
                if (dryRun) status.setRollbackOnly();
                return results;
            });
        }

        private SheetImportResult.RowResult applyRow(User user, Loaded l, RowWithCommand<Row> rw, Lookup lk, int n) {
            Row row = rw.data();
            ImportCommand cmd = rw.command();
            Long id = parseId(row.id);
            if (cmd == ImportCommand.DELETE) {
                if (id == null) return SheetImportResult.RowResult.skip(n);
                CustomTableRecord old = recordRepo.findByIdAndTableIdAndCompanyId(id, table.getId(), user.getCompanyId()).orElse(null);
                if (old == null) return SheetImportResult.RowResult.skip(n);
                records.deleteRecord(user, l, id);
                return SheetImportResult.RowResult.ok(n);
            }
            if (cmd == ImportCommand.CREATE && id != null) throw bad("error.customtable.import_create_with_id");
            if (cmd == ImportCommand.UPDATE && id == null) throw bad("error.customtable.import_update_without_id");
            Map<String, Object> values = new LinkedHashMap<>();
            for (CustomTableColumn c : l.active()) {
                if (!rw.presentColumns().contains(header(c))) continue; // cột không có trong file: giữ nguyên
                values.put(c.getColKey(), convertCell(c, row.cells.get(c.getColKey()), lk));
            }
            if (id == null) {
                CustomTableRecord r = records.createRecord(user, l, values);
                return SheetImportResult.RowResult.of(n, "OK", summary(l, CustomRecordService.parse(r.getData()), null));
            }
            CustomTableRecord old = recordRepo.findByIdAndTableIdAndCompanyId(id, table.getId(), user.getCompanyId()).orElse(null);
            Map<String, Object> before = old == null ? Map.of() : new LinkedHashMap<>(CustomRecordService.parse(old.getData()));
            CustomTableRecord r = records.updateRecord(user, l, id, values);
            String diff = summary(l, CustomRecordService.parse(r.getData()), before);
            return diff.isEmpty() ? SheetImportResult.RowResult.of(n, "OK", "preview.noChange") : SheetImportResult.RowResult.of(n, "OK", diff);
        }

        /** Chữ tóm tắt thay đổi: cột: cũ → mới (before == null: dòng mới, chỉ liệt kê giá trị). */
        private String summary(Loaded l, Map<String, Object> after, Map<String, Object> before) {
            List<String> parts = new ArrayList<>();
            for (CustomTableColumn c : l.active()) {
                String a = show(c, after.get(c.getColKey()));
                if (before == null) { if (!a.isEmpty()) parts.add(c.getLabel() + ": " + a); continue; }
                String b = show(c, before.get(c.getColKey()));
                if (!a.equals(b)) parts.add(c.getLabel() + ": " + b + " → " + a);
            }
            return String.join(" | ", parts);
        }

        private String show(CustomTableColumn c, Object v) {
            if (v == null) return "";
            if (v instanceof Number n && isLink(c)) {
                return "EMPLOYEE".equals(c.getType())
                    ? employeeRepo.findById(n.longValue()).map(Employee::getEmployeeCode).orElse(String.valueOf(v))
                    : departmentRepo.findById(n.longValue()).map(Department::getCode).orElse(String.valueOf(v));
            }
            if (v instanceof Number n && ("NUMBER".equals(c.getType()) || "MONEY".equals(c.getType()))) return new BigDecimal(n.toString()).toPlainString();
            return String.valueOf(v);
        }
    }

    // ── Đọc ô ───────────────────────────────────────────────────────────────

    private record Lookup(Map<String, Long> employeeIdByCode, Map<String, Long> departmentIdByCode) {}

    private Lookup lookup(Long companyId) {
        Map<String, Long> emps = new HashMap<>(), depts = new HashMap<>();
        for (Employee e : employeeRepo.findByCompanyId(companyId)) {
            if (e.getEmployeeCode() != null) emps.put(e.getEmployeeCode().toUpperCase(Locale.ROOT), e.getId());
        }
        for (Department d : departmentRepo.findByCompanyIdOrderByLevelAscNameAsc(companyId)) {
            if (d.getCode() != null) depts.put(d.getCode().toUpperCase(Locale.ROOT), d.getId());
        }
        return new Lookup(emps, depts);
    }

    private static Long parseId(String s) {
        if (s == null || s.isBlank()) return null;
        try { return new BigDecimal(s.trim()).longValueExact(); }
        catch (ArithmeticException | NumberFormatException e) { throw bad("error.customtable.import_id_invalid"); }
    }

    /** Chữ trong ô → giá trị thô cho {@code validate}; ô trống → null (sửa dòng: xoá giá trị). */
    private Object convertCell(CustomTableColumn c, String text, Lookup lk) {
        if (text == null || text.isBlank()) return null;
        String t = text.trim();
        switch (c.getType()) {
            case "NUMBER", "MONEY":
                return t.replace(" ", "").replace(" ", "");
            case "DATE": {
                for (DateTimeFormatter f : DATE_FORMATS) {
                    try { return LocalDate.parse(t, f).toString(); } catch (RuntimeException ignored) { /* thử kiểu khác */ }
                }
                throw bad("error.customtable.invalid_date|" + c.getLabel());
            }
            case "TIME":
                return t;
            case "BOOL": {
                String s = t.toLowerCase(Locale.ROOT);
                if (Set.of("true", "1", "x", "yes", "y", "có", "co").contains(s)) return true;
                if (Set.of("false", "0", "no", "n", "không", "khong").contains(s)) return false;
                throw bad("error.customtable.invalid_bool|" + c.getLabel());
            }
            case "EMPLOYEE": {
                Long id = lk.employeeIdByCode().get(t.toUpperCase(Locale.ROOT));
                if (id == null) throw bad("error.customtable.invalid_employee|" + c.getLabel());
                return id;
            }
            case "DEPARTMENT": {
                Long id = lk.departmentIdByCode().get(t.toUpperCase(Locale.ROOT));
                if (id == null) throw bad("error.customtable.invalid_department|" + c.getLabel());
                return id;
            }
            default:
                return t;
        }
    }

    private User currentUser(Long userId) {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof User u && Objects.equals(u.getId(), userId)) return u;
        return userRepo.findById(userId).orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied"));
    }
}
