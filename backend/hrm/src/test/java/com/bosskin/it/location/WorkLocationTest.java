package com.bosskin.it.location;

import com.bosskin.entity.company.Company;
import com.bosskin.repository.company.CompanyRepository;
import com.bosskin.support.Fixture;
import com.bosskin.support.IntegrationTest;
import tools.jackson.databind.JsonNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Địa điểm làm việc (V35): danh mục, bật / tắt theo công ty, phân quyền, gắn địa điểm vào phân ca, báo cáo. */
class WorkLocationTest extends IntegrationTest {

    private static final LocalDate DAY = LocalDate.of(2026, 11, 9);

    @Autowired CompanyRepository companyRepository;

    private Fixture.TestCompany company(boolean enabled) {
        var c = fixture.standardCompany();
        setEnabled(c, enabled);
        return c;
    }

    private void setEnabled(Fixture.TestCompany c, boolean enabled) {
        Company co = companyRepository.findById(c.id).orElseThrow();
        com.bosskin.core.HrmCompany.update(co, s -> { s.setWorkLocationsEnabled(enabled); s.setShiftLocationEnabled(enabled); });
        companyRepository.save(co);
    }

    private void setSwitches(Fixture.TestCompany c, boolean locations, boolean shift) {
        Company co = companyRepository.findById(c.id).orElseThrow();
        com.bosskin.core.HrmCompany.update(co, s -> { s.setWorkLocationsEnabled(locations); s.setShiftLocationEnabled(shift); });
        companyRepository.save(co);
    }

    private static Map<String, Object> location(String code, String name, String type) {
        Map<String, Object> b = new LinkedHashMap<>();
        b.put("code", code);
        b.put("name", name);
        b.put("type", type);
        return b;
    }

    private long create(Fixture.TestCompany c, String code, String name, String type) {
        return api.post(c.adminToken, "/api/v1/work-locations", location(code, name, type)).expectOk().id();
    }

    private Map<String, Object> assignBody(Fixture.TestCompany c, int emp, String shift, LocalDate d, Long locationId) {
        Map<String, Object> b = new LinkedHashMap<>();
        b.put("employeeId", c.emp(emp).id());
        b.put("shiftId", c.shifts.get(shift));
        b.put("workDate", d.toString());
        if (locationId != null) b.put("workLocationId", locationId);
        return b;
    }

    @Test
    @DisplayName("Công ty tắt chức năng → API địa điểm 403 disabled; cài đặt công ty trả shiftLocation.enabled; bật → dùng được")
    void disabledCompany() {
        var c = company(false);
        var r = api.get(c.adminToken, "/api/v1/work-locations");
        assertThat(r.status()).isEqualTo(403);
        assertThat(r.raw()).contains("error.work_location.disabled");
        assertThat(api.post(c.adminToken, "/api/v1/work-locations", location("KHO", "Kho", "WAREHOUSE")).status()).isEqualTo(403);

        JsonNode settings = api.get(c.adminToken, "/api/v1/company-settings").expectOk().body();
        assertThat(settings.path("workLocations").path("enabled").asBoolean()).isFalse();
        assertThat(settings.path("shiftLocation").path("enabled").asBoolean()).isFalse();

        // Bật quản lý địa điểm qua cài đặt công ty (admin có COMPANY_SETTING_MANAGE)
        ((tools.jackson.databind.node.ObjectNode) settings).set("workLocations",
            new tools.jackson.databind.ObjectMapper().valueToTree(Map.of("enabled", true)));
        JsonNode after = api.put(c.adminToken, "/api/v1/company-settings", settings).expectOk().body();
        assertThat(after.path("workLocations").path("enabled").asBoolean()).isTrue();
        assertThat(api.get(c.adminToken, "/api/v1/work-locations").status()).isEqualTo(200);
    }

