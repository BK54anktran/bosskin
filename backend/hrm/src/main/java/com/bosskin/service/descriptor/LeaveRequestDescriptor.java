package com.bosskin.service.descriptor;

import com.bosskin.dto.leave.LeaveDTO;
import com.bosskin.entity.account.User;
import com.bosskin.repository.company.DepartmentRepository;
import com.bosskin.repository.account.UserRepository;
import com.bosskin.service.leave.LeaveService;
import com.bosskin.util.ExcelColumn;
import com.bosskin.util.ExcelColumn.ColType;
import com.bosskin.util.ExcelEntityDescriptor;
import com.bosskin.util.FilterDefinition;
import com.bosskin.util.SheetImportResult;
import lombok.RequiredArgsConstructor;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Đơn nghỉ phép (loại dữ liệu "leave_request"). Chỉ xuất (không nhập lại): dữ liệu lấy qua đúng hàm của màn hình nên phạm vi phòng ban / quyền xem
 * giống màn hình; tối đa {@value #MAX_ROWS} dòng mỗi lần.
 */
@Component
@Order(130)
@RequiredArgsConstructor
public class LeaveRequestDescriptor implements ExcelEntityDescriptor<LeaveDTO.LeaveRequestResponse> {

    private static final int MAX_ROWS = 10_000;
    private static final int PAGE = 200;
    private static final String G = "request";

    private final LeaveService service;
    private final UserRepository userRepo;
    private final DepartmentRepository deptRepo;

    @Override public String sheetKey() { return "excel.sheet.leave_request.list"; }
    @Override public String type()     { return "leave_request"; }
    @Override public boolean importable() { return false; }

    @Override
    public List<ExcelColumn<LeaveDTO.LeaveRequestResponse>> columns() {
        return List.of(
            ExcelColumn.readOnlyI18n("excel.col.leaveRequest.employeeCode", G, r -> r.getEmployeeCode()),
            ExcelColumn.readOnlyI18n("excel.col.leaveRequest.employeeName", G, r -> r.getEmployeeName()),
            ExcelColumn.readOnlyI18n("excel.col.leaveRequest.departmentName", G, r -> r.getDepartmentName()),
            ExcelColumn.readOnlyI18n("excel.col.leaveRequest.leaveTypeName", G, r -> r.getLeaveTypeName()),
            ExcelColumn.readOnlyI18n("excel.col.leaveRequest.fromDate", G, r -> r.getFromDate()),
            ExcelColumn.readOnlyI18n("excel.col.leaveRequest.toDate", G, r -> r.getToDate()),
            ExcelColumn.readOnlyI18n("excel.col.leaveRequest.fromTime", G, r -> r.getFromTime()),
            ExcelColumn.readOnlyI18n("excel.col.leaveRequest.toTime", G, r -> r.getToTime()),
            ExcelColumn.readOnlyI18n("excel.col.leaveRequest.amount", G, ColType.DECIMAL, r -> r.getRequestedAmount()),
            ExcelColumn.readOnlyI18n("excel.col.leaveRequest.status", G, r -> r.getStatus()),
            ExcelColumn.readOnlyI18n("excel.col.leaveRequest.reason", G, r -> r.getReason()),
            ExcelColumn.readOnlyI18n("excel.col.leaveRequest.adminNote", G, r -> r.getAdminNote()),
            ExcelColumn.readOnlyI18n("excel.col.leaveRequest.processedBy", G, r -> r.getProcessedByName()),
            ExcelColumn.readOnlyI18n("excel.col.leaveRequest.createdAt", G, r -> r.getCreatedAt()),
            ExcelColumn.readOnlyI18n("excel.col.leaveRequest.processedAt", G, r -> r.getProcessedAt())
        );
    }

    @Override
    public LeaveDTO.LeaveRequestResponse newRow() { return new LeaveDTO.LeaveRequestResponse(); }

    @Override
    public List<LeaveDTO.LeaveRequestResponse> loadForExport(Long companyId, Long userId, Map<String, String> filters) {
        User user = userId == null ? null : userRepo.findById(userId).orElse(null);
        if (user == null) return List.of();
        Long deptId = null;
        String code = filters.getOrDefault("departmentCodes", "").split(",")[0].trim();
        if (!code.isEmpty()) {
            deptId = deptRepo.findByCodeAndCompanyId(code, companyId).map(d -> d.getId()).orElse(null);
            if (deptId == null) return List.of();
        }
        String q = filters.getOrDefault("search", "").trim();
        LocalDate from = parse(filters.get("requestDateFrom"));
        LocalDate to = parse(filters.get("requestDateTo"));
        List<LeaveDTO.LeaveRequestResponse> out = new ArrayList<>();
        for (int page = 0; out.size() < MAX_ROWS; page++) {
            List<LeaveDTO.LeaveRequestResponse> chunk = fetch(user, filters, deptId, q.isEmpty() ? null : q, from, to, page);
            if (chunk.isEmpty()) break;
            for (LeaveDTO.LeaveRequestResponse r : chunk) if (inRange(r, from, to)) out.add(r);
            if (chunk.size() < PAGE) break;
        }
        return out.size() > MAX_ROWS ? out.subList(0, MAX_ROWS) : out;
    }

    private List<LeaveDTO.LeaveRequestResponse> fetch(User user, Map<String, String> filters, Long deptId, String q,
                                                       LocalDate from, LocalDate to, int page) {
        String status = filters.getOrDefault("status", "");
        return service.searchRequests(user, status.isBlank() || "ALL".equals(status) ? null : status, deptId, q, page, PAGE).getContent();
    }

    /** Đơn nghỉ giao với khoảng ngày đã chọn (không chọn = lấy hết). */
    private static boolean inRange(LeaveDTO.LeaveRequestResponse r, LocalDate from, LocalDate to) {
        if (from != null && r.getToDate() != null && r.getToDate().isBefore(from)) return false;
        return to == null || r.getFromDate() == null || !r.getFromDate().isAfter(to);
    }

    private static LocalDate parse(String s) {
        try { return s == null || s.isBlank() ? null : LocalDate.parse(s.trim()); } catch (RuntimeException e) { return null; }
    }

    @Override
    public List<FilterDefinition> filterDefinitions(Long companyId) {
        List<FilterDefinition.Option> deptOptions = deptRepo.findByCompanyIdOrderByLevelAscNameAsc(companyId).stream()
            .filter(d -> d.getCode() != null && !d.getCode().isBlank())
            .map(d -> FilterDefinition.opt(d.getCode(), d.getName() + " (" + d.getCode() + ")"))
            .collect(Collectors.toList());
        return List.of(
            FilterDefinition.text("search", "filter.search"),
            FilterDefinition.select("departmentCodes", "filter.department", deptOptions),
            FilterDefinition.dateRange("requestDate", "filter.requestDate"),
            FilterDefinition.select("status", "filter.status", List.of(
                FilterDefinition.opt("ALL", "filter.status.all"),
                FilterDefinition.opt("PENDING", "filter.leave.pending"),
                FilterDefinition.opt("APPROVED", "filter.leave.approved"),
                FilterDefinition.opt("REJECTED", "filter.leave.rejected")
            ))
        );
    }

    @Override
    public String getIdentifier(LeaveDTO.LeaveRequestResponse row) { return String.valueOf(row.getId()); }

    @Override
    public List<SheetImportResult.RowResult> importRows(Long companyId, Long userId,
            List<RowWithCommand<LeaveDTO.LeaveRequestResponse>> rows, boolean dryRun) {
        return rows.stream()
            .map(rw -> SheetImportResult.RowResult.error(rw.rowNum(), "error.excel.import_not_supported"))
            .collect(Collectors.toList());
    }
}
