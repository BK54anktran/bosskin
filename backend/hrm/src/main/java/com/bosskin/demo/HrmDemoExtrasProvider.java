package com.bosskin.demo;

import com.bosskin.core.DemoDataProvider;
import com.bosskin.core.DemoSeedContext;
import com.bosskin.core.HrmCompany;
import com.bosskin.dto.*;
import com.bosskin.entity.Company;
import com.bosskin.entity.User;
import com.bosskin.repository.CompanyRepository;
import com.bosskin.repository.UserRepository;
import com.bosskin.service.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.*;

/**
 * Dữ liệu mẫu nhân sự, phần các tính năng tuỳ chọn (chạy SAU {@link HrmDemoDataProvider}): địa điểm làm việc, khung giờ tính công,
 * KPI, lương sản phẩm, quy trình (mẫu đơn), máy chấm công. Tính năng đang tắt thì bỏ qua và báo lại. Công ty MỚI được bật công tắc
 * của các tính năng đó (để thấy đủ màn hình); công ty đã có thì giữ nguyên công tắc, phần nào công tắc đang tắt thì bỏ qua.
 */
@Component
@Order(20)
@RequiredArgsConstructor
@Slf4j
public class HrmDemoExtrasProvider implements DemoDataProvider {
    private final PlatformTransactionManager txm;
    private final JdbcTemplate jdbc;
    private final CompanyRepository companyRepository;
    private final UserRepository userRepository;
    private final WorkLocationService workLocationService;
    private final WorkShiftService workShiftService;
    private final TimeBandService timeBandService;
    private final KpiService kpiService;
    private final PieceService pieceService;
    private final WorkflowTemplateService workflowTemplateService;
    private final TimeclockService timeclockService;
    private final ObjectMapper om = new ObjectMapper();

    @Override public String module() { return "HRM-EXTRAS"; }