    @Test
    @DisplayName("Hai công tắc độc lập: tắt quản lý địa điểm mà bật gắn vào ca → nhập địa điểm trực tiếp tại ca (gộp trùng, không vào danh mục); tắt gắn vào ca → không gán được")
    void directLocationAtShift() {
        var c = company(false);
        setSwitches(c, false, true);
        LocalDate d = LocalDate.now().plusDays(1);
        Map<String, Object> direct = new LinkedHashMap<>();
        direct.put("name", "Công trình A");
        direct.put("latitude", 10.77);
        direct.put("longitude", 106.70);
        direct.put("radiusMeters", 150);
        Map<String, Object> body = assignBody(c, 0, "HC", d, null);
        body.put("directLocation", direct);
        JsonNode first = api.post(c.adminToken, "/api/v1/shifts/assignments", body).expectOk().body();
        assertThat(first.path("workLocationName").asString()).isEqualTo("Công trình A");
        assertThat(first.path("workLocationDirect").asBoolean()).isTrue();
        assertThat(first.path("workLocationCode").isNull()).isTrue();
        assertThat(first.path("workLocationRadiusMeters").asInt()).isEqualTo(150);

        // cùng tên + vị trí + bán kính ở ca khác → cùng một địa điểm (gộp trùng)
        Map<String, Object> body2 = assignBody(c, 1, "HC", d, null);
        body2.put("directLocation", direct);
        JsonNode second = api.post(c.adminToken, "/api/v1/shifts/assignments", body2).expectOk().body();
        assertThat(second.path("workLocationId").asLong()).isEqualTo(first.path("workLocationId").asLong());

        // quản lý địa điểm tắt: API danh mục 403; bật lên thì danh mục KHÔNG có địa điểm nhập trực tiếp
        assertThat(api.get(c.adminToken, "/api/v1/work-locations").status()).isEqualTo(403);
        setSwitches(c, true, true);
        assertThat(api.get(c.adminToken, "/api/v1/work-locations?includeInactive=true").expectOk().body().size()).isZero();

        // tên trống / bán kính sai bị từ chối
        Map<String, Object> bad = new LinkedHashMap<>(direct);
        bad.put("name", "  ");
        Map<String, Object> b3 = assignBody(c, 2, "HC", d, null);
        b3.put("directLocation", bad);
        assertThat(api.post(c.adminToken, "/api/v1/shifts/assignments", b3).status()).isEqualTo(400);
        bad.put("name", "X");
        bad.put("radiusMeters", 5);
        assertThat(api.post(c.adminToken, "/api/v1/shifts/assignments", b3).raw()).contains("error.work_location.radius_invalid");

        // tắt gắn địa điểm vào ca → không gán được dù còn quản lý địa điểm
        setSwitches(c, true, false);
        long kho = create(c, "KHO", "Kho", "WAREHOUSE");
        var denied = api.post(c.adminToken, "/api/v1/shifts/assignments", assignBody(c, 3, "HC", d, kho));
        assertThat(denied.status()).isEqualTo(403);
        assertThat(denied.raw()).contains("error.work_location.disabled");
    }

    @Test
    @DisplayName("Danh mục: tạo / sửa / mã trùng không phân biệt hoa thường / mã sai / toạ độ nửa vời / ngừng dùng")
    void crud() {
        var c = company(true);
        long kho = create(c, "kho1", "Kho trung tâm", "WAREHOUSE");
        JsonNode list = api.get(c.adminToken, "/api/v1/work-locations").expectOk().body();
        assertThat(list.size()).isEqualTo(1);
        assertThat(list.get(0).path("code").asString()).isEqualTo("KHO1");

        var dup = api.post(c.adminToken, "/api/v1/work-locations", location("KHO1", "Kho khác", "WAREHOUSE"));
        assertThat(dup.status()).isEqualTo(409);
        assertThat(dup.raw()).contains("error.work_location.code_duplicate");
        assertThat(api.post(c.adminToken, "/api/v1/work-locations", location("kho 2", "Kho", "WAREHOUSE")).raw())
            .contains("error.work_location.code_invalid");
        assertThat(api.post(c.adminToken, "/api/v1/work-locations", location("K2", "Kho", "SPACE")).raw())
            .contains("error.work_location.type_invalid");

        Map<String, Object> half = location("K3", "Nhà", "HOME");
        half.put("latitude", 10.77);
        assertThat(api.post(c.adminToken, "/api/v1/work-locations", half).raw()).contains("error.work_location.coordinates_invalid");
        half.put("longitude", 106.7);
        half.put("color", "#2e7d32");
        assertThat(api.post(c.adminToken, "/api/v1/work-locations", half).expectOk().text("color")).isEqualTo("#2E7D32");

        Map<String, Object> upd = location("KHO1", "Kho trung tâm 2", "WAREHOUSE");
        upd.put("active", false);
        JsonNode updated = api.put(c.adminToken, "/api/v1/work-locations/" + kho, upd).expectOk().body();
        assertThat(updated.path("active").asBoolean()).isFalse();
        // Danh sách mặc định chỉ có địa điểm đang dùng; includeInactive=true lấy cả hai
        assertThat(api.get(c.adminToken, "/api/v1/work-locations").expectOk().body().size()).isEqualTo(1);
        assertThat(api.get(c.adminToken, "/api/v1/work-locations?includeInactive=true").expectOk().body().size()).isEqualTo(2);
    }

