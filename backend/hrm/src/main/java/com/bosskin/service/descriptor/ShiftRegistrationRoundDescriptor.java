package com.bosskin.service.descriptor;

import com.bosskin.dto.shift.ShiftRegistrationDTO;
import com.bosskin.entity.account.User;
import com.bosskin.repository.company.CompanyRepository;
import com.bosskin.repository.company.DepartmentRepository;
import com.bosskin.repository.account.UserRepository;
import com.bosskin.service.shift.ShiftRegistrationService;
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

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Excel đợt đăng ký lịch làm việc (V23): khoá = (tên đợt, từ ngày); phòng ban theo MÃ (cách nhau ;); trạng thái DRAFT / OPEN / CLOSED.
 * Chỉ phần đợt — các đăng ký của nhân viên và việc duyệt làm ở màn Đăng ký lịch. Ghi qua {@link ShiftRegistrationService} (phạm vi SHIFT_VIEW, đợt không chồng ngày
 * cùng phòng ban, không xoá đợt đã có đăng ký được duyệt). Mở đợt gửi thông báo cho nhân viên như ở màn hình.
 */
@Component
@Order(160)
@RequiredArgsConstructor
public class ShiftRegistrationRoundDescriptor implements ExcelEntityDescriptor<ShiftRegistrationRoundDescriptor.Row> {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter DT_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final ShiftRegistrationService service;
    private final UserRepository userRepo;
    private final CompanyRepository companyRepo;
    private final DepartmentRepository deptRepo;

    @Data
    public static class Row {
        private String name;
        private String fromDate;
        private String toDate;
        private String departments;
        private String closesAt;
        private String earliestTime;
        private String latestTime;
        private String minHours;
        private String maxHours;
        private String minDays;
        private String neededPerDay;
        private String note;
        private String status;
    }

    @Override public String sheetKey() { return "excel.sheet.shift_round.list"; }
    @Override public String type()     { return "shift_registration_round"; }

