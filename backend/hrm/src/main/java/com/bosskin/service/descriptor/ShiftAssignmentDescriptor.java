package com.bosskin.service.descriptor;

import com.bosskin.dto.shift.ShiftDTO;
import com.bosskin.entity.company.Department;
import com.bosskin.entity.employee.Employee;
import com.bosskin.entity.shift.ShiftAssignment;
import com.bosskin.entity.shift.WorkShift;
import com.bosskin.repository.company.DepartmentRepository;
import com.bosskin.repository.employee.EmployeeRepository;
import com.bosskin.entity.account.User;
import com.bosskin.entity.location.WorkLocation;
import com.bosskin.repository.company.CompanyRepository;
import com.bosskin.repository.shift.ShiftAssignmentRepository;
import com.bosskin.repository.account.UserRepository;
import com.bosskin.repository.location.WorkLocationRepository;
import com.bosskin.repository.shift.WorkShiftRepository;
import com.bosskin.service.company.DeptScopeService;
import com.bosskin.service.shift.ShiftExcelService;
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

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Component
@Order(100) // bước E: thứ tự nhập theo phụ thuộc (phòng ban → … → nhân viên → số dư phép / phân ca)
@RequiredArgsConstructor
public class ShiftAssignmentDescriptor implements ExcelEntityDescriptor<ShiftAssignmentDescriptor.Row> {

    private final ShiftAssignmentRepository assignRepo;
    private final DepartmentRepository      deptRepo;
    private final EmployeeRepository        employeeRepo;
    private final WorkShiftRepository       shiftRepo;
    private final ShiftExcelService         shiftExcelService;
    private final DeptScopeService          deptScopeService;
    private final WorkLocationRepository    locationRepo;
    private final CompanyRepository         companyRepo;
    private final UserRepository            userRepo;

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");

    @Data
    public static class Row {
        private String assignmentId; // ID của ShiftAssignment — dùng để update/delete chính xác
        private String empCode;
        private String empName;
        private String deptName;
        private String date;
        private String shiftCode;
        private String shiftName;
        private String startTime;
        private String endTime;
        private String breakStart;
        private String breakEnd;
        private String locationCode; // V35: mã địa điểm; trống = giữ địa điểm đang có, "-" = bỏ địa điểm
        private String locationName;
        private String note;
    }

    @Override public String sheetKey() { return "excel.sheet.shift.assign"; }
    @Override public String type()     { return "shift_assignment"; }

    @Override
    public List<ExcelColumn<Row>> columns() {
        return List.of(
            ExcelColumn.hiddenI18n("excel.col.assignment.id", r -> r.assignmentId, (r, v) -> r.assignmentId = v),
            ExcelColumn.ofI18n("excel.col.assignment.empCode",   r -> r.empCode,    (r, v) -> r.empCode    = v),
            ExcelColumn.readOnlyI18n("excel.col.assignment.empName",   r -> r.empName),
            ExcelColumn.readOnlyI18n("excel.col.assignment.deptName",  r -> r.deptName),
            ExcelColumn.ofI18n("excel.col.assignment.date",      r -> r.date,       (r, v) -> r.date       = v),
            ExcelColumn.ofI18n("excel.col.assignment.shiftCode", r -> r.shiftCode,  (r, v) -> r.shiftCode  = v),
            ExcelColumn.readOnlyI18n("excel.col.assignment.shiftName", r -> r.shiftName),
            ExcelColumn.readOnlyI18n("excel.col.assignment.startTime", r -> r.startTime),
            ExcelColumn.readOnlyI18n("excel.col.assignment.endTime",   r -> r.endTime),
            ExcelColumn.readOnlyI18n("excel.col.assignment.breakStart",r -> r.breakStart),
            ExcelColumn.readOnlyI18n("excel.col.assignment.breakEnd",  r -> r.breakEnd),
            ExcelColumn.ofI18n("excel.col.assignment.locationCode", r -> r.locationCode, (r, v) -> r.locationCode = v),
            ExcelColumn.readOnlyI18n("excel.col.assignment.locationName", r -> r.locationName),
            ExcelColumn.ofI18n("excel.col.assignment.note",      r -> r.note,       (r, v) -> r.note       = v)
        );
    }