    @Test
    @DisplayName("Gắn địa điểm khi xếp ca: phản hồi có địa điểm; ngừng dùng không gắn được; địa điểm đã dùng không xoá được")
    void assignWithLocation() {
        var c = company(true);
        long kho = create(c, "KHO", "Kho", "WAREHOUSE");
        long nha = create(c, "NHA", "Làm tại nhà", "HOME");

        var a = api.post(c.adminToken, "/api/v1/shifts/assignments", assignBody(c, 6, "HC", DAY, kho)).expectOk();
        assertThat(a.text("workLocationName")).isEqualTo("Kho");
        assertThat(a.text("workLocationCode")).isEqualTo("KHO");

        JsonNode week = api.get(c.adminToken, "/api/v1/shifts/assignments?from=" + DAY + "&to=" + DAY).expectOk().body();
        assertThat(week.get(0).path("workLocationId").asLong()).isEqualTo(kho);

        var used = api.delete(c.adminToken, "/api/v1/work-locations/" + kho);
        assertThat(used.status()).isEqualTo(409);
        assertThat(used.raw()).contains("error.work_location.in_use");
        api.delete(c.adminToken, "/api/v1/work-locations/" + nha).status();
        assertThat(api.get(c.adminToken, "/api/v1/work-locations?includeInactive=true").expectOk().body().size()).isEqualTo(1);

        Map<String, Object> off = location("KHO", "Kho", "WAREHOUSE");
        off.put("active", false);
        api.put(c.adminToken, "/api/v1/work-locations/" + kho, off).expectOk();
        var inactive = api.post(c.adminToken, "/api/v1/shifts/assignments", assignBody(c, 7, "HC", DAY, kho));
        assertThat(inactive.status()).isEqualTo(400);
        assertThat(inactive.raw()).contains("error.work_location.inactive");
    }

    @Test
    @DisplayName("Địa điểm của công ty khác → 404 not_found")
    void otherCompanyLocation() {
        var c = company(true);
        var other = company(true);
        long foreign = create(other, "KHO", "Kho", "WAREHOUSE");
        var r = api.post(c.adminToken, "/api/v1/shifts/assignments", assignBody(c, 6, "HC", DAY, foreign));
        assertThat(r.status()).isEqualTo(404);
        assertThat(r.raw()).contains("error.work_location.not_found");
        assertThat(api.put(c.adminToken, "/api/v1/work-locations/" + foreign, location("KHO", "Kho", "WAREHOUSE")).status()).isEqualTo(404);
    }

    @Test
    @DisplayName("Phân quyền: quản lý ca chưa có WORK_LOCATION_ASSIGN không gắn được địa điểm (xếp ca thường vẫn được); thêm quyền → gắn được; chỉ VIEW không sửa danh mục")
    void permissions() {
        var c = company(true);
        long kho = create(c, "KHO", "Kho", "WAREHOUSE");
        String manager = c.tokenOf(c.emp(1)); // Quản lý chấm công: SHIFT_VIEW + SHIFT_MANAGE

        assertThat(api.post(manager, "/api/v1/shifts/assignments", assignBody(c, 6, "HC", DAY, null)).status()).isEqualTo(201);
        var denied = api.post(manager, "/api/v1/shifts/assignments", assignBody(c, 7, "HC", DAY, kho));
        assertThat(denied.status()).isEqualTo(403);
        assertThat(denied.raw()).contains("error.permission.denied");
        assertThat(api.get(manager, "/api/v1/work-locations").status()).isEqualTo(403);

        List<String> perms = new java.util.ArrayList<>(Fixture.PERMS_QUAN_LY_CONG);
        perms.addAll(List.of("WORK_LOCATION_VIEW", "WORK_LOCATION_ASSIGN"));
        c.createRole("Điều phối", perms);
        c.setRole(c.emp(1), "Điều phối");
        String dispatcher = c.tokenOf(c.emp(1));
        assertThat(api.post(dispatcher, "/api/v1/shifts/assignments", assignBody(c, 7, "HC", DAY, kho)).status()).isEqualTo(201);
        assertThat(api.get(dispatcher, "/api/v1/work-locations").status()).isEqualTo(200);
        // Có VIEW + ASSIGN nhưng không có MANAGE: không tạo / sửa / xoá danh mục
        assertThat(api.post(dispatcher, "/api/v1/work-locations", location("NEW", "Mới", "OTHER")).status()).isEqualTo(403);
        assertThat(api.delete(dispatcher, "/api/v1/work-locations/" + kho).status()).isEqualTo(403);
    }

