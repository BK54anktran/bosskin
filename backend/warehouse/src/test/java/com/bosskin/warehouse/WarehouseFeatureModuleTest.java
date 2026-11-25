package com.bosskin.warehouse;

import com.bosskin.core.CompanyFeatures;
import com.bosskin.i18n.AppText;
import com.bosskin.core.FeatureRoutes;
import com.bosskin.entity.company.Company;
import com.bosskin.entity.role.Permission;
import com.bosskin.entity.role.Role;
import com.bosskin.entity.account.User;
import com.bosskin.security.SysAdminImpersonateUser;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** Module Kho tự đăng ký qua ServiceLoader, mặc định TẮT (không cần DB). */
class WarehouseFeatureModuleTest {

    @Test
    @DisplayName("WAREHOUSE có trong danh sách module, mặc định tắt; công ty chưa chọn gì không bật Kho")
    void registeredAndOffByDefault() {
        CompanyFeatures.ModuleInfo wh = CompanyFeatures.modules().stream()
            .filter(m -> m.id().equals("WAREHOUSE")).findFirst().orElseThrow();
        assertThat(wh.defaultEnabled()).isFalse();
        assertThat(CompanyFeatures.enabledModuleIds(null)).doesNotContain("WAREHOUSE");
        assertThat(CompanyFeatures.enabledModuleIds("WAREHOUSE")).containsExactly("WAREHOUSE");
    }

    @Test
    @DisplayName("Mặc định từ chối: đường dẫn / quyền Kho thuộc module WAREHOUSE theo tiền tố")
    void ownsItsPathsAndPermissions() {
        assertThat(CompanyFeatures.moduleOfPath("/api/v1/warehouse/items")).isEqualTo("WAREHOUSE");
        assertThat(CompanyFeatures.moduleOfPath("/api/v1/employees")).isNull();
        assertThat(CompanyFeatures.moduleOfPermission("WAREHOUSE_VIEW")).isEqualTo("WAREHOUSE");
        assertThat(CompanyFeatures.moduleOfPermission("EMPLOYEE_VIEW")).isNull();
        // đường dẫn Kho đã khai báo tính năng (WH_ITEMS); chặn module tắt vẫn dựa vào tiền tố, không phụ thuộc bảng này
        assertThat(FeatureRoutes.featureOf("GET", "/api/v1/warehouse/items")).isEqualTo("WH_ITEMS");
        CompanyFeatures.checkModulePrefixes();
    }

    @Test
    @DisplayName("Công ty chưa bật Kho: người dùng mất quyền WAREHOUSE_*; bật Kho thì có; quyền module khác không đổi")
    void permissionsFollowModuleSwitch() {
        Set<String> all = Set.of("WAREHOUSE_VIEW", "WAREHOUSE_EDIT", "EMPLOYEE_VIEW");
        assertThat(CompanyFeatures.filterByModules(all, Set.of("HRM"))).containsExactly("EMPLOYEE_VIEW");
        assertThat(CompanyFeatures.filterByModules(all, Set.of("HRM", "WAREHOUSE"))).containsExactlyInAnyOrderElementsOf(all);

        Company off = Company.builder().build();                       // enabled_modules NULL = chỉ HRM
        Company on = Company.builder().enabledModules("HRM,WAREHOUSE").build();
        assertThat(userWith(off, "WAREHOUSE_VIEW", "EMPLOYEE_VIEW").getPermissions()).containsExactly("EMPLOYEE_VIEW");
        assertThat(userWith(on, "WAREHOUSE_VIEW", "EMPLOYEE_VIEW").getPermissions())
            .containsExactlyInAnyOrder("WAREHOUSE_VIEW", "EMPLOYEE_VIEW");
        assertThat(userWith(off, "WAREHOUSE_VIEW").enabledModules()).doesNotContain("WAREHOUSE");

        // system admin đăng nhập thay công ty cũng theo công tắc module
        Set<String> admin = Set.of("WAREHOUSE_VIEW", "EMPLOYEE_VIEW");
        assertThat(new SysAdminImpersonateUser("a@x", 1L, off, admin).can("WAREHOUSE_VIEW")).isFalse();
        assertThat(new SysAdminImpersonateUser("a@x", 1L, off, admin).getPermissions()).containsExactly("EMPLOYEE_VIEW");
        assertThat(new SysAdminImpersonateUser("a@x", 1L, on, admin).can("WAREHOUSE_VIEW")).isTrue();
    }

    @Test
    @DisplayName("Bộ chuỗi riêng của module được AppText nạp thêm (không cần sửa bộ chung); khoá lạ trả lại chính khoá")
    void moduleMessageBundleIsLoaded() {
        assertThat(CompanyFeatures.messageBundles()).contains("messages-warehouse");
        assertThat(AppText.msgIn(java.util.Locale.forLanguageTag("vi"), "warehouse.module.label")).isEqualTo("Kho");
        assertThat(AppText.msgIn(java.util.Locale.ENGLISH, "warehouse.module.label")).isEqualTo("Warehouse");
        assertThat(AppText.msgIn(java.util.Locale.ENGLISH, "no.such.key")).isEqualTo("no.such.key");
    }

    private static User userWith(Company company, String... permissionCodes) {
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
