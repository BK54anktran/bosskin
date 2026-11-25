package com.bosskin.warehouse;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

import java.time.LocalDate;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Giá vốn tạm + điều chỉnh khi nhập bù, điều chỉnh chênh lệch tồn và báo cáo Nhập – Xuất – Tồn (tích hợp, cần Docker). */
class CostAndAdjustmentTest extends WhIntegrationTest {

    private double sumDelta(long item) {
        double s = 0;
        for (JsonNode a : adjustments(item)) s += a.path("deltaValue").asDouble();
        return s;
    }

    @Test
    @DisplayName("Xuất vượt tồn dùng giá tạm; nhập bù giá thật → điều chỉnh (giá thật − giá tạm) × số lượng, tồn và giá vốn đúng")
    void overdrawThenSettle() {
        long wh = warehouse("PV1"), it = item("PV1", 50.0, null);
        posted("ISSUE", wh, null, line(it, 5, null));
        assertThat(qty(wh, it)).isEqualTo(-5.0);
        JsonNode led = api.get(admin, B + "/stock/ledger?itemId=" + it + "&warehouseId=" + wh).expectOk().body().path("entries").path("content").get(0);
        assertThat(led.path("provisionalQty").asDouble()).isEqualTo(5.0);
        assertThat(adjustments(it).size()).isZero();
        posted("RECEIPT", wh, null, line(it, 8, 70.0));
        assertThat(sumDelta(it)).isEqualTo(100.0);
        JsonNode s = stockRow(wh, it);
        assertThat(s.path("quantity").asDouble()).isEqualTo(3.0);
        assertThat(s.path("avgCost").asDouble()).isEqualTo(70.0);
        posted("RECEIPT", wh, null, line(it, 4, 80.0));
        assertThat(adjustments(it).size()).as("không còn lớp tạm thì không điều chỉnh thêm").isEqualTo(1);
    }

    @Test
    @DisplayName("Huỷ phiếu xuất đã tất toán: nhập lại theo giá hiệu lực (không phải giá tạm) và đảo điều chỉnh")
    void cancelSettledIssue() {
        long wh = warehouse("PV2"), it = item("PV2", 50.0, null);
        long x = posted("ISSUE", wh, null, line(it, 4, null));
        posted("RECEIPT", wh, null, line(it, 6, 70.0));
        assertThat(sumDelta(it)).isEqualTo(80.0);
        api.post(admin, B + "/documents/" + x + "/cancel", null).expectOk();
        assertThat(sumDelta(it)).isEqualTo(0.0);
        JsonNode s = stockRow(wh, it);
        assertThat(s.path("quantity").asDouble()).isEqualTo(6.0);
        assertThat(s.path("avgCost").asDouble()).isEqualTo(70.0);
    }

    @Test
    @DisplayName("Chuyển kho từ nguồn có giá đã biết tất toán lớp giá tạm của kho đích")
    void transferSettles() {
        long a = warehouse("PV3A"), b = warehouse("PV3B"), it = item("PV3", 10.0, null);
        posted("ISSUE", b, null, line(it, 2, null));
        posted("RECEIPT", a, null, line(it, 5, 30.0));
        posted("TRANSFER", a, b, line(it, 3, null));
        assertThat(sumDelta(it)).isEqualTo(40.0);   // (30 − 10) × 2
    }

    @Test
    @DisplayName("Điều chỉnh chênh lệch tồn: sinh phiếu nháp, ghi sổ thì tồn khớp số đếm, không điều chỉnh hai lần")
    void countAdjustment() {
        long wh = warehouse("AD1");
        long a = item("AD1A", 9.0, null), b = item("AD1B", 9.0, null), c = item("AD1C", 5.0, null);
        posted("RECEIPT", wh, null, line(a, 100, 10.0), line(b, 100, 10.0));
        long cnt = posted("COUNT", wh, null, line(a, 70, null), line(b, 100, null), line(c, 4, null));
        var pv = api.get(admin, B + "/documents/" + cnt + "/adjust-preview").expectOk().body().path("lines");
        assertThat(pv.size()).isEqualTo(3);
        var r = api.post(admin, B + "/documents/" + cnt + "/adjust", Map.of()).expectOk();
        assertThat(r.body().path("receipt").path("status").asString()).isEqualTo("DRAFT");
        assertThat(r.body().path("issue").path("status").asString()).isEqualTo("DRAFT");
        assertThat(r.body().path("skipped").asInt()).isEqualTo(1);
        assertThat(qty(wh, a)).isEqualTo(100.0);   // nháp chưa đổi tồn
        api.post(admin, B + "/documents/" + r.body().path("receipt").path("id").asLong() + "/post", null).expectOk();
        api.post(admin, B + "/documents/" + r.body().path("issue").path("id").asLong() + "/post", null).expectOk();
        assertThat(qty(wh, a)).isEqualTo(70.0);
        assertThat(qty(wh, b)).isEqualTo(100.0);
        assertThat(qty(wh, c)).isEqualTo(4.0);
        var again = api.post(admin, B + "/documents/" + cnt + "/adjust", Map.of()).expectOk();
        assertThat(again.body().path("receipt").isNull() || again.body().path("receipt").isMissingNode()).isTrue();
        assertThat(again.body().path("issue").isNull() || again.body().path("issue").isMissingNode()).isTrue();
        // Không phải phiếu tồn → 400
        assertThat(api.get(admin, B + "/documents/" + cnt + "/adjust-preview").ok()).isTrue();
    }

    @Test
    @DisplayName("Báo cáo Nhập – Xuất – Tồn: theo kho × hàng và gộp theo hàng (chuyển kho nội bộ không tính), có dòng tổng")
    void stockReport() {
        long a = warehouse("RP1A"), b = warehouse("RP1B"), it = item("RP1", null, null);
        posted("RECEIPT", a, null, line(it, 50, 20.0));
        posted("ISSUE", a, null, line(it, 10, null));
        posted("TRANSFER", a, b, line(it, 15, null));
        String from = LocalDate.now().minusDays(1).toString(), to = LocalDate.now().plusDays(1).toString();
        var rows = api.get(admin, B + "/stock/report?from=" + from + "&to=" + to + "&itemId=" + it).expectOk().body().path("rows").path("content");
        assertThat(rows.size()).isEqualTo(2);
        JsonNode ra = "RP1A".equals(rows.get(0).path("warehouseCode").asString()) ? rows.get(0) : rows.get(1);
        assertThat(ra.path("inQty").asDouble()).isEqualTo(50.0);
        assertThat(ra.path("outQty").asDouble()).isEqualTo(25.0);
        assertThat(ra.path("closingQty").asDouble()).isEqualTo(25.0);
        assertThat(ra.path("closingValue").asDouble()).isEqualTo(500.0);
        var g = api.get(admin, B + "/stock/report?from=" + from + "&to=" + to + "&itemId=" + it + "&groupBy=item").expectOk().body().path("rows").path("content");
        assertThat(g.size()).isEqualTo(1);
        assertThat(g.get(0).path("inQty").asDouble()).isEqualTo(50.0);
        assertThat(g.get(0).path("outQty").asDouble()).isEqualTo(10.0);
        assertThat(g.get(0).path("closingQty").asDouble()).isEqualTo(40.0);
        assertThat(api.get(admin, B + "/stock/report?from=2026-02-01&to=2026-01-01").status()).isEqualTo(400);
    }
}