    @Override
    public Row newRow() { return new Row(); }

    @Override
    public List<Row> loadForExport(Long companyId, Long userId, Map<String, String> filters) {
        LocalDate from;
        LocalDate to;
        String yearStr  = filters.getOrDefault("year",  "");
        String monthStr = filters.getOrDefault("month", "");
        if (!yearStr.isBlank() && !monthStr.isBlank()) {
            try {
                int y = Integer.parseInt(yearStr.trim());
                int m = Integer.parseInt(monthStr.trim());
                from = LocalDate.of(y, m, 1);
                to   = from.withDayOfMonth(from.lengthOfMonth());
            } catch (Exception e) {
                from = com.bosskin.core.CompanyZone.today().withDayOfMonth(1);
                to   = from.withDayOfMonth(from.lengthOfMonth());
            }
        } else {
            from = com.bosskin.core.CompanyZone.today().withDayOfMonth(1);
            to   = from.withDayOfMonth(from.lengthOfMonth());
        }

        List<ShiftAssignment> assignments = assignRepo.findByCompanyAndDateRange(companyId, from, to);

        String deptCodesRaw = filters.getOrDefault("departmentCodes", "").trim();
        Set<String> deptFilter = deptCodesRaw.isEmpty() ? Set.of()
            : java.util.Arrays.stream(deptCodesRaw.split(","))
                .map(String::trim).filter(s -> !s.isEmpty())
                .collect(Collectors.toSet());

        boolean showLocation = hasPermission(userId, "WORK_LOCATION_VIEW");
        // Phạm vi phòng ban của SHIFT_VIEW (rỗng = cả công ty), giống đường nhập — xuất không được rộng hơn quyền xem
        Set<Long> viewScope = deptScopeService.resolvedScopes(userId, "SHIFT_VIEW");
        List<Row> result = new ArrayList<>();
        for (ShiftAssignment a : assignments) {
            if (a.getEmployee() == null) continue;
            if (!viewScope.isEmpty() && (a.getEmployee().getDepartment() == null
                    || !viewScope.contains(a.getEmployee().getDepartment().getId()))) continue;
            Department dept = a.getEmployee().getDepartment();
            if (!deptFilter.isEmpty()) {
                String code = dept != null ? dept.getCode() : "";
                if (!deptFilter.contains(code)) continue;
            }

            Row r = new Row();
            r.assignmentId = String.valueOf(a.getId());
            r.empCode  = a.getEmployee().getEmployeeCode();
            r.empName  = a.getEmployee().getFullName();
            r.deptName = dept != null ? dept.getName() : "";
            r.date     = a.getWorkDate() != null ? a.getWorkDate().format(DATE_FMT) : "";

            WorkShift shift = a.getShift();
            if (shift != null) {
                r.shiftCode  = shift.getCode();
                r.shiftName  = shift.getName();
                r.startTime  = fmt(shift.getStartTime());
                r.endTime    = fmt(shift.getEndTime());
                r.breakStart = fmt(shift.getBreakStart());
                r.breakEnd   = fmt(shift.getBreakEnd());
            } else if (a.getSnapshotCode() != null) {
                r.shiftCode  = a.getSnapshotCode();
                r.shiftName  = nvl(a.getSnapshotName());
                r.startTime  = fmt(a.getSnapshotStartTime());
                r.endTime    = fmt(a.getSnapshotEndTime());
                r.breakStart = fmt(a.getSnapshotBreakStart());
                r.breakEnd   = fmt(a.getSnapshotBreakEnd());
            } else if (a.getCustomStartTime() != null) {
                // Custom time: encode thành shiftCode dạng "07:00~15:00(12:00~13:00)"
                StringBuilder sb = new StringBuilder();
                sb.append(fmt(a.getCustomStartTime())).append("~").append(fmt(a.getCustomEndTime()));
                if (a.getCustomBreakStart() != null && a.getCustomBreakEnd() != null)
                    sb.append("(").append(fmt(a.getCustomBreakStart())).append("~").append(fmt(a.getCustomBreakEnd())).append(")");
                r.shiftCode  = sb.toString();
                r.shiftName  = "Ca tùy chỉnh";
                r.startTime  = fmt(a.getCustomStartTime());
                r.endTime    = fmt(a.getCustomEndTime());
                r.breakStart = fmt(a.getCustomBreakStart());
                r.breakEnd   = fmt(a.getCustomBreakEnd());
            }
            if (showLocation && a.getWorkLocation() != null) {
                r.locationCode = java.util.Objects.toString(a.getWorkLocation().displayCode(), "");
                r.locationName = a.getWorkLocation().getName();
            } else {
                r.locationCode = "";
                r.locationName = "";
            }
            r.note = nvl(a.getNote());
            result.add(r);
        }
        return result;
    }

