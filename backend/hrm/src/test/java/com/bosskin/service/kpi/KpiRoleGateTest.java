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
}
