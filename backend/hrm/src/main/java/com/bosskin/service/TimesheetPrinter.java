package com.bosskin.service;

import com.bosskin.dto.AttendanceDTO.TimesheetRow;
import com.bosskin.i18n.AppText;
import com.bosskin.print.PrintFormat;
import com.bosskin.print.PrintPage;
import com.bosskin.print.PrintPage.Align;
import com.bosskin.print.PrintPage.BlockStyle;
import com.bosskin.print.PrintPage.Cell;
import com.bosskin.print.PrintPage.Span;
import com.bosskin.print.PrintPage.Width;
import com.bosskin.util.ExcelI18n;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

import static com.bosskin.print.PrintPage.line;

/**
 * Bảng công của MỘT nhân viên trong khoảng ngày, trên khung in chung — cùng nội dung cột với file Excel xuất bảng công
 * (ca, giờ vào / ra, tổng giờ, giờ ngày / đêm, tăng ca, trạng thái). Nhãn trạng thái / thứ lấy chung khoá {@code excel.enum.*}
 * với file Excel nên hai nơi luôn cùng chữ. Dòng nhận vào đã qua kiểm quyền + phạm vi ở controller.
 */
@Component
@RequiredArgsConstructor
public class TimesheetPrinter {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
    private final ExcelI18n excelI18n;