    @Override
    public List<FilterDefinition> filterDefinitions(Long companyId) {
        List<FilterDefinition.Option> deptOptions = deptRepo
            .findByCompanyIdOrderByLevelAscNameAsc(companyId).stream()
            .filter(d -> d.getCode() != null && !d.getCode().isBlank())
            .map(d -> FilterDefinition.opt(d.getCode(), d.getName() + " (" + d.getCode() + ")"))
            .collect(Collectors.toList());

        int curYear = com.bosskin.core.CompanyZone.today().getYear();
        List<FilterDefinition.Option> yearOptions = List.of(
            FilterDefinition.opt(String.valueOf(curYear - 1), String.valueOf(curYear - 1)),
            FilterDefinition.opt(String.valueOf(curYear),     String.valueOf(curYear)),
            FilterDefinition.opt(String.valueOf(curYear + 1), String.valueOf(curYear + 1))
        );

        List<FilterDefinition.Option> monthOptions = new ArrayList<>();
        for (int m = 1; m <= 12; m++)
            monthOptions.add(FilterDefinition.opt(String.valueOf(m), String.format("%02d", m)));

        return List.of(
            FilterDefinition.select("departmentCodes", "filter.department", deptOptions),
            FilterDefinition.select("year",  "filter.year",  yearOptions),
            FilterDefinition.select("month", "filter.month", monthOptions)
        );
    }

    @Override
    public String getIdentifier(Row row) {
        // Ưu tiên ID thực của record — chính xác khi 1 NV có nhiều ca/ngày
        if (row.assignmentId != null && !row.assignmentId.isBlank())
            return "id:" + row.assignmentId.trim();
        return nvl(row.empCode) + "|" + nvl(row.date) + "|" + nvl(row.shiftCode);
    }

    @Override
    public boolean importable() { return true; }

