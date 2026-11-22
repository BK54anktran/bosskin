package com.bosskin.service.demo;

import com.bosskin.util.AppJson;
import com.bosskin.core.DemoDataProvider;
import com.bosskin.core.DemoSeedContext;
import com.bosskin.core.db.ForeignKeyGraph;
import com.bosskin.entity.company.Company;
import com.bosskin.repository.company.CompanyRepository;
import tools.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Dữ liệu mẫu cho công ty (08/11/2026): sinh nền bằng các {@link DemoDataProvider} của từng module, ghi dấu dòng gốc ở
 * {@code demo_data_marks}, xoá đúng những dòng đó. Chống bấm hai lần bằng {@code demo_data_runs} (mỗi công ty một dòng).
 */
@Service
@Slf4j
public class DemoDataService {
    private final JdbcTemplate jdbc;
    private final List<DemoDataProvider> providers;
    private final CompanyRepository companyRepository;
    private final PlatformTransactionManager txm;
    private final ObjectMapper om = AppJson.MAPPER;
    private final ExecutorService executor = Executors.newFixedThreadPool(2, r -> {
        Thread t = new Thread(r, "demo-data");
        t.setDaemon(true);
        return t;
    });

    public DemoDataService(JdbcTemplate jdbc, List<DemoDataProvider> providers, CompanyRepository companyRepository,
                           PlatformTransactionManager txm) {
        this.jdbc = jdbc;
        this.providers = providers;
        this.companyRepository = companyRepository;
        this.txm = txm;
    }

    // ── trạng thái ──────────────────────────────────────────────────────

    public record Status(boolean present, String status, Map<String, Object> summary, String errorCode, LocalDateTime startedAt) {}

    @SuppressWarnings("unchecked")
    public Status status(long companyId) {
        boolean present = marksCount(companyId) > 0;
        List<Map<String, Object>> rows = jdbc.queryForList(
            "SELECT status, summary_json, error_code, started_at FROM demo_data_runs WHERE company_id = ?", companyId);
        if (rows.isEmpty()) return new Status(present, present ? "DONE" : "NONE", Map.of(), null, null);
        Map<String, Object> r = rows.get(0);
        Map<String, Object> summary = Map.of();
        try {
            if (r.get("summary_json") != null) summary = om.readValue((String) r.get("summary_json"), Map.class);
        } catch (Exception ignore) { /* tóm tắt hỏng không làm hỏng trạng thái */ }
        Object ts = r.get("started_at");
        LocalDateTime started = ts instanceof LocalDateTime l ? l : ts instanceof java.sql.Timestamp t ? t.toLocalDateTime() : null;
        return new Status(present, (String) r.get("status"), summary, (String) r.get("error_code"), started);
    }

    private long marksCount(long companyId) {
        Long n = jdbc.queryForObject("SELECT COUNT(*) FROM demo_data_marks WHERE company_id = ?", Long.class, companyId);
        return n == null ? 0 : n;
    }

    // ── sinh ───────────────────────────────────────────────────────────

