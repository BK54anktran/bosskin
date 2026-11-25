package com.bosskin.warehouse;

import com.bosskin.support.Fixture;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Phạm vi theo kho và ẩn giá vốn với tài khoản KHÔNG phải admin (tích hợp, cần Docker). */
class WarehouseScopeTest extends WhIntegrationTest {

    private String userWith(List<String> perms, String name) {
        co.createDepartment("D" + name, "Phòng " + name, null);
        Fixture.Emp e = co.createEmployee("Người " + name, "D" + name);
        co.createRole("Vai trò " + name, perms);
        co.setRole(e, "Vai trò " + name);
        return co.tokenOf(e);
    }

    @Test
    @DisplayName("Thủ kho được gán một kho: chỉ thấy / thao tác kho đó, không thấy giá vốn; người chưa gán kho không thấy gì")
    void keeperSeesOnlyAssignedWarehouse() {
        long a = warehouse("SC1A"), b = warehouse("SC1B"), it = item("SC1", null, null);
        long docA = posted("RECEIPT", a, null, line(it, 100, 10.0));
        long docB = posted("RECEIPT", b, null, line(it, 100, 10.0));
        long cntB = posted("COUNT", b, null, line(it, 90, null));

        String keeper = userWith(List.of("WAREHOUSE_VIEW", "WAREHOUSE_EDIT", "WAREHOUSE_POST"), "TK");
        String nobody = userWith(List.of("WAREHOUSE_VIEW", "WAREHOUSE_EDIT", "WAREHOUSE_POST"), "KG");
        long keeperId = co.employees.get(0).userId();
        api.put(admin, B + "/warehouses/" + a + "/members", Map.of("userIds", List.of(keeperId))).expectOk();

        // Tồn: chỉ kho được gán; lọc kho khác → 403; không có giá vốn
        JsonNode rows = api.get(keeper, B + "/stock?itemId=" + it).expectOk().body().path("content");
        assertThat(rows.size()).isEqualTo(1);
        assertThat(rows.get(0).path("warehouseId").asLong()).isEqualTo(a);
        assertThat(rows.get(0).has("avgCost") || rows.get(0).has("value") || rows.get(0).has("costKnown")).isFalse();
        var other = api.get(keeper, B + "/stock?itemId=" + it + "&warehouseId=" + b);
        assertThat(other.status()).isEqualTo(403);
        assertThat(other.raw()).contains("warehouse_forbidden");

        // Thẻ kho: chỉ dòng của kho được gán, không có giá vốn
        JsonNode led = api.get(keeper, B + "/stock/ledger?itemId=" + it).expectOk().body().path("entries").path("content");
        assertThat(led.size()).isEqualTo(1);
        assertThat(led.get(0).has("unitCost")).isFalse();
        assertThat(api.get(keeper, B + "/stock/ledger?itemId=" + it + "&warehouseId=" + b).status()).isEqualTo(403);

        // Phiếu: xem / lập / chuyển tới / huỷ phiếu kho khác đều bị chặn; kho mình thao tác bình thường
        assertThat(api.get(keeper, B + "/documents/" + docB).status()).isEqualTo(403);
        assertThat(api.post(keeper, B + "/documents", Map.of("docType", "RECEIPT", "warehouseId", b)).status()).isEqualTo(403);
        assertThat(api.post(keeper, B + "/documents", Map.of("docType", "TRANSFER", "warehouseId", a, "toWarehouseId", b)).status()).isEqualTo(403);
        assertThat(api.post(keeper, B + "/documents/" + docB + "/cancel", null).status()).isEqualTo(403);
        assertThat(api.get(keeper, B + "/documents/" + docA).status()).isEqualTo(200);

        // Báo cáo: chỉ kho mình, không có giá trị; điều chỉnh giá vốn cần quyền giá vốn; điều chỉnh kho khác bị chặn
        String from = LocalDate.now().minusDays(1).toString(), to = LocalDate.now().plusDays(1).toString();
        JsonNode rep = api.get(keeper, B + "/stock/report?from=" + from + "&to=" + to + "&itemId=" + it).expectOk().body();
        assertThat(rep.path("rows").path("content").size()).isEqualTo(1);
        assertThat(rep.path("costVisible").asBoolean()).isFalse();
        assertThat(rep.path("rows").path("content").get(0).has("closingValue")).isFalse();
        assertThat(api.get(keeper, B + "/stock/cost-adjustments").status()).isEqualTo(403);
        assertThat(api.get(keeper, B + "/documents/" + cntB + "/adjust-preview").status()).isEqualTo(403);
        assertThat(api.post(keeper, B + "/documents/" + cntB + "/adjust", Map.of()).status()).isEqualTo(403);

        // Chưa gán kho nào: không thấy gì, không lập được phiếu
        assertThat(api.get(nobody, B + "/stock?itemId=" + it).expectOk().body().path("content").size()).isZero();
        assertThat(api.get(nobody, B + "/documents").expectOk().body().path("content").size()).isZero();
        assertThat(api.post(nobody, B + "/documents", Map.of("docType", "RECEIPT", "warehouseId", a)).status()).isEqualTo(403);
    }
}