    @Override
    public List<ExcelColumn<Row>> columns() {
        return List.of(
            ExcelColumn.ofI18n("excel.col.shiftRound.name",         r -> r.getName(),         (r, v) -> r.setName(v)),
            ExcelColumn.ofI18n("excel.col.shiftRound.fromDate",     r -> r.getFromDate(),     (r, v) -> r.setFromDate(v)),
            ExcelColumn.ofI18n("excel.col.shiftRound.toDate",       r -> r.getToDate(),       (r, v) -> r.setToDate(v)),
            ExcelColumn.ofI18n("excel.col.shiftRound.departments",  r -> r.getDepartments(),  (r, v) -> r.setDepartments(v)),
            ExcelColumn.ofI18n("excel.col.shiftRound.closesAt",     r -> r.getClosesAt(),     (r, v) -> r.setClosesAt(v)),
            ExcelColumn.ofI18n("excel.col.shiftRound.earliestTime", r -> r.getEarliestTime(), (r, v) -> r.setEarliestTime(v)),
            ExcelColumn.ofI18n("excel.col.shiftRound.latestTime",   r -> r.getLatestTime(),   (r, v) -> r.setLatestTime(v)),
            ExcelColumn.ofI18n("excel.col.shiftRound.minHours",     r -> r.getMinHours(),     (r, v) -> r.setMinHours(v)),
            ExcelColumn.ofI18n("excel.col.shiftRound.maxHours",     r -> r.getMaxHours(),     (r, v) -> r.setMaxHours(v)),
            ExcelColumn.ofI18n("excel.col.shiftRound.minDays",      r -> r.getMinDays(),      (r, v) -> r.setMinDays(v)),
            ExcelColumn.ofI18n("excel.col.shiftRound.neededPerDay", r -> r.getNeededPerDay(), (r, v) -> r.setNeededPerDay(v)),
            ExcelColumn.ofI18n("excel.col.shiftRound.note",         r -> r.getNote(),         (r, v) -> r.setNote(v)),
            ExcelColumn.ofI18n("excel.col.shiftRound.status",       r -> r.getStatus(),       (r, v) -> r.setStatus(v))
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
        if (!enabled(companyId) || user == null) return List.of();
        String search = filters.getOrDefault("search", "").trim().toLowerCase(Locale.ROOT);
        Map<Long, String> codes = deptRepo.findByCompanyIdOrderByLevelAscNameAsc(companyId).stream()
            .filter(x -> x.getCode() != null).collect(Collectors.toMap(x -> x.getId(), x -> x.getCode(), (a, b) -> a));
        List<Row> out = new ArrayList<>();
        for (ShiftRegistrationDTO.RoundResponse r : service.listRounds(user)) {
            if (!search.isEmpty() && !r.getName().toLowerCase(Locale.ROOT).contains(search)) continue;
            Row row = new Row();
            row.setName(r.getName());
            row.setFromDate(r.getFromDate().format(DATE_FMT));
            row.setToDate(r.getToDate().format(DATE_FMT));
            row.setDepartments(r.getDepartments().stream().map(d -> codes.getOrDefault(d.getId(), "")).filter(x -> !x.isEmpty()).collect(Collectors.joining(";")));
            row.setClosesAt(r.getClosesAt() == null ? "" : r.getClosesAt().format(DT_FMT));
            row.setEarliestTime(r.getEarliestTime() == null ? "" : r.getEarliestTime().toString());
            row.setLatestTime(r.getLatestTime() == null ? "" : r.getLatestTime().toString());
            row.setMinHours(r.getMinHours() == null ? "" : r.getMinHours().stripTrailingZeros().toPlainString());
            row.setMaxHours(r.getMaxHours() == null ? "" : r.getMaxHours().stripTrailingZeros().toPlainString());
            row.setMinDays(r.getMinDays() == null ? "" : String.valueOf(r.getMinDays()));
            row.setNeededPerDay(r.getNeededPerDay() == null ? "" : String.valueOf(r.getNeededPerDay()));
            row.setNote(r.getNote() == null ? "" : r.getNote());
            row.setStatus(r.getStatus());
            out.add(row);
        }
        return out;
    }

    @Override public String getIdentifier(Row row) { return nvl(row.getName()).trim() + "|" + nvl(row.getFromDate()).trim(); }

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
            if (blank(d.getName())) { results.add(SheetImportResult.RowResult.error(n, "error.shift_registration.name_required")); continue; }
            if (!enabled) { results.add(SheetImportResult.RowResult.error(n, "error.company.feature_disabled")); continue; }
            if (user == null) { results.add(SheetImportResult.RowResult.error(n, "error.permission.denied")); continue; }
            LocalDate from, to;
            LocalDateTime closes = null;
            LocalTime earliest = null, latest = null;
            BigDecimal minH = null, maxH = null;
            Integer minD = null, need = null;
            try {
                from = date(d.getFromDate());
                to = blank(d.getToDate()) ? from : date(d.getToDate());
                if (!blank(d.getClosesAt())) closes = LocalDateTime.parse(d.getClosesAt().trim(), DT_FMT);
                if (!blank(d.getEarliestTime())) earliest = LocalTime.parse(com.bosskin.util.TimeText.normalize(d.getEarliestTime()));
                if (!blank(d.getLatestTime())) latest = LocalTime.parse(com.bosskin.util.TimeText.normalize(d.getLatestTime()));
                if (!blank(d.getMinHours())) minH = new BigDecimal(d.getMinHours().trim());
                if (!blank(d.getMaxHours())) maxH = new BigDecimal(d.getMaxHours().trim());
                if (!blank(d.getMinDays())) minD = (int) Math.round(Double.parseDouble(d.getMinDays().trim()));
                if (!blank(d.getNeededPerDay())) need = (int) Math.round(Double.parseDouble(d.getNeededPerDay().trim()));
            } catch (Exception e) { results.add(SheetImportResult.RowResult.error(n, "error.shift_registration.limits_invalid")); continue; }
            List<String> depts = blank(d.getDepartments()) ? List.of()
                : Arrays.stream(d.getDepartments().split("[;,]")).map(String::trim).filter(x -> !x.isEmpty()).toList();
            ShiftRegistrationService.RowOutcome o = service.importRound(user, d.getName(), from, to, depts, closes, earliest, latest, minH, maxH, minD, need,
                d.getNote(), d.getStatus(), rw.command() == ImportCommand.DELETE, dryRun);
            if (o.error() != null) results.add(SheetImportResult.RowResult.error(n, o.error()));
            else if (o.skipped()) results.add(SheetImportResult.RowResult.skip(n));
            else if (o.diff() == null) results.add(SheetImportResult.RowResult.ok(n));
            else if (o.diff().isEmpty()) results.add(SheetImportResult.RowResult.of(n, "OK", "preview.noChange"));
            else results.add(SheetImportResult.RowResult.of(n, "OK", o.diff()));
        }
        return results;
    }

    private boolean enabled(Long companyId) {
        return companyRepo.findById(companyId).map(c -> com.bosskin.core.HrmCompany.shiftRegistrationActive(c)).orElse(false);
    }

    private static LocalDate date(String v) {
        String s = nvl(v).trim();
        try { return LocalDate.parse(s, DATE_FMT); } catch (Exception ignore) { /* ISO */ }
        return LocalDate.parse(s);
    }

    private static String nvl(String s) { return s == null ? "" : s; }
    private static boolean blank(String s) { return s == null || s.isBlank(); }
}
