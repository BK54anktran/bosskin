package com.bosskin.service.stock;

import com.bosskin.entity.account.User;
import com.bosskin.i18n.AppText;
import com.bosskin.repository.account.UserRepository;
import com.bosskin.service.notification.PushService;
import com.bosskin.service.warehouse.WhAccess;
import com.bosskin.warehouse.WarehouseFeatureModule;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.*;

/**
 * Thông báo đẩy khi hàng XUỐNG dưới mức tối thiểu của kho (đang ≥ mức, sau lần ghi sổ này &lt; mức) — chỉ lúc vượt ngưỡng, không lặp mỗi lần xuất.
 * Gọi trong giao dịch ghi sổ: người nhận (còn hoạt động, có {@code WAREHOUSE_MANAGE}, thấy kho đó) và nội dung được dựng ngay trong giao dịch,
 * việc đẩy chỉ chạy SAU KHI commit (ghi sổ lỗi thì không có thông báo) và lỗi gửi không bao giờ làm hỏng ghi sổ. Loại {@value #TYPE} không có công tắc riêng.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class StockAlertService {

    public static final String TYPE = "STOCK_LOW";
    private static final int SHOW_ITEMS = 3;

    /** Tồn của một (kho, hàng) trước và sau lần ghi sổ. */
    public record Change(long warehouseId, long itemId, BigDecimal before, BigDecimal after) {}

    private record Low(String warehouseCode, String itemCode, String itemName, String unit, BigDecimal quantity, BigDecimal min) {}

    private final NamedParameterJdbcTemplate named;
    private final UserRepository users;
    private final PushService push;
    private final WhAccess access;
    private final PlatformTransactionManager txManager;

    public void afterPost(Long companyId, Collection<Change> changes) {
        try {
            Map<Long, List<Low>> byWarehouse = lows(changes);
            if (byWarehouse.isEmpty()) return;
            Map<Long, List<User>> recipients = recipients(companyId, byWarehouse.keySet());
            // Trong afterCommit giao dịch cũ đã đóng nhưng vẫn gắn vào luồng: ghi hộp thư phải mở giao dịch MỚI, nếu không không được commit
            TransactionTemplate fresh = new TransactionTemplate(txManager);
            fresh.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
            Runnable send = () -> fresh.executeWithoutResult(st -> send(byWarehouse, recipients));
            if (TransactionSynchronizationManager.isSynchronizationActive()) {
                TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                    @Override public void afterCommit() { send.run(); }
                });
            } else {
                send.run();
            }
        } catch (RuntimeException e) {
            log.warn("Không dựng được thông báo hàng dưới mức tối thiểu: {}", e.toString());
        }
    }

    /** Các hàng vượt ngưỡng, gom theo kho. Hàng không đặt mức tối thiểu (hoặc mức 0) và sản phẩm có định mức (không có tồn riêng) bị bỏ qua. */
    private Map<Long, List<Low>> lows(Collection<Change> changes) {
        List<Change> crossed = new ArrayList<>();
        Set<Long> itemIds = new HashSet<>();
        for (Change c : changes) {
            if (c.after().compareTo(c.before()) < 0) { crossed.add(c); itemIds.add(c.itemId()); }
        }
        if (crossed.isEmpty()) return Map.of();
        Map<Long, Object[]> items = new HashMap<>();
        named.query("SELECT i.id, i.code, i.name, i.unit, i.min_stock FROM wh_items i WHERE i.id IN (:ids) AND i.min_stock IS NOT NULL AND i.min_stock > 0 "
            + "AND NOT EXISTS (SELECT 1 FROM wh_bom_lines b WHERE b.product_id = i.id)", new MapSqlParameterSource("ids", itemIds),
            rs -> { items.put(rs.getLong("id"), new Object[]{rs.getString("code"), rs.getString("name"), rs.getString("unit"), rs.getBigDecimal("min_stock")}); });
        Set<Long> whIds = new HashSet<>();
        for (Change c : crossed) whIds.add(c.warehouseId());
        Map<Long, String> codes = new HashMap<>();
        named.query("SELECT id, code FROM wh_warehouses WHERE id IN (:ids)", new MapSqlParameterSource("ids", whIds), rs -> { codes.put(rs.getLong("id"), rs.getString("code")); });
        Map<Long, List<Low>> out = new LinkedHashMap<>();
        for (Change c : crossed) {
            Object[] it = items.get(c.itemId());
            if (it == null) continue;
            BigDecimal min = (BigDecimal) it[3];
            if (c.before().compareTo(min) >= 0 && c.after().compareTo(min) < 0) {
                out.computeIfAbsent(c.warehouseId(), k -> new ArrayList<>()).add(new Low(codes.get(c.warehouseId()), (String) it[0], (String) it[1], (String) it[2], c.after(), min));
            }
        }
        return out;
    }

    private Map<Long, List<User>> recipients(Long companyId, Set<Long> warehouseIds) {
        Map<Long, List<User>> out = new HashMap<>();
        for (User u : users.findByCompanyId(companyId)) {
            if (!u.isEnabled() || !u.can(WarehouseFeatureModule.PERM_VIEW) || !u.can(WarehouseFeatureModule.PERM_MANAGE)) continue;
            Set<Long> visible = access.visibleWarehouseIds(u);
            for (Long w : warehouseIds) if (visible == null || visible.contains(w)) out.computeIfAbsent(w, k -> new ArrayList<>()).add(u);
        }
        return out;
    }

    private void send(Map<Long, List<Low>> byWarehouse, Map<Long, List<User>> recipients) {
        for (Map.Entry<Long, List<Low>> e : byWarehouse.entrySet()) {
            List<Low> list = e.getValue();
            for (User u : recipients.getOrDefault(e.getKey(), List.of())) {
                try {
                    Locale loc = AppText.localeOf(u.getLanguage());
                    Low first = list.get(0);
                    String body;
                    if (list.size() == 1) {
                        body = AppText.msgIn(loc, "warehouse.push.low.one", first.itemName(), first.itemCode(), first.warehouseCode(), fmt(first.quantity()), first.unit(), fmt(first.min()));
                    } else {
                        String names = String.join(", ", list.stream().limit(SHOW_ITEMS).map(Low::itemCode).toList());
                        body = AppText.msgIn(loc, "warehouse.push.low.many", list.size(), first.warehouseCode(), names);
                    }
                    push.notifyUser(u, TYPE, AppText.msgIn(loc, "warehouse.push.low.title"), body, Map.of("warehouseId", String.valueOf(e.getKey())));
                } catch (RuntimeException ex) {
                    log.warn("Gửi thông báo hàng dưới mức tối thiểu cho tài khoản {} lỗi: {}", u.getId(), ex.toString());
                }
            }
        }
    }

    private static String fmt(BigDecimal v) { return v.stripTrailingZeros().toPlainString(); }
}
