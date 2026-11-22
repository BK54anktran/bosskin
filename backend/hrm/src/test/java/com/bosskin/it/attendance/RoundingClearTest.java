package com.bosskin.it.attendance;

import com.bosskin.support.IntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Làm tròn giờ chấm công: chọn "Không áp dụng" (null) phải xoá được mức đã lưu; client cũ không gửi cờ thì giữ nguyên. */
class RoundingClearTest extends IntegrationTest {

    private Map<String, Object> body(Map<String, Object> rounding) {
        Map<String, Object> att = new HashMap<>(Map.of("dayNightMode", false, "otEnabled", true));
        att.putAll(rounding);
        return Map.of("attendance", att, "leaves", Map.of("hoursPerDay", 8));
    }

    @Test
    @DisplayName("roundingSet=true + null xoá mức làm tròn; không có cờ thì giữ giá trị cũ; mức sai bị từ chối")
    void clearRounding() {
        var c = fixture.newCompany();
        String t = c.adminToken;
        var set = new HashMap<String, Object>();
        set.put("roundingSet", true);
        set.put("roundingCheckInMinutes", 15);
        set.put("roundingCheckOutMinutes", 30);
        set.put("roundingWorkMinutes", 5);
        api.put(t, "/api/v1/company-settings", body(set)).expectOk();
        var att = api.get(t, "/api/v1/company-settings").expectOk().body().path("attendance");
        assertThat(att.path("roundingCheckInMinutes").asInt()).isEqualTo(15);
        assertThat(att.path("roundingWorkMinutes").asInt()).isEqualTo(5);

        // Client cũ: không gửi cờ, không gửi khoá → giữ nguyên
        api.put(t, "/api/v1/company-settings", body(Map.of())).expectOk();
        att = api.get(t, "/api/v1/company-settings").expectOk().body().path("attendance");
        assertThat(att.path("roundingCheckInMinutes").asInt()).isEqualTo(15);

        // Chọn "Không áp dụng" cho check-in và làm tròn giờ làm; check-out đổi sang 1 phút
        var clear = new HashMap<String, Object>();
        clear.put("roundingSet", true);
        clear.put("roundingCheckInMinutes", null);
        clear.put("roundingCheckOutMinutes", 1);
        clear.put("roundingWorkMinutes", null);
        api.put(t, "/api/v1/company-settings", body(clear)).expectOk();
        att = api.get(t, "/api/v1/company-settings").expectOk().body().path("attendance");
        assertThat(att.path("roundingCheckInMinutes").isNull()).isTrue();
        assertThat(att.path("roundingCheckOutMinutes").asInt()).isEqualTo(1);
        assertThat(att.path("roundingWorkMinutes").isNull()).isTrue();

        var bad = new HashMap<String, Object>();
        bad.put("roundingSet", true);
        bad.put("roundingCheckInMinutes", 7);
        assertThat(api.put(t, "/api/v1/company-settings", body(bad)).status()).isEqualTo(400);
    }
}
