package com.bosskin.service.descriptor;

import com.bosskin.entity.role.Role;
import com.bosskin.entity.account.User;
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
 * Excel vai trò của tài khoản (chỉ Excel — KHÔNG có trong gói AI): email + danh sách TÊN vai trò (cách nhau ;) = bộ vai trò mới của tài khoản.
 * Qua {@link AccessImportService}: cần USER_MANAGE, người nhận trong phạm vi, không gán cho chính mình / admin đầu tiên, chỉ gán vai trò có quyền không vượt quyền mình.
 * Không tạo tài khoản (tài khoản sinh từ nhập nhân viên); mật khẩu không đi qua file.
 */
@Component
@Order(82)
@RequiredArgsConstructor
public class UserRoleDescriptor implements ExcelEntityDescriptor<UserRoleDescriptor.Row> {

    private final AccessImportService service;
    private final UserRepository userRepo;

    @Data
    public static class Row {
        private String email;
        private String empName;
        private String roles;
    }

    @Override public String sheetKey() { return "excel.sheet.user_role.list"; }
    @Override public String type()     { return "user_role"; }

    @Override
    public List<ExcelColumn<Row>> columns() {
        return List.of(
            ExcelColumn.ofI18n("excel.col.userRole.email", r -> r.getEmail(), (r, v) -> r.setEmail(v)),
            ExcelColumn.readOnlyI18n("excel.col.userRole.empName", r -> r.getEmpName()),
            ExcelColumn.ofI18n("excel.col.userRole.roles", r -> r.getRoles(), (r, v) -> r.setRoles(v))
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
        if (caller == null || !caller.hasPermission("USER_MANAGE")) return List.of();
        List<Row> out = new ArrayList<>();
        for (User u : userRepo.findByCompanyId(companyId)) {
            if (!service.inManageScope(caller, u)) continue;
            if (!search.isEmpty() && !u.getEmail().toLowerCase(Locale.ROOT).contains(search)) continue;
            Row r = new Row();
            r.setEmail(u.getEmail());
            r.setEmpName(java.util.Objects.requireNonNullElse(com.bosskin.core.UserEmployees.fullNameOf(u), ""));
            r.setRoles(u.getRoles().stream().map(Role::getName).sorted().collect(Collectors.joining(";")));
            out.add(r);
        }
        out.sort(java.util.Comparator.comparing(Row::getEmail));
        return out;
    }

    @Override public String getIdentifier(Row row) { return row.getEmail() == null ? "" : row.getEmail().trim(); }

    @Override
    @Transactional
    public List<SheetImportResult.RowResult> importRows(Long companyId, Long userId, List<RowWithCommand<Row>> rows, boolean dryRun) {
        User caller = userId == null ? null : userRepo.findById(userId).orElse(null);
        List<SheetImportResult.RowResult> results = new ArrayList<>();
        for (RowWithCommand<Row> rw : rows) {
            int n = rw.rowNum();
            if (rw.command() == null) { results.add(SheetImportResult.RowResult.skip(n)); continue; }
            Row d = rw.data();
            if (d.getEmail() == null || d.getEmail().isBlank()) { results.add(SheetImportResult.RowResult.error(n, "error.user.not_found|")); continue; }
            if (caller == null) { results.add(SheetImportResult.RowResult.error(n, "error.permission.denied")); continue; }
            if (rw.command() == ImportCommand.DELETE) { results.add(SheetImportResult.RowResult.error(n, "error.user.import_delete_unsupported")); continue; }
            List<String> names = d.getRoles() == null ? List.of() : Arrays.stream(d.getRoles().split(";")).map(String::trim).filter(x -> !x.isEmpty()).toList();
            AccessImportService.RowOutcome o = service.importUserRoles(caller, d.getEmail(), names, dryRun);
            if (o.error() != null) results.add(SheetImportResult.RowResult.error(n, o.error()));
            else if (o.diff() == null || o.diff().isEmpty()) results.add(SheetImportResult.RowResult.of(n, "OK", "preview.noChange"));
            else results.add(SheetImportResult.RowResult.of(n, "OK", o.diff()));
        }
        return results;
    }
}
