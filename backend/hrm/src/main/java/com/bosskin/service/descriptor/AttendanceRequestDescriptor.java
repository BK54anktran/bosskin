package com.bosskin.service.descriptor;

import com.bosskin.dto.attendance.AttendanceRequestDTO;
import com.bosskin.entity.account.User;
import com.bosskin.repository.company.DepartmentRepository;
import com.bosskin.repository.account.UserRepository;
import com.bosskin.service.attendance.AttendanceRequestService;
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
 * Đơn sửa công / tăng ca (loại dữ liệu "attendance_request"). Chỉ xuất (không nhập lại): dữ liệu lấy qua đúng hàm của màn hình nên phạm vi phòng ban / quyền xem
 * giống màn hình; tối đa {@value #MAX_ROWS} dòng mỗi lần.
 */
@Component
@Order(131)
@RequiredArgsConstructor
public class AttendanceRequestDescriptor implements ExcelEntityDescriptor<AttendanceRequestDTO.Response> {

    private static final int MAX_ROWS = 10_000;
    private static final int PAGE = 200;
    private static final String G = "request";

    private final AttendanceRequestService service;
    private final UserRepository userRepo;
    private final DepartmentRepository deptRepo;

    @Override public String sheetKey() { return "excel.sheet.attendance_request.list"; }
    @Override public String type()     { return "attendance_request"; }
    @Override public boolean importable() { return false; }

    @Override
    public List<ExcelColumn<AttendanceRequestDTO.Response>> columns() {
        return List.of(
            ExcelColumn.readOnlyI18n("excel.col.attendanceRequest.employeeCode", G, r -> r.getEmployeeCode()),
            ExcelColumn.readOnlyI18n("excel.col.attendanceRequest.employeeName", G, r -> r.getEmployeeName()),
            ExcelColumn.readOnlyI18n("excel.col.attendanceRequest.departmentName", G, r -> r.getDepartmentName()),
            ExcelColumn.readOnlyI18n("excel.col.attendanceRequest.requestDate", G, r -> r.getRequestDate()),
            ExcelColumn.readOnlyI18n("excel.col.attendanceRequest.requestType", G, r -> r.getRequestType()),
            ExcelColumn.readOnlyI18n("excel.col.attendanceRequest.shiftName", G, r -> r.getShiftName()),
            ExcelColumn.readOnlyI18n("excel.col.attendanceRequest.checkIn", G, r -> r.getRequestedCheckIn()),
            ExcelColumn.readOnlyI18n("excel.col.attendanceRequest.checkOut", G, r -> r.getRequestedCheckOut()),
            ExcelColumn.readOnlyI18n("excel.col.attendanceRequest.overtimeFrom", G, r -> r.getRequestedOvertimeFrom()),
            ExcelColumn.readOnlyI18n("excel.col.attendanceRequest.overtimeTo", G, r -> r.getRequestedOvertimeTo()),
            ExcelColumn.readOnlyI18n("excel.col.attendanceRequest.overtimeMinutes", G, ColType.INTEGER, r -> r.getRequestedOvertimeMinutes()),
            ExcelColumn.readOnlyI18n("excel.col.attendanceRequest.status", G, r -> r.getStatus()),
            ExcelColumn.readOnlyI18n("excel.col.attendanceRequest.note", G, r -> r.getNote()),
            ExcelColumn.readOnlyI18n("excel.col.attendanceRequest.adminNote", G, r -> r.getAdminNote()),
            ExcelColumn.readOnlyI18n("excel.col.attendanceRequest.processedBy", G, r -> r.getProcessedByName()),
            ExcelColumn.readOnlyI18n("excel.col.attendanceRequest.createdAt", G, r -> r.getCreatedAt()),
            ExcelColumn.readOnlyI18n("excel.col.attendanceRequest.processedAt", G, r -> r.getProcessedAt())
        );
    }

    @Override
    public AttendanceRequestDTO.Response newRow() { return new AttendanceRequestDTO.Response(); }

    @Override
    public List<AttendanceRequestDTO.Response> loadForExport(Long companyId, Long userId, Map<String, String> filters) {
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
        List<AttendanceRequestDTO.Response> out = new ArrayList<>();
        for (int page = 0; out.size() < MAX_ROWS; page++) {
            List<AttendanceRequestDTO.Response> chunk = fetch(user, filters, deptId, q.isEmpty() ? null : q, from, to, page);
            if (chunk.isEmpty()) break;
            for (AttendanceRequestDTO.Response r : chunk) if (inRange(r, from, to)) out.add(r);
            if (chunk.size() < PAGE) break;
        }
        return out.size() > MAX_ROWS ? out.subList(0, MAX_ROWS) : out;
    }

    private List<AttendanceRequestDTO.Response> fetch(User user, Map<String, String> filters, Long deptId, String q,
                                                       LocalDate from, LocalDate to, int page) {
        String type = filters.getOrDefault("requestType", "");
        return service.searchRequests(user, "PENDING".equals(filters.get("status")) ? Boolean.TRUE : null,
            type.isBlank() || "ALL".equals(type) ? null : type, deptId, from, to, q, page, PAGE).getContent();
    }

    private static boolean inRange(AttendanceRequestDTO.Response r, LocalDate from, LocalDate to) { return true; }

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
                FilterDefinition.opt("PENDING", "filter.leave.pending")
            )),
            FilterDefinition.select("requestType", "filter.requestType", List.of(
                FilterDefinition.opt("ALL", "filter.status.all"),
                FilterDefinition.opt("CHECK_IN", "filter.requestType.checkIn"),
                FilterDefinition.opt("CHECK_OUT", "filter.requestType.checkOut"),
                FilterDefinition.opt("OT", "filter.requestType.ot"),
                FilterDefinition.opt("EXTRA", "filter.requestType.extra")
            ))
        );
    }

    @Override
    public String getIdentifier(AttendanceRequestDTO.Response row) { return String.valueOf(row.getId()); }

    @Override
    public List<SheetImportResult.RowResult> importRows(Long companyId, Long userId,
            List<RowWithCommand<AttendanceRequestDTO.Response>> rows, boolean dryRun) {
        return rows.stream()
            .map(rw -> SheetImportResult.RowResult.error(rw.rowNum(), "error.excel.import_not_supported"))
            .collect(Collectors.toList());
    }
}
