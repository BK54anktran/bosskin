package com.bosskin.service.customtable;

import com.bosskin.entity.company.Company;
import com.bosskin.entity.customtable.CustomTable;
import com.bosskin.security.SysAdminImpersonateUser;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Cổng vai trò của bảng dữ liệu: system admin / khoá MCP bỏ qua, quyền vẫn chỉ theo mã quyền của khoá. */
class CustomTableRoleGateTest {

    private static CustomTable table() {
        CustomTable t = new CustomTable();
        t.setViewRoleIds("15,16");
        t.setEditRoleIds("15,16");
        return t;
    }

    @Test
    void restrictedMcpKeyPassesRoleGateButStillNeedsPermissionCodes() {
        SysAdminImpersonateUser key = new SysAdminImpersonateUser("k@bosskin", 6L, new Company(),
            Set.of("CUSTOM_TABLE_VIEW", "CUSTOM_TABLE_EDIT")).restrictedToPermissions();
        assertTrue(CustomTableService.holdsAny(key, "15,16"));
        assertTrue(CustomTableService.canViewRows(key, table()));
        assertTrue(CustomTableService.canEditRows(key, table()));

        SysAdminImpersonateUser viewOnly = new SysAdminImpersonateUser("k@bosskin", 6L, new Company(),
            Set.of("CUSTOM_TABLE_VIEW")).restrictedToPermissions();
        assertTrue(CustomTableService.canViewRows(viewOnly, table()));
        assertFalse(CustomTableService.canEditRows(viewOnly, table()));

        SysAdminImpersonateUser none = new SysAdminImpersonateUser("k@bosskin", 6L, new Company(), Set.of())
            .restrictedToPermissions();
        assertFalse(CustomTableService.canViewRows(none, table()));
    }

    @Test
    void plainUserWithoutRoleIsStillBlocked() {
        assertFalse(CustomTableService.holdsAny(new com.bosskin.entity.account.User(), "15,16"));
    }
}
