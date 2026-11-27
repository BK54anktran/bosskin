package com.bosskin.it.customtable;

import com.bosskin.support.IntegrationTest;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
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

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;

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

    private static final String TYPE = "custom_table:CONG_KT";

    private byte[] export(String token, String lang) throws Exception {
        var r = mvc.perform(MockMvcRequestBuilders.post("/api/v1/excel/export")
                .header("Authorization", "Bearer " + token).header("Accept-Language", lang)
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of("types", List.of(TYPE)))))
            .andReturn().getResponse();
        assertThat(r.getStatus()).as(r.getContentAsString()).isEqualTo(200);
        return r.getContentAsByteArray();
    }

    private static List<JsonNode> diffs(JsonNode body) {
        List<JsonNode> out = new java.util.ArrayList<>();
        body.properties().forEach(e -> e.getValue().forEach(out::add));
        return out;
    }

    @Test
    @DisplayName("Excel chung: loại custom_table:<mã> xuất đủ cột, nhập lại nguyên file = không đổi, thêm + sửa, dòng lỗi không ghi, có trong lịch sử")
    void universalExcel_export_roundTrip_edit_errors() throws Exception {
        var c = fixture.standardCompany();
        String t = c.adminToken;
        api.post(t, "/api/v1/custom-tables", table()).expectOk();
        long e1 = c.emp(3).id(), e2 = c.emp(4).id();
        String u = "/api/v1/custom-tables/CONG_KT";
        api.post(t, u + "/records", rec(e1, "2026-11-02", 12.5, "Bảo hành", true, "Quận 1")).expectOk();
        api.post(t, u + "/records", rec(e2, "2026-11-03", 7, "Lắp đặt", false, "")).expectOk();

        // loại động hiện trong meta của công ty này, không hiện ở công ty khác
        assertThat(api.get(t, "/api/v1/excel/meta").expectOk().body().has(TYPE)).isTrue();
        assertThat(api.get(fixture.standardCompany().adminToken, "/api/v1/excel/meta").expectOk().body().has(TYPE)).isFalse();

        byte[] file = export(t, "vi");
        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(file))) {
            Sheet sh = wb.getSheet("Công kỹ thuật");
            assertThat(sh).as("tên sheet = tên bảng").isNotNull();
            List<String> heads = new java.util.ArrayList<>();
            sh.getRow(0).forEach(cell -> heads.add(cell.getStringCellValue()));
            assertThat(heads).contains("ID", "Nhân viên", "Nhân viên (tên)", "Ngày làm", "Đi xe (km)", "Loại", "Đạt", "Ghi chú");
            // mọi cột (kể cả cột tên chỉ đọc và cột số) có kiểu mặc định có viền: vùng ô trống / hàng gõ thêm cùng viền, không cột nào trống trơn
            for (String h : List.of("Nhân viên", "Nhân viên (tên)", "Ngày làm", "Đi xe (km)", "Ghi chú")) {
                CellStyle cs = sh.getColumnStyle(heads.indexOf(h));
                assertThat(cs).as("kiểu mặc định của cột " + h).isNotNull();
                assertThat(cs.getBorderBottom()).as("viền dưới cột " + h).isEqualTo(BorderStyle.HAIR);
                assertThat(cs.getBorderRight()).as("viền phải cột " + h).isEqualTo(BorderStyle.HAIR);
            }
            assertThat(sh.getLastRowNum()).isEqualTo(2);
        }

        // nhập lại nguyên file vừa xuất: không có dòng đổi ở cả xem trước lẫn nhập thật
        JsonNode same = api.upload(t, "/api/v1/excel/preview-import", "cong.xlsx", file).expectOk().body();
        assertThat(diffs(same)).as("nhập lại nguyên file").isEmpty();
        assertThat(api.upload(t, "/api/v1/excel/import", "cong.xlsx", file).status()).isEqualTo(200);
        assertThat(api.get(t, u + "/records").expectOk().body().path("total").asLong()).isEqualTo(2);

        // sửa km của dòng 02/11 + thêm dòng mới (lệnh CREATE, ID trống) + một dòng lỗi (lựa chọn lạ)
        byte[] edited;
        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(file))) {
            Sheet sh = wb.getSheet("Công kỹ thuật");
            Map<String, Integer> col = new java.util.HashMap<>();
            sh.getRow(0).forEach(cell -> col.put(cell.getStringCellValue(), cell.getColumnIndex()));
            Row old = null;
            for (Row r : sh) if (r.getRowNum() > 0 && "Quận 1".equals(r.getCell(col.get("Ghi chú")).getStringCellValue())) old = r;
            old.getCell(col.get("Đi xe (km)")).setCellValue(99.0);
            Row add = sh.createRow(3);
            add.createCell(0).setCellValue("CREATE");
            add.createCell(col.get("Nhân viên")).setCellValue(c.emp(5).code());
            add.createCell(col.get("Ngày làm")).setCellValue("15/11/2026");
            add.createCell(col.get("Loại")).setCellValue("Lắp đặt");
            Row bad = sh.createRow(4);
            bad.createCell(0).setCellValue("CREATE");
            bad.createCell(col.get("Nhân viên")).setCellValue(c.emp(6).code());
            bad.createCell(col.get("Ngày làm")).setCellValue("16/11/2026");
            bad.createCell(col.get("Loại")).setCellValue("Không có trong danh sách");
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            wb.write(out);
            edited = out.toByteArray();
        }
        JsonNode prev = api.upload(t, "/api/v1/excel/preview-import", "cong.xlsx", edited).expectOk().body();
        String s = prev.toString();
        assertThat(s).contains("12.5 → 99").contains("CREATE").contains("error.customtable.invalid_option|Loại");
        assertThat(api.get(t, u + "/records").expectOk().body().path("total").asLong()).as("xem trước không ghi").isEqualTo(2);

        assertThat(api.upload(t, "/api/v1/excel/import", "cong.xlsx", edited).status()).isEqualTo(200);
        JsonNode all = api.get(t, u + "/records").expectOk().body();
        assertThat(all.path("total").asLong()).as("dòng hợp lệ được ghi, dòng lỗi thì không").isEqualTo(3);
        assertThat(all.toString()).contains("99");

        // lịch sử Excel ghi loại này
        assertThat(api.get(t, "/api/v1/excel/history").expectOk().body().toString()).contains(TYPE);

        // file mẫu có sheet của bảng
        var tpl = mvc.perform(MockMvcRequestBuilders.get("/api/v1/excel/template").param("types", TYPE)
                .header("Authorization", "Bearer " + t).header("Accept-Language", "vi")).andReturn().getResponse();
        assertThat(tpl.getStatus()).isEqualTo(200);
        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(tpl.getContentAsByteArray()))) {
            assertThat(wb.getSheet("Công kỹ thuật")).isNotNull();
        }
    }

    /** Số dòng dữ liệu của file xuất (bảng một tầng tiêu đề) khi xuất kèm bộ lọc. */
    private int exportedRows(String token, Map<String, String> filters) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("types", List.of(TYPE));
        if (!filters.isEmpty()) body.put("filters", Map.of(TYPE, filters));
        var r = mvc.perform(MockMvcRequestBuilders.post("/api/v1/excel/export")
                .header("Authorization", "Bearer " + token).header("Accept-Language", "vi")
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body)))
            .andReturn().getResponse();
        assertThat(r.getStatus()).as(r.getContentAsString()).isEqualTo(200);
        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(r.getContentAsByteArray()))) {
            return wb.getSheet("Công kỹ thuật").getLastRowNum();
        }
    }

    @Test
    @DisplayName("Xuất theo bộ lọc: ngày, nhân viên (mã), phòng ban (mã / id), từ khoá, bộ lọc cột; phòng ban không có thì 0 dòng; hộp xuất khai báo đủ bộ lọc + gợi ý nhân viên")
    void export_followsFilters() throws Exception {
        var c = fixture.standardCompany();
        String t = c.adminToken;
        api.post(t, "/api/v1/custom-tables", table()).expectOk();
        var e1 = c.emp(3); // Kế toán
        var e2 = c.emp(6); // Sản xuất (Fixture: 0–1 Ban giám đốc, 2–4 Kế toán, 5–9 Sản xuất)
        assertThat(e1.departmentId()).as("2 nhân viên khác phòng ban").isNotEqualTo(e2.departmentId());
        String u = "/api/v1/custom-tables/CONG_KT";
        api.post(t, u + "/records", rec(e1.id(), "2026-11-02", 1, "Bảo hành", true, "Quận 1")).expectOk();
        api.post(t, u + "/records", rec(e1.id(), "2026-11-10", 2, "Lắp đặt", true, "Quận 2")).expectOk();
        api.post(t, u + "/records", rec(e2.id(), "2026-11-03", 3, "Lắp đặt", false, "Bình Dương")).expectOk();

        assertThat(exportedRows(t, Map.of())).as("không lọc").isEqualTo(3);
        assertThat(exportedRows(t, Map.of("dateFrom", "2026-11-02", "dateTo", "2026-11-03"))).as("khoảng ngày").isEqualTo(2);
        assertThat(exportedRows(t, Map.of("search", e1.code()))).as("nhân viên chọn ở hộp xuất").isEqualTo(2);
        assertThat(exportedRows(t, Map.of("departmentIds", String.valueOf(e2.departmentId())))).as("phòng ban (id, từ màn bảng)").isEqualTo(1);
        assertThat(exportedRows(t, Map.of("keyword", "bình dương"))).as("từ khoá không phân biệt dấu / hoa thường").isEqualTo(1);
        assertThat(exportedRows(t, Map.of("col.c1", String.valueOf(e2.id())))).as("bộ lọc theo cột Nhân viên").isEqualTo(1);
        assertThat(exportedRows(t, Map.of("departmentCodes", "KHONG_CO"))).as("phòng ban không tồn tại = không có dòng").isZero();
        assertThat(exportedRows(t, Map.of("dateFrom", "2026-11-03", "dateTo", "2026-11-03", "search", e1.code()))).as("nhiều bộ lọc cùng lúc").isZero();

        // hộp xuất: bảng có cột Nhân viên + Ngày → có đủ ô tìm nhân viên, khoảng ngày, phòng ban; ô gợi ý trả nhân viên
        var filters = api.get(t, "/api/v1/excel/meta").expectOk().body().path(TYPE).path("filters").toString();
        assertThat(filters).contains("\"search\"").contains("DATE_RANGE").contains("departmentCodes");
        assertThat(api.get(t, "/api/v1/excel/search?module=" + TYPE + "&q=" + e1.code()).expectOk().body().toString()).contains(e1.code());
    }

    @Test
    @DisplayName("Bảng chỉ có cột Phòng ban (không có cột Nhân viên): liệt kê và lọc theo phòng ban trên màn + khi xuất không ra 0 dòng / không lỗi 500")
    void departmentOnlyTable_listAndExportFilterByDepartment() throws Exception {
        var c = fixture.standardCompany();
        String t = c.adminToken;
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("code", "CHI_PB");
        body.put("name", "Chỉ phòng ban");
        body.put("icon", "table");
        body.put("showInMenu", false);
        body.put("selfEntry", "NONE");
        body.put("columns", List.of(
            col("Ngày", "DATE", true, null, null),
            col("Bộ phận", "DEPARTMENT", true, null, null),
            col("Ghi chú", "TEXT", false, null, null)));
        api.post(t, "/api/v1/custom-tables", body).expectOk();
        long kt = c.emp(3).departmentId(), sx = c.emp(6).departmentId();
        String u = "/api/v1/custom-tables/CHI_PB";
        for (Object[] r : new Object[][]{{kt, "a1"}, {kt, "a2"}, {sx, "b1"}}) {
            Map<String, Object> v = new LinkedHashMap<>();
            v.put("c1", "2026-11-27"); v.put("c2", r[0]); v.put("c3", r[1]);
            api.post(t, u + "/records", Map.of("values", v)).expectOk();
        }
        String range = "from=2026-11-01&to=2026-11-30";
        assertThat(api.get(t, u + "/records?" + range).expectOk().body().path("total").asLong()).as("không lọc").isEqualTo(3);
        assertThat(api.get(t, u + "/records?" + range + "&departmentId=" + kt).expectOk().body().path("total").asLong()).as("lọc phòng ban Kế toán").isEqualTo(2);
        assertThat(api.get(t, u + "/records?" + range + "&departmentId=" + sx).expectOk().body().path("total").asLong()).as("lọc phòng ban Sản xuất").isEqualTo(1);

        for (var e : Map.of(String.valueOf(kt), 2, String.valueOf(sx), 1).entrySet()) {
            var r = mvc.perform(MockMvcRequestBuilders.post("/api/v1/excel/export")
                    .header("Authorization", "Bearer " + t).header("Accept-Language", "vi")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(json.writeValueAsString(Map.of("types", List.of("custom_table:CHI_PB"),
                        "filters", Map.of("custom_table:CHI_PB", Map.of("departmentIds", e.getKey()))))))
                .andReturn().getResponse();
            assertThat(r.getStatus()).as(r.getContentAsString()).isEqualTo(200);
            try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(r.getContentAsByteArray()))) {
                assertThat(wb.getSheet("Chỉ phòng ban").getLastRowNum()).as("xuất theo phòng ban " + e.getKey()).isEqualTo(e.getValue());
            }
        }
    }

    @Test
    @DisplayName("Quyền: không có CUSTOM_TABLE_VIEW / không được vào bảng thì không xuất / nhập được loại này")
    void universalExcel_permissions() throws Exception {
        var c = fixture.standardCompany();
        api.post(c.adminToken, "/api/v1/custom-tables", table()).expectOk();
        String low = c.tokenOf(c.emp(3));
        assertThat(api.get(low, "/api/v1/excel/meta").status()).isIn(200, 403);
        var r = mvc.perform(MockMvcRequestBuilders.post("/api/v1/excel/export")
                .header("Authorization", "Bearer " + low).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("types", List.of(TYPE))))).andReturn().getResponse();
        assertThat(r.getStatus()).isIn(403, 404);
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

    @Test
    @DisplayName("Tiêu đề 2 tầng: cột cùng nhóm gộp ngang, cột lẻ gộp dọc; xuất → nhập lại nguyên file không đổi; sửa giá trị trong file 2 tầng nhập được; file mẫu cũng 2 tầng")
    void twoTierHeader_roundTrip() throws Exception {
        var c = fixture.standardCompany();
        String t = c.adminToken;
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("code", "CONG_KT");
        body.put("name", "Công kỹ thuật");
        body.put("icon", "table");
        body.put("showInMenu", false);
        body.put("selfEntry", "NONE");
        Map<String, Object> a = col("Dự kiến", "TIME", false, null, null); a.put("groupLabel", "Thời gian"); a.put("description", "Giờ ước tính từ khoảng cách");
        Map<String, Object> b = col("Thực tế", "TIME", false, null, null); b.put("groupLabel", "Thời gian");
        body.put("columns", List.of(
            col("Nhân viên", "EMPLOYEE", true, null, null),
            col("Ngày", "DATE", true, null, null),
            col("Đi xe (km)", "NUMBER", false, null, 2),
            a, b,
            col("Ghi chú", "TEXT", false, null, null)));
        api.post(t, "/api/v1/custom-tables", body).expectOk();
        String u = "/api/v1/custom-tables/CONG_KT";
        long e1 = c.emp(3).id();
        Map<String, Object> v = new LinkedHashMap<>();
        v.put("c1", e1); v.put("c2", "2026-11-02"); v.put("c3", 24); v.put("c4", "00:50"); v.put("c5", "01:00"); v.put("c6", "Quận 1");
        api.post(t, u + "/records", Map.of("values", v)).expectOk();
        assertThat(api.get(t, u).expectOk().body().path("columns").get(3).path("groupLabel").asString()).isEqualTo("Thời gian");
        assertThat(api.get(t, u).expectOk().body().path("columns").get(3).path("description").asString()).isEqualTo("Giờ ước tính từ khoảng cách");

        byte[] file = export(t, "vi");
        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(file))) {
            Sheet sh = wb.getSheet("Công kỹ thuật");
            assertThat(sh.getRow(0).getCell(0).getStringCellValue()).isEqualTo("Lệnh");
            boolean groupMerged = false, commandMerged = false;
            for (var r : sh.getMergedRegions()) {
                if (r.getFirstRow() == 0 && r.getLastRow() == 0 && r.getFirstColumn() != r.getLastColumn()) {
                    groupMerged = true;
                    assertThat(sh.getRow(0).getCell(r.getFirstColumn()).getStringCellValue()).isEqualTo("Thời gian");
                    assertThat(r.getLastColumn() - r.getFirstColumn()).as("2 cột con").isEqualTo(1);
                    assertThat(sh.getRow(1).getCell(r.getFirstColumn()).getStringCellValue()).isEqualTo("Dự kiến");
                    assertThat(sh.getRow(1).getCell(r.getLastColumn()).getStringCellValue()).isEqualTo("Thực tế");
                    // ô nhóm không mang viền dưới đậm màu đen (chỉ tầng con có), tiêu đề dài xuống dòng
                    CellStyle gs = sh.getRow(0).getCell(r.getFirstColumn()).getCellStyle();
                    assertThat(gs.getBorderBottom()).as("không viền dưới ô nhóm").isEqualTo(BorderStyle.NONE);
                    assertThat(gs.getWrapText()).isTrue();
                    assertThat(sh.getRow(1).getCell(r.getFirstColumn()).getCellStyle().getBorderBottom()).as("viền dưới tầng con").isEqualTo(BorderStyle.MEDIUM);
                }
                if (r.getFirstColumn() == 0 && r.getFirstRow() == 0 && r.getLastRow() == 1) commandMerged = true;
            }
            assertThat(groupMerged).as("ô nhóm gộp ngang").isTrue();
            assertThat(commandMerged).as("cột lẻ gộp dọc").isTrue();
            assertThat(sh.getLastRowNum()).as("2 dòng tiêu đề + 1 dòng dữ liệu").isEqualTo(2);
        }

        // nhập lại nguyên file 2 tầng: không có dòng đổi
        JsonNode same = api.upload(t, "/api/v1/excel/preview-import", "cong.xlsx", file).expectOk().body();
        assertThat(diffs(same)).as("nhập lại nguyên file 2 tầng").isEmpty();

        // sửa giờ thực tế trong file 2 tầng rồi nhập
        byte[] edited;
        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(file))) {
            Sheet sh = wb.getSheet("Công kỹ thuật");
            int actual = -1;
            for (Cell cell : sh.getRow(1)) if ("Thực tế".equals(cell.getStringCellValue())) actual = cell.getColumnIndex();
            sh.getRow(2).getCell(actual).setCellValue("02:30");
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            wb.write(out);
            edited = out.toByteArray();
        }
        assertThat(api.upload(t, "/api/v1/excel/preview-import", "cong.xlsx", edited).expectOk().body().toString()).contains("01:00 → 02:30");
        assertThat(api.upload(t, "/api/v1/excel/import", "cong.xlsx", edited).status()).isEqualTo(200);
        assertThat(api.get(t, u + "/records").expectOk().body().toString()).contains("02:30");

        // file mẫu cũng 2 tầng
        var tpl = mvc.perform(MockMvcRequestBuilders.get("/api/v1/excel/template").param("types", TYPE)
                .header("Authorization", "Bearer " + t).header("Accept-Language", "vi")).andReturn().getResponse();
        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(tpl.getContentAsByteArray()))) {
            Sheet sh = wb.getSheet("Công kỹ thuật");
            assertThat(sh.getRow(0).getCell(0).getStringCellValue()).isEqualTo("Lệnh");
            boolean found = false;
            for (Cell cell : sh.getRow(1)) if ("Dự kiến".equals(cell.getStringCellValue())) found = true;
            assertThat(found).isTrue();
            // mô tả cột nằm ở sheet Hướng dẫn của file mẫu
            StringBuilder guide = new StringBuilder();
            for (Row gr : wb.getSheetAt(wb.getNumberOfSheets() - 1)) for (Cell gc : gr) guide.append(gc.toString()).append('\n');
            assertThat(guide.toString()).contains("Giờ ước tính từ khoảng cách");
        }
    }
}
