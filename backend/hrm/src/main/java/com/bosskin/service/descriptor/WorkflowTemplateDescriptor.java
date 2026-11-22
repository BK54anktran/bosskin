package com.bosskin.service.descriptor;

import com.bosskin.dto.workflow.WorkflowDTO;
import com.bosskin.entity.account.User;
import com.bosskin.repository.company.CompanyRepository;
import com.bosskin.repository.account.UserRepository;
import com.bosskin.service.workflow.WorkflowTemplateService;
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
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Excel mẫu đơn quy trình (V52): một dòng = một mẫu (khoá = tên mẫu). Ô biểu mẫu và chuỗi duyệt nằm trong hai ô JSON cùng cấu trúc màn "Mẫu đơn & quy trình";
 * vai trò / người duyệt đi bằng TÊN vai trò (roleName) và EMAIL (userEmail) thay vì id. Ghi qua {@link WorkflowTemplateService} (cùng kiểm tra:
 * người duyệt phải có WORKFLOW_SUBMIT, bước hành động cần EMPLOYEE_UPDATE của người nhập). Cần WORKFLOW_MANAGE. Sửa nội dung = phiên bản mới; giống bản đang có = không đổi.
 */
@Component
@Order(150)
@RequiredArgsConstructor
public class WorkflowTemplateDescriptor implements ExcelEntityDescriptor<WorkflowTemplateDescriptor.Row> {

    private final WorkflowTemplateService service;
    private final UserRepository userRepo;
    private final CompanyRepository companyRepo;

    @Data
    public static class Row {
        private String name;
        private String description;
        private String active;
        private String fields;
        private String steps;
        private String submitRoles;
        private String viewRoles;
    }

    @Override public String sheetKey() { return "excel.sheet.workflow_template.list"; }
    @Override public String type()     { return "workflow_template"; }

    @Override
    public List<ExcelColumn<Row>> columns() {
        return List.of(
            ExcelColumn.ofI18n("excel.col.workflowTemplate.name",        r -> r.getName(),        (r, v) -> r.setName(v)),
            ExcelColumn.ofI18n("excel.col.workflowTemplate.description", r -> r.getDescription(), (r, v) -> r.setDescription(v)),
            ExcelColumn.ofI18n("excel.col.workflowTemplate.active",      r -> r.getActive(),      (r, v) -> r.setActive(v)),
            ExcelColumn.ofI18n("excel.col.workflowTemplate.fields",      r -> r.getFields(),      (r, v) -> r.setFields(v)),
            ExcelColumn.ofI18n("excel.col.workflowTemplate.steps",       r -> r.getSteps(),       (r, v) -> r.setSteps(v)),
            ExcelColumn.ofI18n("excel.col.workflowTemplate.submitRoles", r -> r.getSubmitRoles(), (r, v) -> r.setSubmitRoles(v)),
            ExcelColumn.ofI18n("excel.col.workflowTemplate.viewRoles",   r -> r.getViewRoles(),   (r, v) -> r.setViewRoles(v))
        );
    }

    @Override public Row newRow() { return new Row(); }

    @Override
    public List<FilterDefinition> filterDefinitions(Long companyId) {
        return List.of(FilterDefinition.text("search", "filter.search"));
    }

    @Override
    public List<Row> loadForExport(Long companyId, Long userId, Map<String, String> filters) {
        User user = userId == null ? null : userRepo.findById(userId).orElse(null);
        if (!enabled(companyId) || user == null || !user.hasPermission("WORKFLOW_MANAGE")) return List.of();
        String search = filters.getOrDefault("search", "").trim().toLowerCase(Locale.ROOT);
        List<Row> out = new ArrayList<>();
        for (WorkflowDTO.TemplateResponse t : service.list(user, false)) {
            if (!search.isEmpty() && !t.getName().toLowerCase(Locale.ROOT).contains(search)) continue;
            String[] c = service.exportColumns(user, t);
            Row r = new Row();
            r.setName(t.getName());
            r.setDescription(t.getDescription() == null ? "" : t.getDescription());
            r.setActive(String.valueOf(t.isActive()));
            r.setFields(c[0]);
            r.setSteps(c[1]);
            r.setSubmitRoles(c[2]);
            r.setViewRoles(c[3]);
            out.add(r);
        }
        return out;
    }

    @Override public String getIdentifier(Row row) { return row.getName() == null ? "" : row.getName().trim(); }

    @Override
    @Transactional
    public List<SheetImportResult.RowResult> importRows(Long companyId, Long userId, List<RowWithCommand<Row>> rows, boolean dryRun) {
        boolean enabled = enabled(companyId);
        User user = userId == null ? null : userRepo.findById(userId).orElse(null);
        List<SheetImportResult.RowResult> results = new ArrayList<>();
        for (RowWithCommand<Row> rw : rows) {
            int n = rw.rowNum();
            if (rw.command() == null) { results.add(SheetImportResult.RowResult.skip(n)); continue; }
            Row d = rw.data();
            if (d.getName() == null || d.getName().isBlank()) { results.add(SheetImportResult.RowResult.error(n, "error.workflow.name_required")); continue; }
            if (!enabled) { results.add(SheetImportResult.RowResult.error(n, "error.company.feature_disabled")); continue; }
            if (user == null) { results.add(SheetImportResult.RowResult.error(n, "error.permission.denied")); continue; }
            WorkflowTemplateService.RowOutcome o = service.importTemplate(user, d.getName(), d.getDescription(), blank(d.getActive()) ? null : bool(d.getActive()),
                d.getFields(), d.getSteps(), blankToNull(d.getSubmitRoles()), blankToNull(d.getViewRoles()), rw.command() == ImportCommand.DELETE, dryRun);
            if (o.error() != null) results.add(SheetImportResult.RowResult.error(n, o.error()));
            else if (o.skipped()) results.add(SheetImportResult.RowResult.skip(n));
            else if (o.diff() == null) results.add(SheetImportResult.RowResult.ok(n));
            else if (o.diff().isEmpty()) results.add(SheetImportResult.RowResult.of(n, "OK", "preview.noChange"));
            else results.add(SheetImportResult.RowResult.of(n, "OK", o.diff()));
        }
        return results;
    }

    private boolean enabled(Long companyId) {
        return companyRepo.findById(companyId).map(c -> com.bosskin.core.HrmCompany.workflowActive(c)).orElse(false);
    }

    private static boolean blank(String v) { return v == null || v.isBlank(); }

    private static boolean bool(String v) {
        if (v == null || v.isBlank()) return true;
        String s = v.trim().toLowerCase(Locale.ROOT);
        return s.equals("true") || s.equals("1") || s.equals("x") || s.equals("yes") || s.equals("có") || s.equals("co");
    }

    /** Ô trống = giữ nguyên (null); "-" = bỏ giới hạn vai trò (chuỗi rỗng). */
    private static String blankToNull(String v) {
        if (v == null || v.isBlank()) return null;
        return "-".equals(v.trim()) ? "" : v;
    }
}
