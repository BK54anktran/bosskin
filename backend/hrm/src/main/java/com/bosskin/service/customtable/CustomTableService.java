package com.bosskin.service.customtable;

import com.bosskin.audit.AuditService;
import com.bosskin.dto.customtable.CustomTableDTO;
import com.bosskin.entity.account.User;
import com.bosskin.entity.customtable.CustomTable;
import com.bosskin.entity.customtable.CustomTableColumn;
import com.bosskin.entity.role.Role;
import com.bosskin.repository.customtable.CustomTableColumnRepository;
import com.bosskin.repository.customtable.CustomTableRecordRepository;
import com.bosskin.repository.customtable.CustomTableRepository;
import com.bosskin.repository.role.RoleRepository;
import com.bosskin.security.SysAdminImpersonateUser;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Bảng dữ liệu tuỳ biến (V115): định nghĩa bảng + cột, quyền vào bảng, menu. Dòng dữ liệu ở {@link CustomRecordService}.
 * Thiết kế: {@code docs/thiet-ke/doi-tuong-tuy-bien.md}.
 */
@Service
@RequiredArgsConstructor
public class CustomTableService {

    /** Mặc định khi không tra được công ty; giới hạn thật theo công ty ở {@code companies.custom_table_limit}. */
    static final int MAX_TABLES = 20;
    static final int MAX_COLUMNS = 30;
    static final int MAX_COLUMNS_TOTAL = 60;
    static final int MAX_OPTIONS = 50;
    static final int MAX_MENU = 8;
    static final Set<String> TYPES = Set.of("TEXT", "TEXTAREA", "NUMBER", "MONEY", "DATE", "TIME", "BOOL", "SELECT", "EMPLOYEE", "DEPARTMENT");
    /** Chỉ cho chọn trong danh sách cố định: giao diện ánh xạ sang biểu tượng có sẵn (bản release cắt font biểu tượng không dùng). */
    static final Set<String> ICONS = Set.of("table", "people", "build", "inventory", "assignment", "event", "place", "receipt", "folder", "star");
    private static final Pattern CODE = Pattern.compile("^[A-Z][A-Z0-9_]{0,19}$");

    private final CustomTableRepository tables;
    private final com.bosskin.repository.company.CompanyRepository companyRepo;
    private final CustomTableColumnRepository columns;
    private final CustomTableRecordRepository records;
    private final RoleRepository roles;
    private final AuditService audit;

    // ── Quyền ───────────────────────────────────────────────────────────────

    static ResponseStatusException bad(String key) { return new ResponseStatusException(HttpStatus.BAD_REQUEST, key); }