    @Override
    public void seed(DemoSeedContext ctx) {
        boolean vi = !"en".equals(ctx.locale().getLanguage());
        TransactionTemplate tx = new TransactionTemplate(txm);
        List<Long> emps = jdbc.queryForList("SELECT id FROM employees WHERE company_id = ? AND employee_code LIKE ? AND deleted = 0 ORDER BY employee_code",
            Long.class, ctx.companyId(), ctx.companyCode() + "M0__");
        if (emps.size() < 8) { ctx.skip("extras", "no_demo_employees"); return; }
        Company company0 = companyRepository.findById(ctx.companyId()).orElseThrow();
        Set<String> off = company0.disabledFeatureSet();

        // công ty mới: bật công tắc của các tính năng được cấp để thấy đủ màn hình
        if (ctx.newCompany()) {
            tx.executeWithoutResult(st -> {
                Company c = companyRepository.findById(ctx.companyId()).orElseThrow();
                HrmCompany.update(c, s -> {
                    if (!off.contains("KPI")) s.setKpiEnabled(true);
                    if (!off.contains("PIECE")) s.setPieceEnabled(true);
                    if (!off.contains("TIME_BAND")) s.setTimeBandEnabled(true);
                    if (!off.contains("WORK_LOCATION")) s.setWorkLocationsEnabled(true);
                    if (!off.contains("SHIFT_LOCATION")) s.setShiftLocationEnabled(true);
                    if (!off.contains("WORKFLOW")) s.setWorkflowEnabled(true);
                });
            });
        }
        Company company = companyRepository.findById(ctx.companyId()).orElseThrow();
        User admin = userRepository.findById(ctx.adminUserId()).orElseThrow();
        LocalDate start = ctx.today().withDayOfMonth(1).minusMonths(1);

        // địa điểm làm việc + gắn vào vài ca đã phân
        if (off.contains("WORK_LOCATION") || !HrmCompany.workLocationsActive(company)) ctx.skip("workLocations", "feature_off");
        else section(ctx, "workLocations", () -> {
            List<Long> locIds = new ArrayList<>();
            Object[][] locs = vi
                ? new Object[][]{{"VP", "Văn phòng chính", "OFFICE", "25 Lê Lợi, Quận 1, TP.HCM", 10.7769, 106.7009}, {"KHO", "Kho Thủ Đức", "WAREHOUSE", "Khu công nghệ cao, TP. Thủ Đức", 10.8412, 106.8098}}
                : new Object[][]{{"VP", "Head office", "OFFICE", "25 Le Loi, District 1, HCMC", 10.7769, 106.7009}, {"KHO", "Thu Duc warehouse", "WAREHOUSE", "Hi-tech Park, Thu Duc City", 10.8412, 106.8098}};
            tx.executeWithoutResult(st -> {
                for (Object[] x : locs) {
                    if (exists("work_locations", ctx, "M_" + x[0])) continue;
                    WorkLocationDTO.Upsert r = new WorkLocationDTO.Upsert();
                    r.setCode("M_" + x[0]); r.setName((String) x[1]); r.setType((String) x[2]); r.setAddress((String) x[3]);
                    r.setLatitude((Double) x[4]); r.setLongitude((Double) x[5]); r.setRadiusMeters(200); r.setColor("VP".equals(x[0]) ? "#1976D2" : "#F57C00");
                    Long id = workLocationService.create(ctx.companyId(), r).getId();
                    locIds.add(id);
                    ctx.mark("work_locations", id, DemoSeedContext.CATALOG);
                }
            });
            if (!locIds.isEmpty() && HrmCompany.shiftLocationActive(company)) {
                int n = 0;
                for (Long assignment : jdbc.queryForList("SELECT sa.id FROM shift_assignments sa JOIN employees e ON e.id = sa.employee_id WHERE e.company_id = ? AND e.id IN (" + com.bosskin.core.db.ForeignKeyGraph.join(emps) + ") AND sa.work_date >= ? ORDER BY sa.id LIMIT 30", Long.class, ctx.companyId(), ctx.today())) {
                    try { tx.executeWithoutResult(st -> workShiftService.setLocation(assignment, ctx.companyId(), locIds.get(0))); n++; } catch (RuntimeException e) { break; }
                }
                ctx.count("shiftLocations", n);
            }
            ctx.count("workLocations", locIds.size());
        });

        // khung giờ tính công
        if (off.contains("TIME_BAND") || !HrmCompany.timeBandActive(company)) ctx.skip("timeBands", "feature_off");
        else section(ctx, "timeBands", () -> tx.executeWithoutResult(st -> {
            int n = 0;
            String[][] bands = {{"M_NGAY", vi ? "Giờ ban ngày" : "Daytime", "06:00", "22:00", "1"}, {"M_DEM", vi ? "Giờ ban đêm" : "Night time", "22:00", "06:00", "2"}};
            for (String[] b : bands) {
                if (exists("time_bands", ctx, b[0])) continue;
                TimeBandDTO.Upsert r = new TimeBandDTO.Upsert();
                r.setCode(b[0]); r.setName(b[1]); r.setStartTime(b[2]); r.setEndTime(b[3]); r.setSortOrder(Integer.valueOf(b[4])); r.setActive(true);
                Long id = timeBandService.create(ctx.companyId(), r).getId();
                ctx.mark("time_bands", id, DemoSeedContext.CATALOG);
                n++;
            }
            ctx.count("timeBands", n);
        }));

        // KPI: bộ kinh doanh, phân công 3 nhân viên kinh doanh, mục tiêu + bản ghi tháng trước và tháng này
        if (off.contains("KPI") || !HrmCompany.kpiActive(company)) ctx.skip("kpi", "feature_off");
        else if (exists("kpi_sets", ctx, "MKD")) ctx.skip("kpi MKD", "exists");
        else section(ctx, "kpi", () -> seedKpi(ctx, tx, admin, emps, vi, start));

        // lương sản phẩm: 2 sản phẩm + đơn giá + sản lượng của nhân viên bậc "Lương sản phẩm"
        if (off.contains("PIECE") || !HrmCompany.pieceActive(company)) ctx.skip("piece", "feature_off");
        else section(ctx, "piece", () -> seedPiece(ctx, tx, admin, emps.get(7), vi, start));

        // quy trình: một mẫu đơn "Đề nghị mua sắm" do quản trị duyệt
        if (off.contains("WORKFLOW") || !HrmCompany.workflowActive(company)) ctx.skip("workflow", "feature_off");
        else section(ctx, "workflow", () -> tx.executeWithoutResult(st -> {
            if (exists("workflow_templates", ctx, null)) return;
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("name", vi ? "Đề nghị mua sắm" : "Purchase request");
            m.put("description", vi ? "Đề nghị mua thiết bị, vật tư văn phòng" : "Request to buy equipment or supplies");
            m.put("active", true);
            m.put("fields", List.of(
                field("item", vi ? "Hạng mục cần mua" : "Item", "TEXT", true),
                field("amount", vi ? "Số tiền dự kiến" : "Estimated amount", "MONEY", true),
                field("needBy", vi ? "Cần trước ngày" : "Needed by", "DATE", false),
                field("reason", vi ? "Lý do" : "Reason", "TEXTAREA", false)));
            Map<String, Object> step = new LinkedHashMap<>();
            step.put("name", vi ? "Quản trị duyệt" : "Admin approval"); step.put("kind", "USER"); step.put("userId", admin.getId());
            m.put("steps", List.of(step));
            Long id = workflowTemplateService.create(admin, om.convertValue(m, WorkflowDTO.TemplateUpsert.class)).getId();
            ctx.mark("workflow_templates", id, DemoSeedContext.CATALOG);
            ctx.count("workflowTemplates", 1);
        }));

        // máy chấm công: một máy mẫu ở trạng thái TẮT (chưa kết nối) để xem màn hình + thẻ máy, không phát cảnh báo mất kết nối
        if (off.contains("TIMECLOCK")) ctx.skip("timeclock", "feature_off");
        else section(ctx, "timeclock", () -> tx.executeWithoutResult(st -> {
            String serial = "DEMO-" + ctx.companyCode() + "-1";
            if (!jdbc.queryForList("SELECT id FROM timeclock_devices WHERE serial_no = ?", Long.class, serial).isEmpty()) return;
            TimeclockDTO.DeviceUpsert r = new TimeclockDTO.DeviceUpsert();
            r.setVendor("ZK_ADMS");
            r.setSerialNo(serial);
            r.setName(vi ? "Máy chấm công cổng chính" : "Main gate time clock");
            r.setActive(false);
            Long id = timeclockService.createDevice(ctx.companyId(), r, ctx.adminUserId()).getId();
            ctx.mark("timeclock_devices", id, DemoSeedContext.CATALOG);
            ctx.count("timeclockDevices", 1);
        }));
    }

