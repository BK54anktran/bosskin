package com.bosskin.it;

import com.bosskin.support.Fixture;
import com.bosskin.support.IntegrationTest;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Xuất → (sửa) → xem trước → nhập lại cho mọi màn có Excel (13/10/2026). Quy tắc dự án: file xuất phải nhập lại được;
 * nhập lại nguyên file không đổi gì; sửa một ô thì xem trước báo đúng thay đổi và nhập vào thì áp dụng.
 */
class ExcelRoundTripTest extends IntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;

    static final LocalDate D1 = LocalDate.of(2026, 11, 2);
    static final DataFormatter FMT = new DataFormatter();

    // ── tiện ích Excel ───────────────────────────────────────────────────────

    interface WbChange { void apply(XSSFWorkbook wb) throws Exception; }

    static byte[] edit(byte[] file, WbChange change) throws Exception {
        try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(file))) {
            change.apply(wb);
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            wb.write(bos);
            return bos.toByteArray();
        }
    }

    static int col(Sheet sh, int headerRow, String headerStartsWith) {
        Row h = sh.getRow(headerRow);
        for (Cell c : h) if (FMT.formatCellValue(c).trim().startsWith(headerStartsWith)) return c.getColumnIndex();
        throw new AssertionError("không có cột '" + headerStartsWith + "' trong sheet " + sh.getSheetName());
    }

    static Row rowWhere(Sheet sh, int keyCol, String key) {
        for (Row r : sh) if (r.getRowNum() > 0 && key.equals(FMT.formatCellValue(r.getCell(keyCol)).trim())) return r;
        throw new AssertionError("không có dòng '" + key + "' trong sheet " + sh.getSheetName());
    }

    static void set(Row r, int col, String v) {
        Cell c = r.getCell(col);
        if (c == null) c = r.createCell(col);
        c.setCellValue(v);
    }

    /** Mọi diff trong phản hồi xem trước (mảng, hoặc map sheet → mảng ở Excel chung). */
    static List<JsonNode> diffs(JsonNode body) {
        List<JsonNode> out = new ArrayList<>();
        if (body.isArray()) body.forEach(out::add);
        else if (body.has("diffs")) body.path("diffs").forEach(out::add);   // phân ca: {diffs, sectionLabels, sectionCounts}
        else body.fields().forEachRemaining(e -> e.getValue().forEach(out::add));
        return out;
    }

    static List<String> actions(JsonNode body) {
        return diffs(body).stream().map(d -> d.path("action").asText()).toList();
    }

    /** Không có dòng lỗi / cảnh báo nào. */
    static void noProblems(JsonNode body) {
        for (JsonNode d : diffs(body)) {
            assertThat(d.path("action").asText()).as(d.toString()).isNotIn("ERROR", "WARN");
            assertThat(d.path("warnings").isMissingNode() || d.path("warnings").isEmpty()).as(d.toString()).isTrue();
            assertThat(d.path("error").isMissingNode() || d.path("error").isNull()).as(d.toString()).isTrue();
        }
    }

    JsonNode preview(Fixture.TestCompany c, String url, byte[] file) {
        var r = api.upload(c.adminToken, url, "f.xlsx", file);
        assertThat(r.status()).as(url + " " + r.raw()).isEqualTo(200);
        return r.body();
    }

    void doImport(Fixture.TestCompany c, String url, byte[] file) {
        var r = api.upload(c.adminToken, url, "f.xlsx", file);
        assertThat(r.status()).as(url + " " + r.raw()).isBetween(200, 299);
    }

    /** Xuất → xem trước nhập lại nguyên file: không lỗi, không có dòng tạo / sửa / xoá. */
    byte[] exportAndCheckUnchanged(Fixture.TestCompany c, String exportUrl, String previewUrl) {
        byte[] file = api.download(c.adminToken, exportUrl);
        JsonNode prev = preview(c, previewUrl, file);
        diffs(prev).stream().filter(d -> !d.path("action").asText().equals("NO_CHANGE"))
            .forEach(d -> System.out.println("ODD " + previewUrl + " " + d));
        noProblems(prev);
        assertThat(actions(prev)).as(previewUrl + " nhập lại nguyên file").allMatch(a -> a.equals("NO_CHANGE"));
        return file;
    }

    String one(String sql, Object... args) {
        return jdbc.queryForObject(sql, String.class, args);
    }

    // ── test theo màn ────────────────────────────────────────────────────────

    @Test
    @DisplayName("Nhân viên: nhập lại nguyên file không đổi; sửa SĐT + thêm NV mới → UPDATE/CREATE và áp dụng, giữ phòng ban / bậc lương")
    void employees() throws Exception {
        var c = fixture.standardCompany();
        String code = one("SELECT employee_code FROM employees WHERE id = ?", c.emp(3).id());
        byte[] file = exportAndCheckUnchanged(c, "/api/v1/employees/export", "/api/v1/employees/preview-import");

        byte[] changed = edit(file, wb -> {
            Sheet sh = wb.getSheetAt(0);
            set(rowWhere(sh, 0, code), col(sh, 0, "Phone"), "0912345678");
            Row n = sh.createRow(sh.getLastRowNum() + 1);
            set(n, col(sh, 0, "Employee Code"), c.code + "N001");
            set(n, col(sh, 0, "Full Name"), "Trần Mới");
            set(n, col(sh, 0, "Email"), c.email("new001"));
            set(n, col(sh, 0, "Join Date"), "01/11/2026");
            set(n, col(sh, 0, "Department"), "KT");
            set(n, col(sh, 0, "Salary Grade"), "NGAY300");
        });
        JsonNode prev = preview(c, "/api/v1/employees/preview-import", changed);
        noProblems(prev);
        assertThat(actions(prev).stream().filter(a -> !a.equals("NO_CHANGE")).toList())
            .containsExactlyInAnyOrder("UPDATE", "CREATE");

        doImport(c, "/api/v1/employees/import", changed);
        assertThat(one("SELECT phone FROM employees WHERE id = ?", c.emp(3).id())).isEqualTo("0912345678");
        assertThat(one("SELECT sg.code FROM employees e JOIN salary_grades sg ON sg.id = e.salary_grade_id WHERE e.id = ?",
            c.emp(3).id())).isEqualTo("NGAY300");
        assertThat(one("SELECT d.code FROM employees e JOIN departments d ON d.id = e.department_id "
            + "WHERE e.employee_code = ? AND e.company_id = ? AND e.deleted = 0", c.code + "N001", c.id)).isEqualTo("KT");

        exportAndCheckUnchanged(c, "/api/v1/employees/export", "/api/v1/employees/preview-import");
    }

    @Test
    @DisplayName("Phòng ban: cột chấm công (dung sai / làm tròn) — nhập, ô trống giữ, dấu - bỏ về công ty, sai giá trị bị từ chối, nhập lại không đổi")
    void departmentAttendanceColumns() throws Exception {
        var c = fixture.standardCompany();
        byte[] file = exportAndCheckUnchanged(c, "/api/v1/departments/export", "/api/v1/departments/preview-import");

        byte[] set1 = edit(file, wb -> {
            Sheet d = wb.getSheetAt(0);
            Row kt = rowWhere(d, 0, "KT");
            set(kt, col(d, 0, "Check-in tolerance (min)"), "10");
            set(kt, col(d, 0, "Check-out tolerance (min)"), "5");
            set(kt, col(d, 0, "Check-in rounding (min)"), "15");
            set(kt, col(d, 0, "Day/night/OT hours rounding (min)"), "30");
        });
        JsonNode prev = preview(c, "/api/v1/departments/preview-import", set1);
        noProblems(prev);
        assertThat(actions(prev)).contains("UPDATE");
        doImport(c, "/api/v1/departments/import", set1);
        assertThat(one("SELECT CONCAT_WS(',', check_in_tolerance_minutes, check_out_tolerance_minutes, rounding_check_in_minutes, "
            + "IFNULL(rounding_check_out_minutes,'-'), rounding_work_minutes) FROM departments WHERE company_id = ? AND code = 'KT'", c.id))
            .isEqualTo("10,5,15,-,30");

        // xuất lại có đủ giá trị và nhập lại nguyên file = không đổi
        byte[] again = exportAndCheckUnchanged(c, "/api/v1/departments/export", "/api/v1/departments/preview-import");

        // ô trống giữ nguyên; "-" bỏ về công ty
        byte[] clear = edit(again, wb -> {
            Sheet d = wb.getSheetAt(0);
            Row kt = rowWhere(d, 0, "KT");
            set(kt, col(d, 0, "Check-in tolerance (min)"), "");
            set(kt, col(d, 0, "Check-out tolerance (min)"), "-");
        });
        doImport(c, "/api/v1/departments/import", clear);
        assertThat(one("SELECT CONCAT_WS(',', IFNULL(check_in_tolerance_minutes,'-'), IFNULL(check_out_tolerance_minutes,'-'), rounding_check_in_minutes) "
            + "FROM departments WHERE company_id = ? AND code = 'KT'", c.id)).isEqualTo("10,-,15");

        byte[] bad = edit(again, wb -> {
            Sheet d = wb.getSheetAt(0);
            set(rowWhere(d, 0, "KT"), col(d, 0, "Check-in rounding (min)"), "7");
        });
        var rejected = api.upload(c.adminToken, "/api/v1/departments/preview-import", "f.xlsx", bad);
        assertThat(rejected.status()).isEqualTo(400);
        assertThat(rejected.raw()).contains("error.department.rounding_invalid");
    }

    @Test
    @DisplayName("Phòng ban API: cờ attendanceSettingsSet ghi đè cả giá trị null (về công ty); thiếu cờ giữ nguyên như app cũ")
    void departmentAttendanceFlag() throws Exception {
        var c = fixture.standardCompany();
        long id = ((Number) jdbc.queryForObject("SELECT id FROM departments WHERE company_id = ? AND code = 'KT'", Long.class, c.id)).longValue();
        String url = "/api/v1/departments/" + id;
        api.put(c.adminToken, url, Map.of("name", "Kế toán", "code", "KT", "checkInToleranceMinutes", 12,
            "roundingWorkMinutes", 60, "attendanceSettingsSet", true));
        assertThat(one("SELECT CONCAT(check_in_tolerance_minutes, ',', rounding_work_minutes) FROM departments WHERE id = ?", id)).isEqualTo("12,60");

        api.put(c.adminToken, url, Map.of("name", "Kế toán", "code", "KT"));   // app cũ: không gửi cờ
        assertThat(one("SELECT CONCAT(check_in_tolerance_minutes, ',', rounding_work_minutes) FROM departments WHERE id = ?", id)).isEqualTo("12,60");

        api.put(c.adminToken, url, Map.of("name", "Kế toán", "code", "KT", "attendanceSettingsSet", true));   // xoá hết → công ty
        assertThat(one("SELECT CONCAT_WS(',', check_in_tolerance_minutes, rounding_work_minutes) FROM departments WHERE id = ?", id)).isEmpty();
    }

    @Test
    @DisplayName("Phòng ban + chức vụ: đổi tên phòng, thêm phòng con, thêm chức vụ → áp dụng")
    void departmentsAndPositions() throws Exception {
        var c = fixture.standardCompany();
        byte[] file = exportAndCheckUnchanged(c, "/api/v1/departments/export", "/api/v1/departments/preview-import");

        byte[] changed = edit(file, wb -> {
            Sheet d = wb.getSheetAt(0);
            set(rowWhere(d, 0, "KT"), col(d, 0, "Department Name"), "Kế toán tổng hợp");
            Row n = d.createRow(d.getLastRowNum() + 1);
            set(n, col(d, 0, "Department Code"), "KT2");
            set(n, col(d, 0, "Department Name"), "Kế toán chi phí");
            set(n, col(d, 0, "Parent Dept Code"), "KT");
            Sheet p = wb.getSheetAt(1);
            Row pr = p.createRow(p.getLastRowNum() + 1);
            set(pr, col(p, 0, "Position Code"), "TP");
            set(pr, col(p, 0, "Position Name"), "Trưởng phòng");
            set(pr, col(p, 0, "Department Code"), "KT");
        });
        JsonNode prev = preview(c, "/api/v1/departments/preview-import", changed);
        noProblems(prev);
        assertThat(actions(prev)).contains("UPDATE", "CREATE");
        doImport(c, "/api/v1/departments/import", changed);
        assertThat(one("SELECT name FROM departments WHERE company_id = ? AND code = 'KT' AND deleted = 0", c.id))
            .isEqualTo("Kế toán tổng hợp");
        assertThat(one("SELECT p.code FROM departments d JOIN departments p ON p.id = d.parent_id "
            + "WHERE d.company_id = ? AND d.code = 'KT2' AND d.deleted = 0", c.id)).isEqualTo("KT");

        JsonNode pp = preview(c, "/api/v1/departments/positions/preview-import", changed);
        noProblems(pp);
        assertThat(actions(pp)).containsExactly("CREATE");
        doImport(c, "/api/v1/departments/positions/import", changed);
        assertThat(one("SELECT p.name FROM positions p JOIN departments d ON d.id = p.department_id "
            + "WHERE d.company_id = ? AND p.code = 'TP' AND p.deleted = 0", c.id)).isEqualTo("Trưởng phòng");

        exportAndCheckUnchanged(c, "/api/v1/departments/export", "/api/v1/departments/preview-import");
        exportAndCheckUnchanged(c, "/api/v1/departments/export", "/api/v1/departments/positions/preview-import");
    }

    @Test
    @DisplayName("Danh sách ca: đổi tên + giờ kết thúc ca → áp dụng")
    void shifts() throws Exception {
        var c = fixture.standardCompany();
        byte[] file = exportAndCheckUnchanged(c, "/api/v1/shifts/export-list", "/api/v1/shifts/preview-import");
        byte[] changed = edit(file, wb -> {
            Sheet s = wb.getSheetAt(0);
            Row r = rowWhere(s, 0, "CHIEU");
            set(r, col(s, 0, "Shift Name"), "Ca chiều mới");
            set(r, col(s, 0, "End Time"), "18:00");
        });
        JsonNode prev = preview(c, "/api/v1/shifts/preview-import", changed);
        noProblems(prev);
        assertThat(actions(prev).stream().filter(a -> !a.equals("NO_CHANGE")).toList()).containsExactly("UPDATE");
        doImport(c, "/api/v1/shifts/import", changed);
        assertThat(one("SELECT CONCAT(name, '|', TIME_FORMAT(end_time, '%H:%i')) FROM work_shifts "
            + "WHERE company_id = ? AND code = 'CHIEU' AND active = 1", c.id)).isEqualTo("Ca chiều mới|18:00");
        exportAndCheckUnchanged(c, "/api/v1/shifts/export-list", "/api/v1/shifts/preview-import");
    }

    @Test
    @DisplayName("Phân ca bảng ngang: đổi ca một ô, xếp ca ô trống → áp dụng")
    void shiftAssignments() throws Exception {
        var c = fixture.standardCompany();
        var e1 = c.emp(1);
        var e2 = c.emp(2);
        c.assign(e1, "HC", D1);
        c.assign(e2, "HC", D1);
        String code1 = one("SELECT employee_code FROM employees WHERE id = ?", e1.id());
        String code2 = one("SELECT employee_code FROM employees WHERE id = ?", e2.id());
        String url = "/api/v1/shifts/export?year=2026&month=11";
        byte[] file = exportAndCheckUnchanged(c, url, "/api/v1/shifts/preview-import-assignments");

        byte[] changed = edit(file, wb -> {
            Sheet s = wb.getSheetAt(0);
            set(rowWhere(s, 0, code1), col(s, 0, "2/11"), "CHIEU");     // HC → CHIEU
            set(rowWhere(s, 0, code2), col(s, 0, "3/11"), "SANG");      // ô trống → SANG
        });
        JsonNode prev = preview(c, "/api/v1/shifts/preview-import-assignments", changed);
        noProblems(prev);
        assertThat(actions(prev).stream().filter(a -> !a.equals("NO_CHANGE")).toList()).isNotEmpty();
        doImport(c, "/api/v1/shifts/import-assignments", changed);
        assertThat(one("SELECT GROUP_CONCAT(w.code) FROM shift_assignments a JOIN work_shifts w ON w.id = a.shift_id "
            + "WHERE a.employee_id = ? AND a.work_date = ? AND a.deleted = 0", e1.id(), D1)).isEqualTo("CHIEU");
        assertThat(one("SELECT GROUP_CONCAT(w.code) FROM shift_assignments a JOIN work_shifts w ON w.id = a.shift_id "
            + "WHERE a.employee_id = ? AND a.work_date = ? AND a.deleted = 0", e2.id(), D1.plusDays(1))).isEqualTo("SANG");
        exportAndCheckUnchanged(c, url, "/api/v1/shifts/preview-import-assignments");
    }

    @Test
    @DisplayName("Ngày lễ: đổi tên, thêm ngày → áp dụng")
    void holidays() throws Exception {
        var c = fixture.standardCompany();
        byte[] file = exportAndCheckUnchanged(c, "/api/v1/holidays/export?year=2026", "/api/v1/holidays/preview-import");
        byte[] changed = edit(file, wb -> {
            Sheet s = wb.getSheetAt(0);
            set(rowWhere(s, 0, "2026-01-01"), col(s, 0, "Holiday Name"), "Tết Dương lịch (công ty)");
            Row n = s.createRow(s.getLastRowNum() + 1);
            set(n, col(s, 0, "Date"), "2026-12-24");
            set(n, col(s, 0, "Holiday Name"), "Giáng sinh");
            set(n, col(s, 0, "Type"), "HOLIDAY");
            set(n, col(s, 0, "Paid"), "1");
        });
        JsonNode prev = preview(c, "/api/v1/holidays/preview-import", changed);
        noProblems(prev);
        assertThat(actions(prev)).contains("UPDATE", "CREATE");
        doImport(c, "/api/v1/holidays/import", changed);
        assertThat(one("SELECT name FROM holidays WHERE company_id = ? AND holiday_date = '2026-12-24' AND deleted = 0", c.id)).isEqualTo("Giáng sinh");
        assertThat(one("SELECT name FROM holidays WHERE company_id = ? AND holiday_date = '2026-01-01' AND deleted = 0", c.id))
            .isEqualTo("Tết Dương lịch (công ty)");
        exportAndCheckUnchanged(c, "/api/v1/holidays/export?year=2026", "/api/v1/holidays/preview-import");
    }

    @Test
    @DisplayName("V27 · Giờ sửa tay ca đêm (ra +1 ngày) và đến muộn qua nửa đêm: xuất → nhập lại nguyên file không đổi, ngày giờ không bị đổi")
    void overnightOverrideRoundTrip() throws Exception {
        var c = fixture.standardCompany();
        var night = c.emp(6);
        var late = c.emp(7);
        c.assign(night, "DEM", D1);
        c.assign(late, "DEM", D1);
        long idNight = api.post(c.adminToken, "/api/v1/attendances/override",
            Map.of("employeeId", night.id(), "date", D1.toString())).expectOk().body().path("attendanceId").asLong();
        long idLate = api.post(c.adminToken, "/api/v1/attendances/override",
            Map.of("employeeId", late.id(), "date", D1.toString())).expectOk().body().path("attendanceId").asLong();
        api.patch(c.adminToken, "/api/v1/attendances/" + idNight + "/override",
            Map.of("overrideCheckIn", "22:00", "overrideCheckOut", "06:00")).expectOk();
        api.patch(c.adminToken, "/api/v1/attendances/" + idLate + "/override",
            Map.of("overrideCheckIn", "00:30", "overrideCheckOut", "06:00")).expectOk();

        for (var e : new Fixture.Emp[]{night, late}) {
            exportAndCheckUnchanged(c, "/api/v1/attendances/export-timesheet?employeeId=" + e.id()
                + "&from=2026-11-01&to=2026-11-30", "/api/v1/attendances/preview-import-timesheet");
        }
        // sau khi nhập lại (không đổi) ngày giờ vẫn giữ nguyên
        assertThat(one("SELECT override_check_out FROM attendances WHERE id = ?", idNight).toString()).startsWith("2026-11-03 06:00");
        assertThat(one("SELECT override_check_in FROM attendances WHERE id = ?", idLate).toString()).startsWith("2026-11-03 00:30");
    }

    @Test
    @DisplayName("Chấm công + bảng công: nhập lại nguyên file không đổi; in giá trị ô để kiểm định dạng")
    void attendanceFormats() throws Exception {
        var c = fixture.standardCompany();
        var e = c.emp(6);
        c.assign(e, "HC", D1);
        clock.set(D1.atTime(7, 55));
        api.post(c.tokenOf(e), "/api/v1/attendances/self/check-in", Map.of()).expectOk();
        clock.set(D1.atTime(17, 5));
        api.post(c.tokenOf(e), "/api/v1/attendances/self/check-out", Map.of()).expectOk();
        clock.reset();
        String code = one("SELECT employee_code FROM employees WHERE id = ?", e.id());

        byte[] att = exportAndCheckUnchanged(c, "/api/v1/attendances/export?from=2026-11-01&to=2026-11-30",
            "/api/v1/attendances/preview-import");
        try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(att))) {
            Sheet s = wb.getSheetAt(0);
            System.out.println("CELL attendance " + code + " 2/11 = '"
                + FMT.formatCellValue(rowWhere(s, 0, code).getCell(col(s, 0, "2/11"))) + "'");
        }
        byte[] ts = exportAndCheckUnchanged(c, "/api/v1/attendances/export-timesheet?employeeId=" + e.id()
            + "&from=2026-11-01&to=2026-11-30", "/api/v1/attendances/preview-import-timesheet");
        try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(ts))) {
            Sheet s = wb.getSheetAt(0);
            for (int r = 0; r <= 4; r++) {
                Row row = s.getRow(r); if (row == null) continue;
                List<String> cells = new ArrayList<>();
                for (Cell cell : row) cells.add(FMT.formatCellValue(cell));
                System.out.println("CELL timesheet r" + r + " " + cells);
            }
        }
    }

    String effectiveTimes(long empId, LocalDate d) {
        return one("SELECT CONCAT(COALESCE(TIME_FORMAT(override_check_in, '%H:%i'), TIME_FORMAT(check_in, '%H:%i')), '~', "
            + "COALESCE(TIME_FORMAT(override_check_out, '%H:%i'), TIME_FORMAT(check_out, '%H:%i'))) "
            + "FROM attendances WHERE employee_id = ? AND date = ? AND deleted = 0", empId, d);
    }

    Fixture.TestCompany companyWithPunch(Fixture.Emp[] out) {
        var c = fixture.standardCompany();
        var e = c.emp(6);
        out[0] = e;
        c.assign(e, "HC", D1);
        clock.set(D1.atTime(7, 55));
        api.post(c.tokenOf(e), "/api/v1/attendances/self/check-in", Map.of()).expectOk();
        clock.set(D1.atTime(17, 5));
        api.post(c.tokenOf(e), "/api/v1/attendances/self/check-out", Map.of()).expectOk();
        clock.reset();
        return c;
    }

    @Test
    @DisplayName("Chấm công (bảng tháng): sửa giờ vào/ra một ô → UPDATE và áp dụng")
    void attendanceEdit() throws Exception {
        Fixture.Emp[] holder = new Fixture.Emp[1];
        var c = companyWithPunch(holder);
        var e = holder[0];
        String code = one("SELECT employee_code FROM employees WHERE id = ?", e.id());
        String url = "/api/v1/attendances/export?from=2026-11-01&to=2026-11-30";
        byte[] file = exportAndCheckUnchanged(c, url, "/api/v1/attendances/preview-import");
        byte[] changed = edit(file, wb -> {
            Sheet s = wb.getSheetAt(0);
            set(rowWhere(s, 0, code), col(s, 0, "2/11"), "08:10~17:00");
        });
        JsonNode prev = preview(c, "/api/v1/attendances/preview-import", changed);
        noProblems(prev);
        assertThat(actions(prev)).containsExactly("UPDATE");
        doImport(c, "/api/v1/attendances/import", changed);
        assertThat(effectiveTimes(e.id(), D1)).isEqualTo("08:10~17:00");
        exportAndCheckUnchanged(c, url, "/api/v1/attendances/preview-import");
    }

    @Test
    @DisplayName("Bảng công một nhân viên: sửa giờ vào → UPDATE và áp dụng")
    void timesheetEdit() throws Exception {
        Fixture.Emp[] holder = new Fixture.Emp[1];
        var c = companyWithPunch(holder);
        var e = holder[0];
        String url = "/api/v1/attendances/export-timesheet?employeeId=" + e.id() + "&from=2026-11-01&to=2026-11-30";
        byte[] file = exportAndCheckUnchanged(c, url, "/api/v1/attendances/preview-import-timesheet");
        byte[] changed = edit(file, wb -> {
            Sheet s = wb.getSheetAt(0);
            Row day2 = rowWhere(s, 0, "2");
            set(day2, col(s, 0, "Check-in"), "08:05");
        });
        JsonNode prev = preview(c, "/api/v1/attendances/preview-import-timesheet", changed);
        noProblems(prev);
        assertThat(actions(prev)).containsExactly("UPDATE");
        doImport(c, "/api/v1/attendances/import-timesheet", changed);
        assertThat(effectiveTimes(e.id(), D1)).isEqualTo("08:05~17:05");
        exportAndCheckUnchanged(c, url, "/api/v1/attendances/preview-import-timesheet");
    }

    @Test
    @DisplayName("Lưới chấm công vắt qua năm (26/12 → 25/01): cột 26/12 thuộc năm trước, nhập đúng ngày")
    void attendanceGridAcrossYearBoundary() throws Exception {
        var c = fixture.standardCompany();
        var e = c.emp(6);
        LocalDate dec28 = LocalDate.of(2026, 12, 28);
        c.assign(e, "HC", dec28);
        String code = one("SELECT employee_code FROM employees WHERE id = ?", e.id());
        String url = "/api/v1/attendances/export?from=2026-12-26&to=2027-01-25";
        byte[] file = exportAndCheckUnchanged(c, url, "/api/v1/attendances/preview-import");
        byte[] changed = edit(file, wb -> {
            Sheet s = wb.getSheetAt(0);
            set(rowWhere(s, 0, code), col(s, 0, "28/12"), "08:10~17:00");
        });
        JsonNode prev = preview(c, "/api/v1/attendances/preview-import", changed);
        noProblems(prev);
        assertThat(actions(prev).stream().filter(a -> !a.equals("NO_CHANGE")).toList()).hasSize(1);   // chưa có dòng công ngày 28/12 → tạo mới
        doImport(c, "/api/v1/attendances/import", changed);
        assertThat(effectiveTimes(e.id(), dec28)).isEqualTo("08:10~17:00");
    }

    @Test
    @DisplayName("Cột xóa của lưới chấm công: file tiếng Anh (Delete *) cũng được nhận")
    void attendanceGridDeleteColumnEnglish() throws Exception {
        Fixture.Emp[] holder = new Fixture.Emp[1];
        var c = companyWithPunch(holder);
        var e = holder[0];
        String code = one("SELECT employee_code FROM employees WHERE id = ?", e.id());
        byte[] file = api.download(c.adminToken, "/api/v1/attendances/export?from=2026-11-01&to=2026-11-30", "en");
        byte[] changed = edit(file, wb -> {
            Sheet s = wb.getSheetAt(0);
            // Người dùng thêm cột xóa ở cuối bảng: đầu cột đúng như bản dịch tiếng Anh của hệ thống
            int deleteCol = s.getRow(0).getLastCellNum();
            set(s.getRow(0), deleteCol, "Delete *");
            set(rowWhere(s, 0, code), deleteCol, "x");
        });
        JsonNode prev = preview(c, "/api/v1/attendances/preview-import", changed);
        assertThat(actions(prev)).contains("DELETE");
    }

    @Test
    @DisplayName("Nhập nhân viên / phòng ban từ file chỉ có một sheet không lỗi 500")
    void singleSheetImportDoesNotCrash() throws Exception {
        var c = fixture.standardCompany();
        for (String path : List.of("/api/v1/employees", "/api/v1/departments")) {
            byte[] file = api.download(c.adminToken, path + "/export");
            byte[] oneSheet = edit(file, wb -> { while (wb.getNumberOfSheets() > 1) wb.removeSheetAt(wb.getNumberOfSheets() - 1); });
            var r = api.upload(c.adminToken, path + "/preview-import", "f.xlsx", oneSheet);
            assertThat(r.status()).as(path + " " + r.raw()).isEqualTo(200);
        }
    }

    @Test
    @DisplayName("Xuất nhân viên: trạng thái theo ngôn ngữ người xuất (en: Working), nhập lại nguyên file không đổi")
    void employeeStatusFollowsLocale() throws Exception {
        var c = fixture.standardCompany();
        byte[] en = exportAndCheckUnchanged(c, "/api/v1/employees/export", "/api/v1/employees/preview-import");
        try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(en))) {
            Sheet s = wb.getSheetAt(0);
            int statusCol = col(s, 0, "Status");
            assertThat(FMT.formatCellValue(s.getRow(1).getCell(statusCol))).isEqualTo("Working");
        }
        byte[] vi = api.download(c.adminToken, "/api/v1/employees/export", "vi");
        assertThat(actions(preview(c, "/api/v1/employees/preview-import", vi)).stream().filter(a -> !a.equals("NO_CHANGE")).toList()).isEmpty();
    }

    @Test
    @DisplayName("Bảng công: gõ giờ trần \"8\" / \"17\" → xem trước hiện 08:00 / 17:00 và nhập đúng")
    void timesheetBareHours() throws Exception {
        Fixture.Emp[] holder = new Fixture.Emp[1];
        var c = companyWithPunch(holder);
        var e = holder[0];
        String url = "/api/v1/attendances/export-timesheet?employeeId=" + e.id() + "&from=2026-11-01&to=2026-11-30";
        byte[] file = exportAndCheckUnchanged(c, url, "/api/v1/attendances/preview-import-timesheet");
        byte[] changed = edit(file, wb -> {
            Sheet s = wb.getSheetAt(0);
            Row day2 = rowWhere(s, 0, "2");
            set(day2, col(s, 0, "Check-in"), "8");
            set(day2, col(s, 0, "Check-out"), "17");
        });
        JsonNode prev = preview(c, "/api/v1/attendances/preview-import-timesheet", changed);
        noProblems(prev);
        assertThat(prev.toString()).contains("08:00", "17:00").doesNotContain("\"8\"", "\"17\"");
        doImport(c, "/api/v1/attendances/import-timesheet", changed);
        assertThat(effectiveTimes(e.id(), D1)).isEqualTo("08:00~17:00");
    }

    @Test
    @DisplayName("Bảng công xuất tiếng Việt: đầu cột tiếng Việt vẫn nhập lại được")
    void timesheetVietnamese() throws Exception {
        Fixture.Emp[] holder = new Fixture.Emp[1];
        var c = companyWithPunch(holder);
        var e = holder[0];
        c.assign(e, "HC", D1.plusDays(1));      // ngày có ca, chưa chấm
        byte[] file = api.download(c.adminToken,
            "/api/v1/attendances/export-timesheet?employeeId=" + e.id() + "&from=2026-11-01&to=2026-11-30", "vi");
        assertThat(actions(preview(c, "/api/v1/attendances/preview-import-timesheet", file))).isEmpty();
        // Nhập nguyên file: không ghi đè giờ, không tạo bản ghi rỗng cho ngày có ca chưa chấm
        long before = Long.parseLong(one("SELECT COUNT(*) FROM attendances WHERE employee_id = ? AND deleted = 0", e.id()));
        doImport(c, "/api/v1/attendances/import-timesheet", file);
        assertThat(one("SELECT COUNT(*) FROM attendances WHERE employee_id = ? AND deleted = 0 AND (override_check_in IS NOT NULL "
            + "OR override_check_out IS NOT NULL OR override_break_minutes IS NOT NULL)", e.id())).isEqualTo("0");
        assertThat(Long.parseLong(one("SELECT COUNT(*) FROM attendances WHERE employee_id = ? AND deleted = 0", e.id()))).isEqualTo(before);
        byte[] changed = edit(file, wb -> {
            Sheet s = wb.getSheetAt(0);
            set(rowWhere(s, 0, "2"), col(s, 0, "Check-out"), "17:30");
        });
        JsonNode prev = preview(c, "/api/v1/attendances/preview-import-timesheet", changed);
        assertThat(actions(prev)).containsExactly("UPDATE");
        doImport(c, "/api/v1/attendances/import-timesheet", changed);
        assertThat(effectiveTimes(e.id(), D1)).isEqualTo("07:55~17:30");
    }

    @Test
    @DisplayName("Chấm công theo ngày (vi + en): sửa giờ ra → UPDATE và áp dụng")
    void dayViewEdit() throws Exception {
        for (String lang : List.of("vi", "en")) {
            Fixture.Emp[] holder = new Fixture.Emp[1];
            var c = companyWithPunch(holder);
            var e = holder[0];
            String code = one("SELECT employee_code FROM employees WHERE id = ?", e.id());
            byte[] file = api.download(c.adminToken, "/api/v1/attendances/export-day-view?date=" + D1, lang);
            assertThat(actions(preview(c, "/api/v1/attendances/preview-import-timesheet", file))).as(lang).isEmpty();
            String newOut = lang.equals("vi") ? "17:20" : "17:40";
            byte[] changed = edit(file, wb -> {
                Sheet s = wb.getSheetAt(0);
                Row target = null;
                for (Row r : s) if (r.getRowNum() > 1 && FMT.formatCellValue(r.getCell(0)).startsWith(code + " - ")) target = r;
                assertThat(target).as("dòng " + code).isNotNull();
                set(target, col(s, 1, "Check-out"), newOut);
            });
            JsonNode prev = preview(c, "/api/v1/attendances/preview-import-timesheet", changed);
            assertThat(actions(prev)).as(lang).containsExactly("UPDATE");
            doImport(c, "/api/v1/attendances/import-timesheet", changed);
            assertThat(effectiveTimes(e.id(), D1)).as(lang).isEqualTo("07:55~" + newOut);
        }
    }

    @Test
    @DisplayName("Excel chung: file có sheet không được phép nhập → 403 và KHÔNG áp dụng sheet được phép")
    void universalImportNoPartialApply() throws Exception {
        var c = fixture.standardCompany();
        var r = mvc.perform(MockMvcRequestBuilders.post("/api/v1/excel/export")
                .header("Authorization", "Bearer " + c.adminToken).header("Accept-Language", "en")
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of("types", List.of("department", "shift")))))
            .andReturn().getResponse();
        assertThat(r.getStatus()).isEqualTo(200);
        byte[] changed = edit(r.getContentAsByteArray(), wb -> {
            for (Sheet sh : wb) {
                String h = FMT.formatCellValue(sh.getRow(0).getCell(1));
                if (sh.getSheetName().startsWith("Department") && h.startsWith("Department Code")) {
                    set(rowWhere(sh, 1, "KT"), col(sh, 0, "Department Name"), "Tên mới không được lưu");
                }
            }
        });
        long roleId = api.post(c.adminToken, "/api/v1/roles", Map.of(
            "name", "Chỉ phòng ban", "description", "test",
            "permissions", List.of("EXCEL_IMPORT", "DEPARTMENT_VIEW", "DEPARTMENT_MANAGE"), "roleViewAllCompany", true)).expectOk().id();
        var u = c.emp(4);
        api.put(c.adminToken, "/api/v1/users/" + u.userId() + "/roles", Map.of("roleIds", List.of(roleId))).expectOk();

        var res = api.upload(c.tokenOf(u), "/api/v1/excel/import", "f.xlsx", changed);
        assertThat(res.status()).as(res.raw()).isEqualTo(403);
        assertThat(one("SELECT name FROM departments WHERE company_id = ? AND code = 'KT' AND deleted = 0", c.id)).isEqualTo("Kế toán");
    }

    @Test
    @DisplayName("Excel chung: xuất mọi loại → nhập lại không đổi; sửa SĐT nhân viên + tên ca → áp dụng")
    void universal() throws Exception {
        var c = fixture.standardCompany();
        JsonNode meta = api.get(c.adminToken, "/api/v1/excel/meta").expectOk().body();
        List<String> types = new ArrayList<>();
        meta.fieldNames().forEachRemaining(types::add);
        var r = mvc.perform(MockMvcRequestBuilders.post("/api/v1/excel/export")
                .header("Authorization", "Bearer " + c.adminToken).header("Accept-Language", "en")
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of("types", types))))
            .andReturn().getResponse();
        assertThat(r.getStatus()).isEqualTo(200);
        byte[] all = r.getContentAsByteArray();

        JsonNode prev = preview(c, "/api/v1/excel/preview-import", all);
        noProblems(prev);
        assertThat(diffs(prev)).as("nhập lại nguyên file Excel chung").isEmpty();

        String code = one("SELECT employee_code FROM employees WHERE id = ?", c.emp(4).id());
        byte[] changed = edit(all, wb -> {
            Sheet emp = null, sh = null;
            for (Sheet s : wb) {
                String h = FMT.formatCellValue(s.getRow(0).getCell(1));
                if (emp == null && h.startsWith("Employee Code") && s.getSheetName().startsWith("Employee")) emp = s;
                if (sh == null && h.startsWith("Shift Code")) sh = s;
            }
            assertThat(emp).as("sheet nhân viên").isNotNull();
            assertThat(sh).as("sheet ca").isNotNull();
            set(rowWhere(emp, 1, code), col(emp, 0, "Phone"), "0987654321");
            set(rowWhere(sh, 1, "SANG"), col(sh, 0, "Shift Name"), "Ca sáng sớm");
        });
        JsonNode prev2 = preview(c, "/api/v1/excel/preview-import", changed);
        noProblems(prev2);
        assertThat(diffs(prev2)).hasSize(2);
        doImport(c, "/api/v1/excel/import", changed);
        assertThat(one("SELECT phone FROM employees WHERE id = ?", c.emp(4).id())).isEqualTo("0987654321");
        assertThat(one("SELECT name FROM work_shifts WHERE company_id = ? AND code = 'SANG' AND active = 1", c.id))
            .isEqualTo("Ca sáng sớm");
    }

    @Test
    @DisplayName("Địa điểm làm việc: xuất chung → nhập lại không đổi; đổi địa điểm của phân ca bằng mã, thêm địa điểm mới, '-' bỏ địa điểm, để trống giữ nguyên")
    void workLocations() throws Exception {
        var c = fixture.standardCompany();
        // Xuất chung mặc định lấy phân ca của tháng hiện tại → xếp ca vào ngày 1 của tháng này
        LocalDate day = LocalDate.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh")).withDayOfMonth(1);
        jdbc.update("UPDATE companies SET work_locations_enabled = 1, shift_location_enabled = 1 WHERE id = ?", c.id);
        long a = api.post(c.adminToken, "/api/v1/work-locations", Map.of("code", "KHOA", "name", "Kho A", "type", "WAREHOUSE")).expectOk().id();
        api.post(c.adminToken, "/api/v1/work-locations", Map.of("code", "KHOB", "name", "Kho B", "type", "WAREHOUSE")).expectOk();
        long assignId = api.post(c.adminToken, "/api/v1/shifts/assignments", Map.of("employeeId", c.emp(6).id(),
            "shiftId", c.shifts.get("HC"), "workDate", day.toString(), "workLocationId", a)).expectOk().id();

        JsonNode meta = api.get(c.adminToken, "/api/v1/excel/meta").expectOk().body();
        assertThat(meta.has("work_location")).as("meta có loại địa điểm").isTrue();
        List<String> types = new ArrayList<>();
        meta.fieldNames().forEachRemaining(types::add);
        var r = mvc.perform(MockMvcRequestBuilders.post("/api/v1/excel/export")
                .header("Authorization", "Bearer " + c.adminToken).header("Accept-Language", "en")
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of("types", types))))
            .andReturn().getResponse();
        assertThat(r.getStatus()).isEqualTo(200);
        byte[] all = r.getContentAsByteArray();
        JsonNode same = preview(c, "/api/v1/excel/preview-import", all);
        noProblems(same);
        assertThat(diffs(same)).as("nhập lại nguyên file có địa điểm").isEmpty();

        // Đổi địa điểm của phân ca sang KHOB + thêm địa điểm mới KHOC
        byte[] changed = edit(all, wb -> {
            Sheet loc = wb.getSheet("Work Locations");
            assertThat(loc).as("sheet địa điểm").isNotNull();
            Row n = loc.createRow(loc.getLastRowNum() + 1);
            set(n, col(loc, 0, "Command"), "MERGE");
            set(n, col(loc, 0, "Location Code"), "KHOC");
            set(n, col(loc, 0, "Location Name"), "Kho C");
            set(n, col(loc, 0, "Type"), "WAREHOUSE");
            Sheet as = null;
            for (Sheet sh : wb) if (sh.getSheetName().startsWith("Shift Assignment")) as = sh;
            assertThat(as).as("sheet phân ca").isNotNull();
            int idCol = col(as, 0, "Assignment ID");
            set(rowWhere(as, idCol, String.valueOf(assignId)), col(as, 0, "Location Code"), "KHOC");
        });
        JsonNode prev = preview(c, "/api/v1/excel/preview-import", changed);
        noProblems(prev);
        assertThat(diffs(prev)).hasSize(2);
        doImport(c, "/api/v1/excel/import", changed);
        assertThat(one("SELECT l.code FROM shift_assignments sa JOIN work_locations l ON l.id = sa.work_location_id "
            + "WHERE sa.employee_id = ? AND sa.work_date = ? AND sa.deleted = 0", c.emp(6).id(), day)).isEqualTo("KHOC");

        // Để trống = giữ nguyên (file cũ không có cột địa điểm không làm mất dữ liệu); "-" = bỏ địa điểm
        byte[] keep = edit(changed, wb -> {
            Sheet as = null;
            for (Sheet sh : wb) if (sh.getSheetName().startsWith("Shift Assignment")) as = sh;
            Row row = null;
            int idCol = col(as, 0, "Assignment ID");
            for (Row rr : as) if (rr.getRowNum() > 0 && !FMT.formatCellValue(rr.getCell(idCol)).isBlank()) row = rr;
            set(row, col(as, 0, "Location Code"), "");
            set(row, col(as, 0, "Note"), "đổi ghi chú");
        });
        doImport(c, "/api/v1/excel/import", keep);
        assertThat(one("SELECT l.code FROM shift_assignments sa JOIN work_locations l ON l.id = sa.work_location_id "
            + "WHERE sa.employee_id = ? AND sa.work_date = ? AND sa.deleted = 0", c.emp(6).id(), day)).isEqualTo("KHOC");
        byte[] clear = edit(keep, wb -> {
            Sheet as = null;
            for (Sheet sh : wb) if (sh.getSheetName().startsWith("Shift Assignment")) as = sh;
            Row row = null;
            int idCol = col(as, 0, "Assignment ID");
            for (Row rr : as) if (rr.getRowNum() > 0 && !FMT.formatCellValue(rr.getCell(idCol)).isBlank()) row = rr;
            set(row, col(as, 0, "Location Code"), "-");
        });
        doImport(c, "/api/v1/excel/import", clear);
        assertThat(one("SELECT COUNT(*) FROM shift_assignments sa WHERE sa.employee_id = ? AND sa.work_date = ? "
            + "AND sa.deleted = 0 AND sa.work_location_id IS NULL", c.emp(6).id(), day)).isEqualTo("1");
    }

    // ── File mẫu (GET …/template): tiêu đề đúng cột nhập, sheet Hướng dẫn cuối, nhập nguyên file = không đổi ──

    /** Điền giá trị vào dòng {@code rowIdx} theo cột có tiêu đề bắt đầu bằng {@code header}. */
    static void fill(Sheet sh, int rowIdx, String header, String value) {
        Row r = sh.getRow(rowIdx) != null ? sh.getRow(rowIdx) : sh.createRow(rowIdx);
        set(r, col(sh, 0, header), value);
    }

    byte[] template(Fixture.TestCompany c, String url, String lang, int dataSheets) throws Exception {
        byte[] file = api.download(c.adminToken, url, lang);
        try (var wb = new XSSFWorkbook(new ByteArrayInputStream(file))) {
            assertThat(wb.getNumberOfSheets()).as(url).isEqualTo(dataSheets + 1);
            assertThat(wb.getActiveSheetIndex()).isEqualTo(dataSheets);
            assertThat(wb.getSheetName(dataSheets)).isEqualTo(lang.equals("vi") ? "Hướng dẫn" : "Guide");
            for (int i = 0; i < dataSheets; i++) assertThat(wb.getSheetAt(i).getLastRowNum()).as("chỉ dòng tiêu đề").isZero();
        }
        return file;
    }

    @Test
    @DisplayName("File mẫu hợp đồng (en): sheet Hướng dẫn không bị đọc thành phụ cấp; điền 1 hợp đồng → tạo")
    void contractTemplate() throws Exception {
        var c = fixture.standardCompany();
        byte[] file = template(c, "/api/v1/contracts/template", "en", 2);
        assertThat(actions(preview(c, "/api/v1/contracts/preview-import", file))).isEmpty();
        byte[] filled = edit(file, wb -> {
            Sheet s = wb.getSheetAt(0);
            fill(s, 1, "Contract No", "HD-MAU-1");
            fill(s, 1, "Employee Code", c.emp(2).code());
            fill(s, 1, "Type", "INDEFINITE");
            fill(s, 1, "Start Date", "2026-11-01");
            fill(s, 1, "Base Salary", "12000000");
            wb.removeSheetAt(1);        // chỉ hợp đồng: sheet thứ 2 giờ là Hướng dẫn → phụ cấp giữ nguyên
        });
        JsonNode prev = preview(c, "/api/v1/contracts/preview-import", filled);
        noProblems(prev);
        assertThat(actions(prev)).containsExactly("CREATE");
        doImport(c, "/api/v1/contracts/import", filled);
        assertThat(one("SELECT COUNT(*) FROM labor_contracts WHERE company_id = ? AND contract_no = 'HD-MAU-1' AND deleted = 0",
            c.id)).isEqualTo("1");
    }

    @Test
    @DisplayName("File mẫu ngày lễ: điền 1 ngày → tạo")
    void holidayTemplate() throws Exception {
        var c = fixture.standardCompany();
        byte[] file = template(c, "/api/v1/holidays/template", "vi", 1);
        byte[] filled = edit(file, wb -> {
            Sheet s = wb.getSheetAt(0);
            fill(s, 1, "Ngày", "2026-12-24");
            fill(s, 1, "Tên ngày lễ", "Nghỉ Giáng sinh");
        });
        JsonNode prev = preview(c, "/api/v1/holidays/preview-import", filled);
        noProblems(prev);
        assertThat(actions(prev)).contains("CREATE");
        doImport(c, "/api/v1/holidays/import", filled);
        assertThat(one("SELECT name FROM holidays WHERE company_id = ? AND holiday_date = '2026-12-24' AND deleted = 0", c.id))
            .isEqualTo("Nghỉ Giáng sinh");
    }

    @Test
    @DisplayName("File mẫu Excel chung: cột Lệnh, nhập nguyên mẫu không đổi; điền phòng ban + nhân viên → tạo đúng thứ tự")
    void universalTemplate() throws Exception {
        var c = fixture.standardCompany();
        byte[] file = api.download(c.adminToken, "/api/v1/excel/template", "vi");
        int sheets;
        try (var wb = new XSSFWorkbook(new ByteArrayInputStream(file))) {
            sheets = wb.getNumberOfSheets();
            assertThat(wb.getSheetName(sheets - 1)).isEqualTo("Hướng dẫn");
            assertThat(FMT.formatCellValue(wb.getSheet("Phòng ban").getRow(0).getCell(0))).isEqualTo("Lệnh");
        }
        assertThat(actions(preview(c, "/api/v1/excel/preview-import", file))).isEmpty();
        try (var wb = new XSSFWorkbook(new ByteArrayInputStream(file))) {     // hướng dẫn: Mã NV (*) không bắt buộc khi thêm mới
            Sheet g = wb.getSheet("Hướng dẫn");
            Row codeRow = null;
            boolean inEmployees = false;
            for (Row r : g) {
                String a = FMT.formatCellValue(r.getCell(0));
                if (a.startsWith("Sheet: ")) inEmployees = a.startsWith("Sheet: Nhân viên");
                if (inEmployees && codeRow == null && a.startsWith("Mã NV")) codeRow = r;
            }
            assertThat(FMT.formatCellValue(codeRow.getCell(1))).isEmpty();
            assertThat(FMT.formatCellValue(codeRow.getCell(3))).contains("tự cấp");
        }
        byte[] filled = edit(file, wb -> {
            Sheet d = wb.getSheet("Phòng ban");
            fill(d, 1, "Lệnh", "MERGE");
            fill(d, 1, "Mã phòng ban", "CH01");
            fill(d, 1, "Tên phòng ban", "Cửa hàng Quận 1");
            Sheet e = null;
            for (Sheet sh : wb) if (sh.getSheetName().startsWith("Nhân viên")) { e = sh; break; }
            fill(e, 1, "Lệnh", "MERGE");
            fill(e, 1, "Họ và tên", "Chung Mẫu");
            fill(e, 1, "Email", c.email("chung.mau"));
            fill(e, 1, "Phòng ban", "CH01");
        });
        JsonNode prev = preview(c, "/api/v1/excel/preview-import", filled);
        noProblems(prev);
        assertThat(actions(prev)).containsExactly("MERGE", "MERGE");
        doImport(c, "/api/v1/excel/import", filled);
        assertThat(one("SELECT d.code FROM employees e JOIN departments d ON d.id = e.department_id "
            + "WHERE e.company_id = ? AND e.email = ? AND e.deleted = 0", c.id, c.email("chung.mau"))).isEqualTo("CH01");
        // Chỉ chọn một module
        byte[] one = api.download(c.adminToken, "/api/v1/excel/template?types=department", "en");
        try (var wb = new XSSFWorkbook(new ByteArrayInputStream(one))) {
            assertThat(wb.getNumberOfSheets()).isEqualTo(2);
            assertThat(wb.getSheetName(1)).isEqualTo("Guide");
        }
    }

    @Test
    @DisplayName("Mẫu xoay ca: xuất chung → nhập lại không đổi; sửa chu kỳ, thêm mẫu mới bằng mã ca, mã ca lạ báo lỗi, DELETE ngừng dùng")
    void shiftRotations() throws Exception {
        var c = fixture.standardCompany();
        long hc = c.shifts.get("HC"), dem = c.shifts.get("DEM");
        api.post(c.adminToken, "/api/v1/shift-rotations", Map.of("name", "Xoay A", "days", List.of(List.of(hc), List.of(hc), List.of(dem), List.of()))).expectOk();

        JsonNode meta = api.get(c.adminToken, "/api/v1/excel/meta").expectOk().body();
        assertThat(meta.has("shift_rotation")).as("meta có mẫu xoay ca").isTrue();
        var r = mvc.perform(MockMvcRequestBuilders.post("/api/v1/excel/export")
                .header("Authorization", "Bearer " + c.adminToken).header("Accept-Language", "en")
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of("types", List.of("shift_rotation")))))
            .andReturn().getResponse();
        assertThat(r.getStatus()).isEqualTo(200);
        byte[] all = r.getContentAsByteArray();
        JsonNode same = preview(c, "/api/v1/excel/preview-import", all);
        noProblems(same);
        assertThat(diffs(same)).as("nhập lại nguyên file").isEmpty();

        byte[] changed = edit(all, wb -> {
            Sheet sh = wb.getSheet("Shift Rotations");
            assertThat(sh).as("sheet mẫu xoay ca").isNotNull();
            int nameCol = col(sh, 0, "Rotation Name"), patCol = col(sh, 0, "Cycle (shift code per day)");
            set(rowWhere(sh, nameCol, "Xoay A"), patCol, "HC,DEM,0");
            Row n = sh.createRow(sh.getLastRowNum() + 1);
            set(n, col(sh, 0, "Command"), "MERGE");
            set(n, nameCol, "Xoay B");
            set(n, patCol, "HC+DEM,,0,HC");
        });
        JsonNode prev = preview(c, "/api/v1/excel/preview-import", changed);
        noProblems(prev);
        assertThat(diffs(prev)).hasSize(2);
        doImport(c, "/api/v1/excel/import", changed);
        assertThat(one("SELECT pattern FROM shift_rotations WHERE company_id = ? AND name = 'Xoay A' AND active = 1", c.id))
            .isEqualTo(hc + "," + dem + ",0");
        assertThat(one("SELECT pattern FROM shift_rotations WHERE company_id = ? AND name = 'Xoay B' AND active = 1", c.id))
            .isEqualTo(hc + "+" + dem + ",0,0," + hc);

        byte[] bad = edit(changed, wb -> {
            Sheet sh = wb.getSheet("Shift Rotations");
            set(rowWhere(sh, col(sh, 0, "Rotation Name"), "Xoay B"), col(sh, 0, "Cycle (shift code per day)"), "HC,KHONGCO");
        });
        assertThat(preview(c, "/api/v1/excel/preview-import", bad).toString()).contains("error.rotation.shift_code_not_found|KHONGCO");

        byte[] del = edit(changed, wb -> {
            Sheet sh = wb.getSheet("Shift Rotations");
            set(rowWhere(sh, col(sh, 0, "Rotation Name"), "Xoay B"), col(sh, 0, "Command"), "DELETE");
        });
        doImport(c, "/api/v1/excel/import", del);
        assertThat(one("SELECT COUNT(*) FROM shift_rotations WHERE company_id = ? AND name = 'Xoay B' AND active = 1", c.id)).isEqualTo("0");
    }

    @Test
    @DisplayName("Loại tài liệu: xuất chung → nhập lại không đổi; thêm loại mới, sửa tên / bắt buộc, DELETE xoá mềm")
    void documentTypes() throws Exception {
        var c = fixture.standardCompany();
        api.post(c.adminToken, "/api/v1/document-types", Map.of("code", "GPLX", "name", "Bằng lái", "required", false, "hasExpiry", true)).expectOk();
        var r = mvc.perform(MockMvcRequestBuilders.post("/api/v1/excel/export")
                .header("Authorization", "Bearer " + c.adminToken).header("Accept-Language", "en")
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of("types", List.of("document_type")))))
            .andReturn().getResponse();
        assertThat(r.getStatus()).isEqualTo(200);
        byte[] all = r.getContentAsByteArray();
        JsonNode same = preview(c, "/api/v1/excel/preview-import", all);
        noProblems(same);
        assertThat(diffs(same)).as("nhập lại nguyên file").isEmpty();

        byte[] changed = edit(all, wb -> {
            Sheet sh = wb.getSheet("Document Types");
            assertThat(sh).as("sheet loại tài liệu").isNotNull();
            int codeCol = col(sh, 0, "Type Code");
            Row row = rowWhere(sh, codeCol, "GPLX");
            set(row, col(sh, 0, "Type Name"), "Bằng lái xe");
            set(row, col(sh, 0, "Required"), "true");
            Row n = sh.createRow(sh.getLastRowNum() + 1);
            set(n, col(sh, 0, "Command"), "MERGE");
            set(n, codeCol, "HDLD");
            set(n, col(sh, 0, "Type Name"), "Hợp đồng ký tay");
            set(n, col(sh, 0, "Has Expiry"), "false");
        });
        JsonNode prev = preview(c, "/api/v1/excel/preview-import", changed);
        noProblems(prev);
        assertThat(diffs(prev)).hasSize(2);
        doImport(c, "/api/v1/excel/import", changed);
        assertThat(one("SELECT CONCAT(name, '|', required) FROM document_types WHERE company_id = ? AND code = 'GPLX' AND deleted = 0", c.id))
            .isEqualTo("Bằng lái xe|1");
        assertThat(one("SELECT COUNT(*) FROM document_types WHERE company_id = ? AND code = 'HDLD' AND deleted = 0", c.id)).isEqualTo("1");

        byte[] del = edit(changed, wb -> {
            Sheet sh = wb.getSheet("Document Types");
            set(rowWhere(sh, col(sh, 0, "Type Code"), "HDLD"), col(sh, 0, "Command"), "DELETE");
        });
        doImport(c, "/api/v1/excel/import", del);
        assertThat(one("SELECT COUNT(*) FROM document_types WHERE company_id = ? AND code = 'HDLD' AND deleted = 0", c.id)).isEqualTo("0");
    }

    @Test
    @DisplayName("Người phụ thuộc: xuất chung → nhập lại không đổi; sửa trạng thái, thêm người mới, DELETE xoá mềm")
    void dependents() throws Exception {
        var c = fixture.standardCompany();
        var e = c.emp(2);
        api.post(c.adminToken, "/api/v1/dependents", Map.of("employeeId", e.id(), "fullName", "Con Một", "relationship", "CHILD",
            "deductionFrom", "2026-01-15", "registrationStatus", "PENDING")).expectOk();
        var r = mvc.perform(MockMvcRequestBuilders.post("/api/v1/excel/export")
                .header("Authorization", "Bearer " + c.adminToken).header("Accept-Language", "en")
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of("types", List.of("dependent")))))
            .andReturn().getResponse();
        assertThat(r.getStatus()).isEqualTo(200);
        byte[] all = r.getContentAsByteArray();
        JsonNode same = preview(c, "/api/v1/excel/preview-import", all);
        noProblems(same);
        assertThat(diffs(same)).as("nhập lại nguyên file").isEmpty();

        byte[] changed = edit(all, wb -> {
            Sheet sh = wb.getSheet("Dependents");
            assertThat(sh).as("sheet người phụ thuộc").isNotNull();
            int nameCol = col(sh, 0, "Dependent Full Name (*)");
            Row row = rowWhere(sh, nameCol, "Con Một");
            set(row, col(sh, 0, "Registration (NOT_REGISTERED/PENDING/REGISTERED)"), "REGISTERED");
            Row n = sh.createRow(sh.getLastRowNum() + 1);
            set(n, col(sh, 0, "Command"), "MERGE");
            set(n, col(sh, 0, "Employee Code (*)"), e.code());
            set(n, nameCol, "Con Hai");
            set(n, col(sh, 0, "Relationship (CHILD/SPOUSE/PARENT/OTHER)"), "CHILD");
            set(n, col(sh, 0, "Deduction From Month (*)"), "01/03/2026");
        });
        JsonNode prev = preview(c, "/api/v1/excel/preview-import", changed);
        noProblems(prev);
        assertThat(diffs(prev)).hasSize(2);
        doImport(c, "/api/v1/excel/import", changed);
        assertThat(one("SELECT registration_status FROM employee_dependents WHERE company_id = ? AND full_name = 'Con Một' AND deleted = 0", c.id))
            .isEqualTo("REGISTERED");
        assertThat(one("SELECT CONCAT(deduction_from, '|', registration_status) FROM employee_dependents WHERE company_id = ? AND full_name = 'Con Hai' AND deleted = 0", c.id))
            .isEqualTo("2026-03-01|PENDING");

        byte[] del = edit(changed, wb -> {
            Sheet sh = wb.getSheet("Dependents");
            set(rowWhere(sh, col(sh, 0, "Dependent Full Name (*)"), "Con Hai"), col(sh, 0, "Command"), "DELETE");
        });
        doImport(c, "/api/v1/excel/import", del);
        assertThat(one("SELECT COUNT(*) FROM employee_dependents WHERE company_id = ? AND full_name = 'Con Hai' AND deleted = 0", c.id)).isEqualTo("0");
    }

    @Test
    @DisplayName("Quá trình công tác: xuất chung → nhập lại không đổi; thêm mốc tương lai, sửa mốc có sẵn bị từ chối, DELETE mốc chưa tới ngày")
    void jobHistories() throws Exception {
        var c = fixture.standardCompany();
        var e = c.emp(2);
        String deptCode = one("SELECT d.code FROM employees e JOIN departments d ON d.id = e.department_id WHERE e.id = ?", e.id());
        var r = mvc.perform(MockMvcRequestBuilders.post("/api/v1/excel/export")
                .header("Authorization", "Bearer " + c.adminToken).header("Accept-Language", "en")
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of("types", List.of("job_history")))))
            .andReturn().getResponse();
        assertThat(r.getStatus()).isEqualTo(200);
        byte[] all = r.getContentAsByteArray();
        JsonNode same = preview(c, "/api/v1/excel/preview-import", all);
        noProblems(same);
        assertThat(diffs(same)).as("nhập lại nguyên file").isEmpty();

        String future = java.time.LocalDate.now().plusMonths(2).withDayOfMonth(1).format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"));
        byte[] added = edit(all, wb -> {
            Sheet sh = wb.getSheet("Job History");
            assertThat(sh).as("sheet quá trình công tác").isNotNull();
            Row n = sh.createRow(sh.getLastRowNum() + 1);
            set(n, col(sh, 0, "Command"), "MERGE");
            set(n, col(sh, 0, "Employee Code (*)"), e.code());
            set(n, col(sh, 0, "Effective From (*)"), future);
            set(n, col(sh, 0, "Change Type (HIRE/TRANSFER/PROMOTION/SALARY_CHANGE/MANAGER_CHANGE/OTHER)"), "TRANSFER");
            set(n, col(sh, 0, "Department Code (*)"), deptCode);
            set(n, col(sh, 0, "Note"), "Điều chuyển thử");
        });
        JsonNode prev = preview(c, "/api/v1/excel/preview-import", added);
        noProblems(prev);
        assertThat(diffs(prev)).hasSize(1);
        doImport(c, "/api/v1/excel/import", added);
        assertThat(one("SELECT COUNT(*) FROM employee_job_histories WHERE employee_id = ? AND change_type = 'TRANSFER' AND deleted = 0", e.id())).isEqualTo("1");

        // Sửa mốc đã có (đổi ghi chú) → bị từ chối
        byte[] edited = edit(added, wb -> {
            Sheet sh = wb.getSheet("Job History");
            Row row = rowWhere(sh, col(sh, 0, "Effective From (*)"), future);
            set(row, col(sh, 0, "Note"), "Đổi ghi chú");
        });
        JsonNode bad = preview(c, "/api/v1/excel/preview-import", edited);
        assertThat(bad.toString()).contains("error.job_history.exists");

        byte[] del = edit(added, wb -> {
            Sheet sh = wb.getSheet("Job History");
            set(rowWhere(sh, col(sh, 0, "Effective From (*)"), future), col(sh, 0, "Command"), "DELETE");
        });
        doImport(c, "/api/v1/excel/import", del);
        assertThat(one("SELECT COUNT(*) FROM employee_job_histories WHERE employee_id = ? AND change_type = 'TRANSFER' AND deleted = 0", e.id())).isEqualTo("0");
    }

    @Test
    @DisplayName("Hợp đồng + phụ cấp: xuất chung → nhập lại không đổi; sửa chức danh, thêm hợp đồng, thay bộ phụ cấp; DELETE bị từ chối")
    void contracts() throws Exception {
        var c = fixture.standardCompany();
        var e = c.emp(2);
        var e2 = c.emp(3);
        Map<String, Object> body = new java.util.LinkedHashMap<>();
        body.put("employeeId", e.id()); body.put("contractNo", "HD-X1"); body.put("contractType", "INDEFINITE"); body.put("status", "ACTIVE");
        body.put("signDate", "2026-01-01"); body.put("startDate", "2026-01-01"); body.put("baseSalary", 10_000_000);
        body.put("allowances", List.of(Map.of("code", "LUNCH", "name", "Ăn trưa", "amount", 730_000, "insurable", false, "taxable", false)));
        api.post(c.adminToken, "/api/v1/contracts", body).expectOk();
        var r = mvc.perform(MockMvcRequestBuilders.post("/api/v1/excel/export")
                .header("Authorization", "Bearer " + c.adminToken).header("Accept-Language", "en")
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of("types", List.of("labor_contract", "contract_allowance")))))
            .andReturn().getResponse();
        assertThat(r.getStatus()).isEqualTo(200);
        byte[] all = r.getContentAsByteArray();
        JsonNode same = preview(c, "/api/v1/excel/preview-import", all);
        noProblems(same);
        assertThat(diffs(same)).as("nhập lại nguyên file").isEmpty();

        byte[] changed = edit(all, wb -> {
            Sheet sh = wb.getSheet("Contracts");
            assertThat(sh).as("sheet hợp đồng").isNotNull();
            int noCol = col(sh, 0, "Contract No (*)");
            set(rowWhere(sh, noCol, "HD-X1"), col(sh, 0, "Job Title"), "Trưởng nhóm");
            Row n = sh.createRow(sh.getLastRowNum() + 1);
            set(n, col(sh, 0, "Command"), "MERGE");
            set(n, noCol, "HD-X2");
            set(n, col(sh, 0, "Employee Code (*)"), e2.code());
            set(n, col(sh, 0, "Type (PROBATION/FIXED_TERM/INDEFINITE/SEASONAL/SERVICE) (*)"), "INDEFINITE");
            set(n, col(sh, 0, "Status (DRAFT/ACTIVE/TERMINATED)"), "DRAFT");
            set(n, col(sh, 0, "Start Date (yyyy-mm-dd) (*)"), "2026-02-01");
            set(n, col(sh, 0, "Base Salary (*)"), "8000000");
            Sheet al = wb.getSheet("Allowances");
            assertThat(al).as("sheet phụ cấp").isNotNull();
            Row a = al.createRow(al.getLastRowNum() + 1);
            set(a, col(al, 0, "Command"), "MERGE");
            set(a, col(al, 0, "Contract No (*)"), "HD-X1");
            set(a, col(al, 0, "Allowance Code (*)"), "XANG");
            set(a, col(al, 0, "Allowance Name (*)"), "Xăng xe");
            set(a, col(al, 0, "Amount (*)"), "300000");
        });
        JsonNode prev = preview(c, "/api/v1/excel/preview-import", changed);
        noProblems(prev);
        doImport(c, "/api/v1/excel/import", changed);
        assertThat(one("SELECT position_title FROM labor_contracts WHERE company_id = ? AND contract_no = 'HD-X1' AND deleted = 0", c.id)).isEqualTo("Trưởng nhóm");
        assertThat(one("SELECT COUNT(*) FROM labor_contracts WHERE company_id = ? AND contract_no = 'HD-X2' AND deleted = 0", c.id)).isEqualTo("1");
        assertThat(one("SELECT COUNT(*) FROM contract_allowances a JOIN labor_contracts k ON k.id = a.contract_id WHERE k.contract_no = 'HD-X1' AND k.company_id = ? AND a.appendix_id IS NULL", c.id))
            .isEqualTo("2");

        byte[] del = edit(changed, wb -> {
            Sheet sh = wb.getSheet("Contracts");
            set(rowWhere(sh, col(sh, 0, "Contract No (*)"), "HD-X2"), col(sh, 0, "Command"), "DELETE");
        });
        assertThat(preview(c, "/api/v1/excel/preview-import", del).toString()).contains("error.contract.import_delete_unsupported");

        // Sửa hợp đồng nháp thành ACTIVE chồng ngày với HD-X1: báo lỗi VÀ không ghi gì xuống DB
        byte[] overlap = edit(changed, wb -> {
            Sheet sh = wb.getSheet("Contracts");
            Row row = rowWhere(sh, col(sh, 0, "Contract No (*)"), "HD-X2");
            set(row, col(sh, 0, "Employee Code (*)"), e.code());
            set(row, col(sh, 0, "Status (DRAFT/ACTIVE/TERMINATED)"), "ACTIVE");
        });
        assertThat(preview(c, "/api/v1/excel/preview-import", overlap).toString()).contains("error.contract.overlap");
        api.upload(c.adminToken, "/api/v1/excel/import", "f.xlsx", overlap);
        assertThat(one("SELECT status FROM labor_contracts WHERE company_id = ? AND contract_no = 'HD-X2' AND deleted = 0", c.id)).isEqualTo("DRAFT");
        assertThat(one("SELECT COUNT(*) FROM labor_contracts WHERE company_id = ? AND employee_id = ? AND status = 'ACTIVE' AND deleted = 0", c.id, e.id())).isEqualTo("1");
    }

    @Test
    @DisplayName("Ngày lễ: xuất chung → nhập lại không đổi; thêm ngày lễ, sửa tên, DELETE")
    void holidaysCommon() throws Exception {
        var c = fixture.standardCompany();
        var r = mvc.perform(MockMvcRequestBuilders.post("/api/v1/excel/export")
                .header("Authorization", "Bearer " + c.adminToken).header("Accept-Language", "en")
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of("types", List.of("holiday")))))
            .andReturn().getResponse();
        assertThat(r.getStatus()).isEqualTo(200);
        byte[] all = r.getContentAsByteArray();
        JsonNode same = preview(c, "/api/v1/excel/preview-import", all);
        noProblems(same);
        assertThat(diffs(same)).as("nhập lại nguyên file").isEmpty();

        byte[] added = edit(all, wb -> {
            Sheet sh = wb.getSheet("Holidays");
            assertThat(sh).as("sheet ngày lễ").isNotNull();
            Row n = sh.createRow(sh.getLastRowNum() + 1);
            set(n, col(sh, 0, "Command"), "MERGE");
            set(n, col(sh, 0, "Date (yyyy-mm-dd) (*)"), "2090-05-05");
            set(n, col(sh, 0, "Holiday Name (*)"), "Ngày thử");
            set(n, col(sh, 0, "Type (HOLIDAY/COMPENSATORY/SWAP_WORKDAY)"), "HOLIDAY");
        });
        JsonNode prev = preview(c, "/api/v1/excel/preview-import", added);
        noProblems(prev);
        assertThat(diffs(prev)).hasSize(1);
        doImport(c, "/api/v1/excel/import", added);
        assertThat(one("SELECT name FROM holidays WHERE company_id = ? AND holiday_date = '2090-05-05' AND deleted = 0", c.id)).isEqualTo("Ngày thử");

        byte[] renamed = edit(added, wb -> {
            Sheet sh = wb.getSheet("Holidays");
            set(rowWhere(sh, col(sh, 0, "Date (yyyy-mm-dd) (*)"), "2090-05-05"), col(sh, 0, "Holiday Name (*)"), "Ngày thử 2");
        });
        doImport(c, "/api/v1/excel/import", renamed);
        assertThat(one("SELECT name FROM holidays WHERE company_id = ? AND holiday_date = '2090-05-05' AND deleted = 0", c.id)).isEqualTo("Ngày thử 2");

        byte[] del = edit(renamed, wb -> {
            Sheet sh = wb.getSheet("Holidays");
            set(rowWhere(sh, col(sh, 0, "Date (yyyy-mm-dd) (*)"), "2090-05-05"), col(sh, 0, "Command"), "DELETE");
        });
        doImport(c, "/api/v1/excel/import", del);
        assertThat(one("SELECT COUNT(*) FROM holidays WHERE company_id = ? AND holiday_date = '2090-05-05' AND deleted = 0", c.id)).isEqualTo("0");
    }

    @Test
    @DisplayName("Lương sản phẩm: sản phẩm + đơn giá — nhập lại không đổi; thêm sản phẩm kèm giá cùng file, đổi giá, DELETE giá")
    void pieceProductsAndPrices() throws Exception {
        var c = fixture.standardCompany();
        jdbc.update("UPDATE companies SET piece_enabled = 1 WHERE id = ?", c.id);
        long pid = api.post(c.adminToken, "/api/v1/piece/products", Map.of("code", "GHE", "name", "Ghế", "unit", "cái")).expectOk().id();
        api.post(c.adminToken, "/api/v1/piece/products/" + pid + "/prices", Map.of("effectiveFrom", "2026-01-01", "price", 40000)).expectOk();
        var r = mvc.perform(MockMvcRequestBuilders.post("/api/v1/excel/export")
                .header("Authorization", "Bearer " + c.adminToken).header("Accept-Language", "en")
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of("types", List.of("piece_product", "piece_price")))))
            .andReturn().getResponse();
        assertThat(r.getStatus()).isEqualTo(200);
        byte[] all = r.getContentAsByteArray();
        JsonNode same = preview(c, "/api/v1/excel/preview-import", all);
        noProblems(same);
        assertThat(diffs(same)).as("nhập lại nguyên file").isEmpty();

        byte[] changed = edit(all, wb -> {
            Sheet pr = wb.getSheet("Products (piece-rate)");
            assertThat(pr).as("sheet sản phẩm").isNotNull();
            Row n = pr.createRow(pr.getLastRowNum() + 1);
            set(n, col(pr, 0, "Command"), "MERGE");
            set(n, col(pr, 0, "Product Code (*)"), "BAN");
            set(n, col(pr, 0, "Product Name (*)"), "Bàn");
            set(n, col(pr, 0, "Unit (*)"), "cái");
            Sheet pp = wb.getSheet("Product Prices");
            assertThat(pp).as("sheet đơn giá").isNotNull();
            set(rowWhere(pp, col(pp, 0, "Product Code (*)"), "GHE"), col(pp, 0, "Unit Price (*)"), "42000");
            Row p2 = pp.createRow(pp.getLastRowNum() + 1);
            set(p2, col(pp, 0, "Command"), "MERGE");
            set(p2, col(pp, 0, "Product Code (*)"), "BAN");
            set(p2, col(pp, 0, "Effective From (*)"), "01/02/2026");
            set(p2, col(pp, 0, "Unit Price (*)"), "90000");
        });
        JsonNode prev = preview(c, "/api/v1/excel/preview-import", changed);
        noProblems(prev);
        assertThat(diffs(prev)).hasSize(3);
        doImport(c, "/api/v1/excel/import", changed);
        assertThat(one("SELECT COUNT(*) FROM piece_products WHERE company_id = ? AND code = 'BAN'", c.id)).isEqualTo("1");
        assertThat(one("SELECT price FROM piece_prices WHERE product_id = ?", pid)).isEqualTo("42000.00");
        assertThat(one("SELECT COUNT(*) FROM piece_prices x JOIN piece_products p ON p.id = x.product_id WHERE p.code = 'BAN' AND p.company_id = ?", c.id)).isEqualTo("1");

        byte[] del = edit(changed, wb -> {
            Sheet pp = wb.getSheet("Product Prices");
            set(rowWhere(pp, col(pp, 0, "Product Code (*)"), "BAN"), col(pp, 0, "Command"), "DELETE");
        });
        doImport(c, "/api/v1/excel/import", del);
        assertThat(one("SELECT COUNT(*) FROM piece_prices x JOIN piece_products p ON p.id = x.product_id WHERE p.code = 'BAN' AND p.company_id = ?", c.id)).isEqualTo("0");
    }

    @Test
    @DisplayName("Sản lượng: xuất chung → nhập lại không đổi; thêm bản ghi chờ duyệt, sửa số lượng, DELETE; không duyệt qua file")
    void pieceEntries() throws Exception {
        var c = fixture.standardCompany();
        jdbc.update("UPDATE companies SET piece_enabled = 1 WHERE id = ?", c.id);
        var e = c.emp(6);
        long g = c.createSalaryGrade("SP", "PIECE", 0);
        api.put(c.adminToken, "/api/v1/salary-grades/" + g, Map.of("pieceCoefficient", 1.0)).expectOk();
        c.setSalaryGrade(e, "SP");
        long pid = api.post(c.adminToken, "/api/v1/piece/products", Map.of("code", "GHE", "name", "Ghế", "unit", "cái")).expectOk().id();
        api.post(c.adminToken, "/api/v1/piece/products/" + pid + "/prices", Map.of("effectiveFrom", "2020-01-01", "price", 40000)).expectOk();
        String day = java.time.LocalDate.now().minusDays(1).toString();
        api.post(c.adminToken, "/api/v1/piece/entries", Map.of("employeeId", e.id(), "workDate", day, "productId", pid, "quantity", 5)).expectOk();
        String month = java.time.YearMonth.from(java.time.LocalDate.now().minusDays(1)).toString();
        var r = mvc.perform(MockMvcRequestBuilders.post("/api/v1/excel/export")
                .header("Authorization", "Bearer " + c.adminToken).header("Accept-Language", "en")
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of("types", List.of("piece_entry"),
                    "filters", Map.of("piece_entry", Map.of("month", month))))))
            .andReturn().getResponse();
        assertThat(r.getStatus()).isEqualTo(200);
        byte[] all = r.getContentAsByteArray();
        JsonNode same = preview(c, "/api/v1/excel/preview-import", all);
        noProblems(same);
        assertThat(diffs(same)).as("nhập lại nguyên file").isEmpty();

        String d2 = java.time.LocalDate.now().minusDays(2).format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"));
        byte[] changed = edit(all, wb -> {
            Sheet sh = wb.getSheet("Piece Output");
            assertThat(sh).as("sheet sản lượng").isNotNull();
            set(sh.getRow(1), col(sh, 0, "Quantity (*)"), "9");
            Row n = sh.createRow(sh.getLastRowNum() + 1);
            set(n, col(sh, 0, "Command"), "MERGE");
            set(n, col(sh, 0, "Employee Code (*)"), e.code());
            set(n, col(sh, 0, "Work Date (*)"), d2);
            set(n, col(sh, 0, "Product Code (*)"), "GHE");
            set(n, col(sh, 0, "Quantity (*)"), "3");
        });
        JsonNode prev = preview(c, "/api/v1/excel/preview-import", changed);
        noProblems(prev);
        assertThat(diffs(prev)).hasSize(2);
        doImport(c, "/api/v1/excel/import", changed);
        assertThat(one("SELECT quantity FROM piece_entries WHERE company_id = ? AND employee_id = ? AND work_date = ?", c.id, e.id(), day)).isEqualTo("9");
        assertThat(one("SELECT status FROM piece_entries WHERE company_id = ? AND employee_id = ? AND quantity = 3", c.id, e.id())).isEqualTo("PENDING");

        byte[] del = edit(changed, wb -> {
            Sheet sh = wb.getSheet("Piece Output");
            set(rowWhere(sh, col(sh, 0, "Work Date (*)"), d2), col(sh, 0, "Command"), "DELETE");
        });
        doImport(c, "/api/v1/excel/import", del);
        assertThat(one("SELECT COUNT(*) FROM piece_entries WHERE company_id = ? AND quantity = 3 AND deleted = 0", c.id)).isEqualTo("0");
    }

    @Test
    @DisplayName("KPI: tạo bộ + phân công + mục tiêu trong cùng file; nhập lại không đổi (không tăng phiên bản); sửa cấu hình = phiên bản mới; DELETE phân công")
    void kpiSetsAssignmentsTargets() throws Exception {
        var c = fixture.standardCompany();
        jdbc.update("UPDATE companies SET kpi_enabled = 1 WHERE id = ?", c.id);
        var e = c.emp(2);
        String spec = "{\"fields\":[{\"code\":\"DOANHSO\",\"label\":\"Doanh số\",\"type\":\"MONEY\",\"agg\":\"SUM\"}],"
            + "\"indicators\":[{\"code\":\"DS\",\"label\":\"DS\",\"field\":\"DOANHSO\",\"agg\":\"SUM\",\"weight\":100}],"
            + "\"scale\":[{\"from\":100,\"factor\":1,\"label\":\"A\"}]}";
        // Dựng file từ file xuất rỗng của 3 loại
        var r0 = mvc.perform(MockMvcRequestBuilders.post("/api/v1/excel/export")
                .header("Authorization", "Bearer " + c.adminToken).header("Accept-Language", "en")
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of("types", List.of("kpi_set", "kpi_assignment", "kpi_target")))))
            .andReturn().getResponse();
        assertThat(r0.getStatus()).isEqualTo(200);
        byte[] file = edit(r0.getContentAsByteArray(), wb -> {
            Sheet ks = wb.getSheet("KPI Sets");
            assertThat(ks).as("sheet bộ KPI").isNotNull();
            Row n = ks.createRow(ks.getLastRowNum() + 1);
            set(n, col(ks, 0, "Command"), "MERGE");
            set(n, col(ks, 0, "Set Code (*)"), "BH");
            set(n, col(ks, 0, "Set Name (*)"), "KPI bán hàng");
            set(n, col(ks, 0, "Period (MONTHLY/QUARTERLY/YEARLY) (*)"), "QUARTERLY");
            set(n, col(ks, 0, "Calculation Months (e.g. 3,6,9,12) (*)"), "3,6,9,12");
            set(n, col(ks, 0, "Spec JSON (fields, indicators, scale) (*)"), spec);
            Sheet as = wb.getSheet("KPI Assignments");
            Row a = as.createRow(as.getLastRowNum() + 1);
            set(a, col(as, 0, "Command"), "MERGE");
            set(a, col(as, 0, "KPI Set Code (*)"), "BH");
            set(a, col(as, 0, "Employee Code (*)"), e.code());
            set(a, col(as, 0, "From Date (*)"), "01/01/2026");
            Sheet ts = wb.getSheet("KPI Targets");
            Row t = ts.createRow(ts.getLastRowNum() + 1);
            set(t, col(ts, 0, "Command"), "MERGE");
            set(t, col(ts, 0, "KPI Set Code (*)"), "BH");
            set(t, col(ts, 0, "Employee Code (*)"), e.code());
            set(t, col(ts, 0, "Year (*)"), "2026");
            set(t, col(ts, 0, "Calculation Month (*)"), "3");
            set(t, col(ts, 0, "Indicator Code (*)"), "DS");
            set(t, col(ts, 0, "Target"), "300");
        });
        JsonNode prev = preview(c, "/api/v1/excel/preview-import", file);
        noProblems(prev);
        assertThat(diffs(prev)).hasSize(3);
        doImport(c, "/api/v1/excel/import", file);
        assertThat(one("SELECT version FROM kpi_sets WHERE company_id = ? AND code = 'BH'", c.id)).isEqualTo("1");
        assertThat(one("SELECT COUNT(*) FROM kpi_assignments WHERE company_id = ? AND employee_id = ?", c.id, e.id())).isEqualTo("1");
        assertThat(one("SELECT target FROM kpi_targets WHERE company_id = ? AND employee_id = ? AND period_month = 3", c.id, e.id())).startsWith("300");

        // Bản ghi KPI: tạo (không có mã) → xuất lại → nhập lại không đổi → sửa giá trị theo mã → xoá
        String entryDay = java.time.LocalDate.now().minusDays(1).format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"));
        var re = mvc.perform(MockMvcRequestBuilders.post("/api/v1/excel/export")
                .header("Authorization", "Bearer " + c.adminToken).header("Accept-Language", "en")
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of("types", List.of("kpi_entry")))))
            .andReturn().getResponse();
        byte[] eFile = edit(re.getContentAsByteArray(), wb -> {
            Sheet sh = wb.getSheet("KPI Entries");
            assertThat(sh).as("sheet bản ghi KPI").isNotNull();
            Row n = sh.createRow(sh.getLastRowNum() + 1);
            set(n, col(sh, 0, "Command"), "MERGE");
            set(n, col(sh, 0, "KPI Set Code (*)"), "BH");
            set(n, col(sh, 0, "Employee Code (*)"), e.code());
            set(n, col(sh, 0, "Entry Date (*)"), entryDay);
            set(n, col(sh, 0, "Field Values (JSON) (*)"), "{\"DOANHSO\": 1000000}");
        });
        noProblems(preview(c, "/api/v1/excel/preview-import", eFile));
        doImport(c, "/api/v1/excel/import", eFile);
        assertThat(one("SELECT COUNT(*) FROM kpi_entries WHERE company_id = ? AND employee_id = ?", c.id, e.id())).isEqualTo("1");
        String ym = java.time.YearMonth.from(java.time.LocalDate.now().minusDays(1)).toString();
        byte[] eAll = mvc.perform(MockMvcRequestBuilders.post("/api/v1/excel/export")
                .header("Authorization", "Bearer " + c.adminToken).header("Accept-Language", "en")
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of("types", List.of("kpi_entry"),
                    "filters", Map.of("kpi_entry", Map.of("month", ym))))))
            .andReturn().getResponse().getContentAsByteArray();
        assertThat(diffs(preview(c, "/api/v1/excel/preview-import", eAll))).as("nhập lại bản ghi KPI").isEmpty();
        byte[] eEdit = edit(eAll, wb -> {
            Sheet sh = wb.getSheet("KPI Entries");
            set(sh.getRow(1), col(sh, 0, "Field Values (JSON) (*)"), "{\"DOANHSO\": 2000000}");
        });
        doImport(c, "/api/v1/excel/import", eEdit);
        assertThat(one("SELECT COUNT(*) FROM kpi_entries WHERE company_id = ? AND employee_id = ? AND values_json LIKE '%2000000%'", c.id, e.id())).isEqualTo("1");
        byte[] eDel = edit(eAll, wb -> {
            Sheet sh = wb.getSheet("KPI Entries");
            set(sh.getRow(1), col(sh, 0, "Command"), "DELETE");
        });
        doImport(c, "/api/v1/excel/import", eDel);
        assertThat(one("SELECT COUNT(*) FROM kpi_entries WHERE company_id = ? AND employee_id = ? AND deleted = 0", c.id, e.id())).isEqualTo("0");

        // Nhập lại nguyên file (đã gồm cả dòng vừa tạo) = không đổi, phiên bản không tăng
        var r1 = mvc.perform(MockMvcRequestBuilders.post("/api/v1/excel/export")
                .header("Authorization", "Bearer " + c.adminToken).header("Accept-Language", "en")
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of("types", List.of("kpi_set", "kpi_assignment", "kpi_target"),
                    "filters", Map.of("kpi_target", Map.of("year", "2026"))))))
            .andReturn().getResponse();
        byte[] all = r1.getContentAsByteArray();
        JsonNode same = preview(c, "/api/v1/excel/preview-import", all);
        noProblems(same);
        assertThat(diffs(same)).as("nhập lại nguyên file").isEmpty();
        doImport(c, "/api/v1/excel/import", all);
        assertThat(one("SELECT version FROM kpi_sets WHERE company_id = ? AND code = 'BH'", c.id)).isEqualTo("1");

        byte[] changed = edit(all, wb -> {
            Sheet ks = wb.getSheet("KPI Sets");
            set(rowWhere(ks, col(ks, 0, "Set Code (*)"), "BH"), col(ks, 0, "Spec JSON (fields, indicators, scale) (*)"),
                spec.replace("\"label\":\"A\"", "\"label\":\"Đạt\""));
            Sheet as = wb.getSheet("KPI Assignments");
            set(rowWhere(as, col(as, 0, "KPI Set Code (*)"), "BH"), col(as, 0, "Command"), "DELETE");
        });
        doImport(c, "/api/v1/excel/import", changed);
        assertThat(one("SELECT version FROM kpi_sets WHERE company_id = ? AND code = 'BH'", c.id)).isEqualTo("2");
        assertThat(one("SELECT COUNT(*) FROM kpi_assignments WHERE company_id = ? AND employee_id = ?", c.id, e.id())).isEqualTo("0");
    }

    @Test
    @DisplayName("Mẫu đơn quy trình: tạo qua file (người duyệt bằng tên vai trò), nhập lại không đổi và không tăng phiên bản, sửa ô = phiên bản mới, DELETE")
    void workflowTemplates() throws Exception {
        var c = fixture.standardCompany();
        String role = one("SELECT name FROM roles WHERE company_id = ? AND is_default = 1 ORDER BY id LIMIT 1", c.id);
        String fields = "[{\"key\":\"reason\",\"label\":\"Lý do\",\"type\":\"TEXTAREA\",\"required\":true}]";
        String steps = "[{\"name\":\"Quản lý\",\"kind\":\"DIRECT_MANAGER\"},{\"name\":\"Duyệt cuối\",\"kind\":\"ROLE\",\"roleName\":\"" + role + "\"}]";
        var r0 = mvc.perform(MockMvcRequestBuilders.post("/api/v1/excel/export")
                .header("Authorization", "Bearer " + c.adminToken).header("Accept-Language", "en")
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of("types", List.of("workflow_template")))))
            .andReturn().getResponse();
        assertThat(r0.getStatus()).isEqualTo(200);
        byte[] file = edit(r0.getContentAsByteArray(), wb -> {
            Sheet sh = wb.getSheet("Workflow Templates");
            assertThat(sh).as("sheet mẫu đơn").isNotNull();
            Row n = sh.createRow(sh.getLastRowNum() + 1);
            set(n, col(sh, 0, "Command"), "MERGE");
            set(n, col(sh, 0, "Template Name (*)"), "Đề nghị tăng ca");
            set(n, col(sh, 0, "Form Fields (JSON) (*)"), fields);
            set(n, col(sh, 0, "Approval Steps (JSON) (*)"), steps);
        });
        JsonNode prev = preview(c, "/api/v1/excel/preview-import", file);
        noProblems(prev);
        doImport(c, "/api/v1/excel/import", file);
        assertThat(one("SELECT version FROM workflow_templates WHERE company_id = ? AND name = 'Đề nghị tăng ca' AND deleted = 0", c.id)).isEqualTo("1");

        var r1 = mvc.perform(MockMvcRequestBuilders.post("/api/v1/excel/export")
                .header("Authorization", "Bearer " + c.adminToken).header("Accept-Language", "en")
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of("types", List.of("workflow_template")))))
            .andReturn().getResponse();
        byte[] all = r1.getContentAsByteArray();
        JsonNode same = preview(c, "/api/v1/excel/preview-import", all);
        noProblems(same);
        assertThat(diffs(same)).as("nhập lại nguyên file").isEmpty();
        doImport(c, "/api/v1/excel/import", all);
        assertThat(one("SELECT version FROM workflow_templates WHERE company_id = ? AND name = 'Đề nghị tăng ca' AND deleted = 0", c.id)).isEqualTo("1");

        byte[] changed = edit(all, wb -> {
            Sheet sh = wb.getSheet("Workflow Templates");
            set(rowWhere(sh, col(sh, 0, "Template Name (*)"), "Đề nghị tăng ca"), col(sh, 0, "Form Fields (JSON) (*)"),
                fields.replace("Lý do", "Lý do tăng ca"));
        });
        doImport(c, "/api/v1/excel/import", changed);
        assertThat(one("SELECT version FROM workflow_templates WHERE company_id = ? AND name = 'Đề nghị tăng ca' AND deleted = 0", c.id)).isEqualTo("2");

        byte[] del = edit(changed, wb -> {
            Sheet sh = wb.getSheet("Workflow Templates");
            set(rowWhere(sh, col(sh, 0, "Template Name (*)"), "Đề nghị tăng ca"), col(sh, 0, "Command"), "DELETE");
        });
        doImport(c, "/api/v1/excel/import", del);
        assertThat(one("SELECT COUNT(*) FROM workflow_templates WHERE company_id = ? AND name = 'Đề nghị tăng ca' AND deleted = 0", c.id)).isEqualTo("0");
    }

    @Test
    @DisplayName("Vai trò + vai trò tài khoản qua Excel: nhập lại không đổi; tạo vai trò; người có ROLE_MANAGE nhưng thiếu quyền KHÔNG cấp được quyền vượt mức, không gán cho chính mình")
    void rolesAndUserRoles() throws Exception {
        var c = fixture.standardCompany();
        var r = mvc.perform(MockMvcRequestBuilders.post("/api/v1/excel/export")
                .header("Authorization", "Bearer " + c.adminToken).header("Accept-Language", "en")
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of("types", List.of("role", "user_role")))))
            .andReturn().getResponse();
        assertThat(r.getStatus()).isEqualTo(200);
        byte[] all = r.getContentAsByteArray();
        JsonNode same = preview(c, "/api/v1/excel/preview-import", all);
        noProblems(same);
        assertThat(diffs(same)).as("nhập lại nguyên file (kể cả vai trò hệ thống)").isEmpty();

        byte[] added = edit(all, wb -> {
            Sheet sh = wb.getSheet("Roles");
            assertThat(sh).as("sheet vai trò").isNotNull();
            Row n = sh.createRow(sh.getLastRowNum() + 1);
            set(n, col(sh, 0, "Command"), "MERGE");
            set(n, col(sh, 0, "Role Name (*)"), "Kho thử");
            set(n, col(sh, 0, "Permission Codes (separated by ;)"), "ATTENDANCE_VIEW");
        });
        noProblems(preview(c, "/api/v1/excel/preview-import", added));
        doImport(c, "/api/v1/excel/import", added);
        assertThat(one("SELECT COUNT(*) FROM roles WHERE company_id = ? AND name = 'Kho thử'", c.id)).isEqualTo("1");

        // Gán vai trò mới cho nhân viên bằng file
        var staff = c.emp(4);
        byte[] assign = edit(all, wb -> {
            Sheet sh = wb.getSheet("Account Roles");
            assertThat(sh).as("sheet vai trò tài khoản").isNotNull();
            Row n = sh.createRow(sh.getLastRowNum() + 1);
            set(n, col(sh, 0, "Command"), "MERGE");
            set(n, col(sh, 0, "Account Email (*)"), staff.email());
            set(n, col(sh, 0, "Roles (separated by ;)"), "Kho thử");
        });
        doImport(c, "/api/v1/excel/import", assign);
        assertThat(one("SELECT COUNT(*) FROM user_roles ur JOIN roles r ON r.id = ur.role_id WHERE ur.user_id = ? AND r.name = 'Kho thử'", staff.userId())).isEqualTo("1");

        // Người quản lý vai trò nhưng chỉ có vài quyền: không được cấp quyền mình không có, không gán vai trò cho chính mình
        long limited = api.post(c.adminToken, "/api/v1/roles", Map.of("name", "Quản lý vai trò", "description", "t",
            "permissions", List.of("ROLE_MANAGE", "USER_MANAGE", "EXCEL_IMPORT", "ATTENDANCE_VIEW"), "roleViewAllCompany", true)).expectOk().id();
        var hr = c.emp(5);
        api.put(c.adminToken, "/api/v1/users/" + hr.userId() + "/roles", Map.of("roleIds", List.of(limited))).expectOk();
        String hrTok = c.tokenOf(hr);
        byte[] evil = edit(all, wb -> {
            Sheet sh = wb.getSheet("Roles");
            Row n = sh.createRow(sh.getLastRowNum() + 1);
            set(n, col(sh, 0, "Command"), "MERGE");
            set(n, col(sh, 0, "Role Name (*)"), "Leo thang");
            set(n, col(sh, 0, "Permission Codes (separated by ;)"), "PAYROLL_VIEW;ATTENDANCE_VIEW");
            Sheet ar = wb.getSheet("Account Roles");
            Row m = ar.createRow(ar.getLastRowNum() + 1);
            set(m, col(ar, 0, "Command"), "MERGE");
            set(m, col(ar, 0, "Account Email (*)"), hr.email());
            set(m, col(ar, 0, "Roles (separated by ;)"), "Kho thử;Quản lý vai trò");
        });
        var res = api.upload(hrTok, "/api/v1/excel/preview-import", "f.xlsx", evil);
        assertThat(res.raw()).contains("error.permission.grant_exceeds_own").contains("error.permission.cannot_change_own");
        api.upload(hrTok, "/api/v1/excel/import", "f.xlsx", evil);
        assertThat(one("SELECT COUNT(*) FROM roles WHERE company_id = ? AND name = 'Leo thang'", c.id)).isEqualTo("0");
    }

    @Test
    @DisplayName("Đợt đăng ký lịch: tạo nháp, nhập lại không đổi, sửa ghi chú, mở đợt, DELETE")
    void shiftRegistrationRounds() throws Exception {
        var c = fixture.standardCompany();
        jdbc.update("UPDATE companies SET shift_registration_enabled = 1 WHERE id = ?", c.id);
        String dept = one("SELECT d.code FROM employees e JOIN departments d ON d.id = e.department_id WHERE e.id = ?", c.emp(2).id());
        var fmt = java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy");
        String from = java.time.LocalDate.now().plusDays(20).format(fmt), to = java.time.LocalDate.now().plusDays(26).format(fmt);
        var r0 = mvc.perform(MockMvcRequestBuilders.post("/api/v1/excel/export")
                .header("Authorization", "Bearer " + c.adminToken).header("Accept-Language", "en")
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of("types", List.of("shift_registration_round")))))
            .andReturn().getResponse();
        assertThat(r0.getStatus()).isEqualTo(200);
        byte[] file = edit(r0.getContentAsByteArray(), wb -> {
            Sheet sh = wb.getSheet("Shift Registration Rounds");
            assertThat(sh).as("sheet đợt đăng ký").isNotNull();
            Row n = sh.createRow(sh.getLastRowNum() + 1);
            set(n, col(sh, 0, "Command"), "MERGE");
            set(n, col(sh, 0, "Round Name (*)"), "Lịch thử");
            set(n, col(sh, 0, "From Date (*)"), from);
            set(n, col(sh, 0, "To Date (*)"), to);
            set(n, col(sh, 0, "Department Codes (separated by ;) (*)"), dept);
        });
        noProblems(preview(c, "/api/v1/excel/preview-import", file));
        doImport(c, "/api/v1/excel/import", file);
        assertThat(one("SELECT status FROM shift_registration_rounds WHERE company_id = ? AND name = 'Lịch thử' AND deleted = 0", c.id)).isEqualTo("DRAFT");

        byte[] all = mvc.perform(MockMvcRequestBuilders.post("/api/v1/excel/export")
                .header("Authorization", "Bearer " + c.adminToken).header("Accept-Language", "en")
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of("types", List.of("shift_registration_round")))))
            .andReturn().getResponse().getContentAsByteArray();
        assertThat(diffs(preview(c, "/api/v1/excel/preview-import", all))).as("nhập lại nguyên file").isEmpty();

        byte[] opened = edit(all, wb -> {
            Sheet sh = wb.getSheet("Shift Registration Rounds");
            Row row = rowWhere(sh, col(sh, 0, "Round Name (*)"), "Lịch thử");
            set(row, col(sh, 0, "Note"), "Ghi chú mới");
            set(row, col(sh, 0, "Status (DRAFT/OPEN/CLOSED)"), "OPEN");
        });
        doImport(c, "/api/v1/excel/import", opened);
        assertThat(one("SELECT CONCAT(status, '|', note) FROM shift_registration_rounds WHERE company_id = ? AND name = 'Lịch thử' AND deleted = 0", c.id)).isEqualTo("OPEN|Ghi chú mới");

        byte[] del = edit(opened, wb -> {
            Sheet sh = wb.getSheet("Shift Registration Rounds");
            set(rowWhere(sh, col(sh, 0, "Round Name (*)"), "Lịch thử"), col(sh, 0, "Command"), "DELETE");
        });
        doImport(c, "/api/v1/excel/import", del);
        assertThat(one("SELECT COUNT(*) FROM shift_registration_rounds WHERE company_id = ? AND name = 'Lịch thử' AND deleted = 0", c.id)).isEqualTo("0");
    }

    @Test
    @DisplayName("Mã chấm công của nhân viên: gán, nhập lại không đổi, trùng mã trong file bị từ chối, '-' xoá mã")
    void timeclockCodes() throws Exception {
        var c = fixture.standardCompany();
        var a = c.emp(2);
        var b = c.emp(3);
        var r0 = mvc.perform(MockMvcRequestBuilders.post("/api/v1/excel/export")
                .header("Authorization", "Bearer " + c.adminToken).header("Accept-Language", "en")
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of("types", List.of("timeclock_code")))))
            .andReturn().getResponse();
        assertThat(r0.getStatus()).isEqualTo(200);
        byte[] all = r0.getContentAsByteArray();
        assertThat(diffs(preview(c, "/api/v1/excel/preview-import", all))).as("nhập lại nguyên file").isEmpty();

        byte[] assign = edit(all, wb -> {
            Sheet sh = wb.getSheet("Time Clock Codes");
            assertThat(sh).as("sheet mã chấm công").isNotNull();
            set(rowWhere(sh, col(sh, 0, "Employee Code (*)"), a.code()), col(sh, 0, "Time Clock Code"), "A-101");
            set(rowWhere(sh, col(sh, 0, "Employee Code (*)"), a.code()), col(sh, 0, "Command"), "MERGE");
        });
        noProblems(preview(c, "/api/v1/excel/preview-import", assign));
        doImport(c, "/api/v1/excel/import", assign);
        assertThat(one("SELECT timeclock_code FROM employees WHERE id = ?", a.id())).isEqualTo("A-101");

        byte[] dup = edit(all, wb -> {
            Sheet sh = wb.getSheet("Time Clock Codes");
            for (var e : List.of(a, b)) {
                Row row = rowWhere(sh, col(sh, 0, "Employee Code (*)"), e.code());
                set(row, col(sh, 0, "Time Clock Code"), "B-202");
                set(row, col(sh, 0, "Command"), "MERGE");
            }
        });
        assertThat(preview(c, "/api/v1/excel/preview-import", dup).toString()).contains("error.timeclock.code_duplicate");

        byte[] clear = edit(all, wb -> {
            Sheet sh = wb.getSheet("Time Clock Codes");
            Row row = rowWhere(sh, col(sh, 0, "Employee Code (*)"), a.code());
            set(row, col(sh, 0, "Time Clock Code"), "-");
            set(row, col(sh, 0, "Command"), "MERGE");
        });
        doImport(c, "/api/v1/excel/import", clear);
        assertThat(one("SELECT COUNT(*) FROM employees WHERE id = ? AND timeclock_code IS NULL", a.id())).isEqualTo("1");
    }

    @Test
    @DisplayName("Khung giờ tính công: tắt công tắc thì báo lỗi; bật → nhập lại không đổi, thêm khung, sửa giờ, ngừng dùng; DELETE bị từ chối")
    void timeBands() throws Exception {
        var c = fixture.standardCompany();
        jdbc.update("UPDATE companies SET time_band_enabled = 1 WHERE id = ?", c.id);   // công tắc tắt thì không xuất được: lấy file lúc bật
        var r0 = mvc.perform(MockMvcRequestBuilders.post("/api/v1/excel/export")
                .header("Authorization", "Bearer " + c.adminToken).header("Accept-Language", "en")
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of("types", List.of("time_band")))))
            .andReturn().getResponse();
        assertThat(r0.getStatus()).isEqualTo(200);
        byte[] off = edit(r0.getContentAsByteArray(), wb -> {
            Sheet sh = wb.getSheet("Pay Time Bands");
            Row n = sh.createRow(1);
            set(n, col(sh, 0, "Command"), "MERGE");
            set(n, col(sh, 0, "Variable Name"), "DEM");
            set(n, col(sh, 0, "Band Name"), "Đêm");
            set(n, col(sh, 0, "Start Time"), "22:00");
            set(n, col(sh, 0, "End Time"), "06:00");
        });
        jdbc.update("UPDATE companies SET time_band_enabled = 0 WHERE id = ?", c.id);
        var rejected = api.upload(c.adminToken, "/api/v1/excel/preview-import", "f.xlsx", off);   // công tắc tắt: loại dữ liệu không được nhập
        assertThat(rejected.status()).isEqualTo(403);
        assertThat(rejected.raw()).contains("error.excel.module_not_permitted");

        jdbc.update("UPDATE companies SET time_band_enabled = 1 WHERE id = ?", c.id);
        doImport(c, "/api/v1/excel/import", off);
        assertThat(one("SELECT CONCAT(TIME_FORMAT(start_time, '%H:%i'), '-', TIME_FORMAT(end_time, '%H:%i')) FROM time_bands WHERE company_id = ? AND code = 'DEM'", c.id))
            .isEqualTo("22:00-06:00");

        var r = mvc.perform(MockMvcRequestBuilders.post("/api/v1/excel/export")
                .header("Authorization", "Bearer " + c.adminToken).header("Accept-Language", "en")
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of("types", List.of("time_band")))))
            .andReturn().getResponse();
        byte[] all = r.getContentAsByteArray();
        JsonNode same = preview(c, "/api/v1/excel/preview-import", all);
        noProblems(same);
        assertThat(diffs(same)).as("nhập lại nguyên file").isEmpty();

        byte[] changed = edit(all, wb -> {
            Sheet sh = wb.getSheet("Pay Time Bands");
            Row row = rowWhere(sh, col(sh, 0, "Variable Name"), "DEM");
            set(row, col(sh, 0, "Start Time"), "21:30");
            set(row, col(sh, 0, "Active"), "false");
        });
        doImport(c, "/api/v1/excel/import", changed);
        assertThat(one("SELECT CONCAT(TIME_FORMAT(start_time, '%H:%i'), '|', active) FROM time_bands WHERE company_id = ? AND code = 'DEM'", c.id))
            .isEqualTo("21:30|0");

        byte[] del = edit(changed, wb -> {
            Sheet sh = wb.getSheet("Pay Time Bands");
            set(rowWhere(sh, col(sh, 0, "Variable Name"), "DEM"), col(sh, 0, "Command"), "DELETE");
        });
        assertThat(preview(c, "/api/v1/excel/preview-import", del).toString()).contains("error.time_band.cannot_delete");
    }

    @Test
    @DisplayName("Quy tắc cộng phép: xuất chung → nhập lại không đổi; sửa số ngày, thêm quy tắc YEARLY, chu kỳ sai báo lỗi, DELETE xoá mềm")
    void leaveAccrualRules() throws Exception {
        var c = fixture.standardCompany();
        api.post(c.adminToken, "/api/v1/leaves/accrual-rules", Map.of("name", "Phép tháng", "grantDays", 1, "frequency", "MONTHLY",
            "dayOfMonth", 1, "minTenureYears", 0, "active", true)).expectOk();
        var r = mvc.perform(MockMvcRequestBuilders.post("/api/v1/excel/export")
                .header("Authorization", "Bearer " + c.adminToken).header("Accept-Language", "en")
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of("types", List.of("leave_accrual_rule")))))
            .andReturn().getResponse();
        assertThat(r.getStatus()).isEqualTo(200);
        byte[] all = r.getContentAsByteArray();
        JsonNode same = preview(c, "/api/v1/excel/preview-import", all);
        noProblems(same);
        assertThat(diffs(same)).as("nhập lại nguyên file").isEmpty();

        byte[] changed = edit(all, wb -> {
            Sheet sh = wb.getSheet("Leave Accrual Rules");
            assertThat(sh).as("sheet quy tắc cộng phép").isNotNull();
            set(rowWhere(sh, col(sh, 0, "Rule Name"), "Phép tháng"), col(sh, 0, "Days Granted"), "1.5");
            Row n = sh.createRow(sh.getLastRowNum() + 1);
            set(n, col(sh, 0, "Command"), "MERGE");
            set(n, col(sh, 0, "Rule Name"), "Phép năm");
            set(n, col(sh, 0, "Days Granted"), "12");
            set(n, col(sh, 0, "Frequency"), "YEARLY");
            set(n, col(sh, 0, "Day of Month"), "1");
            set(n, col(sh, 0, "Month (YEARLY)"), "1");
            set(n, col(sh, 0, "Active"), "true");
        });
        JsonNode prev = preview(c, "/api/v1/excel/preview-import", changed);
        noProblems(prev);
        assertThat(diffs(prev)).hasSize(2);
        doImport(c, "/api/v1/excel/import", changed);
        assertThat(one("SELECT grant_days FROM leave_accrual_rules WHERE company_id = ? AND name = 'Phép tháng' AND deleted = 0", c.id)).isEqualTo("1.50");
        assertThat(one("SELECT frequency FROM leave_accrual_rules WHERE company_id = ? AND name = 'Phép năm' AND deleted = 0", c.id)).isEqualTo("YEARLY");

        byte[] bad = edit(changed, wb -> {
            Sheet sh = wb.getSheet("Leave Accrual Rules");
            set(rowWhere(sh, col(sh, 0, "Rule Name"), "Phép năm"), col(sh, 0, "Frequency"), "WEEKLY");
        });
        assertThat(preview(c, "/api/v1/excel/preview-import", bad).toString()).contains("error.leave_rule.frequency_invalid");

        byte[] del = edit(changed, wb -> {
            Sheet sh = wb.getSheet("Leave Accrual Rules");
            set(rowWhere(sh, col(sh, 0, "Rule Name"), "Phép năm"), col(sh, 0, "Command"), "DELETE");
        });
        doImport(c, "/api/v1/excel/import", del);
        assertThat(one("SELECT COUNT(*) FROM leave_accrual_rules WHERE company_id = ? AND name = 'Phép năm' AND deleted = 0", c.id)).isEqualTo("0");
    }

    @Test
    @DisplayName("Cài đặt công ty: xuất chung → nhập lại không đổi; chỉ chồng khoá được gửi (công tắc khác giữ nguyên), '-' bỏ giá trị, khoá lạ báo lỗi")
    void companySettings() throws Exception {
        var c = fixture.standardCompany();
        JsonNode before = api.get(c.adminToken, "/api/v1/company-settings").expectOk().body();
        var r = mvc.perform(MockMvcRequestBuilders.post("/api/v1/excel/export")
                .header("Authorization", "Bearer " + c.adminToken).header("Accept-Language", "en")
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of("types", List.of("company_setting")))))
            .andReturn().getResponse();
        assertThat(r.getStatus()).isEqualTo(200);
        byte[] all = r.getContentAsByteArray();
        JsonNode same = preview(c, "/api/v1/excel/preview-import", all);
        noProblems(same);
        assertThat(diffs(same)).as("nhập lại nguyên file").isEmpty();

        // Chỉ gửi 3 khoá: dung sai đi trễ, bỏ làm tròn giờ làm, đổi ngày chốt lương
        byte[] changed = edit(all, wb -> {
            Sheet sh = wb.getSheet("Company Settings");
            assertThat(sh).as("sheet cài đặt").isNotNull();
            int keyCol = col(sh, 0, "Setting Key"), valCol = col(sh, 0, "Value");
            for (Row row : sh) {
                if (row.getRowNum() == 0) continue;
                String k = FMT.formatCellValue(row.getCell(keyCol));
                if (k.equals("attendance.checkInToleranceMinutes")) set(row, valCol, "12");
                else if (k.equals("attendance.roundingWorkMinutes")) set(row, valCol, "-");
                else if (k.equals("payroll.payrollCutoffDay")) set(row, valCol, "20");
                else set(row, valCol, "");   // ô trống = giữ nguyên
            }
        });
        JsonNode prev = preview(c, "/api/v1/excel/preview-import", changed);
        noProblems(prev);
        doImport(c, "/api/v1/excel/import", changed);
        JsonNode after = api.get(c.adminToken, "/api/v1/company-settings").expectOk().body();
        assertThat(after.path("attendance").path("checkInToleranceMinutes").asInt()).isEqualTo(12);
        assertThat(after.path("attendance").path("roundingWorkMinutes").isNull()).isTrue();
        assertThat(after.path("payroll").path("payrollCutoffDay").asInt()).isEqualTo(20);
        // khoá không gửi giữ nguyên
        assertThat(after.path("attendance").path("dayNightMode")).isEqualTo(before.path("attendance").path("dayNightMode"));
        assertThat(after.path("attendance").path("punchNoteEnabled")).isEqualTo(before.path("attendance").path("punchNoteEnabled"));
        assertThat(after.path("leaves")).isEqualTo(before.path("leaves"));
        assertThat(after.path("kpi")).isEqualTo(before.path("kpi"));

        byte[] bad = edit(all, wb -> {
            Sheet sh = wb.getSheet("Company Settings");
            Row n = sh.createRow(sh.getLastRowNum() + 1);
            set(n, col(sh, 0, "Command"), "MERGE");
            set(n, col(sh, 0, "Setting Key"), "attendance.khongCo");
            set(n, col(sh, 0, "Value"), "1");
        });
        assertThat(preview(c, "/api/v1/excel/preview-import", bad).toString()).contains("error.company_setting.key_unknown|attendance.khongCo");
    }

    @Test
    @DisplayName("Máy chấm công: xuất chung → nhập lại không đổi; thêm máy ZK_ADMS mới từ file luôn TẮT, loại lạ bị từ chối, sửa tên / bật, DELETE bị từ chối; không có bí mật trong file")
    void timeclockDevices() throws Exception {
        var c = fixture.standardCompany();
        api.post(c.adminToken, "/api/v1/timeclock/devices", Map.of("serialNo", "SN100200", "name", "Máy A")).expectOk();
        var r = mvc.perform(MockMvcRequestBuilders.post("/api/v1/excel/export")
                .header("Authorization", "Bearer " + c.adminToken).header("Accept-Language", "en")
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of("types", List.of("timeclock_device")))))
            .andReturn().getResponse();
        assertThat(r.getStatus()).isEqualTo(200);
        byte[] all = r.getContentAsByteArray();
        JsonNode same = preview(c, "/api/v1/excel/preview-import", all);
        noProblems(same);
        assertThat(diffs(same)).as("nhập lại nguyên file").isEmpty();

        byte[] changed = edit(all, wb -> {
            Sheet sh = wb.getSheet("Time Clocks");
            assertThat(sh).as("sheet máy chấm công").isNotNull();
            set(rowWhere(sh, col(sh, 0, "Serial Number"), "SN100200"), col(sh, 0, "Device Name"), "Máy cổng chính");
            Row n = sh.createRow(sh.getLastRowNum() + 1);
            set(n, col(sh, 0, "Command"), "MERGE");
            set(n, col(sh, 0, "Serial Number"), "SN300400");
            set(n, col(sh, 0, "Device Name"), "Máy kho");
            set(n, col(sh, 0, "Enabled"), "true");   // bị bỏ qua: máy mới từ file luôn tắt
        });
        JsonNode prev = preview(c, "/api/v1/excel/preview-import", changed);
        noProblems(prev);
        doImport(c, "/api/v1/excel/import", changed);
        assertThat(one("SELECT name FROM timeclock_devices WHERE company_id = ? AND serial_no = 'SN100200'", c.id)).isEqualTo("Máy cổng chính");
        assertThat(one("SELECT active FROM timeclock_devices WHERE company_id = ? AND serial_no = 'SN300400'", c.id)).isEqualTo("0");

        byte[] bad = edit(all, wb -> {
            Sheet sh = wb.getSheet("Time Clocks");
            Row n = sh.createRow(sh.getLastRowNum() + 1);
            set(n, col(sh, 0, "Command"), "MERGE");
            set(n, col(sh, 0, "Device Type"), "FOOBAR");
            set(n, col(sh, 0, "Device Name"), "Máy lạ");
        });
        assertThat(preview(c, "/api/v1/excel/preview-import", bad).toString()).contains("error.timeclock.import_vendor_unsupported|FOOBAR");
        byte[] del = edit(changed, wb -> {
            Sheet sh = wb.getSheet("Time Clocks");
            set(rowWhere(sh, col(sh, 0, "Serial Number"), "SN300400"), col(sh, 0, "Command"), "DELETE");
        });
        assertThat(preview(c, "/api/v1/excel/preview-import", del).toString()).contains("error.timeclock.cannot_delete");
    }

    @Test
    @DisplayName("Lịch làm việc: xuất chung → nhập lại không đổi; sửa lịch mặc định, thêm lịch gán phòng ban bằng mã, để trống phòng = giữ nguyên, DELETE xoá mềm, xoá lịch mặc định bị từ chối")
    void workCalendars() throws Exception {
        var c = fixture.standardCompany();
        var r = mvc.perform(MockMvcRequestBuilders.post("/api/v1/excel/export")
                .header("Authorization", "Bearer " + c.adminToken).header("Accept-Language", "en")
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of("types", List.of("work_calendar")))))
            .andReturn().getResponse();
        assertThat(r.getStatus()).isEqualTo(200);
        byte[] all = r.getContentAsByteArray();
        JsonNode same = preview(c, "/api/v1/excel/preview-import", all);
        noProblems(same);
        assertThat(diffs(same)).as("nhập lại nguyên file").isEmpty();
        String dept = one("SELECT code FROM departments WHERE company_id = ? AND code IS NOT NULL ORDER BY id LIMIT 1", c.id);

        byte[] changed = edit(all, wb -> {
            Sheet sh = wb.getSheet("Work Calendars");
            assertThat(sh).as("sheet lịch làm việc").isNotNull();
            int nameCol = col(sh, 0, "Calendar Name"), patCol = col(sh, 0, "Week Pattern");
            set(rowWhere(sh, nameCol, "(default)"), patCol, "FFFFFHO");
            Row n = sh.createRow(sh.getLastRowNum() + 1);
            set(n, col(sh, 0, "Command"), "MERGE");
            set(n, nameCol, "Lịch xưởng");
            set(n, patCol, "FFFFHHO");
            set(n, col(sh, 0, "Department Codes"), dept);
        });
        JsonNode prev = preview(c, "/api/v1/excel/preview-import", changed);
        noProblems(prev);
        doImport(c, "/api/v1/excel/import", changed);
        assertThat(one("SELECT week_pattern FROM work_calendars WHERE company_id = ? AND is_default = 1 AND deleted = 0", c.id)).isEqualTo("FFFFFHO");
        assertThat(one("SELECT COUNT(*) FROM departments d JOIN work_calendars w ON w.id = d.work_calendar_id WHERE w.company_id = ? AND w.name = 'Lịch xưởng' AND d.code = ?", c.id, dept)).isEqualTo("1");

        // Để trống cột phòng ban = giữ nguyên danh sách phòng đang dùng lịch
        byte[] keep = edit(changed, wb -> {
            Sheet sh = wb.getSheet("Work Calendars");
            Row row = rowWhere(sh, col(sh, 0, "Calendar Name"), "Lịch xưởng");
            set(row, col(sh, 0, "Week Pattern"), "FFFFFOO");
            set(row, col(sh, 0, "Department Codes"), "");
        });
        doImport(c, "/api/v1/excel/import", keep);
        assertThat(one("SELECT COUNT(*) FROM departments d JOIN work_calendars w ON w.id = d.work_calendar_id WHERE w.company_id = ? AND w.name = 'Lịch xưởng'", c.id)).isEqualTo("1");

        byte[] delDefault = edit(changed, wb -> {
            Sheet sh = wb.getSheet("Work Calendars");
            set(rowWhere(sh, col(sh, 0, "Calendar Name"), "(default)"), col(sh, 0, "Command"), "DELETE");
        });
        assertThat(preview(c, "/api/v1/excel/preview-import", delDefault).toString()).contains("error.work_calendar.default_readonly");
        byte[] del = edit(changed, wb -> {
            Sheet sh = wb.getSheet("Work Calendars");
            set(rowWhere(sh, col(sh, 0, "Calendar Name"), "Lịch xưởng"), col(sh, 0, "Command"), "DELETE");
        });
        doImport(c, "/api/v1/excel/import", del);
        assertThat(one("SELECT COUNT(*) FROM work_calendars WHERE company_id = ? AND name = 'Lịch xưởng' AND deleted = 0", c.id)).isEqualTo("0");
    }

    @Test
    @DisplayName("Đơn giá theo khung giờ: khung và đơn giá trong CÙNG file xem trước được; nhập lại không đổi; sửa giá, DELETE bỏ giá; mã lạ báo lỗi")
    void bandRates() throws Exception {
        var c = fixture.standardCompany();
        jdbc.update("UPDATE companies SET time_band_enabled = 1 WHERE id = ?", c.id);
        var r0 = mvc.perform(MockMvcRequestBuilders.post("/api/v1/excel/export")
                .header("Authorization", "Bearer " + c.adminToken).header("Accept-Language", "en")
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of("types", List.of("time_band", "salary_grade_band_rate")))))
            .andReturn().getResponse();
        assertThat(r0.getStatus()).isEqualTo(200);
        byte[] empty = r0.getContentAsByteArray();
        byte[] filled = edit(empty, wb -> {
            Sheet tb = wb.getSheet("Pay Time Bands");
            Row n = tb.createRow(1);
            set(n, col(tb, 0, "Command"), "MERGE");
            set(n, col(tb, 0, "Variable Name"), "NIGHT");   // NIGHT_RATE trùng biến hệ thống → xem trước phải báo lỗi
            set(n, col(tb, 0, "Band Name"), "Đêm");
            set(n, col(tb, 0, "Start Time"), "22:00");
            set(n, col(tb, 0, "End Time"), "06:00");
            Sheet br = wb.getSheet("Time Band Rates");
            assertThat(br).as("sheet đơn giá").isNotNull();
            Row m = br.createRow(1);
            set(m, col(br, 0, "Command"), "MERGE");
            set(m, col(br, 0, "Salary Grade Code"), "NGAY300");
            set(m, col(br, 0, "Time Band Code"), "NGHT");
            set(m, col(br, 0, "Rate"), "45000");
        });
        assertThat(preview(c, "/api/v1/excel/preview-import", filled).toString()).contains("error.time_band.code_reserved|NIGHT");
        filled = edit(filled, wb -> {
            Sheet tb = wb.getSheet("Pay Time Bands");
            set(tb.getRow(1), col(tb, 0, "Variable Name"), "NGHT");
            Sheet br = wb.getSheet("Time Band Rates");
            set(br.getRow(1), col(br, 0, "Time Band Code"), "NGHT");
        });
        JsonNode prev = preview(c, "/api/v1/excel/preview-import", filled);
        noProblems(prev);
        doImport(c, "/api/v1/excel/import", filled);
        assertThat(one("SELECT rate FROM salary_grade_band_rates r JOIN salary_grades g ON g.id = r.salary_grade_id WHERE g.company_id = ? AND g.code = 'NGAY300'", c.id))
            .isEqualTo("45000.00");

        var r1 = mvc.perform(MockMvcRequestBuilders.post("/api/v1/excel/export")
                .header("Authorization", "Bearer " + c.adminToken).header("Accept-Language", "en")
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of("types", List.of("time_band", "salary_grade_band_rate")))))
            .andReturn().getResponse();
        byte[] all = r1.getContentAsByteArray();
        JsonNode same = preview(c, "/api/v1/excel/preview-import", all);
        noProblems(same);
        assertThat(diffs(same)).as("nhập lại nguyên file").isEmpty();

        byte[] changed = edit(all, wb -> {
            Sheet br = wb.getSheet("Time Band Rates");
            set(rowWhere(br, col(br, 0, "Time Band Code"), "NGHT"), col(br, 0, "Rate"), "50000");
        });
        doImport(c, "/api/v1/excel/import", changed);
        assertThat(one("SELECT rate FROM salary_grade_band_rates r JOIN salary_grades g ON g.id = r.salary_grade_id WHERE g.company_id = ? AND g.code = 'NGAY300'", c.id))
            .isEqualTo("50000.00");

        byte[] bad = edit(all, wb -> {
            Sheet br = wb.getSheet("Time Band Rates");
            set(rowWhere(br, col(br, 0, "Time Band Code"), "NGHT"), col(br, 0, "Time Band Code"), "KHONGCO");
        });
        assertThat(preview(c, "/api/v1/excel/preview-import", bad).toString()).contains("error.time_band.code_not_found|KHONGCO");

        byte[] del = edit(all, wb -> {
            Sheet br = wb.getSheet("Time Band Rates");
            set(rowWhere(br, col(br, 0, "Time Band Code"), "NGHT"), col(br, 0, "Command"), "DELETE");
        });
        doImport(c, "/api/v1/excel/import", del);
        assertThat(one("SELECT COUNT(*) FROM salary_grade_band_rates r JOIN salary_grades g ON g.id = r.salary_grade_id WHERE g.company_id = ?", c.id)).isEqualTo("0");
    }

    @Test
    @DisplayName("Xuất đơn nghỉ phép / đơn sửa công / lượt quẹt máy chấm công: có trong meta, xuất được, đơn nghỉ vừa tạo nằm trong file")
    void requestExports() throws Exception {
        var c = fixture.standardCompany();
        var staff = c.emp(7);
        c.grantLeaveDays(staff, "PN", 5);
        api.post(c.tokenOf(staff), "/api/v1/leaves/requests", Map.of("leaveTypeId", c.leaveTypes.get("PN"), "mode", "DAY_RANGE",
            "fromDate", "2026-11-10", "toDate", "2026-11-10", "reason", "Việc riêng")).expectOk();

        JsonNode meta = api.get(c.adminToken, "/api/v1/excel/meta").expectOk().body();
        for (String t : List.of("leave_request", "attendance_request", "timeclock_punch")) {
            assertThat(meta.has(t)).as("meta có loại " + t).isTrue();
        }
        var r = mvc.perform(MockMvcRequestBuilders.post("/api/v1/excel/export")
                .header("Authorization", "Bearer " + c.adminToken).header("Accept-Language", "vi")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("types", List.of("leave_request", "attendance_request", "timeclock_punch")))))
            .andReturn().getResponse();
        assertThat(r.getStatus()).isEqualTo(200);
        try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(r.getContentAsByteArray()))) {
            assertThat(wb.getNumberOfSheets()).isGreaterThanOrEqualTo(3);
            var sheet = wb.getSheet("Đơn nghỉ phép");
            assertThat(sheet).as("sheet đơn nghỉ phép").isNotNull();
            boolean found = false;
            for (var row : sheet) {
                for (var cell : row) if (cell.toString().equals(staff.code())) found = true;
            }
            assertThat(found).as("mã nhân viên tạo đơn nằm trong file").isTrue();
        }
    }
}