    @Override
    @Transactional
    public List<SheetImportResult.RowResult> importRows(
            Long companyId, Long userId,
            List<RowWithCommand<Row>> rows,
            boolean dryRun) {

        Set<Long> scopeIds = deptScopeService.resolvedScopes(userId, "SHIFT_VIEW");
        Map<String, Employee> empMap = employeeRepo.findAllByCompanyIdFetchDepartment(companyId)
            .stream()
            .filter(e -> scopeIds.isEmpty() || (e.getDepartment() != null && scopeIds.contains(e.getDepartment().getId())))
            .collect(Collectors.toMap(Employee::getEmployeeCode, e -> e, (a, b) -> a));
        Map<String, WorkShift> shiftMap = shiftRepo.findByCompanyIdAndActiveTrue(companyId)
            .stream().collect(Collectors.toMap(WorkShift::getCode, s -> s, (a, b) -> a));

        Map<String, WorkLocation> locationMap = locationRepo.findByCompanyIdAndDirectEntryFalseOrderByNameAsc(companyId).stream()
            .collect(Collectors.toMap(l -> l.getCode().toUpperCase(Locale.ROOT), l -> l, (a, b) -> a));
        boolean locationEnabled = companyRepo.findById(companyId).map(c -> com.bosskin.core.HrmCompany.shiftLocationActive(c) && com.bosskin.core.HrmCompany.workLocationsActive(c)).orElse(false);
        boolean shiftLocationOn = companyRepo.findById(companyId).map(com.bosskin.core.HrmCompany::shiftLocationActive).orElse(false);
        boolean canAssignLocation = hasPermission(userId, "WORK_LOCATION_ASSIGN");

        List<SheetImportResult.RowResult> results = new ArrayList<>();
        for (RowWithCommand<Row> rw : rows) {
            int rowNum = rw.rowNum();
            Row row = rw.data();
            ImportCommand cmd = rw.command();

            if (cmd == null) { results.add(SheetImportResult.RowResult.skip(rowNum)); continue; }
            if (row.empCode == null || row.empCode.isBlank()) {
                results.add(SheetImportResult.RowResult.error(rowNum, "error.employee.code_required"));
                continue;
            }
            if (row.date == null || row.date.isBlank()) {
                results.add(SheetImportResult.RowResult.error(rowNum, "error.assignment.date_required"));
                continue;
            }

            try {
                Employee emp = empMap.get(row.empCode.trim());
                if (emp == null) {
                    results.add(SheetImportResult.RowResult.error(rowNum, "error.employee.not_found|" + row.empCode));
                    continue;
                }

                LocalDate date = LocalDate.parse(row.date.trim(), DATE_FMT);

                // Nếu có assignmentId → thao tác chính xác trên record đó
                Long assignId = null;
                if (row.assignmentId != null && !row.assignmentId.isBlank()) {
                    try { assignId = Long.parseLong(row.assignmentId.trim()); } catch (Exception ignored) {}
                }

                if (cmd == ImportCommand.DELETE) {
                    if (!dryRun) {
                        shiftExcelService.replaceOneInNewTx(companyId, assignId, emp.getId(), date, null);
                    }
                    results.add(SheetImportResult.RowResult.ok(rowNum));
                    continue;
                }

                if (row.shiftCode == null || row.shiftCode.isBlank()) {
                    results.add(SheetImportResult.RowResult.error(rowNum, "error.assignment.shift_required"));
                    continue;
                }

                Long locationId = resolveLocation(row, assignId, locationMap, locationEnabled, canAssignLocation, shiftLocationOn);

                String code = row.shiftCode.trim();
                WorkShift shift = shiftMap.get(code);
                ShiftDTO.AssignRequest req;

                if (shift != null) {
                    req = new ShiftDTO.AssignRequest(emp.getId(), shift.getId(), date, nvl(row.note).isBlank() ? null : row.note.trim(), null, null, null, null, locationId, null);
                } else {
                    LocalTime[] custom = shiftExcelService.parseCustomTimePublic(code);
                    if (custom == null) {
                        results.add(SheetImportResult.RowResult.error(rowNum, "error.assignment.invalid_shift|" + code));
                        continue;
                    }
                    req = new ShiftDTO.AssignRequest(emp.getId(), null, date, nvl(row.note).isBlank() ? null : row.note.trim(),
                        custom[0], custom[1], custom[2], custom[3], locationId, null);
                }

                // Có ID và ca không đổi → không xoá / tạo lại: không đổi gì thì bỏ qua, chỉ đổi ghi chú / địa điểm thì sửa tại chỗ
                // (giữ liên kết dòng công; phân ca đã có công vẫn đổi được địa điểm)
                ShiftAssignment same = assignId == null ? null : assignRepo.findById(assignId)
                    .filter(a -> a.getEmployee().getId().equals(emp.getId()) && date.equals(a.getWorkDate())
                        && sameShift(a, shift, req))
                    .orElse(null);
                if (same != null) {
                    Long currentLoc = same.getWorkLocation() != null ? same.getWorkLocation().getId() : null;
                    String newNote = req.getNote();
                    if (Objects.equals(nvl(same.getNote()), nvl(newNote)) && Objects.equals(currentLoc, locationId)) {
                        results.add(SheetImportResult.RowResult.of(rowNum, "OK", "preview.noChange"));
                        continue;
                    }
                    if (!dryRun) shiftExcelService.updateMetaInPlace(companyId, same.getId(), newNote, locationId);
                    results.add(SheetImportResult.RowResult.ok(rowNum));
                    continue;
                }

                if (!dryRun) {
                    // Có ID → xóa đúng record đó rồi tạo lại (thay thế ca cụ thể, không ảnh hưởng ca khác cùng ngày)
                    shiftExcelService.replaceOneInNewTx(companyId, assignId, emp.getId(), date, req);
                }
                results.add(SheetImportResult.RowResult.ok(rowNum));
            } catch (Exception e) {
                results.add(SheetImportResult.RowResult.error(rowNum, e.getMessage()));
            }
        }
        return results;
    }

