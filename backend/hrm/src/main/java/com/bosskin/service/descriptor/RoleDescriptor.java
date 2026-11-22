package com.bosskin.service.descriptor;

import com.bosskin.entity.role.Permission;
import com.bosskin.entity.role.Role;
import com.bosskin.entity.account.User;
import com.bosskin.repository.role.RoleRepository;
import com.bosskin.repository.account.UserRepository;
import com.bosskin.service.employee.AccessImportService;
import com.bosskin.util.ExcelColumn;
import com.bosskin.util.ExcelEntityDescriptor;
import com.bosskin.util.FilterDefinition;
import com.bosskin.util.ImportCommand;
import com.bosskin.util.SheetImportResult;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Excel vai trò (chỉ Excel — KHÔNG có trong gói AI): tên, mô tả, danh sách MÃ quyền (cách nhau ;). Qua {@link AccessImportService}: cần ROLE_MANAGE, chỉ cấp được quyền
 * mình đang có, không sửa vai trò của chính mình / vai trò hệ thống, phạm vi phòng ban theo quyền giữ nguyên. Không xoá vai trò qua Excel.
 */
@Component
@Order(6)
@RequiredArgsConstructor
public class RoleDescriptor implements ExcelEntityDescriptor<RoleDescriptor.Row> {

    private final AccessImportService service;
    private final RoleRepository roleRepo;
    private final UserRepository userRepo;

    @Data
    public static class Row {
        private String name;
        private String description;
        private String permissions;
        private String system;
    }

    @Override public String sheetKey() { return "excel.sheet.role.list"; }
    @Override public String type()     { return "role"; }

    @Override
    public List<ExcelColumn<Row>> columns() {
        return List.of(
            ExcelColumn.ofI18n("excel.col.role.name",        r -> r.getName(),        (r, v) -> r.setName(v)),
            ExcelColumn.ofI18n("excel.col.role.description", r -> r.getDescription(), (r, v) -> r.setDescription(v)),
            ExcelColumn.ofI18n("excel.col.role.permissions", r -> r.getPermissions(), (r, v) -> r.setPermissions(v)),
            ExcelColumn.readOnlyI18n("excel.col.role.system", r -> r.getSystem())
        );
    }

    @Override public Row newRow() { return new Row(); }

    @Override
    public List<FilterDefinition> filterDefinitions(Long companyId) {
        return List.of(FilterDefinition.text("search", "filter.search"));
    }

    @Override
    @Transactional(readOnly = true)
    public List<Row> loadForExport(Long companyId, Long userId, Map<String, String> filters) {
        String search = filters.getOrDefault("search", "").trim().toLowerCase(Locale.ROOT);
        User caller = userId == null ? null : userRepo.findById(userId).orElse(null);
        if (caller == null || !caller.hasPermission("ROLE_MANAGE")) return List.of();
        List<Row> out = new ArrayList<>();
        for (Role r : roleRepo.findByCompanyId(companyId)) {
            if (!search.isEmpty() && !r.getName().toLowerCase(Locale.ROOT).contains(search)) continue;
            Row row = new Row();
            row.setName(r.getName());
            row.setDescription(r.getDescription() == null ? "" : r.getDescription());
            row.setPermissions(r.getPermissions().stream().map(Permission::getCode).sorted().collect(Collectors.joining(";")));
            row.setSystem(String.valueOf(r.isSystem()));
            out.add(row);
        }
        out.sort(java.util.Comparator.comparing(Row::getName));
        return out;
    }

    @Override public String getIdentifier(Row row) { return row.getName() == null ? "" : row.getName().trim(); }

    @Override
    @Transactional
    public List<SheetImportResult.RowResult> importRows(Long companyId, Long userId, List<RowWithCommand<Row>> rows, boolean dryRun) {
        User user = userId == null ? null : userRepo.findById(userId).orElse(null);
        List<SheetImportResult.RowResult> results = new ArrayList<>();
        for (RowWithCommand<Row> rw : rows) {
            int n = rw.rowNum();
            if (rw.command() == null) { results.add(SheetImportResult.RowResult.skip(n)); continue; }
            Row d = rw.data();
            if (d.getName() == null || d.getName().isBlank()) { results.add(SheetImportResult.RowResult.error(n, "error.role.name_invalid")); continue; }
            if (user == null) { results.add(SheetImportResult.RowResult.error(n, "error.permission.denied")); continue; }
            if (rw.command() == ImportCommand.DELETE) { results.add(SheetImportResult.RowResult.error(n, "error.role.import_delete_unsupported")); continue; }
            List<String> perms = d.getPermissions() == null || d.getPermissions().isBlank() ? null
                : Arrays.stream(d.getPermissions().split("[;,\\s]+")).filter(x -> !x.isBlank()).map(String::trim).toList();
            AccessImportService.RowOutcome o = service.importRole(user, d.getName(), d.getDescription(), perms, dryRun);
            if (o.error() != null) results.add(SheetImportResult.RowResult.error(n, o.error()));
            else if (o.diff() == null) results.add(SheetImportResult.RowResult.ok(n));
            else if (o.diff().isEmpty()) results.add(SheetImportResult.RowResult.of(n, "OK", "preview.noChange"));
            else results.add(SheetImportResult.RowResult.of(n, "OK", o.diff()));
        }
        return results;
    }
}
