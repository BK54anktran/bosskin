package com.bosskin.it.account;

import com.bosskin.entity.payroll.SalaryFormula;
import com.bosskin.service.payroll.PayrollService;
import com.bosskin.support.IntegrationTest;
import tools.jackson.databind.ObjectMapper;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import java.io.ByteArrayInputStream;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** Xuất Excel / thẻ lương Tổng quan phải theo phạm vi phòng ban của người xem (rà soát 22/10/2026). */
class ScopeLeakTest extends IntegrationTest {

    @Autowired PayrollService payrollService;
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;

    private static final DataFormatter FMT = new DataFormatter();

    private static Set<String> cellTexts(byte[] xlsx) throws Exception {
        Set<String> out = new HashSet<>();
        try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(xlsx))) {
            for (Sheet s : wb) for (Row r : s) for (Cell c : r) out.add(FMT.formatCellValue(c));
        }
        return out;
    }

    @Test
    @DisplayName("Xuất lịch ca: người chỉ xem ca của chính mình không xuất được ca của người khác")
    void shiftExportSelfOnly() throws Exception {
        var c = fixture.standardCompany();
        var me = c.emp(4);
        var other = c.emp(6);
        long roleId = api.post(c.adminToken, "/api/v1/roles", Map.of(
            "name", "Xem ca của tôi", "description", "test",
            "permissions", List.of("SHIFT_VIEW"), "roleViewAllCompany", true,
            "deptScopes", Map.of("SHIFT_VIEW", List.of(-1)))).expectOk().id();
        api.put(c.adminToken, "/api/v1/users/" + me.userId() + "/roles", Map.of("roleIds", List.of(roleId))).expectOk();

        byte[] file = api.download(c.tokenOf(me), "/api/v1/shifts/export?from=2026-11-01&to=2026-11-30");
        Set<String> texts = cellTexts(file);
        assertThat(texts).contains(me.code());
        assertThat(texts).doesNotContain(other.code());

        // Giới hạn theo phòng ban (không phải chỉ bản thân): chỉ KT
        long kt = c.departments.get("KT");
        long roleKt = api.post(c.adminToken, "/api/v1/roles", Map.of(
            "name", "Xem ca KT", "description", "test",
            "permissions", List.of("SHIFT_VIEW"), "roleViewAllCompany", true,
            "deptScopes", Map.of("SHIFT_VIEW", List.of(kt)))).expectOk().id();
        api.put(c.adminToken, "/api/v1/users/" + me.userId() + "/roles", Map.of("roleIds", List.of(roleKt))).expectOk();
        Set<String> kt1 = cellTexts(api.download(c.tokenOf(me), "/api/v1/shifts/export?from=2026-11-01&to=2026-11-30"));
        assertThat(kt1).contains(me.code()).doesNotContain(other.code());
        // Lọc phòng ngoài phạm vi (SX) → không được tràn ra toàn công ty
        long sx = c.departments.get("SX");
        Set<String> kt2 = cellTexts(api.download(c.tokenOf(me), "/api/v1/shifts/export?from=2026-11-01&to=2026-11-30&departmentIds=" + sx));
        assertThat(kt2).doesNotContain(other.code());
    }

    @Test
    @DisplayName("Xuất số dư phép (Excel tổng hợp): chỉ NV trong phạm vi LEAVE_VIEW của người xuất")
    void leaveGrantExportScope() throws Exception {
        var c = fixture.standardCompany();
        var me = c.emp(4);       // KT
        var other = c.emp(6);    // SX
        c.grantLeaveDays(me, "PN", 5);
        c.grantLeaveDays(other, "PN", 5);
        long kt = c.departments.get("KT");
        long roleId = api.post(c.adminToken, "/api/v1/roles", Map.of(
            "name", "Xem phép KT", "description", "test",
            "permissions", List.of("LEAVE_VIEW", "EXCEL_EXPORT"), "roleViewAllCompany", true,
            "deptScopes", Map.of("LEAVE_VIEW", List.of(kt)))).expectOk().id();
        api.put(c.adminToken, "/api/v1/users/" + me.userId() + "/roles", Map.of("roleIds", List.of(roleId))).expectOk();

        var r = mvc.perform(MockMvcRequestBuilders.post("/api/v1/excel/export")
                .header("Authorization", "Bearer " + c.tokenOf(me)).header("Accept-Language", "en")
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of("types", List.of("leave_grant")))))
            .andReturn().getResponse();
        assertThat(r.getStatus()).isEqualTo(200);
        Set<String> texts = cellTexts(r.getContentAsByteArray());
        assertThat(texts).contains(me.code());
        assertThat(texts).doesNotContain(other.code());
    }

    @Test
    @DisplayName("Thẻ lương ở Tổng quan chỉ cộng phiếu của phòng ban đang chọn, không lộ tổng cả công ty")
    void dashboardPayrollCardFollowsDepartment() {
        var c = fixture.standardCompany();
        var kt = c.emp(3);       // KT
        var sx = c.emp(6);       // SX
        var f = SalaryFormula.builder().name("Test").expressionGross("20000000").expressionNet("GROSS").build();
        payrollService.generatePayrollWithFormula(kt.id(), 2026, 11, f);
        payrollService.generatePayrollWithFormula(sx.id(), 2026, 11, f);

        long ktId = c.departments.get("KT");
        long roleId = api.post(c.adminToken, "/api/v1/roles", Map.of(
            "name", "Xem lương KT", "description", "test",
            "permissions", List.of("DASHBOARD_VIEW", "PAYROLL_VIEW"), "roleViewAllCompany", true,
            "deptScopes", Map.of("PAYROLL_VIEW", List.of(ktId)))).expectOk().id();
        var me = c.emp(4);
        api.put(c.adminToken, "/api/v1/users/" + me.userId() + "/roles", Map.of("roleIds", List.of(roleId))).expectOk();

        var body = api.get(c.tokenOf(me), "/api/v1/dashboard/kpi?date=2026-11-15&departmentId=" + ktId).expectOk().body();
        assertThat(body.path("currentMonthPayroll").asDouble()).isEqualTo(20_000_000d);
        assertThat(body.path("currentMonthPayrollCount").asLong()).isEqualTo(1);

        var admin = api.get(c.adminToken, "/api/v1/dashboard/kpi?date=2026-11-15").expectOk().body();
        assertThat(admin.path("currentMonthPayroll").asDouble()).isEqualTo(40_000_000d);
        assertThat(admin.path("currentMonthPayrollCount").asLong()).isEqualTo(2);
    }
}
