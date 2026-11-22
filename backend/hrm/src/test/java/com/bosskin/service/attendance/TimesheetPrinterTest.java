package com.bosskin.service.attendance;

import com.bosskin.dto.attendance.AttendanceDTO.TimesheetRow;
import com.bosskin.print.PrintPdf;
import com.bosskin.util.ExcelI18n;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.ResourceBundleMessageSource;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import com.bosskin.service.attendance.TimesheetPrinter;

import static org.assertj.core.api.Assertions.assertThat;

/** Bảng công cá nhân PDF: thuần (không CSDL). */
class TimesheetPrinterTest {

    private static TimesheetPrinter printer() {
        ResourceBundleMessageSource ms = new ResourceBundleMessageSource();
        ms.setBasenames("excel");
        ms.setDefaultEncoding("UTF-8");
        ms.setUseCodeAsDefaultMessage(true);
        ms.setFallbackToSystemLocale(false);
        return new TimesheetPrinter(new ExcelI18n(ms));
    }

    private static String text(byte[] pdf) throws Exception {
        try (PDDocument d = PDDocument.load(pdf)) { return new PDFTextStripper().getText(d); }
    }

    private static List<TimesheetRow> rows(int n) {
        List<TimesheetRow> rows = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            LocalDate d = LocalDate.of(2026, 11, 1).plusDays(i);
            TimesheetRow r = new TimesheetRow();
            r.setDate(d);
            r.setShiftStart(java.time.LocalTime.of(8, 0));
            r.setShiftEnd(java.time.LocalTime.of(17, 0));
            r.setCheckIn(d.atTime(7, 55));
            r.setCheckOut(d.atTime(17, 5));
            r.setTotalHours(8);
            r.setRegularDayHours(8);
            r.setOtDayHours(i == 0 ? 1.5 : 0);
            r.setApproved(true);
            r.setAttendanceId((long) i + 1);
            r.setWorkFlags("ON_TIME");
            rows.add(r);
        }
        return rows;
    }

    @Test
    void monthlyTimesheetHasRowsAndSummary() throws Exception {
        byte[] pdf = PrintPdf.render(printer().page("Công ty XYZ", "Phạm Văn <B>", "TH00002", "Sản xuất", LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30),
            rows(30), false, true, Locale.forLanguageTag("vi")));
        String txt = text(pdf);
        assertThat(txt).contains("BẢNG CÔNG CÁ NHÂN", "TH00002", "Phạm Văn <B>", "01/11/2026 – 30/11/2026", "07:55", "17:05", "08:00-17:00",
            "Số ngày có chấm công", "30", "Tổng giờ làm", "240:00", "Tổng giờ tăng ca", "01:30");
        try (PDDocument d = PDDocument.load(pdf)) { assertThat(d.getNumberOfPages()).isLessThanOrEqualTo(2); }
    }

    @Test
    void englishLabels() throws Exception {
        String txt = text(PrintPdf.render(printer().page("XYZ Ltd", "A B", "X1", null, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 3),
            rows(3), true, true, Locale.forLanguageTag("en"))));
        assertThat(txt).contains("PERSONAL TIMESHEET", "Total hours worked", "Night");
    }
}
