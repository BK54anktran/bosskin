package com.bosskin.service.company;
import com.bosskin.service.storage.DocumentStorageService;


import com.bosskin.core.CompanyPurgeHook;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.*;

/**
 * Xoá HẲN toàn bộ dữ liệu của MỘT công ty (không hoàn tác), dùng cho tự xoá theo thời hạn lưu ({@link RetentionService}).
 *
 * <p>Không liệt kê bảng bằng tay (sẽ lỗi thời khi thêm bảng): đọc đồ thị khoá ngoại từ {@code information_schema} lúc chạy.
 * Bảng "thuộc công ty" = có cột {@code company_id}, hoặc có khoá ngoại tới một bảng thuộc công ty (đi tiếp theo từng tầng).
 * Xoá từ tầng sâu nhất lên (con trước, cha sau) để điều kiện chọn dòng còn tìm được cha; cả lượt chạy trong MỘT giao dịch với
 * kiểm tra khoá ngoại tạm tắt trong phiên đó (vì có vòng tham chiếu giữa các bảng, vd. tài khoản ↔ người), lỗi giữa chừng → huỷ hết.
 * Sau cùng dòng {@code companies} chỉ còn mã + đuôi email, mọi thông tin liên hệ bị xoá, {@code purged_at} được ghi.
 * Bảng dùng chung mọi công ty (permissions, tax_policies, flyway…) và đăng ký dùng thử không bị đụng ở đây.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CompanyPurgeService {

    /** Bảng không bao giờ xoá theo công ty. */
    static final Set<String> SKIP = Set.of("companies", "flyway_schema_history", "permissions", "tax_policies", "system_admins",
        "trial_signups", "trial_requests",
        // Chứng từ kế toán (đề nghị thanh toán) giữ lại khi công ty bị xoá dữ liệu; company_ref_id không phải khoá ngoại nên các bảng này vốn không bị quét,
        // khai báo ở đây để ý đồ rõ ràng và không bị thêm khoá ngoại sau này kéo vào việc xoá
        "payment_requests", "payment_request_lines", "payment_request_counters", "billing_items");

    public record Result(int tables, long rows, int files, Map<String, Long> perTable) {}

    private final JdbcTemplate jdbc;
    private final DocumentStorageService storage;
    private final java.util.List<CompanyPurgeHook> hooks;

    /** Câu DELETE theo thứ tự thực thi (tầng sâu trước) cho công ty {@code cid}; chỉ sinh câu lệnh, không chạy. */
    List<Map.Entry<String, String>> plan(long cid) {
        Set<String> baseTables = new HashSet<>(jdbc.queryForList(
            "SELECT TABLE_NAME FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_TYPE = 'BASE TABLE'", String.class));
        Set<String> direct = new HashSet<>(jdbc.queryForList(
            "SELECT TABLE_NAME FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND COLUMN_NAME = 'company_id'", String.class));
        direct.retainAll(baseTables);
        direct.removeAll(SKIP);
        List<Map<String, Object>> fks = jdbc.queryForList(
            "SELECT TABLE_NAME t, COLUMN_NAME c, REFERENCED_TABLE_NAME r, REFERENCED_COLUMN_NAME rc FROM information_schema.KEY_COLUMN_USAGE " +
                "WHERE TABLE_SCHEMA = DATABASE() AND REFERENCED_TABLE_NAME IS NOT NULL ORDER BY TABLE_NAME, COLUMN_NAME");

        Map<String, String> pred = new LinkedHashMap<>();
        Map<String, Integer> depth = new HashMap<>();
        for (String t : new TreeSet<>(direct)) { pred.put(t, "`company_id` = " + cid); depth.put(t, 0); }
        boolean changed = true;
        while (changed) {
            changed = false;
            for (Map<String, Object> fk : fks) {
                String t = (String) fk.get("t"), c = (String) fk.get("c"), r = (String) fk.get("r"), rc = (String) fk.get("rc");
                if (pred.containsKey(t) || SKIP.contains(t) || !baseTables.contains(t) || !pred.containsKey(r)) continue;
                pred.put(t, "`" + c + "` IN (SELECT `" + rc + "` FROM `" + r + "` WHERE " + pred.get(r) + ")");
                depth.put(t, depth.get(r) + 1);
                changed = true;
            }
        }
        List<String> order = new ArrayList<>(pred.keySet());
        order.sort(Comparator.<String>comparingInt(depth::get).reversed().thenComparing(Comparator.naturalOrder()));
        List<Map.Entry<String, String>> out = new ArrayList<>();
        for (String t : order) out.add(Map.entry(t, "DELETE FROM `" + t + "` WHERE " + pred.get(t)));
        return out;
    }

    /** Xoá toàn bộ dữ liệu công ty rồi dọn tệp. Ném lỗi (đã huỷ giao dịch) nếu có bất kỳ câu lệnh nào lỗi. */
    public Result purge(long companyId) {
        List<Map.Entry<String, String>> stmts = plan(companyId);
        Map<String, Long> per = new LinkedHashMap<>();
        jdbc.execute((java.sql.Connection con) -> {
            boolean oldAuto = con.getAutoCommit();
            con.setAutoCommit(false);
            try (Statement st = con.createStatement()) {
                st.execute("SET FOREIGN_KEY_CHECKS = 0");
                for (Map.Entry<String, String> e : stmts) {
                    long n = st.executeUpdate(e.getValue());
                    if (n > 0) per.put(e.getKey(), n);
                }
                st.executeUpdate("DELETE FROM `trial_signups` WHERE `company_id` = " + companyId);
                st.executeUpdate("UPDATE `companies` SET `name` = `code`, `logo` = NULL, `address` = NULL, `phone` = NULL, `email` = NULL, `signup_email` = NULL, " +
                    "`active` = 0, `purged_at` = NOW(6) WHERE `id` = " + companyId);
                // Cột riêng của module trên dòng công ty (vd. vị trí chấm công) do module ẩn danh nốt
                for (CompanyPurgeHook hook : hooks) for (String sql : hook.anonymizeSql(companyId)) st.executeUpdate(sql);
                st.execute("SET FOREIGN_KEY_CHECKS = 1");
                con.commit();
            } catch (SQLException | RuntimeException ex) {
                con.rollback();
                throw ex;
            } finally {
                try (Statement st = con.createStatement()) { st.execute("SET FOREIGN_KEY_CHECKS = 1"); } catch (SQLException ignore) { }
                con.setAutoCommit(oldAuto);
            }
            return null;
        });
        int files = storage.deleteCompanyFiles(companyId);
        long rows = per.values().stream().mapToLong(Long::longValue).sum();
        log.info("Đã xoá dữ liệu công ty id={}: {} dòng / {} bảng, {} tệp", companyId, rows, per.size(), files);
        return new Result(per.size(), rows, files, per);
    }
}