    public PrintPage page(String companyName, String employeeName, String employeeCode, String departmentName, LocalDate from, LocalDate to,
                          List<TimesheetRow> rows, boolean dayNightMode, boolean otEnabled, Locale locale, LocalDate printedOn) {
        String period = PrintFormat.date(from) + " – " + PrintFormat.date(to);
        PrintPage page = PrintPage.create(locale, t(locale, "timesheet.print.title") + " " + employeeCode + " " + period)
            .title(t(locale, "timesheet.print.title"))
            .subtitle((companyName == null || companyName.isBlank() ? "" : companyName + " · ") + t(locale, "timesheet.print.period") + ": " + period)
            .meta(line(t(locale, "timesheet.print.code") + ": ", Span.b(nz(employeeCode))))
            .compact();
        @SuppressWarnings("unchecked")
        List<Span>[] who = new List[] {
            line(Span.b(employeeName)),
            line(t(locale, "timesheet.print.department") + ": " + nz(departmentName))
        };
        page.block(BlockStyle.NORMAL, who);

        PrintPage.Table table = new PrintPage.Table()
            .col(t(locale, "timesheet.print.colDate"), Width.NARROW, Align.CENTER)
            .col(t(locale, "timesheet.print.colDow"), Width.NARROW, Align.CENTER)
            .col(t(locale, "timesheet.print.colLeave"), Width.NARROW, Align.CENTER)
            .col(t(locale, "timesheet.print.colShift"), Width.AUTO, Align.CENTER)
            .col(t(locale, "timesheet.print.colIn"), Width.NARROW, Align.CENTER)
            .col(t(locale, "timesheet.print.colOut"), Width.NARROW, Align.CENTER)
            .col(t(locale, "timesheet.print.colTotal"), Width.NARROW, Align.CENTER)
            .col(t(locale, "timesheet.print.colDay"), Width.NARROW, Align.CENTER);
        if (otEnabled) table.col(t(locale, "timesheet.print.colOtDay"), Width.NARROW, Align.CENTER);
        if (dayNightMode) {
            table.col(t(locale, "timesheet.print.colNight"), Width.NARROW, Align.CENTER);
            if (otEnabled) table.col(t(locale, "timesheet.print.colOtNight"), Width.NARROW, Align.CENTER);
        }
        table.col(t(locale, "timesheet.print.colStatus"), Width.AUTO, Align.LEFT);

        double totalHours = 0, totalOt = 0;
        int days = 0;
        for (TimesheetRow r : rows) {
            LocalDate d = r.getDate();
            String shift = r.getShiftStart() != null && r.getShiftEnd() != null
                ? r.getShiftStart().format(TIME) + "-" + r.getShiftEnd().format(TIME) : nz(r.getShiftName());
            var in = r.getOverrideCheckIn() != null ? r.getOverrideCheckIn() : r.getCheckIn();
            var out = r.getOverrideCheckOut() != null ? r.getOverrideCheckOut() : r.getCheckOut();
            double otDay = r.getOverrideOtDayMinutes() != null ? r.getOverrideOtDayMinutes() / 60.0 : r.getOtDayHours();
            double otNight = r.getOverrideOtNightMinutes() != null ? r.getOverrideOtNightMinutes() / 60.0 : r.getOtNightHours();
            totalHours += r.getTotalHours();
            if (otEnabled) totalOt += otDay + (dayNightMode ? otNight : 0);
            if (in != null) days++;

            String status = "";
            if (r.getWorkFlags() != null && !r.getWorkFlags().isEmpty()) {
                status = Arrays.stream(r.getWorkFlags().split(",")).map(f -> label("excel.enum.attFlag.", f.trim(), locale)).collect(Collectors.joining(", "));
            } else if (r.getStatus() != null && r.getAttendanceId() != null) {
                status = label("excel.enum.attStatus.", r.getStatus().name(), locale);
            }
            if (r.getHolidayName() != null && !r.getHolidayName().isBlank()) status = status.isEmpty() ? r.getHolidayName() : r.getHolidayName() + "; " + status;
            if (r.getAttendanceId() != null && !r.isApproved()) status = status.isEmpty() ? t(locale, "timesheet.print.unapproved") : status + " (" + t(locale, "timesheet.print.unapproved") + ")";

            java.util.ArrayList<Cell> cells = new java.util.ArrayList<>(List.of(
                Cell.of(d == null ? "" : d.getDayOfMonth()),
                Cell.of(d == null ? "" : label("excel.enum.weekday.", String.valueOf(d.getDayOfWeek().getValue() % 7), locale)),
                Cell.of(nz(r.getLeaveCode())), Cell.of(shift),
                Cell.of(in == null ? "" : in.format(TIME)), Cell.of(out == null ? "" : out.format(TIME)),
                Cell.of(hours(r.getTotalHours())), Cell.of(hours(r.getRegularDayHours()))));
            if (otEnabled) cells.add(Cell.of(hours(otDay)));
            if (dayNightMode) {
                cells.add(Cell.of(hours(r.getRegularNightHours())));
                if (otEnabled) cells.add(Cell.of(hours(otNight)));
            }
            cells.add(Cell.of(status));
            table.row(cells.toArray(new Cell[0]));
        }
        page.table(table);

        @SuppressWarnings("unchecked")
        List<Span>[] sum = new List[] {
            line(t(locale, "timesheet.print.daysWorked") + ": ", Span.b(String.valueOf(days))),
            line(t(locale, "timesheet.print.totalHours") + ": ", Span.b(hoursOrZero(totalHours))),
            line(t(locale, "timesheet.print.totalOt") + ": ", Span.b(hoursOrZero(totalOt)))
        };
        page.section(t(locale, "timesheet.print.summary")).block(BlockStyle.NORMAL, sum);
        return page.footer(t(locale, "timesheet.print.footer", PrintFormat.date(printedOn)) + " " + t(locale, "print.poweredBy"));
    }

    private String label(String prefix, String key, Locale locale) {
        String v = excelI18n.resolve(prefix + key, locale);
        return v == null || v.equals(prefix + key) ? key : v;
    }

    private static String hours(double h) { return h <= 0 ? "" : hoursOrZero(h); }

    private static String hoursOrZero(double h) {
        int total = (int) Math.round(h * 60);
        return String.format("%02d:%02d", total / 60, total % 60);
    }

    private static String t(Locale locale, String key, Object... args) { return AppText.msgIn(locale, key, args); }
    private static String nz(String s) { return s == null ? "" : s; }
}
