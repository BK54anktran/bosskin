package com.bosskin.service.descriptor;

import com.bosskin.dto.timeclock.TimeclockDTO;
import com.bosskin.entity.account.User;
import com.bosskin.repository.account.UserRepository;
import com.bosskin.service.timeclock.TimeclockService;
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
 * Lượt quẹt máy chấm công (loại dữ liệu "timeclock_punch"). Chỉ xuất (không nhập lại): dữ liệu lấy qua đúng hàm của màn hình nên phạm vi phòng ban / quyền xem
 * giống màn hình; tối đa {@value #MAX_ROWS} dòng mỗi lần.
 */
@Component
@Order(132)
@RequiredArgsConstructor
public class TimeclockPunchDescriptor implements ExcelEntityDescriptor<TimeclockDTO.PunchResponse> {

    private static final int MAX_ROWS = 10_000;
    private static final int PAGE = 200;
    private static final String G = "request";

    private final TimeclockService service;
    private final UserRepository userRepo;

    @Override public String sheetKey() { return "excel.sheet.timeclock_punch.list"; }
    @Override public String type()     { return "timeclock_punch"; }
    @Override public boolean importable() { return false; }

    @Override
    public List<ExcelColumn<TimeclockDTO.PunchResponse>> columns() {
        return List.of(
            ExcelColumn.readOnlyI18n("excel.col.timeclockPunch.deviceName", G, r -> r.getDeviceName()),
            ExcelColumn.readOnlyI18n("excel.col.timeclockPunch.code", G, r -> r.getCode()),
            ExcelColumn.readOnlyI18n("excel.col.timeclockPunch.employeeCode", G, r -> r.getEmployeeCode()),
            ExcelColumn.readOnlyI18n("excel.col.timeclockPunch.employeeName", G, r -> r.getEmployeeName()),
            ExcelColumn.readOnlyI18n("excel.col.timeclockPunch.punchedAt", G, r -> r.getPunchedAt()),
            ExcelColumn.readOnlyI18n("excel.col.timeclockPunch.status", G, r -> r.getStatus()),
            ExcelColumn.readOnlyI18n("excel.col.timeclockPunch.reason", G, r -> r.getReason()),
            ExcelColumn.readOnlyI18n("excel.col.timeclockPunch.receivedAt", G, r -> r.getReceivedAt())
        );
    }

    @Override
    public TimeclockDTO.PunchResponse newRow() { return new TimeclockDTO.PunchResponse(); }

    @Override
    public List<TimeclockDTO.PunchResponse> loadForExport(Long companyId, Long userId, Map<String, String> filters) {
        User user = userId == null ? null : userRepo.findById(userId).orElse(null);
        if (user == null) return List.of();
        Long deptId = null;
        String q = filters.getOrDefault("search", "").trim();
        LocalDate from = parse(filters.get("requestDateFrom"));
        LocalDate to = parse(filters.get("requestDateTo"));
        List<TimeclockDTO.PunchResponse> out = new ArrayList<>();
        for (int page = 0; out.size() < MAX_ROWS; page++) {
            List<TimeclockDTO.PunchResponse> chunk = fetch(user, filters, deptId, q.isEmpty() ? null : q, from, to, page);
            if (chunk.isEmpty()) break;
            for (TimeclockDTO.PunchResponse r : chunk) if (inRange(r, from, to)) out.add(r);
            if (chunk.size() < PAGE) break;
        }
        return out.size() > MAX_ROWS ? out.subList(0, MAX_ROWS) : out;
    }

    private List<TimeclockDTO.PunchResponse> fetch(User user, Map<String, String> filters, Long deptId, String q,
                                                    LocalDate from, LocalDate to, int page) {
        String st = filters.getOrDefault("status", "");
        com.bosskin.entity.timeclock.TimeclockPunch.Status status = null;
        if (!st.isBlank() && !"ALL".equals(st)) {
            try { status = com.bosskin.entity.timeclock.TimeclockPunch.Status.valueOf(st); } catch (IllegalArgumentException e) { return List.of(); }
        }
        return service.listPunches(user, from, to, status, null, null, page, PAGE).getContent().stream()
            .filter(p -> q == null || contains(p.getEmployeeName(), q) || contains(p.getEmployeeCode(), q) || contains(p.getCode(), q))
            .collect(Collectors.toList());
    }

    private static boolean contains(String v, String q) { return v != null && v.toLowerCase().contains(q.toLowerCase()); }

    private static boolean inRange(TimeclockDTO.PunchResponse r, LocalDate from, LocalDate to) { return true; }

    private static LocalDate parse(String s) {
        try { return s == null || s.isBlank() ? null : LocalDate.parse(s.trim()); } catch (RuntimeException e) { return null; }
    }

    @Override
    public List<FilterDefinition> filterDefinitions(Long companyId) {
        return List.of(
            FilterDefinition.text("search", "filter.search"),
            FilterDefinition.dateRange("requestDate", "filter.requestDate"),
            FilterDefinition.select("status", "filter.status", List.of(
                FilterDefinition.opt("ALL", "filter.status.all"),
                FilterDefinition.opt("APPLIED", "filter.timeclock.applied"),
                FilterDefinition.opt("DUPLICATE", "filter.timeclock.duplicate"),
                FilterDefinition.opt("UNMAPPED", "filter.timeclock.unmapped"),
                FilterDefinition.opt("REJECTED", "filter.timeclock.rejected")
            ))
        );
    }

    @Override
    public String getIdentifier(TimeclockDTO.PunchResponse row) { return String.valueOf(row.getId()); }

    @Override
    public List<SheetImportResult.RowResult> importRows(Long companyId, Long userId,
            List<RowWithCommand<TimeclockDTO.PunchResponse>> rows, boolean dryRun) {
        return rows.stream()
            .map(rw -> SheetImportResult.RowResult.error(rw.rowNum(), "error.excel.import_not_supported"))
            .collect(Collectors.toList());
    }
}
