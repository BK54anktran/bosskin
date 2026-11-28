package com.bosskin.service.kpi;

import com.bosskin.entity.account.User;
import com.bosskin.entity.company.Company;
import com.bosskin.security.SysAdminImpersonateUser;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Cổng vai trò của bộ KPI: khoá MCP / system admin đi thẳng qua, người dùng thường vẫn phải giữ vai trò. */
class KpiRoleGateTest {

    @Test
    void mcpKeyBypassesRoleGateButPlainUserDoesNot() {
        User key = new SysAdminImpersonateUser("k@bosskin", 6L, new Company(), Set.of("KPI_VIEW")).restrictedToPermissions();
        assertTrue(KpiService.holdsAny(key, List.of(15L, 16L)));
        assertTrue(KpiService.holdsAny(key, List.of()));

        User plain = new User();
        assertFalse(KpiService.holdsAny(plain, List.of(15L, 16L)));
        assertFalse(KpiService.holdsAny(plain, List.of()));
    }

    @Test
    void writeRoleGate_restrictedMcpKeyIsNotBypassed() {
        User keyViewOnly = new SysAdminImpersonateUser("k@bosskin", 6L, new Company(), Set.of("KPI_VIEW")).restrictedToPermissions();
        assertFalse(KpiService.holdsAnyForWrite(keyViewOnly, List.of(15L, 16L)), "khoá chỉ có KPI_VIEW không ghi được");
        assertFalse(KpiService.holdsAnyForWrite(keyViewOnly, List.of()), "danh sách vai trò ghi rỗng cũng không");

        User full = new SysAdminImpersonateUser("sys@bosskin", 6L, new Company(), Set.of());
        assertTrue(KpiService.holdsAnyForWrite(full, List.of(15L)), "system admin đăng nhập thay không giới hạn đi thẳng");

        assertFalse(KpiService.holdsAnyForWrite(new User(), List.of(15L)), "người dùng thường không có vai trò thì không");
    }
}