    @Test
    @DisplayName("Gán địa điểm cho phân ca đã có (một ca / hàng loạt nhiều nhân viên) và bỏ địa điểm")
    void setLocationOnExistingAssignments() {
        var c = company(true);
        long a = create(c, "A", "Địa điểm A", "SITE");
        long b = create(c, "B", "Địa điểm B", "SITE");
        long id6 = c.assign(c.emp(6), "HC", DAY);
        c.assign(c.emp(7), "HC", DAY);
        c.assign(c.emp(8), "HC", DAY);

        var one = api.patch(c.adminToken, "/api/v1/shifts/assignments/" + id6 + "/location", Map.of("workLocationId", a)).expectOk();
        assertThat(one.text("workLocationCode")).isEqualTo("A");

        Map<String, Object> bulk = new LinkedHashMap<>();
        bulk.put("employeeIds", List.of(c.emp(6).id(), c.emp(7).id(), c.emp(8).id()));
        bulk.put("startDate", DAY.toString());
        bulk.put("endDate", DAY.plusDays(2).toString());
        bulk.put("workLocationId", b);
        // emp 6 đang ở A → đổi sang B; emp 7, 8 chưa có → gắn B. Ngày không có phân ca bỏ qua.
        assertThat(api.post(c.adminToken, "/api/v1/shifts/assignments/location", bulk).expectOk().body().path("updated").asInt()).isEqualTo(3);
        // Chạy lại cùng yêu cầu: không còn gì đổi
        assertThat(api.post(c.adminToken, "/api/v1/shifts/assignments/location", bulk).expectOk().body().path("updated").asInt()).isZero();

        // Khoảng ngày sai (đảo ngược hoặc quá 93 ngày) → 400
        Map<String, Object> tooLong = new LinkedHashMap<>(bulk);
        tooLong.put("endDate", DAY.plusDays(120).toString());
        assertThat(api.post(c.adminToken, "/api/v1/shifts/assignments/location", tooLong).raw()).contains("error.date.range_invalid");
        Map<String, Object> reversed = new LinkedHashMap<>(bulk);
        reversed.put("startDate", DAY.plusDays(5).toString());
        assertThat(api.post(c.adminToken, "/api/v1/shifts/assignments/location", reversed).status()).isEqualTo(400);

        bulk.put("workLocationId", null);
        assertThat(api.post(c.adminToken, "/api/v1/shifts/assignments/location", bulk).expectOk().body().path("updated").asInt()).isEqualTo(3);
        JsonNode day = api.get(c.adminToken, "/api/v1/shifts/assignments?from=" + DAY + "&to=" + DAY).expectOk().body();
        for (JsonNode n : day) assertThat(n.path("workLocationId").isNull()).isTrue();

        // Xếp ca hàng loạt kèm địa điểm; xếp lại không gửi địa điểm thì giữ địa điểm đang có
        Map<String, Object> ba = new LinkedHashMap<>();
        ba.put("employeeIds", List.of(c.emp(6).id()));
        ba.put("shiftId", c.shifts.get("CHIEU"));
        ba.put("startDate", DAY.toString());
        ba.put("endDate", DAY.toString());
        ba.put("workLocationId", a);
        api.post(c.adminToken, "/api/v1/shifts/assignments/bulk", ba).expectOk();
        ba.remove("workLocationId");
        ba.put("shiftId", c.shifts.get("SANG"));
        api.post(c.adminToken, "/api/v1/shifts/assignments/bulk", ba).expectOk();
        JsonNode after = api.get(c.adminToken, "/api/v1/shifts/assignments?from=" + DAY + "&to=" + DAY).expectOk().body();
        boolean kept = false;
        for (JsonNode n : after) {
            if (n.path("employeeId").asLong() == c.emp(6).id()) kept = "A".equals(n.path("workLocationCode").asString(null));
        }
        assertThat(kept).as("đổi ca hàng loạt không gửi địa điểm thì giữ địa điểm cũ").isTrue();
    }

