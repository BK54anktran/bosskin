package com.bosskin.core;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * Giá vốn tạm của phần xuất vượt tồn (thiết kế warehouse.md mục 12). Thuần tính toán, không Spring / DB.
 * <p>
 * Xuất khi tồn không đủ (hoặc hàng chưa từng nhập) phải dùng giá tạm. Phần vượt tồn của MỖI dòng xuất thành một "lớp giá tạm"
 * (số lượng còn chưa tất toán + giá tạm). Khi nhập hàng có giá thật bù vào, các lớp được dùng theo thứ tự cũ → mới và mỗi lần dùng
 * sinh một khoản điều chỉnh {@code (giá thật − giá tạm) × số lượng}. Sổ kho không bị sửa; Kế toán đọc khoản điều chỉnh để hạch toán
 * lại giá vốn hàng bán. Bất biến: tổng số lượng còn của các lớp ≤ max(0, −tồn).
 */
public final class ProvisionalCost {

    private ProvisionalCost() {}

    /** Một lớp giá tạm. {@code id} null = lớp mới chưa lưu. */
    public static final class Layer {
        public final Long id;
        public final Long movementId;   // dòng sổ kho của lần xuất tạo lớp (null cho tới khi ghi sổ)
        public final Long documentId;
        public final int opIndex;       // chỉ số thao tác tạo lớp trong lượt ghi sổ hiện tại (-1 nếu lớp đã lưu)
        public final BigDecimal unitCost;
        public final BigDecimal quantity;   // số lượng ban đầu của lớp
        public BigDecimal remaining;
        public boolean dirty;

        public Layer(Long id, Long movementId, Long documentId, int opIndex, BigDecimal remaining, BigDecimal unitCost) {
            this.id = id; this.movementId = movementId; this.documentId = documentId; this.opIndex = opIndex;
            this.remaining = remaining; this.quantity = remaining; this.unitCost = unitCost;
        }
    }

    /** Một lần tất toán: dùng {@code quantity} của {@code layer} với giá thật {@code actualCost}. */
    public record Settlement(Layer layer, BigDecimal quantity, BigDecimal provisionalCost, BigDecimal actualCost, BigDecimal delta) {}

    /** Phần của lần xuất {@code issueQty} vượt quá tồn đang có {@code stockQty} (tồn âm coi như 0). */
    public static BigDecimal beyondStock(BigDecimal stockQty, BigDecimal issueQty) {
        BigDecimal pq = issueQty.subtract(stockQty.max(BigDecimal.ZERO));
        return pq.signum() > 0 ? pq.setScale(StockMath.QTY_SCALE, RoundingMode.HALF_UP) : BigDecimal.ZERO;
    }

    /**
     * Nhập {@code qty}: dùng các lớp còn lại theo thứ tự cũ → mới (lớp của {@code preferDocumentId} trước nếu có).
     * Lớp của phiếu ưu tiên tất toán với {@code preferredActual}, lớp khác với {@code othersActual}; giá thật null = chỉ dùng lớp
     * (giảm số lượng còn) mà KHÔNG sinh điều chỉnh. Trả về các khoản điều chỉnh khác 0.
     */
    public static List<Settlement> consume(List<Layer> layers, BigDecimal qty, Long preferDocumentId, BigDecimal preferredActual, BigDecimal othersActual) {
        List<Settlement> out = new ArrayList<>();
        BigDecimal left = qty;
        for (int pass = 0; pass < 2 && left.signum() > 0; pass++) {
            for (Layer l : layers) {
                if (left.signum() <= 0) break;
                boolean preferred = preferDocumentId != null && preferDocumentId.equals(l.documentId);
                if ((pass == 0) != preferred || l.remaining.signum() <= 0) continue;
                BigDecimal take = left.min(l.remaining);
                l.remaining = l.remaining.subtract(take);
                l.dirty = true;
                left = left.subtract(take);
                BigDecimal actual = preferred ? preferredActual : othersActual;
                if (actual != null) {
                    BigDecimal delta = actual.subtract(l.unitCost).multiply(take).setScale(2, RoundingMode.HALF_UP);
                    if (delta.signum() != 0) out.add(new Settlement(l, take, l.unitCost, actual, delta));
                }
            }
        }
        return out;
    }

    /** Giữ bất biến sau một thao tác: nếu tổng còn vượt max(0, −tồn) thì bớt từ lớp mới nhất, không sinh điều chỉnh. */
    public static void clamp(List<Layer> layers, BigDecimal stockQtyAfter) {
        BigDecimal allowed = stockQtyAfter.signum() < 0 ? stockQtyAfter.negate() : BigDecimal.ZERO;
        BigDecimal total = BigDecimal.ZERO;
        for (Layer l : layers) total = total.add(l.remaining);
        BigDecimal excess = total.subtract(allowed);
        for (int i = layers.size() - 1; i >= 0 && excess.signum() > 0; i--) {
            Layer l = layers.get(i);
            BigDecimal cut = excess.min(l.remaining);
            if (cut.signum() > 0) { l.remaining = l.remaining.subtract(cut); l.dirty = true; excess = excess.subtract(cut); }
        }
    }
}