    /** Nhận lượt chạy (409 nếu đang chạy hoặc đã có dữ liệu mẫu) rồi sinh nền. Trả về ngay. */
    public void startSeed(long companyId, Long byUserId, Locale locale, boolean newCompany) {
        if (providers.isEmpty()) throw new ResponseStatusException(HttpStatus.CONFLICT, "error.demo.unavailable");
        Company company = companyRepository.findById(companyId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.company.not_found"));
        if (company.getPurgedAt() != null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "error.company.not_found");
        if (marksCount(companyId) > 0) throw new ResponseStatusException(HttpStatus.CONFLICT, "error.demo.already_present");
        claim(companyId, byUserId, "RUNNING");
        executor.submit(() -> runSeed(companyId, locale, newCompany));
    }

    /** Nhận lượt (RUNNING hoặc CLEARING) bằng một câu UPDATE có điều kiện, trong giao dịch riêng (không phụ thuộc giao dịch của nơi gọi). Lượt treo quá 30 phút coi là đã hỏng. */
    private void claim(long companyId, Long byUserId, String status) {
        TransactionTemplate own = new TransactionTemplate(txm);
        own.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        Boolean ok = own.execute(st -> {
            LocalDateTime now = LocalDateTime.now();
            int claimed = jdbc.update(
                "UPDATE demo_data_runs SET status = ?, by_user_id = ?, started_at = ?, finished_at = NULL, summary_json = NULL, error_code = NULL " +
                    "WHERE company_id = ? AND (status NOT IN ('RUNNING', 'CLEARING') OR started_at < ?)", status, byUserId, now, companyId, now.minusMinutes(30));
            if (claimed > 0) return true;
            try {
                jdbc.update("INSERT INTO demo_data_runs (company_id, status, by_user_id, started_at) VALUES (?, ?, ?, ?)", companyId, status, byUserId, now);
                return true;
            } catch (DataAccessException dup) {
                return false;
            }
        });
        if (!Boolean.TRUE.equals(ok)) throw new ResponseStatusException(HttpStatus.CONFLICT, "error.demo.running");
    }

    /** Khởi động lại giữa lúc đang sinh / xoá thì dòng lượt chạy còn kẹt: đánh dấu hỏng để lần sau thêm / xoá được. */
    @org.springframework.context.event.EventListener(org.springframework.boot.context.event.ApplicationReadyEvent.class)
    public void recoverInterruptedRuns() {
        try {
            int n = jdbc.update("UPDATE demo_data_runs SET status = 'FAILED', error_code = 'error.demo.interrupted', finished_at = ? WHERE status IN ('RUNNING', 'CLEARING')", LocalDateTime.now());
            if (n > 0) log.warn("Dữ liệu mẫu: {} lượt chạy dở dang trước khi khởi động lại đã được đánh dấu hỏng", n);
        } catch (RuntimeException e) {
            log.warn("Không khôi phục được lượt dữ liệu mẫu dở dang: {}", e.getClass().getSimpleName());
        }
    }

    private void runSeed(long companyId, Locale locale, boolean newCompany) {
        Map<String, Object> summary = new LinkedHashMap<>();
        Map<String, Integer> counts = new LinkedHashMap<>();
        List<String> skipped = new ArrayList<>();
        String error = null;
        try {
            Company company = companyRepository.findById(companyId).orElseThrow();
            ZoneId zone = ZoneId.of(company.getTimezone());
            // tài khoản đầu tiên của công ty là quản trị viên lập cùng lúc với công ty
            Long admin = jdbc.queryForObject(
                "SELECT MIN(id) FROM users WHERE company_id = ?", Long.class, companyId);
            if (admin == null) throw new IllegalStateException("no_admin");
            DemoSeedContext ctx = new Ctx(companyId, admin, locale, LocalDate.now(zone), company.getCode(), newCompany, counts, skipped);
            for (DemoDataProvider p : providers) {
                try {
                    p.seed(ctx);
                } catch (RuntimeException e) {
                    log.warn("Dữ liệu mẫu module {} lỗi: {}", p.module(), e.getClass().getSimpleName());
                    skipped.add(p.module() + ": error");
                    error = "error.demo.seed_failed";
                }
            }
        } catch (RuntimeException e) {
            log.warn("Dữ liệu mẫu công ty {} lỗi: {}", companyId, e.getClass().getSimpleName());
            error = "error.demo.seed_failed";
        }
        summary.put("created", counts);
        summary.put("skipped", skipped);
        try {
            jdbc.update("UPDATE demo_data_runs SET status = ?, finished_at = ?, summary_json = ?, error_code = ? WHERE company_id = ?",
                error != null && counts.isEmpty() ? "FAILED" : "DONE", LocalDateTime.now(), om.writeValueAsString(summary), error, companyId);
        } catch (Exception e) {
            log.warn("Không ghi được kết quả dữ liệu mẫu công ty {}", companyId);
        }
    }

    private final class Ctx implements DemoSeedContext {
        private final long companyId, admin;
        private final Locale locale;
        private final LocalDate today;
        private final String code;
        private final boolean newCompany;
        private final Map<String, Integer> counts;
        private final List<String> skipped;

        Ctx(long companyId, long admin, Locale locale, LocalDate today, String code, boolean newCompany, Map<String, Integer> counts, List<String> skipped) {
            this.companyId = companyId; this.admin = admin; this.locale = locale; this.today = today; this.code = code; this.newCompany = newCompany;
            this.counts = counts; this.skipped = skipped;
        }
        @Override public long companyId() { return companyId; }
        @Override public long adminUserId() { return admin; }
        @Override public Locale locale() { return locale; }
        @Override public LocalDate today() { return today; }
        @Override public String companyCode() { return code; }
        @Override public boolean newCompany() { return newCompany; }
        @Override public void mark(String table, Long id, String kind) {
            jdbc.update("INSERT INTO demo_data_marks (company_id, table_name, row_id, kind, marked_at) VALUES (?, ?, ?, ?, ?)",
                companyId, table, id, kind, LocalDateTime.now());
        }
        @Override public void markChildren(String table, Long id) {
            for (Map<String, Object> ref : jdbc.queryForList(
                "SELECT TABLE_NAME t, COLUMN_NAME c FROM information_schema.KEY_COLUMN_USAGE WHERE TABLE_SCHEMA = DATABASE() AND REFERENCED_TABLE_NAME = ? AND REFERENCED_COLUMN_NAME = 'id'", table)) {
                String t = (String) ref.get("t");
                Integer hasId = jdbc.queryForObject("SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ? AND COLUMN_NAME = 'id' AND COLUMN_KEY = 'PRI'", Integer.class, t);
                if (hasId == null || hasId == 0) continue;
                for (Long childId : jdbc.queryForList("SELECT id FROM `" + t + "` WHERE `" + ref.get("c") + "` = ?", Long.class, id)) {
                    jdbc.update("INSERT IGNORE INTO demo_data_marks (company_id, table_name, row_id, kind, marked_at) VALUES (?, ?, ?, 'DERIVED', ?)",
                        companyId, t, childId, LocalDateTime.now());
                }
            }
        }
        @Override public void skip(String section, String reason) { skipped.add(section + ": " + reason); }
        @Override public void count(String what, int n) { counts.merge(what, n, Integer::sum); }
    }

    // ── xoá ────────────────────────────────────────────────────────────

    public record ClearPlan(Map<String, Long> delete, List<String> kept) {}
    public record ClearResult(Map<String, Long> deleted, List<String> kept) {}

    private ForeignKeyGraph.Plan ownerPlan(long companyId) {
        Map<String, List<Long>> ids = new LinkedHashMap<>();
        for (Map<String, Object> m : jdbc.queryForList(
            "SELECT table_name t, row_id r FROM demo_data_marks WHERE company_id = ? AND kind = 'OWNER'", companyId)) {
            ids.computeIfAbsent((String) m.get("t"), k -> new ArrayList<>()).add(((Number) m.get("r")).longValue());
        }
        if (ids.isEmpty()) return new ForeignKeyGraph.Plan(List.of(), List.of(), Map.of());
        Map<String, String> roots = new LinkedHashMap<>();
        for (Map.Entry<String, List<Long>> e : ids.entrySet()) roots.put(e.getKey(), "`id` IN (" + ForeignKeyGraph.join(e.getValue()) + ")");
        for (DemoDataProvider p : providers) {
            for (Map.Entry<String, String> x : p.extraRoots(ids).entrySet()) roots.merge(x.getKey(), x.getValue(), (a, b) -> a + " OR " + b);
        }
        return ForeignKeyGraph.plan(jdbc, roots);
    }

    /** Số dòng sẽ xoá + các mục danh mục đã bị sửa (sẽ được giữ lại) — cho hộp xác nhận. Mục đang được dữ liệu khác của khách dùng chỉ biết lúc xoá. */
    public ClearPlan preview(long companyId) {
        Map<String, Long> del = new LinkedHashMap<>();
        for (ForeignKeyGraph.Action a : ownerPlan(companyId).actions()) {
            long n = a.byId() ? a.ids().size() : countBy(a);
            if (n > 0) del.merge(a.table(), n, Long::sum);
        }
        List<String> kept = new ArrayList<>();
        for (Map<String, Object> m : catalogMarks(companyId)) {
            String why = catalogKeepReason(m);
            if (why != null) kept.add(m.get("t") + "#" + m.get("r") + ": " + why);
            else del.merge((String) m.get("t"), 1L, Long::sum);
        }
        return new ClearPlan(del, kept);
    }

    private long countBy(ForeignKeyGraph.Action a) {
        long total = 0;
        for (List<Long> part : ForeignKeyGraph.chunks(a.ids())) {
            Long n = jdbc.queryForObject("SELECT COUNT(*) FROM `" + a.table() + "` WHERE `" + a.column() + "` IN (" + ForeignKeyGraph.join(part) + ")", Long.class);
            if (n != null) total += n;
        }
        return total;
    }

    private List<Map<String, Object>> catalogMarks(long companyId) {
        return jdbc.queryForList("SELECT table_name t, row_id r, marked_at m FROM demo_data_marks WHERE company_id = ? AND kind = 'CATALOG' ORDER BY id DESC", companyId);
    }

    /** Lý do phải giữ một dòng danh mục, hoặc null nếu xoá được. Chưa tính các dòng sẽ bị xoá theo OWNER (đã xoá trước khi gọi). */
    private String catalogKeepReason(Map<String, Object> mark) {
        String table = (String) mark.get("t");
        long id = ((Number) mark.get("r")).longValue();
        Integer has = jdbc.queryForObject("SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ? AND COLUMN_NAME = 'updated_at'", Integer.class, table);
        if (has != null && has > 0) {
            Integer edited = jdbc.queryForObject("SELECT COUNT(*) FROM `" + table + "` WHERE id = ? AND updated_at > DATE_ADD(?, INTERVAL 60 SECOND)",
                Integer.class, id, mark.get("m"));
            if (edited != null && edited > 0) return "edited";
        }
        return null;
    }

    public ClearResult clear(long companyId) {
        claim(companyId, null, "CLEARING"); // chặn thêm / xoá chạy cùng lúc
        try {
            return doClear(companyId);
        } catch (RuntimeException e) {
            jdbc.update("UPDATE demo_data_runs SET status = 'FAILED', error_code = 'error.demo.clear_failed', finished_at = ? WHERE company_id = ?", LocalDateTime.now(), companyId);
            throw e;
        }
    }

    private ClearResult doClear(long companyId) {
        Map<String, Long> deleted = new LinkedHashMap<>();
        List<String> kept = new ArrayList<>();
        TransactionTemplate tx = new TransactionTemplate(txm);
        // 1. dòng gốc (OWNER) và mọi thứ treo dưới chúng — một giao dịch, kiểm tra khoá ngoại BẬT: lỗi thì huỷ hết
        ForeignKeyGraph.Plan plan = ownerPlan(companyId);
        tx.executeWithoutResult(st -> {
            // dòng của NGƯỜI KHÁC chỉ trỏ tới dòng bị xoá (quản lý trực tiếp, quản lý phòng ban…): gỡ liên kết, không xoá
            for (ForeignKeyGraph.NullRef ref : plan.nullRefs()) {
                List<Long> gone = plan.idsByTable().getOrDefault(ref.refTable(), List.of());
                for (List<Long> part : ForeignKeyGraph.chunks(gone)) {
                    String in = ForeignKeyGraph.join(part);
                    jdbc.update("UPDATE `" + ref.table() + "` SET `" + ref.column() + "` = NULL WHERE `" + ref.column() + "` IN (" + in + ")");
                }
            }
            for (ForeignKeyGraph.Action a : plan.actions()) {
                for (List<Long> part : ForeignKeyGraph.chunks(a.ids())) {
                    String col = a.byId() ? "id" : a.column();
                    int n = jdbc.update("DELETE FROM `" + a.table() + "` WHERE `" + col + "` IN (" + ForeignKeyGraph.join(part) + ")");
                    if (n > 0) deleted.merge(a.table(), (long) n, Long::sum);
                }
            }
        });
        // 2. danh mục: chỉ xoá khi chưa ai tham chiếu và chưa bị sửa; mỗi dòng một giao dịch riêng
        TransactionTemplate each = new TransactionTemplate(txm);
        each.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        Map<String, List<Long>> derived = derivedMarks(companyId);
        for (Map<String, Object> m : catalogMarks(companyId)) {
            String table = (String) m.get("t");
            long id = ((Number) m.get("r")).longValue();
            String why = catalogKeepReason(m);
            if (why == null) why = referencedBy(table, id, derived);
            if (why != null) { kept.add(table + "#" + id + ": " + why); continue; }
            try {
                Integer n = each.execute(st -> {
                    // dòng con do chính bộ sinh tạo kèm (đánh dấu DERIVED) xoá trước
                    for (Map<String, Object> ref : refsTo(table)) {
                        List<Long> ids = derived.get((String) ref.get("t"));
                        if (ids == null || ids.isEmpty()) continue;
                        jdbc.update("DELETE FROM `" + ref.get("t") + "` WHERE `" + ref.get("c") + "` = ? AND id IN (" + ForeignKeyGraph.join(ids) + ")", id);
                    }
                    return jdbc.update("DELETE FROM `" + table + "` WHERE id = ?", id);
                });
                if (n != null && n > 0) deleted.merge(table, (long) n, Long::sum);
            } catch (DataAccessException e) {
                kept.add(table + "#" + id + ": in_use");
            }
        }
        // 3. bỏ dấu (dòng được giữ từ giờ là dữ liệu của khách) và bản ghi lượt chạy
        jdbc.update("DELETE FROM demo_data_marks WHERE company_id = ?", companyId);
        jdbc.update("DELETE FROM demo_data_runs WHERE company_id = ?", companyId);
        return new ClearResult(deleted, kept);
    }

    private List<Map<String, Object>> refsTo(String table) {
        return jdbc.queryForList(
            "SELECT TABLE_NAME t, COLUMN_NAME c FROM information_schema.KEY_COLUMN_USAGE WHERE TABLE_SCHEMA = DATABASE() AND REFERENCED_TABLE_NAME = ? AND REFERENCED_COLUMN_NAME = 'id'", table);
    }

    private Map<String, List<Long>> derivedMarks(long companyId) {
        Map<String, List<Long>> out = new LinkedHashMap<>();
        for (Map<String, Object> m : jdbc.queryForList("SELECT table_name t, row_id r FROM demo_data_marks WHERE company_id = ? AND kind = 'DERIVED'", companyId)) {
            out.computeIfAbsent((String) m.get("t"), k -> new ArrayList<>()).add(((Number) m.get("r")).longValue());
        }
        return out;
    }

    /** Có dòng nào KHÁC (không phải dòng con do bộ sinh tạo kèm) đang tham chiếu tới dòng này qua khoá ngoại không? */
    private String referencedBy(String table, long id, Map<String, List<Long>> derived) {
        for (DemoDataProvider p : providers) if (p.inUse(table, id)) return "in_use"; // tham chiếu bằng cột số không có khoá ngoại
        for (Map<String, Object> r : refsTo(table)) {
            List<Long> own = derived.get((String) r.get("t"));
            String except = own == null || own.isEmpty() ? "" : " AND id NOT IN (" + ForeignKeyGraph.join(own) + ")";
            Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM `" + r.get("t") + "` WHERE `" + r.get("c") + "` = ?" + except, Integer.class, id);
            if (n != null && n > 0) return "in_use";
        }
        return null;
    }
}