    @Test
    @DisplayName("Báo cáo địa điểm: có file, tôn trọng quyền; chấm công theo ngày trả địa điểm của ca")
    void reportAndAttendanceRows() {
        var c = company(true);
        long kho = create(c, "KHO", "Kho", "WAREHOUSE");
        api.post(c.adminToken, "/api/v1/shifts/assignments", assignBody(c, 6, "HC", DAY, kho)).expectOk();
        c.assign(c.emp(7), "HC", DAY);

        byte[] xlsx = api.download(c.adminToken, "/api/v1/reports/work-locations?from=" + DAY + "&to=" + DAY.plusDays(6));
        assertThat(xlsx.length).isGreaterThan(1000);
        // người chỉ có quyền nhân viên không xem được
        assertThat(api.get(c.tokenOf(c.emp(6)), "/api/v1/reports/work-locations?from=" + DAY + "&to=" + DAY).status()).isEqualTo(403);
        assertThat(api.get(c.adminToken, "/api/v1/reports/work-locations?from=" + DAY.plusDays(1) + "&to=" + DAY).status()).isEqualTo(400);

        JsonNode rows = api.get(c.adminToken, "/api/v1/attendances/day-view?date=" + DAY).expectOk().body();
        boolean found = false;
        for (JsonNode r : rows) {
            if (r.path("employeeId").asLong() == c.emp(6).id()) found = "KHO".equals(r.path("workLocationCode").asString(null));
        }
        assertThat(found).as("dòng chấm công theo ngày có địa điểm của ca").isTrue();
    }

    @Test
    @DisplayName("Địa điểm có toạ độ là vùng chấm công của ca: vòng tròn trả ở /self/today, chấm vào / ra ngoài bán kính bị chặn; địa điểm không toạ độ không giới hạn")
    void shiftLocationIsCheckInArea() {
        var c = company(true);
        Map<String, Object> kho = location("KHO", "Kho", "WAREHOUSE");
        kho.put("latitude", 10.7769);
        kho.put("longitude", 106.7009);
        kho.put("radiusMeters", 150);
        var created = api.post(c.adminToken, "/api/v1/work-locations", kho).expectOk();
        assertThat(created.body().path("radiusMeters").asInt()).isEqualTo(150);
        long khoId = created.id();
        long nha = create(c, "NHA", "Làm tại nhà", "HOME");           // không toạ độ → không giới hạn
        assertThat(api.get(c.adminToken, "/api/v1/work-locations").expectOk().body().get(0).path("radiusMeters").asInt())
            .isPositive();
        Map<String, Object> bad = location("BAD", "Sai", "OTHER");
        bad.put("radiusMeters", 5);
        assertThat(api.post(c.adminToken, "/api/v1/work-locations", bad).status()).isEqualTo(400);

        LocalDate day = LocalDate.of(2026, 11, 9);
        api.post(c.adminToken, "/api/v1/shifts/assignments", assignBody(c, 6, "HC", day, khoId)).expectOk();
        api.post(c.adminToken, "/api/v1/shifts/assignments", assignBody(c, 7, "HC", day, nha)).expectOk();
        String token = c.tokenOf(c.emp(6));
        String free = c.tokenOf(c.emp(7));

        clock.set(day.atTime(8, 5));
        JsonNode today = api.get(token, "/api/v1/attendances/self/today").expectOk().body();
        assertThat(today.path("workLocation").path("name").asString()).isEqualTo("Kho");
        assertThat(today.path("workLocation").path("geofenced").asBoolean()).isTrue();
        assertThat(today.path("allowedLocations").get(0).path("source").asString()).isEqualTo("workLocation");
        assertThat(today.path("allowedLocations").get(0).path("radiusMeters").asInt()).isEqualTo(150);
        assertThat(today.path("shift").path("workLocationCode").asString()).isEqualTo("KHO");

        var noGps = api.post(token, "/api/v1/attendances/self/check-in", Map.of());
        assertThat(noGps.status()).isEqualTo(400);
        assertThat(noGps.raw()).contains("error.attendance.location_required");
        var far = api.post(token, "/api/v1/attendances/self/check-in", Map.of("latitude", 10.80, "longitude", 106.70));
        assertThat(far.status()).isEqualTo(400);
        assertThat(far.raw()).contains("error.attendance.out_of_work_location");
        assertThat(api.post(token, "/api/v1/attendances/self/check-in", Map.of("latitude", 10.7770, "longitude", 106.7010)).status())
            .isEqualTo(201);

        clock.set(day.atTime(17, 2));
        assertThat(api.post(token, "/api/v1/attendances/self/check-out", Map.of("latitude", 10.80, "longitude", 106.70)).status())
            .isEqualTo(400);
        assertThat(api.post(token, "/api/v1/attendances/self/check-out", Map.of("latitude", 10.7770, "longitude", 106.7010)).status())
            .isEqualTo(200);

        // Địa điểm không toạ độ: chấm công không cần GPS, không có vòng tròn
        clock.set(day.atTime(8, 5));
        JsonNode freeToday = api.get(free, "/api/v1/attendances/self/today").expectOk().body();
        assertThat(freeToday.path("workLocation").path("geofenced").asBoolean()).isFalse();
        assertThat(freeToday.path("allowedLocations").isNull() || freeToday.path("allowedLocations").isMissingNode()).isTrue();
        assertThat(api.post(free, "/api/v1/attendances/self/check-in", Map.of()).status()).isEqualTo(201);
    }

