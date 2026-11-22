package com.bosskin.core;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class PermissionDependencyTest {

    private static Map<String, String> rules() {
        Map<String, String> m = new HashMap<>();
        m.put("SHIFT_VIEW", null);
        m.put("SHIFT_MANAGE", "SHIFT_VIEW");
        m.put("WORK_LOCATION_VIEW", "SHIFT_VIEW");
        m.put("WORK_LOCATION_ASSIGN", "WORK_LOCATION_VIEW");
        m.put("SHIFT_REGISTRATION_SELF", null);
        return m;
    }

    @Test
    @DisplayName("Thiếu quyền Xem: quyền phụ thuộc (kể cả bậc 2) bị vô hiệu hoá, quyền độc lập giữ nguyên")
    void dependentsDisabledWithoutParent() {
        Set<String> eff = CompanyFeatures.dropUnmetDependencies(
            Set.of("SHIFT_MANAGE", "WORK_LOCATION_VIEW", "WORK_LOCATION_ASSIGN", "SHIFT_REGISTRATION_SELF"), rules());
        assertThat(eff).containsExactly("SHIFT_REGISTRATION_SELF");
    }

    @Test
    @DisplayName("Có quyền Xem: mọi quyền phụ thuộc có hiệu lực")
    void dependentsEnabledWithParent() {
        Set<String> all = Set.of("SHIFT_VIEW", "SHIFT_MANAGE", "WORK_LOCATION_VIEW", "WORK_LOCATION_ASSIGN");
        assertThat(CompanyFeatures.dropUnmetDependencies(all, rules())).containsExactlyInAnyOrderElementsOf(all);
    }
}
