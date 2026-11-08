package com.bosskin.core.db;

import org.springframework.jdbc.core.JdbcTemplate;

import java.util.*;

/**
 * Đồ thị khoá ngoại đọc từ {@code information_schema} lúc chạy. Từ vài "dòng gốc" (bảng → điều kiện SQL) đi theo mọi khoá ngoại
 * ngược chiều (bảng con tham chiếu bảng cha) tới các dòng của bảng khác, gom id THẬT của từng dòng (không ghép điều kiện lồng nhau,
 * nên không phình theo độ sâu) rồi trả về thứ tự xoá an toàn: bảng con trước, bảng cha sau.
 * Khoá ngoại trỏ về chính bảng đó (vd. {@code manager_id}) KHÔNG được đi theo — dòng của người khác chỉ trỏ tới dòng bị xoá
 * thì được gỡ liên kết ({@link Plan#selfRefs}) chứ không bị xoá theo.
 */
public final class ForeignKeyGraph {
    private ForeignKeyGraph() {}

    /** Bảng không bao giờ bị xoá theo đồ thị (dữ liệu dùng chung mọi công ty hoặc chính bảng dấu). */
    private static final Set<String> SKIP = Set.of("companies", "flyway_schema_history", "permissions", "tax_policies", "system_admins",
        "trial_signups", "trial_requests", "demo_data_marks", "demo_data_runs");
    private static final int CHUNK = 500;

    /** Một bước xoá: bảng có cột {@code id} thì xoá theo id; bảng không có thì xoá theo cột khoá ngoại {@code column}. */
    public record Action(String table, String column, List<Long> ids, int depth) {
        public boolean byId() { return column == null; }
    }
    public record SelfRef(String table, String column) {}
    public record Plan(List<Action> actions, List<SelfRef> selfRefs, Map<String, List<Long>> idsByTable) {}

    public static Plan plan(JdbcTemplate jdbc, Map<String, String> roots) {
        Set<String> baseTables = new HashSet<>(jdbc.queryForList(
            "SELECT TABLE_NAME FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_TYPE = 'BASE TABLE'", String.class));
        Set<String> withId = new HashSet<>(jdbc.queryForList(
            "SELECT TABLE_NAME FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND COLUMN_NAME = 'id' AND COLUMN_KEY = 'PRI'", String.class));
        List<Map<String, Object>> fks = jdbc.queryForList(
            "SELECT TABLE_NAME t, COLUMN_NAME c, REFERENCED_TABLE_NAME r FROM information_schema.KEY_COLUMN_USAGE " +
                "WHERE TABLE_SCHEMA = DATABASE() AND REFERENCED_TABLE_NAME IS NOT NULL AND REFERENCED_COLUMN_NAME = 'id' ORDER BY TABLE_NAME, COLUMN_NAME");

        Map<String, Set<Long>> ids = new LinkedHashMap<>();
        Map<String, Integer> depth = new HashMap<>();
        Map<String, Set<Long>> keylessSeen = new LinkedHashMap<>(); // "bảng\0cột" → id cha đã gặp
        Deque<String> queue = new ArrayDeque<>();
        Map<String, Set<Long>> pending = new HashMap<>();
        for (Map.Entry<String, String> e : roots.entrySet()) {
            List<Long> found = jdbc.queryForList("SELECT id FROM `" + e.getKey() + "` WHERE " + e.getValue(), Long.class);
            if (found.isEmpty()) continue;
            ids.computeIfAbsent(e.getKey(), k -> new LinkedHashSet<>()).addAll(found);
            depth.put(e.getKey(), 0);
            pending.computeIfAbsent(e.getKey(), k -> new LinkedHashSet<>()).addAll(found);
            queue.add(e.getKey());
        }
        List<SelfRef> selfRefs = new ArrayList<>();
        Set<String> selfSeen = new HashSet<>();
        int guard = 0;
        while (!queue.isEmpty() && guard++ < 20_000) {
            String r = queue.poll();
            Set<Long> delta = pending.remove(r);
            if (delta == null || delta.isEmpty()) continue;
            for (Map<String, Object> fk : fks) {
                if (!r.equals(fk.get("r"))) continue;
                String t = (String) fk.get("t"), c = (String) fk.get("c");
                if (SKIP.contains(t) || !baseTables.contains(t)) continue;
                if (t.equals(r)) { if (selfSeen.add(t + "." + c)) selfRefs.add(new SelfRef(t, c)); continue; }
                int d = depth.getOrDefault(r, 0) + 1;
                if (withId.contains(t)) {
                    Set<Long> have = ids.computeIfAbsent(t, k -> new LinkedHashSet<>());
                    Set<Long> fresh = new LinkedHashSet<>();
                    for (List<Long> part : chunks(delta)) {
                        for (Long id : jdbc.queryForList("SELECT id FROM `" + t + "` WHERE `" + c + "` IN (" + join(part) + ")", Long.class)) {
                            if (have.add(id)) fresh.add(id);
                        }
                    }
                    if (!fresh.isEmpty() || depth.getOrDefault(t, -1) < d) {
                        depth.merge(t, d, Math::max);
                        if (!fresh.isEmpty()) { pending.computeIfAbsent(t, k -> new LinkedHashSet<>()).addAll(fresh); queue.add(t); }
                    }
                } else {
                    Set<Long> seen = keylessSeen.computeIfAbsent(t + "\0" + c, k -> new LinkedHashSet<>());
                    seen.addAll(delta);
                    depth.merge(t + "\0" + c, d, Math::max);
                }
            }
        }
        List<Action> actions = new ArrayList<>();
        for (Map.Entry<String, Set<Long>> e : ids.entrySet()) actions.add(new Action(e.getKey(), null, new ArrayList<>(e.getValue()), depth.getOrDefault(e.getKey(), 0)));
        for (Map.Entry<String, Set<Long>> e : keylessSeen.entrySet()) {
            String[] tc = e.getKey().split("\0");
            actions.add(new Action(tc[0], tc[1], new ArrayList<>(e.getValue()), depth.getOrDefault(e.getKey(), 1)));
        }
        actions.sort(Comparator.comparingInt(Action::depth).reversed().thenComparing(Action::table));
        Map<String, List<Long>> byTable = new LinkedHashMap<>();
        for (Map.Entry<String, Set<Long>> e : ids.entrySet()) byTable.put(e.getKey(), new ArrayList<>(e.getValue()));
        return new Plan(actions, selfRefs, byTable);
    }

    public static List<List<Long>> chunks(Collection<Long> all) {
        List<List<Long>> out = new ArrayList<>();
        List<Long> cur = new ArrayList<>();
        for (Long id : all) { cur.add(id); if (cur.size() == CHUNK) { out.add(cur); cur = new ArrayList<>(); } }
        if (!cur.isEmpty()) out.add(cur);
        return out;
    }

    public static String join(Collection<Long> ids) {
        StringBuilder sb = new StringBuilder();
        for (Long id : ids) { if (sb.length() > 0) sb.append(','); sb.append(id.longValue()); }
        return sb.toString();
    }
}