    /**
     * V35: cột Mã địa điểm — trống giữ địa điểm đang có của dòng (nhập lại file cũ / file xuất khi người xuất không xem được
     * địa điểm không làm mất dữ liệu), "-" bỏ địa điểm, mã khác gắn địa điểm đó (cần chức năng bật + WORK_LOCATION_ASSIGN
     * khi giá trị thực sự đổi).
     */
    private Long resolveLocation(Row row, Long assignId, Map<String, WorkLocation> locationMap,
                                 boolean enabled, boolean canAssign, boolean shiftOn) {
        Long current = assignId == null ? null : assignRepo.findById(assignId)
            .map(a -> a.getWorkLocation() != null ? a.getWorkLocation().getId() : null).orElse(null);
        String raw = nvl(row.locationCode).trim();
        if (raw.isEmpty()) return current;
        WorkLocation target = null;
        if (!raw.equals("-")) {
            target = locationMap.get(raw.toUpperCase(Locale.ROOT));
            if (target == null) throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.BAD_REQUEST, "error.work_location.not_found|" + raw);
        }
        Long targetId = target != null ? target.getId() : null;
        if (Objects.equals(targetId, current)) return current;
        // bỏ địa điểm ("-") chỉ cần bật "Gắn địa điểm vào ca"; gán theo mã danh mục cần thêm "Quản lý địa điểm"
        if (target == null ? !shiftOn : !enabled) throw new org.springframework.web.server.ResponseStatusException(
            org.springframework.http.HttpStatus.FORBIDDEN, "error.work_location.disabled");
        if (!canAssign) throw new org.springframework.web.server.ResponseStatusException(
            org.springframework.http.HttpStatus.FORBIDDEN, "error.permission.denied");
        if (target != null && !target.isActive()) throw new org.springframework.web.server.ResponseStatusException(
            org.springframework.http.HttpStatus.BAD_REQUEST, "error.work_location.inactive|" + target.getCode());
        return targetId;
    }

    private boolean hasPermission(Long userId, String permission) {
        if (userId == null) return true; // job nền / không có người dùng: như các nơi khác, xem đủ
        User u = userRepo.findById(userId).orElse(null);
        return u != null && u.hasPermission(permission);
    }

    /** Phân ca hiện có đúng là ca / giờ tuỳ chỉnh mà dòng nhập yêu cầu. */
    private static boolean sameShift(ShiftAssignment a, WorkShift shift, ShiftDTO.AssignRequest req) {
        if (shift != null) {
            return a.getShift() != null && a.getShift().getId().equals(shift.getId()) && a.getCustomStartTime() == null;
        }
        return a.getShift() == null
            && Objects.equals(a.getCustomStartTime(), req.getCustomStartTime())
            && Objects.equals(a.getCustomEndTime(), req.getCustomEndTime())
            && Objects.equals(a.getCustomBreakStart(), req.getCustomBreakStart())
            && Objects.equals(a.getCustomBreakEnd(), req.getCustomBreakEnd());
    }

    private String fmt(LocalTime t) { return t != null ? t.format(TIME_FMT) : ""; }
    private String nvl(String s)    { return s != null ? s : ""; }
}
