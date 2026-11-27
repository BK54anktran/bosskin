package com.bosskin.service.workflow;

import com.bosskin.entity.account.User;
import com.bosskin.entity.company.Company;
import com.bosskin.security.SysAdminImpersonateUser;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Cổng vai trò của mẫu quy trình: khoá MCP / system admin đi thẳng qua, người dùng thường vẫn phải giữ vai trò. */
class WorkflowRoleGateTest {

    @Test
    void mcpKeyBypassesRoleGateButPlainUserDoesNot() {
        User key = new SysAdminImpersonateUser("k@bosskin", 6L, new Company(), Set.of("WORKFLOW_SUBMIT")).restrictedToPermissions();
        assertTrue(WorkflowTemplateService.holdsAny(key, List.of(15L, 16L)));

        assertFalse(WorkflowTemplateService.holdsAny(new User(), List.of(15L, 16L)));
    }
}