    @Test
    @DisplayName("Ca gắn địa điểm không toạ độ = làm ở đâu cũng được: dù công ty bật kiểm vị trí, không rơi về phòng ban / công ty; ca không gắn địa điểm vẫn bị kiểm")
    void locationWithoutCoordinatesIsFree() {
        var c = company(true);
        Company co = companyRepository.findById(c.id).orElseThrow();
        com.bosskin.core.HrmCompany.update(co, s -> s.setLocationCheckEnabled(true));
        com.bosskin.core.HrmCompany.update(co, s -> s.setCheckInLatitude(21.0285));
        com.bosskin.core.HrmCompany.update(co, s -> s.setCheckInLongitude(105.8542));
        com.bosskin.core.HrmCompany.update(co, s -> s.setCheckInRadiusMeters(100));
        companyRepository.save(co);
        long nha = create(c, "NHA", "Làm tại nhà", "HOME");
        LocalDate day = LocalDate.of(2026, 11, 9);
        api.post(c.adminToken, "/api/v1/shifts/assignments", assignBody(c, 7, "HC", day, nha)).expectOk();
        api.post(c.adminToken, "/api/v1/shifts/assignments", assignBody(c, 8, "HC", day, null)).expectOk();
        String home = c.tokenOf(c.emp(7));
        String office = c.tokenOf(c.emp(8));
        clock.set(day.atTime(8, 5));

        JsonNode today = api.get(home, "/api/v1/attendances/self/today").expectOk().body();
        assertThat(today.path("allowedLocations").isNull() || today.path("allowedLocations").isMissingNode()).isTrue();
        assertThat(api.post(home, "/api/v1/attendances/self/check-in", Map.of("latitude", 10.7769, "longitude", 106.7009)).status())
            .isEqualTo(201);

        assertThat(api.get(office, "/api/v1/attendances/self/today").expectOk().body().path("allowedLocations").size()).isEqualTo(1);
        var far = api.post(office, "/api/v1/attendances/self/check-in", Map.of("latitude", 10.7769, "longitude", 106.7009));
        assertThat(far.status()).isEqualTo(400);
        assertThat(far.raw()).contains("error.attendance.out_of_company_range");
    }

