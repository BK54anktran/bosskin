package com.bosskin.core;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.IsoFields;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;

/**
 * Phép tính thuần của Kho (không Spring, không DB): giá vốn bình quân di động, tách định mức BOM, mức dùng thực tế, chia kỳ báo cáo.
 * Thiết kế: docs/thiet-ke/warehouse.md mục 2 ("Giá vốn bình quân di động", "Mức dùng thực tế và cảnh báo").
 */
public final class StockMath {

    public static final int QTY_SCALE = 3;
    public static final int COST_SCALE = 4;

    private StockMath() {}

    /** Tồn + giá vốn của một (kho, hàng). {@code known} = false: chưa có giá vốn (hàng chưa từng nhập, giá đang là giá tạm). */
    public record State(BigDecimal quantity, BigDecimal avgCost, boolean known) {
        public static State empty() {
            return new State(BigDecimal.ZERO.setScale(QTY_SCALE), BigDecimal.ZERO.setScale(COST_SCALE), false);
        }
    }

    /**
     * Nhập {@code q} với giá {@code c}. Tồn đang dương: {@code A' = (Q·A + q·c) / (Q + q)} (làm tròn 4 số lẻ); tồn ≤ 0 thì không bình quân
     * với số âm: {@code A' = c} (phần tồn âm được bù bằng lượng nhập). Sau nhập luôn có giá vốn.
     */
    public static State receive(State s, BigDecimal q, BigDecimal c) {
        BigDecimal qty = s.quantity().add(q).setScale(QTY_SCALE, RoundingMode.HALF_UP);
        BigDecimal cost;
        if (s.quantity().signum() <= 0 || qty.signum() == 0) {
            cost = c.setScale(COST_SCALE, RoundingMode.HALF_UP);
        } else {
            cost = s.quantity().multiply(s.avgCost()).add(q.multiply(c)).divide(qty, COST_SCALE, RoundingMode.HALF_UP);
        }
        return new State(qty, cost, true);
    }

    /** Giá vốn của một lần xuất: giá bình quân hiện tại; hàng chưa có giá vốn lấy giá nhập mặc định của hàng, không có thì 0. */
    public static BigDecimal issueCost(State s, BigDecimal purchasePrice) {
        if (s.known()) return s.avgCost();
        return (purchasePrice == null ? BigDecimal.ZERO : purchasePrice).setScale(COST_SCALE, RoundingMode.HALF_UP);
    }

    /** Xuất {@code q}: tồn giảm (có thể âm), giá vốn bình quân và cờ "đã biết" giữ nguyên. */
    public static State issue(State s, BigDecimal q) {
        return new State(s.quantity().subtract(q).setScale(QTY_SCALE, RoundingMode.HALF_UP), s.avgCost(), s.known());
    }

    /** Một dòng định mức: {@code itemId} cần {@code perUnit} cho 1 đơn vị sản phẩm. */
    public record BomEntry(Long itemId, BigDecimal perUnit) {}

    /** Vật tư phải trừ khi xuất {@code qty} sản phẩm: {@code perUnit × qty}, làm tròn 3 số lẻ. */
    public record Part(Long itemId, BigDecimal quantity) {}

    public static List<Part> explodeBom(BigDecimal qty, List<BomEntry> bom) {
        List<Part> parts = new ArrayList<>(bom.size());
        for (BomEntry b : bom) {
            parts.add(new Part(b.itemId(), b.perUnit().multiply(qty).setScale(QTY_SCALE, RoundingMode.HALF_UP)));
        }
        return parts;
    }

    /** Phần xuất lấy từ tồn riêng của sản phẩm ({@code own}) và phần trừ theo định mức ({@code bom}); own + bom = số lượng xuất. */
    public record OwnSplit(BigDecimal own, BigDecimal bom) {}