    private static Map<String, Object> field(String key, String label, String type, boolean required) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("key", key); m.put("label", label); m.put("type", type); m.put("required", required);
        return m;
    }

    private void seedKpi(DemoSeedContext ctx, TransactionTemplate tx, User admin, List<Long> emps, boolean vi, LocalDate start) {
        Map<String, Object> spec = new LinkedHashMap<>();
        spec.put("fields", List.of(kf("DOANHSO", vi ? "Doanh số" : "Sales", "MONEY", "SUM"), kf("HOPDONG", vi ? "Số hợp đồng" : "Contracts", "NUMBER", "COUNT")));
        spec.put("indicators", List.of(ki("DS", vi ? "Doanh số" : "Sales", "DOANHSO", "SUM", 70), ki("HD", vi ? "Số hợp đồng" : "Contracts", "HOPDONG", "COUNT", 30)));
        spec.put("scale", List.of(ks(100, 1.0, "A"), ks(90, 0.8, "B"), ks(70, 0.5, "C")));
        Map<String, Object> set = new LinkedHashMap<>();
        set.put("code", "MKD"); set.put("name", vi ? "KPI kinh doanh" : "Sales KPI"); set.put("periodType", "MONTHLY");
        set.put("calcMonths", List.of(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12)); set.put("active", true); set.put("selfEntry", false);
        set.put("viewRoleIds", List.of()); set.put("writeRoleIds", List.of()); set.put("spec", spec);
        Long[] setId = new Long[1];
        tx.executeWithoutResult(st -> {
            setId[0] = kpiService.createSet(admin, om.convertValue(set, KpiDTO.SetUpsert.class)).getId();
            ctx.mark("kpi_sets", setId[0], DemoSeedContext.CATALOG);
            ctx.markChildren("kpi_sets", setId[0]);
        });
        List<Long> sales = emps.subList(0, 3);
        int entries = 0;
        for (Long emp : sales) {
            KpiDTO.AssignmentUpsert a = new KpiDTO.AssignmentUpsert();
            a.setEmployeeId(emp); a.setFromDate(start);
            tx.executeWithoutResult(st -> kpiService.assign(admin, setId[0], a));
            for (LocalDate month : List.of(start, ctx.today().withDayOfMonth(1))) {
                KpiDTO.TargetUpsert t = new KpiDTO.TargetUpsert();
                t.setEmployeeId(emp); t.setYear(month.getYear()); t.setMonth(month.getMonthValue());
                t.setTargets(Map.of("DS", BigDecimal.valueOf(300_000_000L), "HD", BigDecimal.valueOf(10)));
                tx.executeWithoutResult(st -> kpiService.setTargets(admin, setId[0], t));
            }
            for (int d = 0; d < 6; d++) {
                LocalDate date = nextWeekday(start.plusDays(2L + d * 4L), ctx.today().minusDays(1));
                KpiDTO.EntryUpsert e = new KpiDTO.EntryUpsert();
                e.setEmployeeId(emp); e.setEntryDate(date);
                e.setValues(Map.of("DOANHSO", 25_000_000L + (emp % 7) * 4_000_000L + d * 3_500_000L, "HOPDONG", 1 + (d % 2)));
                try { tx.executeWithoutResult(st -> kpiService.createEntry(admin, setId[0], e)); entries++; }
                catch (RuntimeException ex) { log.warn("Dữ liệu mẫu: bản ghi KPI lỗi {}", describe(ex)); }
            }
        }
        ctx.count("kpiSets", 1);
        ctx.count("kpiEntries", entries);
    }

    private void seedPiece(DemoSeedContext ctx, TransactionTemplate tx, User admin, Long worker, boolean vi, LocalDate start) {
        Map<String, Long> prod = new LinkedHashMap<>();
        String[][] ps = vi ? new String[][]{{"GHE", "Ghế gỗ", "cái", "85000"}, {"BAN", "Bàn làm việc", "cái", "140000"}}
                           : new String[][]{{"GHE", "Wooden chair", "pcs", "85000"}, {"BAN", "Office desk", "pcs", "140000"}};
        for (String[] p : ps) {
            if (exists("piece_products", ctx, "M_" + p[0])) continue;
            tx.executeWithoutResult(st -> {
                PieceDTO.ProductUpsert r = new PieceDTO.ProductUpsert();
                r.setCode("M_" + p[0]); r.setName(p[1]); r.setUnit(p[2]); r.setActive(true);
                Long id = pieceService.createProduct(admin, r).getId();
                prod.put(p[0], id);
                ctx.mark("piece_products", id, DemoSeedContext.CATALOG);
                PieceDTO.PriceUpsert price = new PieceDTO.PriceUpsert();
                price.setEffectiveFrom(start.minusDays(30)); price.setPrice(new BigDecimal(p[3]));
                pieceService.addPrice(admin, id, price);
                ctx.markChildren("piece_products", id);
            });
        }
        if (prod.isEmpty()) return;
        int n = 0;
        List<Long> entryIds = new ArrayList<>();
        for (LocalDate d = start.plusDays(1); !d.isAfter(ctx.today().minusDays(1)); d = d.plusDays(1)) {
            if (d.getDayOfWeek() == DayOfWeek.SATURDAY || d.getDayOfWeek() == DayOfWeek.SUNDAY) continue;
            for (Map.Entry<String, Long> p : prod.entrySet()) {
                PieceDTO.EntryUpsert e = new PieceDTO.EntryUpsert();
                e.setEmployeeId(worker); e.setWorkDate(d); e.setProductId(p.getValue());
                e.setQuantity("GHE".equals(p.getKey()) ? 6 + (d.getDayOfMonth() % 4) : 3 + (d.getDayOfMonth() % 3));
                try {
                    Long id = tx.execute(st -> pieceService.createEntry(admin, e).getId());
                    entryIds.add(id);
                    n++;
                } catch (RuntimeException ex) { log.warn("Dữ liệu mẫu: sản lượng lỗi {}", describe(ex)); return; }
            }
        }
        // sản lượng cũ hơn 7 ngày được duyệt; 7 ngày gần nhất để chờ duyệt
        PieceDTO.BulkApproveRequest b = new PieceDTO.BulkApproveRequest();
        b.setFrom(start); b.setTo(ctx.today().minusDays(8)); b.setEmployeeIds(List.of(worker));
        try { tx.execute(st -> pieceService.approveBulk(admin, b)); } catch (RuntimeException ex) { log.warn("Dữ liệu mẫu: duyệt sản lượng lỗi {}", describe(ex)); }
        ctx.count("pieceProducts", prod.size());
        ctx.count("pieceEntries", n);
    }

    private static LocalDate nextWeekday(LocalDate d, LocalDate max) {
        while (d.getDayOfWeek() == DayOfWeek.SATURDAY || d.getDayOfWeek() == DayOfWeek.SUNDAY) d = d.plusDays(1);
        return d.isAfter(max) ? max : d;
    }

    private static Map<String, Object> kf(String code, String label, String type, String agg) {
        Map<String, Object> m = new LinkedHashMap<>(); m.put("code", code); m.put("label", label); m.put("type", type); m.put("agg", agg); return m;
    }
    private static Map<String, Object> ki(String code, String label, String field, String agg, int weight) {
        Map<String, Object> m = new LinkedHashMap<>(); m.put("code", code); m.put("label", label); m.put("field", field); m.put("agg", agg); m.put("weight", weight); return m;
    }
    private static Map<String, Object> ks(int from, double factor, String label) {
        Map<String, Object> m = new LinkedHashMap<>(); m.put("from", from); m.put("factor", factor); m.put("label", label); return m;
    }

    /** Đã có dòng cùng mã trong công ty (code == null: bất kỳ dòng nào của công ty). */
    private boolean exists(String table, DemoSeedContext ctx, String code) {
        String sql = "SELECT COUNT(*) FROM `" + table + "` WHERE company_id = ?" + (code != null ? " AND UPPER(code) = ?" : "");
        Integer n = code != null ? jdbc.queryForObject(sql, Integer.class, ctx.companyId(), code.toUpperCase()) : jdbc.queryForObject(sql, Integer.class, ctx.companyId());
        return n != null && n > 0;
    }

    private static String describe(RuntimeException e) {
        return e.getClass().getSimpleName() + (e instanceof ResponseStatusException r ? " " + r.getReason() : "");
    }

    private void section(DemoSeedContext ctx, String name, Runnable body) {
        try {
            body.run();
        } catch (RuntimeException e) {
            log.warn("Dữ liệu mẫu nhân sự (mở rộng): phần {} lỗi: {}", name, describe(e));
            ctx.skip(name, "error");
        }
    }
}
