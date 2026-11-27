package com.bosskin.it.customtable;

import com.bosskin.support.IntegrationTest;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Xuất / nhập Excel của bảng dữ liệu tuỳ biến: xuất đủ cột, nhập lại nguyên file = không đổi, thêm / sửa, dòng lỗi chặn cả file. */
class CustomTableExcelTest extends IntegrationTest {

    private static Map<String, Object> col(String label, String type, boolean required, List<String> options, Integer decimals) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("label", label);
        m.put("type", type);
        m.put("required", required);
        if (options != null) m.put("options", options);
        if (decimals != null) m.put("decimals", decimals);
        return m;
    }

    private static Map<String, Object> table() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("code", "CONG_KT");
        body.put("name", "Công kỹ thuật");
        body.put("icon", "table");
        body.put("showInMenu", false);
        body.put("selfEntry", "NONE");
        body.put("columns", List.of(
            col("Nhân viên", "EMPLOYEE", true, null, null),
            col("Ngày làm", "DATE", true, null, null),
            col("Đi xe (km)", "NUMBER", false, null, 2),
            col("Loại", "SELECT", false, List.of("Bảo hành", "Lắp đặt"), null),
            col("Đạt", "BOOL", false, null, null),
            col("Ghi chú", "TEXT", false, null, null)));
        return body;
    }

    private static Map<String, Object> rec(Object emp, String date, Object km, String type, Object ok, String note) {
        Map<String, Object> v = new LinkedHashMap<>();
        v.put("c1", emp); v.put("c2", date); v.put("c3", km); v.put("c4", type); v.put("c5", ok); v.put("c6", note);
        return Map.of("values", v);
    }

    private static Workbook open(byte[] xlsx) throws IOException { return new XSSFWorkbook(new ByteArrayInputStream(xlsx)); }

    private static byte[] save(Workbook wb) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        wb.write(out);
        wb.close();
        return out.toByteArray();
    }

    private static void setText(Row row, int col, String v) { row.createCell(col).setCellValue(v); }

    @Test
    @DisplayName("Xuất đủ cột + cột tên tham khảo; nhập lại nguyên file = không đổi; thêm + sửa; dòng lỗi chặn cả file; không nhập một phần")
    void export_roundTrip_edit_errors() throws IOException {
        var c = fixture.standardCompany();
        String t = c.adminToken;
        api.post(t, "/api/v1/custom-tables", table()).expectOk();
        long e1 = c.emp(3).id(), e2 = c.emp(4).id();
        String u = "/api/v1/custom-tables/CONG_KT";
        api.post(t, u + "/records", rec(e1, "2026-11-02", 12.5, "Bảo hành", true, "Quận 1")).expectOk();
        api.post(t, u + "/records", rec(e2, "2026-11-03", 7, "Lắp đặt", false, "")).expectOk();

        byte[] file = api.download(t, u + "/export", "vi");
        try (Workbook wb = open(file)) {
            Sheet sh = wb.getSheetAt(0);
            Row h = sh.getRow(0);
            assertThat(h.getCell(0).getStringCellValue()).isEqualTo("ID");
            assertThat(h.getCell(1).getStringCellValue()).isEqualTo("Nhân viên");
            assertThat(h.getCell(2).getStringCellValue()).isEqualTo("Nhân viên (tên)");
            assertThat(h.getLastCellNum()).as("ID + 6 cột + 1 cột tên").isEqualTo((short) 8);
            assertThat(sh.getLastRowNum()).isEqualTo(2);
            Row first = sh.getRow(1); // mới nhất trước: 03/11
            assertThat(first.getCell(1).getStringCellValue()).isEqualTo(c.emp(4).code());
            assertThat(first.getCell(6).getStringCellValue()).isEqualTo("Không");
        }

        // nhập lại nguyên file vừa xuất: không đổi ở cả xem trước lẫn nhập thật
        JsonNode same = api.upload(t, u + "/preview-import", "cong.xlsx", file).expectOk().body();
        assertThat(same).hasSize(2);
        same.forEach(d -> {
            assertThat(d.path("action").asString()).isEqualTo("NO_CHANGE");
            assertThat(d.path("warnings")).isEmpty();
        });
        JsonNode done = api.upload(t, u + "/import", "cong.xlsx", file).expectOk().body();
        assertThat(done.path("NO_CHANGE").asInt()).isEqualTo(2);
        assertThat(done.path("CREATE").asInt()).isZero();

        // sửa km dòng 1, thêm dòng mới (ID trống)
        byte[] edited;
        try (Workbook wb = open(file)) {
            Sheet sh = wb.getSheetAt(0);
            sh.getRow(2).getCell(4).setCellValue(99.0);   // dòng 02/11: km
            Row add = sh.createRow(3);
            setText(add, 1, c.emp(5).code());
            setText(add, 3, "15/11/2026");
            add.createCell(4).setCellValue(3.0);
            setText(add, 5, "Lắp đặt");
            setText(add, 6, "Có");
            edited = save(wb);
        }
        JsonNode prev = api.upload(t, u + "/preview-import", "cong.xlsx", edited).expectOk().body();
        assertThat(prev.toString()).contains("\"UPDATE\"").contains("\"CREATE\"");
        assertThat(api.get(t, u + "/records").expectOk().body().path("total").asLong()).as("xem trước không ghi").isEqualTo(2);
        api.upload(t, u + "/import", "cong.xlsx", edited).expectOk();
        JsonNode all = api.get(t, u + "/records").expectOk().body();
        assertThat(all.path("total").asLong()).isEqualTo(3);
        assertThat(all.toString()).contains("99");

        // một dòng lỗi (lựa chọn lạ) → xem trước báo lỗi dòng đó; nhập thật bị chặn, không ghi dòng hợp lệ
        byte[] bad;
        try (Workbook wb = open(edited)) {
            Sheet sh = wb.getSheetAt(0);
            Row a = sh.createRow(4);
            setText(a, 1, c.emp(6).code()); setText(a, 3, "16/11/2026"); setText(a, 5, "Lắp đặt");
            Row b = sh.createRow(5);
            setText(b, 1, c.emp(6).code()); setText(b, 3, "17/11/2026"); setText(b, 5, "Không có trong danh sách");
            bad = save(wb);
        }
        JsonNode pv = api.upload(t, u + "/preview-import", "cong.xlsx", bad).expectOk().body();
        long withWarn = 0;
        for (JsonNode d : pv) if (d.path("warnings").size() > 0) withWarn++;
        assertThat(withWarn).isEqualTo(1);
        assertThat(pv.toString()).contains("error.customtable.invalid_option|Loại");
        assertThat(api.upload(t, u + "/import", "cong.xlsx", bad).status()).isEqualTo(400);
        assertThat(api.get(t, u + "/records").expectOk().body().path("total").asLong()).as("không nhập một phần").isEqualTo(3);

        // file mẫu: sheet dữ liệu chỉ có tiêu đề + sheet hướng dẫn
        try (Workbook wb = open(api.download(t, u + "/template", "vi"))) {
            assertThat(wb.getNumberOfSheets()).isEqualTo(2);
            assertThat(wb.getSheetAt(0).getLastRowNum()).isZero();
            assertThat(wb.getSheetAt(0).getRow(0).getLastCellNum()).isEqualTo((short) 7);
        }
    }

    @Test
    @DisplayName("Không đủ quyền: người không được nhập dòng bị 403 ở nhập / mẫu; file sai định dạng 400")
    void permissions_and_bad_file() throws IOException {
        var c = fixture.standardCompany();
        api.post(c.adminToken, "/api/v1/custom-tables", table()).expectOk();
        String u = "/api/v1/custom-tables/CONG_KT";
        String low = c.tokenOf(c.emp(3));
        assertThat(api.get(low, u + "/template").status()).isIn(403, 404);
        assertThat(api.upload(low, u + "/import", "a.xlsx", new byte[]{1, 2, 3}).status()).isIn(403, 404);
        assertThat(api.upload(c.adminToken, u + "/preview-import", "a.xlsx", new byte[]{1, 2, 3}).status()).isEqualTo(400);
    }

    @Test
    @DisplayName("Nhập hàng loạt JSON: thêm + sửa trong một lần; một dòng lỗi thì không dòng nào được ghi; quá 500 dòng bị từ chối")
    void bulk_json_allOrNothing() {
        var c = fixture.standardCompany();
        String t = c.adminToken;
        api.post(t, "/api/v1/custom-tables", table()).expectOk();
        String u = "/api/v1/custom-tables/CONG_KT";
        long e1 = c.emp(3).id(), e2 = c.emp(4).id();
        Long first = api.post(t, u + "/records", rec(e1, "2026-11-02", 1, "Bảo hành", true, "a")).expectOk().body().path("id").asLong();

        Map<String, Object> upd = new LinkedHashMap<>();
        upd.put("id", first);
        upd.put("values", Map.of("c3", 50));
        Map<String, Object> add = Map.of("values", Map.of("c1", e2, "c2", "2026-11-05", "c3", 7, "c4", "Lắp đặt"));
        JsonNode ok = api.post(t, u + "/records/bulk", Map.of("rows", List.of(upd, add))).expectOk().body();
        assertThat(ok.path("created").asInt()).isEqualTo(1);
        assertThat(ok.path("updated").asInt()).isEqualTo(1);
        JsonNode all = api.get(t, u + "/records").expectOk().body();
        assertThat(all.path("total").asLong()).isEqualTo(2);
        assertThat(all.toString()).contains("50");

        Map<String, Object> bad = Map.of("values", Map.of("c1", e2, "c2", "2026-11-06", "c4", "Không có"));
        var res = api.post(t, u + "/records/bulk", Map.of("rows", List.of(add, bad)));
        assertThat(res.status()).isEqualTo(400);
        assertThat(res.body().toString()).contains("error.customtable.bulk_row|2|");
        assertThat(api.get(t, u + "/records").expectOk().body().path("total").asLong()).as("không ghi một phần").isEqualTo(2);

        assertThat(api.post(t, u + "/records/bulk", Map.of("rows", List.of())).status()).isEqualTo(400);
        List<Object> many = new java.util.ArrayList<>();
        for (int i = 0; i < 501; i++) many.add(add);
        assertThat(api.post(t, u + "/records/bulk", Map.of("rows", many)).status()).isEqualTo(400);
    }
}
