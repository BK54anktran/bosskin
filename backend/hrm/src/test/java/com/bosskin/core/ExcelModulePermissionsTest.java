package com.bosskin.core;

import com.bosskin.entity.company.Company;
import com.bosskin.entity.role.Permission;
import com.bosskin.entity.role.Role;
import com.bosskin.entity.account.User;
import com.bosskin.service.excel.ExcelModulePermissions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Bảng loại dữ liệu Excel do module nhân sự khai báo ({@code FeatureModule.excelTypes}) được lõi gộp và áp đúng quyền / tính năng / công tắc (không cần DB). */
class ExcelModulePermissionsTest {

    @Test
    @DisplayName("Bảng loại dữ liệu: đủ 40 loại, đúng quyền xuất / nhập, tính năng, công tắc như trước khi chuyển lên lõi")
    void table() {
        var types = CompanyFeatures.excelTypes();
        assertThat(types).hasSize(40);
        assertThat(ExcelModulePermissions.exportPermission("employee")).isEqualTo("EMPLOYEE_VIEW");
        assertThat(ExcelModulePermissions.exportPermission("payroll")).isEqualTo("PAYROLL_VIEW");
        assertThat(types.get("payroll").importPerm()).isNull();                       // bảng lương chỉ xuất
        assertThat(types.get("salary_grade").importPerm()).isEqualTo("PAYROLL_CREATE");
        assertThat(ExcelModulePermissions.featureOf("salary_grade")).isEqualTo(CompanyFeatures.PAY_BASIC);
        assertThat(ExcelModulePermissions.featureOf("kpi_entry")).isEqualTo(CompanyFeatures.KPI);
        assertThat(ExcelModulePermissions.featureOf("employee")).isNull();            // lõi, luôn có
        assertThat(types.get("kpi_set").switchFeature()).isEqualTo(CompanyFeatures.KPI);
        assertThat(types.get("work_location").switchFeature()).isEqualTo(CompanyFeatures.WORK_LOCATION);
        assertThat(types.get("holiday").switchFeature()).isNull();
        assertThat(ExcelModulePermissions.exportPermission("no_such_type")).isNull(); // chưa khai báo = đóng
    }

    @Test
    @DisplayName("Quyền + tính năng + công tắc: thiếu quyền, tắt tính năng hoặc tắt công tắc công ty đều không xuất / nhập được")
    void gates() {
        User allowed = user(Company.builder().build(), "EMPLOYEE_VIEW", "EMPLOYEE_CREATE", "PAYROLL_VIEW", "KPI_MANAGE");
        assertThat(ExcelModulePermissions.canExport(allowed, "employee")).isTrue();
        assertThat(ExcelModulePermissions.canImport(allowed, "employee")).isTrue();
        assertThat(ExcelModulePermissions.canExport(allowed, "department")).isFalse();     // thiếu quyền
        assertThat(ExcelModulePermissions.canImport(allowed, "payroll")).isFalse();        // loại chỉ xuất
        assertThat(ExcelModulePermissions.canExport(allowed, "salary_grade")).isTrue();    // PAYROLL_VIEW + PAY_BASIC bật
        assertThat(ExcelModulePermissions.exportableTypes(allowed)).contains("employee", "salary_grade", "payroll");

        User payBasicOff = user(Company.builder().disabledFeatures(CompanyFeatures.PAY_BASIC).build(), "PAYROLL_VIEW");
        assertThat(ExcelModulePermissions.canExport(payBasicOff, "salary_grade")).isFalse(); // tính năng tắt

        // cổng Excel của nhân sự (DATA_EXCEL) tắt → mọi loại của nhân sự đóng, kể cả loại lõi không có tính năng riêng
        User gateOff = user(Company.builder().disabledFeatures(CompanyFeatures.DATA_EXCEL).build(), "EMPLOYEE_VIEW", "PAYROLL_VIEW");
        assertThat(ExcelModulePermissions.canExport(gateOff, "employee")).isFalse();
        assertThat(ExcelModulePermissions.canExport(gateOff, "payroll")).isFalse();
        assertThat(ExcelModulePermissions.exportableTypes(gateOff)).isEmpty();

        // KPI: có quyền + tính năng bật nhưng công tắc công ty KPI mặc định TẮT (JwtAuthFilter nạp sẵn từ module nhân sự) → không xuất được
        allowed.setSwitchesOffLoaded(java.util.Set.of(CompanyFeatures.KPI));
        assertThat(ExcelModulePermissions.canExport(allowed, "kpi_set")).isFalse();
    }

    private static User user(Company company, String... permissionCodes) {
        Role role = new Role();
        for (String code : permissionCodes) {
            Permission p = new Permission();
            p.setCode(code);
            role.getPermissions().add(p);
        }
        User u = new User();
        u.setCompany(company);
        u.getRoles().add(role);
        return u;
    }
}