    private static <T> List<T> inParallel(List<java.util.concurrent.Callable<T>> jobs) throws Exception {
        var pool = java.util.concurrent.Executors.newFixedThreadPool(jobs.size());
        var go = new java.util.concurrent.CountDownLatch(1);
        try {
            List<java.util.concurrent.Future<T>> fs = new java.util.ArrayList<>();
            for (var job : jobs) fs.add(pool.submit(() -> { go.await(); return job.call(); }));
            go.countDown();
            List<T> out = new java.util.ArrayList<>();
            for (var f : fs) out.add(f.get());
            return out;
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    @DisplayName("Tạo hai địa điểm cùng mã cùng lúc: một 201, một 409 — không có 500")
    void concurrentCreateSameCode() throws Exception {
        var c = company(true);
        List<Integer> results = inParallel(List.<java.util.concurrent.Callable<Integer>>of(
            () -> api.post(c.adminToken, "/api/v1/work-locations", location("DUA", "Địa điểm A", "SITE")).status(),
            () -> api.post(c.adminToken, "/api/v1/work-locations", location("DUA", "Địa điểm B", "SITE")).status()));
        assertThat(results).containsExactlyInAnyOrder(201, 409);
        assertThat(api.get(c.adminToken, "/api/v1/work-locations").expectOk().body().size()).isEqualTo(1);
    }

    @Test
    @DisplayName("Xoá địa điểm cùng lúc với gán ca: kết quả nhất quán, không có ca trỏ tới địa điểm đã xoá")
    void deleteVersusAssign() throws Exception {
        for (int round = 0; round < 5; round++) {
            var c = company(true);
            long loc = create(c, "RACE", "Địa điểm đua", "SITE");
            List<Integer> results = inParallel(List.<java.util.concurrent.Callable<Integer>>of(
                () -> api.delete(c.adminToken, "/api/v1/work-locations/" + loc).status(),
                () -> api.post(c.adminToken, "/api/v1/shifts/assignments", assignBody(c, 6, "HC", DAY, loc)).status()));
            int del = results.get(0), asg = results.get(1);
            JsonNode week = api.get(c.adminToken, "/api/v1/shifts/assignments?from=" + DAY + "&to=" + DAY).expectOk().body();
            boolean listed = api.get(c.adminToken, "/api/v1/work-locations?includeInactive=true").expectOk().body().size() == 1;
            if (del == 204) {
                assertThat(asg).isIn(400, 404);
                assertThat(listed).isFalse();
                assertThat(week.size() == 0 || week.get(0).path("workLocationId").isNull()).isTrue();
            } else {
                assertThat(del).isEqualTo(409);
                assertThat(asg).isEqualTo(201);
                assertThat(listed).isTrue();
            }
        }
    }

    @Test
    @DisplayName("Gán địa điểm hàng loạt: quá 200 nhân viên bị chặn")
    void bulkLocationEmployeeCap() {
        var c = company(true);
        long loc = create(c, "CAP", "Địa điểm", "SITE");
        List<Long> ids = new java.util.ArrayList<>();
        for (int i = 0; i < 21; i++) for (int e = 0; e < 10; e++) ids.add(c.emp(e).id());
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("employeeIds", ids);
        body.put("startDate", DAY.toString());
        body.put("endDate", DAY.toString());
        body.put("workLocationId", loc);
        var res = api.post(c.adminToken, "/api/v1/shifts/assignments/location", body);
        assertThat(res.status()).isEqualTo(400);
        assertThat(res.raw()).contains("error.work_location.too_many_employees");
    }

    private long createWithCoords(Fixture.TestCompany c, String code, String name, double lat, double lng, int radius) {
        Map<String, Object> b = location(code, name, "SITE");
        b.put("latitude", lat);
        b.put("longitude", lng);
        b.put("radiusMeters", radius);
        return api.post(c.adminToken, "/api/v1/work-locations", b).expectOk().id();
    }

    private JsonNode historyOf(String token) {
        return api.get(token, "/api/v1/attendances/self/history?year=2026&month=11").expectOk().body().get(0);
    }

    @Test
    @DisplayName("Chấm công tự do: vị trí nằm trong bán kính địa điểm đã lưu thì dòng công ghi địa điểm đó (gần nhất nếu chồng nhau); ngoài mọi vòng / địa điểm ngừng dùng / không toạ độ thì không ghi")
    void savedLocationMark() {
        var c = company(true);
        createWithCoords(c, "HQ", "Trụ sở", 10.7769, 106.7009, 150);
        createWithCoords(c, "CN2", "Chi nhánh 2", 10.7775, 106.7015, 300);   // vòng rộng hơn, chồng lên HQ
        long off = createWithCoords(c, "OLD", "Điểm cũ", 10.9000, 106.9000, 200);
        create(c, "NOGPS", "Không toạ độ", "HOME");
        Map<String, Object> retire = location("OLD", "Điểm cũ", "SITE");
        retire.put("latitude", 10.9000);
        retire.put("longitude", 106.9000);
        retire.put("active", false);
        api.put(c.adminToken, "/api/v1/work-locations/" + off, retire).expectOk();

        LocalDate day = LocalDate.of(2026, 11, 9);
        for (int e : new int[] {6, 7, 8}) api.post(c.adminToken, "/api/v1/shifts/assignments", assignBody(c, e, "HC", day, null)).expectOk();
        clock.set(day.atTime(8, 5));

        // 6: đứng trong cả hai vòng, gần HQ hơn → HQ; ra ở ngoài mọi vòng → không ghi
        String t6 = c.tokenOf(c.emp(6));
        assertThat(api.post(t6, "/api/v1/attendances/self/check-in", Map.of("latitude", 10.7770, "longitude", 106.7010)).status()).isEqualTo(201);
        clock.set(day.atTime(17, 2));
        assertThat(api.post(t6, "/api/v1/attendances/self/check-out", Map.of("latitude", 10.8500, "longitude", 106.7500)).status()).isEqualTo(200);
        JsonNode h6 = historyOf(t6);
        assertThat(h6.path("checkInSavedLocationName").asString()).isEqualTo("Trụ sở");
        assertThat(h6.path("checkInSavedLocationCode").asString()).isEqualTo("HQ");
        assertThat(h6.path("checkOutSavedLocationName").isNull()).isTrue();

        // 7: đứng gần tâm CN2 (ngoài vòng HQ) → CN2; ra tại điểm cũ đã ngừng dùng → không ghi
        clock.set(day.atTime(8, 6));
        String t7 = c.tokenOf(c.emp(7));
        assertThat(api.post(t7, "/api/v1/attendances/self/check-in", Map.of("latitude", 10.7790, "longitude", 106.7030)).status()).isEqualTo(201);
        clock.set(day.atTime(17, 3));
        assertThat(api.post(t7, "/api/v1/attendances/self/check-out", Map.of("latitude", 10.9000, "longitude", 106.9000)).status()).isEqualTo(200);
        JsonNode h7 = historyOf(t7);
        assertThat(h7.path("checkInSavedLocationCode").asString()).isEqualTo("CN2");
        assertThat(h7.path("checkOutSavedLocationName").isNull()).isTrue();

        // Công ty tắt chức năng địa điểm: không đánh dấu dù vị trí khớp
        setEnabled(c, false);
        clock.set(day.atTime(8, 7));
        String t8 = c.tokenOf(c.emp(8));
        assertThat(api.post(t8, "/api/v1/attendances/self/check-in", Map.of("latitude", 10.7770, "longitude", 106.7010)).status()).isEqualTo(201);
        assertThat(historyOf(t8).path("checkInSavedLocationName").isNull()).isTrue();
        // tắt chức năng: tên đã đánh dấu trước đó cũng không hiện nữa (còn toạ độ)
        assertThat(historyOf(t6).path("checkInSavedLocationName").isNull()).isTrue();
        assertThat(historyOf(t6).path("checkInLatitude").asDouble()).isEqualTo(10.7770);
    }

    @Test
    void backfillSavedLocationForOldPunches() {
        var c = company(true);
        LocalDate day = LocalDate.of(2026, 11, 9);
        api.post(c.adminToken, "/api/v1/shifts/assignments", assignBody(c, 6, "HC", day, null)).expectOk();
        clock.set(day.atTime(8, 5));
        String t6 = c.tokenOf(c.emp(6));
        // chấm khi chưa có địa điểm nào → chưa đánh dấu
        assertThat(api.post(t6, "/api/v1/attendances/self/check-in", Map.of("latitude", 10.7770, "longitude", 106.7010)).status()).isEqualTo(201);
        clock.set(day.atTime(17, 2));
        assertThat(api.post(t6, "/api/v1/attendances/self/check-out", Map.of("latitude", 10.8500, "longitude", 106.7500)).status()).isEqualTo(200);

        createWithCoords(c, "HQ", "Trụ sở", 10.7769, 106.7009, 150);
        assertThat(historyOf(t6).path("checkInSavedLocationName").isNull()).isTrue();

        // khoảng ngày quá dài / sai thứ tự → 400
        assertThat(api.post(c.adminToken, "/api/v1/work-locations/backfill", Map.of("from", "2026-01-01", "to", "2026-11-09")).raw())
            .contains("error.work_location.backfill_range_invalid");
        assertThat(api.post(c.adminToken, "/api/v1/work-locations/backfill", Map.of("from", "2026-11-10", "to", "2026-11-09")).status()).isEqualTo(400);

        var res = api.post(c.adminToken, "/api/v1/work-locations/backfill", Map.of("from", "2026-11-01", "to", "2026-11-30"));
        res.expectOk();
        assertThat(res.body().path("checkIn").asInt()).isEqualTo(1);
        assertThat(res.body().path("checkOut").asInt()).isEqualTo(0);   // lượt ra nằm ngoài mọi vòng
        assertThat(historyOf(t6).path("checkInSavedLocationCode").asText()).isEqualTo("HQ");

        // chạy lại: không ghi đè, không còn gì để bù
        var again = api.post(c.adminToken, "/api/v1/work-locations/backfill", Map.of("from", "2026-11-01", "to", "2026-11-30"));
        assertThat(again.body().path("checkIn").asInt()).isEqualTo(0);

        // xoá địa điểm đã đánh dấu: lượt chấm coi như chưa gán địa điểm, lịch sử vẫn đọc được và còn toạ độ
        long hq = api.get(c.adminToken, "/api/v1/work-locations").body().get(0).path("id").asLong();
        api.delete(c.adminToken, "/api/v1/work-locations/" + hq).expectOk();
        JsonNode afterDelete = historyOf(t6);
        assertThat(afterDelete.path("checkInSavedLocationName").isNull()).isTrue();
        assertThat(afterDelete.path("checkInLatitude").asDouble()).isEqualTo(10.7770);

        // thiếu quyền quản lý địa điểm → 403
        assertThat(api.post(t6, "/api/v1/work-locations/backfill", Map.of("from", "2026-11-01", "to", "2026-11-30")).status()).isEqualTo(403);
    }
}
