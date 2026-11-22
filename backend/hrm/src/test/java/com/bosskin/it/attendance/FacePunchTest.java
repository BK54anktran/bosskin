package com.bosskin.it.attendance;

import com.bosskin.support.IntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;

/** V89: chấm công bằng khuôn mặt (cách A) — đăng ký, so khớp lúc chấm, FLAG / BLOCK, quyền, công tắc, xoá mẫu. */
class FacePunchTest extends IntegrationTest {

    private static final LocalDate DAY = LocalDate.of(2026, 11, 2);
    private static final String MODEL = "faceapi-128-v1";
    private static final String SET = "/api/v1/company-settings";

    private static List<Double> vec(long seed) {
        Random r = new Random(seed);
        List<Double> v = new ArrayList<>();
        for (int i = 0; i < 128; i++) v.add(r.nextGaussian() * 0.1);
        return v;
    }

    private static List<Double> near(List<Double> v) {
        List<Double> o = new ArrayList<>();
        for (double x : v) o.add(x + 0.004);
        return o;
    }

    private void settings(String token, Map<String, Object> extra) {
        Map<String, Object> att = new HashMap<>(Map.of("dayNightMode", false, "otEnabled", true));
        att.putAll(extra);
        api.put(token, SET, Map.of("attendance", att, "leaves", Map.of("hoursPerDay", 8))).expectOk();
    }

    private Map<String, Object> enroll(List<Double> v) {
        return Map.of("embedding", v, "modelVersion", MODEL, "consent", true);
    }

    @Test
    @DisplayName("Mặc định tắt; bật rồi mới đăng ký được; thiếu đồng ý / sai độ dài / sai mô hình bị từ chối; API không trả vector")
    void enrollRules() {
        var c = fixture.standardCompany();
        String t = c.tokenOf(c.emp(6));
        assertThat(api.get(t, "/api/v1/face/me").expectOk().body().path("enabled").asBoolean(true)).isFalse();
        assertThat(api.put(t, "/api/v1/face/me", enroll(vec(1))).raw()).contains("error.face.disabled");

        settings(c.adminToken, Map.of("facePunchEnabled", true));
        assertThat(api.put(t, "/api/v1/face/me", Map.of("embedding", vec(1), "modelVersion", MODEL)).raw())
            .contains("error.face.consent_required");
        assertThat(api.put(t, "/api/v1/face/me", Map.of("embedding", vec(1).subList(0, 10), "modelVersion", MODEL, "consent", true)).raw())
            .contains("error.face.embedding_invalid");
        assertThat(api.put(t, "/api/v1/face/me", Map.of("embedding", vec(1), "modelVersion", "x", "consent", true)).raw())
            .contains("error.face.model_changed");

        var ok = api.put(t, "/api/v1/face/me", enroll(vec(1))).expectOk();
        assertThat(ok.body().path("enrolled").asBoolean()).isTrue();
        assertThat(api.get(t, "/api/v1/face/me").expectOk().raw()).doesNotContain("embedding").doesNotContain("template");
    }

    @Test
    @DisplayName("Ngưỡng ngoài 0,30–0,80 và cách xử lý lạ bị từ chối khi lưu cài đặt")
    void settingValidation() {
        var c = fixture.standardCompany();
        assertThat(api.put(c.adminToken, SET, Map.of("attendance",
            Map.of("dayNightMode", false, "otEnabled", true, "faceMatchThreshold", 0.9), "leaves", Map.of("hoursPerDay", 8))).raw())
            .contains("error.face.threshold_invalid");
        assertThat(api.put(c.adminToken, SET, Map.of("attendance",
            Map.of("dayNightMode", false, "otEnabled", true, "faceOnMismatch", "KILL"), "leaves", Map.of("hoursPerDay", 8))).raw())
            .contains("error.face.on_mismatch_invalid");
    }