    /** Xuất {@code qty} sản phẩm có tồn riêng: lấy tối đa tồn riêng hiện có (tồn âm hoặc chưa có = 0), phần còn lại trừ theo định mức. */
    public static OwnSplit splitOwnStock(BigDecimal stock, BigDecimal qty) {
        BigDecimal avail = stock == null || stock.signum() < 0 ? BigDecimal.ZERO : stock;
        BigDecimal own = avail.min(qty).setScale(QTY_SCALE, RoundingMode.HALF_UP);
        return new OwnSplit(own, qty.subtract(own).setScale(QTY_SCALE, RoundingMode.HALF_UP));
    }

    // ───── Mức dùng thực tế ─────

    /** Cảnh báo mức dùng: null = bình thường. */
    public enum UsageWarning { NEGATIVE_USAGE, UNRECORDED_HIGH, NO_COUNT }

    /**
     * Mức dùng giữa hai lần đếm: {@code dùng thực tế = C1 + nhập thêm − C2}; {@code chưa ghi nhận = dùng thực tế − đã ghi nhận (xuất)}.
     * Cảnh báo: dùng thực tế &lt; 0 (tồn đếm tăng mà không có phiếu nhập) → NEGATIVE_USAGE; chưa ghi nhận &gt; 0 và vượt
     * {@code thresholdPercent}% của mức dùng thực tế → UNRECORDED_HIGH.
     */
    public record Usage(BigDecimal countOpening, BigDecimal received, BigDecimal countClosing,
                        BigDecimal actualUsage, BigDecimal recorded, BigDecimal unrecorded, UsageWarning warning) {}

    public static Usage usage(BigDecimal c1, BigDecimal received, BigDecimal c2, BigDecimal recorded, BigDecimal thresholdPercent) {
        BigDecimal actual = c1.add(received).subtract(c2).setScale(QTY_SCALE, RoundingMode.HALF_UP);
        BigDecimal unrecorded = actual.subtract(recorded).setScale(QTY_SCALE, RoundingMode.HALF_UP);
        UsageWarning w = null;
        if (actual.signum() < 0) {
            w = UsageWarning.NEGATIVE_USAGE;
        } else if (unrecorded.signum() > 0 && actual.signum() > 0
            && unrecorded.multiply(BigDecimal.valueOf(100)).compareTo(actual.multiply(thresholdPercent)) > 0) {
            w = UsageWarning.UNRECORDED_HIGH;
        }
        return new Usage(c1, received, c2, actual, recorded, unrecorded, w);
    }

    // ───── Chia kỳ báo cáo ─────

    public enum Group {
        DAY, WEEK, MONTH, QUARTER, YEAR;

        public static Group parse(String s) {
            if (s == null || s.isBlank()) return MONTH;
            return Group.valueOf(s.trim().toUpperCase(java.util.Locale.ROOT));
        }
    }

    /** Kỳ [from, to] (gồm cả hai đầu). */
    public record Period(LocalDate from, LocalDate to) {}

    /** Chia [from, to] thành các kỳ theo nhóm; kỳ đầu / cuối bị cắt theo [from, to]. Mỗi kỳ không rỗng, nối tiếp nhau. */
    public static List<Period> periods(LocalDate from, LocalDate to, Group group) {
        List<Period> out = new ArrayList<>();
        LocalDate ps = from;
        while (!ps.isAfter(to)) {
            LocalDate end = switch (group) {
                case DAY -> ps;
                case WEEK -> ps.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY));
                case MONTH -> ps.with(TemporalAdjusters.lastDayOfMonth());
                case QUARTER -> ps.with(IsoFields.DAY_OF_QUARTER, ps.range(IsoFields.DAY_OF_QUARTER).getMaximum());
                case YEAR -> ps.with(TemporalAdjusters.lastDayOfYear());
            };
            LocalDate pe = end.isAfter(to) ? to : end;
            out.add(new Period(ps, pe));
            ps = pe.plusDays(1);
        }
        return out;
    }
}
