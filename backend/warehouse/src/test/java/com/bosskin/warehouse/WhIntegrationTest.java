package com.bosskin.warehouse;

import com.bosskin.support.Fixture;
import com.bosskin.support.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.boot.test.context.SpringBootTest;
import tools.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Nền test tích hợp của Kho (cần Docker): nền nhân sự dùng chung ({@code BosskinApplication}) + module Kho cùng classpath, MySQL 8 thật, toàn bộ migration.
 * Mỗi test có công ty riêng đã bật module Kho. {@code WarehouseApplication} cùng gói nên cũng bị quét → phải cho ghi đè bean (jpaAuditingHandler khai báo hai lần) — chỉ trong test.
 */
@SpringBootTest(classes = com.bosskin.BosskinApplication.class, properties = "spring.main.allow-bean-definition-overriding=true")
abstract class WhIntegrationTest extends IntegrationTest {

    protected static final String B = "/api/v1/warehouse";
    protected Fixture.TestCompany co;
    protected String admin;

    @BeforeEach
    void companyWithWarehouse() {
        co = fixture.newCompany();
        admin = co.adminToken;
        String sys = api.post(null, "/admin/auth/login", Map.of("email", "sysadmin@test.local", "password", "Test-SysAdmin-123")).expectOk().text("accessToken");
        api.put(sys, "/admin/companies/" + co.id, Map.of("appModules", List.of("HRM", "WAREHOUSE"))).expectOk();
    }

    protected long warehouse(String code) {
        return api.post(admin, B + "/warehouses", Map.of("code", code, "name", "Kho " + code, "active", true)).expectOk().id();
    }

    protected long item(String code, Double purchasePrice, Double minStock) {
        Map<String, Object> body = new java.util.HashMap<>(Map.of("code", code, "name", "Hàng " + code, "unit", "cái", "kind", "ITEM", "active", true));
        if (purchasePrice != null) body.put("purchasePrice", purchasePrice);
        if (minStock != null) body.put("minStock", minStock);
        return api.post(admin, B + "/items", body).expectOk().id();
    }

    /** Dòng phiếu: {itemId, quantity} hoặc {itemId, quantity, unitCost}. */
    protected static Object[] line(long itemId, double qty, Double cost) { return new Object[]{itemId, qty, cost}; }

    protected long draft(String type, long wh, Long toWh, Object[]... lines) {
        Map<String, Object> head = new java.util.HashMap<>(Map.of("docType", type, "warehouseId", wh));
        if (toWh != null) head.put("toWarehouseId", toWh);
        long id = api.post(admin, B + "/documents", head).expectOk().id();
        List<Map<String, Object>> ls = new ArrayList<>();
        for (Object[] l : lines) {
            Map<String, Object> m = new java.util.HashMap<>(Map.of("itemId", l[0], "quantity", l[1]));
            if (l[2] != null) m.put("unitCost", l[2]);
            ls.add(m);
        }
        if (!ls.isEmpty()) api.post(admin, B + "/documents/" + id + "/lines", Map.of("lines", ls)).expectOk();
        return id;
    }

    protected long posted(String type, long wh, Long toWh, Object[]... lines) {
        long id = draft(type, wh, toWh, lines);
        api.post(admin, B + "/documents/" + id + "/post", null).expectOk();
        return id;
    }

    protected JsonNode stockRow(long wh, long item) {
        return api.get(admin, B + "/stock?warehouseId=" + wh + "&itemId=" + item).expectOk().body().path("content").get(0);
    }

    protected double qty(long wh, long item) {
        JsonNode r = api.get(admin, B + "/stock?warehouseId=" + wh + "&itemId=" + item).expectOk().body().path("content");
        return r.isEmpty() ? 0.0 : r.get(0).path("quantity").asDouble();
    }

    protected JsonNode adjustments(long item) {
        return api.get(admin, B + "/stock/cost-adjustments?itemId=" + item).expectOk().body().path("content");
    }
}