    @Test
    @DisplayName("FLAG: không khớp vẫn chấm được nhưng gắn cờ; chưa đăng ký = NO_TEMPLATE; khớp ghi MATCH")
    void flagMode() {
        var c = fixture.standardCompany();
        settings(c.adminToken, Map.of("facePunchEnabled", true, "faceOnMismatch", "FLAG"));
        var a = c.emp(6);
        var b = c.emp(7);
        c.assign(a, "HC", DAY);
        c.assign(b, "HC", DAY);
        String ta = c.tokenOf(a);
        String tb = c.tokenOf(b);
        api.put(ta, "/api/v1/face/me", enroll(vec(1))).expectOk();

        clock.set(DAY.atTime(8, 0));
        var in = api.post(ta, "/api/v1/attendances/self/check-in", Map.of("faceEmbedding", near(vec(1)), "faceModelVersion", MODEL)).expectOk();
        assertThat(in.raw()).contains("\"checkInFaceResult\":\"MATCH\"");
        clock.set(DAY.atTime(17, 0));
        var out = api.post(ta, "/api/v1/attendances/self/check-out", Map.of("faceEmbedding", vec(99), "faceModelVersion", MODEL)).expectOk();
        assertThat(out.raw()).contains("\"checkOutFaceResult\":\"MISMATCH\"");

        clock.set(DAY.atTime(8, 0));
        assertThat(api.post(tb, "/api/v1/attendances/self/check-in", Map.of()).expectOk().raw())
            .contains("\"checkInFaceResult\":\"NO_TEMPLATE\"");
    }

    @Test
    @DisplayName("BLOCK: không khớp 403, thiếu vector 400, sai mô hình 409; đúng người thì chấm được")
    void blockMode() {
        var c = fixture.standardCompany();
        settings(c.adminToken, Map.of("facePunchEnabled", true, "faceOnMismatch", "BLOCK"));
        var a = c.emp(6);
        c.assign(a, "HC", DAY);
        String ta = c.tokenOf(a);
        api.put(ta, "/api/v1/face/me", enroll(vec(1))).expectOk();
        clock.set(DAY.atTime(8, 0));

        assertThat(api.post(ta, "/api/v1/attendances/self/check-in", Map.of("faceEmbedding", vec(99), "faceModelVersion", MODEL)).raw())
            .contains("error.face.mismatch");
        assertThat(api.post(ta, "/api/v1/attendances/self/check-in", Map.of()).raw()).contains("error.face.embedding_required");
        assertThat(api.post(ta, "/api/v1/attendances/self/check-in", Map.of("faceEmbedding", vec(1), "faceModelVersion", "x")).raw())
            .contains("error.face.model_changed");
        api.post(ta, "/api/v1/attendances/self/check-in", Map.of("faceEmbedding", vec(1), "faceModelVersion", MODEL)).expectOk();
    }

    @Test
    @DisplayName("Quản lý xoá được mẫu của nhân viên; nhân viên không xoá được mẫu người khác; công tắc tắt thì bỏ qua vector")
    void managerDeleteAndSwitch() {
        var c = fixture.standardCompany();
        settings(c.adminToken, Map.of("facePunchEnabled", true));
        var a = c.emp(6);
        var b = c.emp(7);
        String ta = c.tokenOf(a);
        api.put(ta, "/api/v1/face/me", enroll(vec(1))).expectOk();

        assertThat(api.delete(c.tokenOf(b), "/api/v1/face/" + a.id()).status()).isEqualTo(403);
        assertThat(api.delete(c.adminToken, "/api/v1/face/" + a.id()).status()).isEqualTo(204);
        assertThat(api.get(ta, "/api/v1/face/me").expectOk().body().path("enrolled").asBoolean(true)).isFalse();

        settings(c.adminToken, Map.of("facePunchEnabled", false));
        c.assign(a, "HC", DAY);
        clock.set(DAY.atTime(8, 0));
        assertThat(api.post(ta, "/api/v1/attendances/self/check-in", Map.of("faceEmbedding", vec(5), "faceModelVersion", MODEL)).expectOk().raw())
            .doesNotContain("\"checkInFaceResult\":\"M");
    }

    @Test
    @DisplayName("Bắt buộc: chưa đăng ký khuôn mặt thì không tự chấm công được; đăng ký rồi thì chấm bình thường")
    void requiredMode() {
        var c = fixture.standardCompany();
        settings(c.adminToken, Map.of("facePunchEnabled", true, "faceRequired", true));
        var a = c.emp(6);
        c.assign(a, "HC", DAY);
        String ta = c.tokenOf(a);
        assertThat(api.get(ta, "/api/v1/face/me").expectOk().body().path("required").asBoolean()).isTrue();
        clock.set(DAY.atTime(8, 0));
        assertThat(api.post(ta, "/api/v1/attendances/self/check-in", Map.of()).raw()).contains("error.face.required");
        api.put(ta, "/api/v1/face/me", enroll(vec(1))).expectOk();
        api.post(ta, "/api/v1/attendances/self/check-in", Map.of("faceEmbedding", near(vec(1)), "faceModelVersion", MODEL)).expectOk();
    }
}