    static ResponseStatusException forbidden() { return new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied"); }

    static ResponseStatusException notFound() { return new ResponseStatusException(HttpStatus.NOT_FOUND, "error.customtable.not_found"); }

    static List<Long> parseIds(String csv) {
        if (csv == null || csv.isBlank()) return List.of();
        List<Long> out = new ArrayList<>();
        for (String s : csv.split(",")) {
            try { out.add(Long.parseLong(s.trim())); } catch (NumberFormatException ignored) { /* bỏ mục hỏng */ }
        }
        return out;
    }

    static String joinIds(Collection<Long> ids) {
        return ids == null || ids.isEmpty() ? null : ids.stream().map(String::valueOf).collect(Collectors.joining(","));
    }

    /**
     * Danh sách vai trò của bảng chỉ là CỔNG VÀO: trống = ai có mã quyền cũng vào; phạm vi phòng ban vẫn theo người dùng.
     * System admin (impersonate) và khoá MCP đi thẳng qua cổng này (không có vai trò để so); khoá MCP vẫn chỉ làm được việc
     * mà mã quyền {@code CUSTOM_TABLE_*} trong khoá cho phép ({@code hasPermission} ở các hàm gọi).
     */
    static boolean holdsAny(User u, String roleIdsCsv) {
        List<Long> ids = parseIds(roleIdsCsv);
        if (ids.isEmpty() || SysAdminImpersonateUser.bypassesRoleGates(u)) return true;
        return u.getRoles() != null && u.getRoles().stream().anyMatch(r -> ids.contains(r.getId()));
    }

    static boolean canManage(User u) { return u.hasPermission("CUSTOM_TABLE_MANAGE"); }

    static boolean canViewRows(User u, CustomTable t) { return u.hasPermission("CUSTOM_TABLE_VIEW") && holdsAny(u, t.getViewRoleIds()); }

    static boolean canEditRows(User u, CustomTable t) {
        return canViewRows(u, t) && u.hasPermission("CUSTOM_TABLE_EDIT") && holdsAny(u, t.getEditRoleIds());
    }

    static boolean canSelfView(User u, CustomTable t, boolean hasOwner) {
        return hasOwner && u.getEmployeeId() != null && u.hasPermission("CUSTOM_TABLE_SELF") && t.getSelfEntry() != CustomTable.SelfEntry.NONE;
    }

    static boolean canSelfEnter(User u, CustomTable t, boolean hasOwner) {
        return canSelfView(u, t, hasOwner) && t.getSelfEntry() == CustomTable.SelfEntry.ENTER;
    }

    /** Cột đầu tiên (chưa ẩn, theo thứ tự) của một kiểu — nguồn của nhân viên / phòng ban / ngày của dòng. */
    static CustomTableColumn firstOf(List<CustomTableColumn> cols, String type) {
        return cols.stream().filter(c -> !c.isArchived() && type.equals(c.getType()))
            .min(Comparator.comparingInt(CustomTableColumn::getSortOrder).thenComparing(CustomTableColumn::getId)).orElse(null);
    }

    static boolean hasOwner(List<CustomTableColumn> cols) { return firstOf(cols, "EMPLOYEE") != null; }

    static boolean canUse(User u, CustomTable t, List<CustomTableColumn> cols) {
        return canManage(u) || canViewRows(u, t) || canSelfView(u, t, hasOwner(cols));
    }

    private static boolean hasAnyTablePermission(User u) {
        return u.hasPermission("CUSTOM_TABLE_VIEW") || u.hasPermission("CUSTOM_TABLE_EDIT")
            || u.hasPermission("CUSTOM_TABLE_SELF") || u.hasPermission("CUSTOM_TABLE_MANAGE");
    }

    static Long companyOf(User user) {
        if (user == null || user.getCompanyId() == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        return user.getCompanyId();
    }

    // ── Đọc ─────────────────────────────────────────────────────────────────

    /** Bảng + cột (đã nạp) với kiểm quyền "được dùng bảng này"; không dùng được = 404 để không lộ bảng có tồn tại. */
    Loaded requireUsable(User user, String code) {
        Long companyId = companyOf(user);
        if (!hasAnyTablePermission(user)) throw forbidden();
        CustomTable t = tables.findByCompanyIdAndCode(companyId, code == null ? "" : code.trim().toUpperCase(Locale.ROOT)).orElseThrow(CustomTableService::notFound);
        List<CustomTableColumn> cols = columns.findByTableIdOrderBySortOrderAscIdAsc(t.getId());
        if (!canUse(user, t, cols)) throw notFound();
        return new Loaded(t, cols);
    }

    record Loaded(CustomTable table, List<CustomTableColumn> columns) {
        List<CustomTableColumn> active() { return columns.stream().filter(c -> !c.isArchived()).toList(); }
    }

    @Transactional(readOnly = true)
    public List<CustomTableDTO.TableResponse> list(User user) {
        Long companyId = companyOf(user);
        if (!hasAnyTablePermission(user)) throw forbidden();
        List<CustomTable> all = tables.findByCompanyIdOrderByMenuOrderAscNameAsc(companyId);
        Map<Long, List<CustomTableColumn>> byTable = all.isEmpty() ? Map.of() : columns
            .findByTableIdInOrderBySortOrderAscIdAsc(all.stream().map(CustomTable::getId).toList())
            .stream().collect(Collectors.groupingBy(CustomTableColumn::getTableId));
        List<CustomTableDTO.TableResponse> out = new ArrayList<>();
        for (CustomTable t : all) {
            List<CustomTableColumn> cols = byTable.getOrDefault(t.getId(), List.of());
            if (canUse(user, t, cols)) out.add(toResponse(user, t, cols, records.countByTableId(t.getId())));
        }
        return out;
    }

    @Transactional(readOnly = true)
    public CustomTableDTO.TableResponse get(User user, String code) {
        Loaded l = requireUsable(user, code);
        return toResponse(user, l.table(), l.columns(), records.countByTableId(l.table().getId()));
    }

    /** Các bảng hiện ở menu của người dùng (tối đa {@value #MAX_MENU}). */
    @Transactional(readOnly = true)
    public List<CustomTableDTO.MenuItem> menu(User user) {
        Long companyId = companyOf(user);
        if (!hasAnyTablePermission(user)) return List.of();
        List<CustomTable> shown = tables.findByCompanyIdOrderByMenuOrderAscNameAsc(companyId).stream().filter(CustomTable::isShowInMenu).toList();
        if (shown.isEmpty()) return List.of();
        Map<Long, List<CustomTableColumn>> byTable = columns.findByTableIdInOrderBySortOrderAscIdAsc(shown.stream().map(CustomTable::getId).toList())
            .stream().collect(Collectors.groupingBy(CustomTableColumn::getTableId));
        return shown.stream().filter(t -> canUse(user, t, byTable.getOrDefault(t.getId(), List.of())))
            .limit(MAX_MENU)
            .map(t -> CustomTableDTO.MenuItem.builder().code(t.getCode()).name(t.getName()).icon(t.getIcon()).build()).toList();
    }

    // ── Ghi định nghĩa ──────────────────────────────────────────────────────

    @Transactional
    public CustomTableDTO.TableResponse create(User user, CustomTableDTO.TableUpsert body) {
        Long companyId = companyOf(user);
        if (!canManage(user)) throw forbidden();
        if (body == null) throw bad("error.customtable.name_invalid");
        String code = body.getCode() == null ? "" : body.getCode().trim().toUpperCase(Locale.ROOT);
        if (!CODE.matcher(code).matches()) throw bad("error.customtable.code_invalid");
        int limit = companyRepo.findById(companyId).map(c -> c.getCustomTableLimit()).orElse(MAX_TABLES);
        if (tables.countByCompanyId(companyId) >= limit) throw bad("error.customtable.limit_tables|" + limit);
        if (tables.findByCompanyIdAndCode(companyId, code).isPresent()) throw bad("error.customtable.code_duplicate");
        CustomTable t = CustomTable.builder().companyId(companyId).code(code).build();
        applyHeader(user, t, body);
        t = tables.save(t);
        saveColumns(t, body.getColumns(), false);
        audit.log("CUSTOM_TABLE_CREATE").entity("CUSTOM_TABLE", t.getId()).summary(t.getName() + " (" + t.getCode() + ")").save();
        return toResponse(user, t, columns.findByTableIdOrderBySortOrderAscIdAsc(t.getId()), 0);
    }

    @Transactional
    public CustomTableDTO.TableResponse update(User user, String code, CustomTableDTO.TableUpsert body) {
        Long companyId = companyOf(user);
        if (!canManage(user)) throw forbidden();
        CustomTable t = tables.findByCompanyIdAndCode(companyId, code == null ? "" : code.trim().toUpperCase(Locale.ROOT)).orElseThrow(CustomTableService::notFound);
        if (body == null) throw bad("error.customtable.name_invalid");
        applyHeader(user, t, body);
        boolean hasRecords = records.countByTableId(t.getId()) > 0;
        tables.save(t);
        saveColumns(t, body.getColumns(), hasRecords);
        audit.log("CUSTOM_TABLE_UPDATE").entity("CUSTOM_TABLE", t.getId()).summary(t.getName() + " (" + t.getCode() + ")").save();
        return toResponse(user, t, columns.findByTableIdOrderBySortOrderAscIdAsc(t.getId()), records.countByTableId(t.getId()));
    }

    @Transactional
    public void delete(User user, String code) {
        Long companyId = companyOf(user);
        if (!canManage(user)) throw forbidden();
        CustomTable t = tables.findByCompanyIdAndCode(companyId, code == null ? "" : code.trim().toUpperCase(Locale.ROOT)).orElseThrow(CustomTableService::notFound);
        tables.delete(t);
        audit.log("CUSTOM_TABLE_DELETE").entity("CUSTOM_TABLE", t.getId()).summary(t.getName() + " (" + t.getCode() + ")").save();
    }

    private void applyHeader(User user, CustomTable t, CustomTableDTO.TableUpsert body) {
        String name = body.getName() == null ? "" : body.getName().trim();
        if (name.isEmpty() || name.length() > 100) throw bad("error.customtable.name_invalid");
        String icon = body.getIcon() == null || body.getIcon().isBlank() ? "table" : body.getIcon().trim();
        if (!ICONS.contains(icon)) throw bad("error.customtable.icon_invalid");
        CustomTable.SelfEntry self;
        try {
            self = body.getSelfEntry() == null || body.getSelfEntry().isBlank() ? CustomTable.SelfEntry.NONE : CustomTable.SelfEntry.valueOf(body.getSelfEntry().trim());
        } catch (IllegalArgumentException e) {
            throw bad("error.customtable.self_entry_invalid");
        }
        String addLabel = body.getAddLabel() == null ? null : body.getAddLabel().trim();
        if (addLabel != null && addLabel.isEmpty()) addLabel = null;
        if (addLabel != null && addLabel.length() > 40) throw bad("error.customtable.add_label_invalid");
        boolean show = Boolean.TRUE.equals(body.getShowInMenu());
        if (show && !t.isShowInMenu()) {
            long shown = tables.findByCompanyIdOrderByMenuOrderAscNameAsc(companyOf(user)).stream().filter(CustomTable::isShowInMenu).count();
            if (shown >= MAX_MENU) throw bad("error.customtable.menu_limit");
        }
        t.setName(name);
        t.setIcon(icon);
        t.setShowInMenu(show);
        t.setMenuOrder(body.getMenuOrder() == null ? 0 : Math.max(0, Math.min(body.getMenuOrder(), 9999)));
        t.setSelfEntry(self);
        t.setAddLabel(addLabel);
        t.setViewRoleIds(checkRoles(user, body.getViewRoleIds()));
        t.setEditRoleIds(checkRoles(user, body.getEditRoleIds()));
    }

    private String checkRoles(User user, List<Long> ids) {
        if (ids == null || ids.isEmpty()) return null;
        Set<Long> want = new LinkedHashSet<>(ids);
        if (want.size() > 20) throw bad("error.customtable.role_unknown");
        Set<Long> have = roles.findByCompanyId(user.getCompanyId()).stream().map(Role::getId).collect(Collectors.toSet());
        if (!have.containsAll(want)) throw bad("error.customtable.role_unknown");
        return joinIds(want);
    }

    /**
     * Lưu danh sách cột theo thứ tự gửi lên. Cột có khoá cũ = sửa; không có khoá = cột mới (khoá c{n} tiếp theo); cột cũ vắng mặt = ẩn
     * (dữ liệu giữ nguyên). Khi bảng đã có dòng: không đổi kiểu cột, không đổi cột Nhân viên / Phòng ban / Ngày đầu tiên.
     */
    private void saveColumns(CustomTable t, List<CustomTableDTO.ColumnUpsert> req, boolean hasRecords) {
        List<CustomTableColumn> old = columns.findByTableIdOrderBySortOrderAscIdAsc(t.getId());
        if (req == null || req.isEmpty()) throw bad("error.customtable.columns_required");
        if (req.size() > MAX_COLUMNS) throw bad("error.customtable.limit_columns");
        Map<String, CustomTableColumn> byKey = old.stream().collect(Collectors.toMap(CustomTableColumn::getColKey, c -> c));
        int next = old.stream().mapToInt(c -> numberOf(c.getColKey())).max().orElse(0) + 1;
        String oldEmp = keyOf(firstOf(old, "EMPLOYEE")), oldDept = keyOf(firstOf(old, "DEPARTMENT")), oldDate = keyOf(firstOf(old, "DATE"));

        List<CustomTableColumn> result = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        int order = 0;
        for (CustomTableDTO.ColumnUpsert c : req) {
            String label = c.getLabel() == null ? "" : c.getLabel().trim();
            if (label.isEmpty() || label.length() > 100) throw bad("error.customtable.column_label_invalid");
            String group = c.getGroupLabel() == null ? null : c.getGroupLabel().trim();
            if (group != null && group.isEmpty()) group = null;
            if (group != null && group.length() > 60) throw bad("error.customtable.group_label_invalid");
            String desc = c.getDescription() == null ? null : c.getDescription().trim();
            if (desc != null && desc.isEmpty()) desc = null;
            if (desc != null && desc.length() > 200) throw bad("error.customtable.description_invalid");
            String type = c.getType() == null ? "" : c.getType().trim().toUpperCase(Locale.ROOT);
            if (!TYPES.contains(type)) throw bad("error.customtable.column_type_invalid|" + label);
            CustomTableColumn col;
            if (c.getKey() == null || c.getKey().isBlank()) {
                if (old.size() + result.stream().filter(x -> x.getId() == null).count() >= MAX_COLUMNS_TOTAL) throw bad("error.customtable.limit_columns");
                col = CustomTableColumn.builder().tableId(t.getId()).colKey("c" + (next++)).build();
            } else {
                col = byKey.get(c.getKey().trim());
                if (col == null) throw bad("error.customtable.column_unknown|" + c.getKey());
                if (!seen.add(col.getColKey())) throw bad("error.customtable.column_duplicate|" + label);
                if (hasRecords && !col.getType().equals(type)) throw bad("error.customtable.type_locked|" + label);
            }
            col.setLabel(label);
            col.setGroupLabel(group);
            col.setDescription(desc);
            col.setType(type);
            col.setRequired(Boolean.TRUE.equals(c.getRequired()));
            col.setShowInList(c.getShowInList() == null || c.getShowInList());
            col.setArchived(false);
            col.setSortOrder(order++);
            col.setDecimals(("NUMBER".equals(type) || "MONEY".equals(type)) ? Math.max(0, Math.min(c.getDecimals() == null ? 0 : c.getDecimals(), 4)) : 0);
            if ("SELECT".equals(type)) {
                List<String> opts = c.getOptions() == null ? List.of() : c.getOptions().stream().filter(Objects::nonNull).map(String::trim).filter(s -> !s.isEmpty()).distinct().toList();
                if (opts.isEmpty()) throw bad("error.customtable.options_required|" + label);
                if (opts.size() > MAX_OPTIONS || opts.stream().anyMatch(s -> s.length() > 100)) throw bad("error.customtable.options_invalid|" + label);
                col.setOptions(String.join("\n", opts));
            } else {
                col.setOptions(null);
            }
            result.add(col);
        }
        // cột cũ vắng mặt = ẩn
        List<CustomTableColumn> archived = new ArrayList<>();
        int tail = 1000;
        for (CustomTableColumn o : old) {
            if (!seen.contains(o.getColKey()) && !o.isArchived()) {
                o.setArchived(true);
                o.setSortOrder(tail++);
                archived.add(o);
            }
        }
        if (hasRecords) {
            String newEmp = keyOf(firstOf(result, "EMPLOYEE")), newDept = keyOf(firstOf(result, "DEPARTMENT")), newDate = keyOf(firstOf(result, "DATE"));
            if ((oldEmp != null && !oldEmp.equals(newEmp)) || (oldDept != null && !oldDept.equals(newDept)) || (oldDate != null && !oldDate.equals(newDate))) {
                throw bad("error.customtable.owner_column_locked");
            }
        }
        columns.saveAll(result);
        if (!archived.isEmpty()) columns.saveAll(archived);
    }

    private static String keyOf(CustomTableColumn c) { return c == null ? null : c.getColKey(); }

    private static int numberOf(String key) {
        try { return Integer.parseInt(key.substring(1)); } catch (RuntimeException e) { return 0; }
    }

    // ── Chuyển đổi ──────────────────────────────────────────────────────────

    private CustomTableDTO.TableResponse toResponse(User user, CustomTable t, List<CustomTableColumn> cols, long recordCount) {
        boolean manage = canManage(user);
        List<CustomTableDTO.ColumnResponse> cr = cols.stream().filter(c -> manage || !c.isArchived()).map(c ->
            CustomTableDTO.ColumnResponse.builder().key(c.getColKey()).label(c.getLabel()).groupLabel(c.getGroupLabel()).description(c.getDescription()).type(c.getType()).required(c.isRequired())
                .options(c.getOptions() == null || c.getOptions().isBlank() ? List.of() : Arrays.asList(c.getOptions().split("\n")))
                .decimals(c.getDecimals()).showInList(c.isShowInList()).archived(c.isArchived()).build()).toList();
        return CustomTableDTO.TableResponse.builder().id(t.getId()).code(t.getCode()).name(t.getName()).icon(t.getIcon())
            .showInMenu(t.isShowInMenu()).menuOrder(t.getMenuOrder())
            .viewRoleIds(manage ? parseIds(t.getViewRoleIds()) : List.of()).editRoleIds(manage ? parseIds(t.getEditRoleIds()) : List.of())
            .selfEntry(t.getSelfEntry().name()).addLabel(t.getAddLabel()).columns(cr).recordCount(recordCount)
            .canView(canViewRows(user, t) || canSelfView(user, t, hasOwner(cols)))
            .canEdit(canEditRows(user, t) || canSelfEnter(user, t, hasOwner(cols))).canManage(manage)
            .hasEmployee(firstOf(cols, "EMPLOYEE") != null).hasDepartment(firstOf(cols, "DEPARTMENT") != null).hasDate(firstOf(cols, "DATE") != null)
            .build();
    }
}
