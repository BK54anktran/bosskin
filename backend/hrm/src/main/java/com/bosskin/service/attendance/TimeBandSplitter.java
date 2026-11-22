package com.bosskin.service.attendance;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Chia giờ công (phút) theo khung giờ của công ty (V38). Thuần tính toán, không đụng DB.
 *
 * <p>Giờ thường và giờ tăng ca là hai nhóm; mỗi nhóm có TỔNG phút cuối cùng (sau làm tròn, giới hạn, sửa tay, đơn làm thêm)
 * và các khoảng giờ thật dùng làm tỉ trọng. Phút mỗi khung = tổng nhóm × phần chồng giữa khoảng giờ và khung / độ dài toàn bộ
 * khoảng giờ (làm tròn theo phần dư lớn nhất). Giờ nằm ngoài mọi khung không dồn sang khung nào — vẫn là giờ thường.
 *
 * <p>Nguồn khoảng giờ của nhóm tăng ca: phần có mặt ngoài ca (theo thứ tự thời gian) trước, rồi lấy từ CUỐI giờ trong ca
 * cho phần tăng ca "chuyển từ giờ thường". Nhóm có tổng nhưng không có khoảng giờ nào (đơn làm thêm bổ sung, sửa tay giờ OT)
 * chia theo phần chồng của khung với giờ trong ca; vẫn không có thì không tính vào khung nào.
 */
public final class TimeBandSplitter {

    private static final int DAY = 1440;

    /** Khung giờ: phút bắt đầu trong ngày, phút kết thúc (&gt; bắt đầu, qua nửa đêm thì cộng 1440). */
    public record Band(String code, int start, int end) {}

    /** Phút thường / phút tăng ca của một khung. */
    public record Minutes(int regular, int ot) {}

    private TimeBandSplitter() {}

    public static Map<String, Minutes> split(List<Band> bands, List<int[]> regular, List<int[]> outside,
                                             int regularTotal, int otTotal) {
        return split(bands, regular, outside, regularTotal, otTotal, true);
    }

    /**
     * {@code wrap = false}: khung nằm trên trục phút tuyệt đối từ 00:00 ngày công, KHÔNG lặp theo ngày (dùng cho ô giờ,
     * mỗi ô một khoảng riêng — lặp ±1 ngày sẽ đếm trùng).
     */
    public static Map<String, Minutes> split(List<Band> bands, List<int[]> regular, List<int[]> outside,
                                             int regularTotal, int otTotal, boolean wrap) {
        Map<String, Minutes> out = new LinkedHashMap<>();
        if (bands.isEmpty()) return out;
        int regSum = sum(regular);
        int outsideSum = sum(outside);
        int fromOutside = Math.min(otTotal, outsideSum);
        int fromRegularTail = Math.min(Math.max(0, otTotal - fromOutside), regSum);

        List<int[]> otIntervals = new ArrayList<>(takeHead(outside, fromOutside));
        List<int[]> regularHead = regular;
        if (fromRegularTail > 0) {
            otIntervals.addAll(takeTail(regular, fromRegularTail));
            regularHead = takeHead(regular, regSum - fromRegularTail);
        }

        int[] reg = distribute(bands, regularHead.isEmpty() ? regular : regularHead, regularTotal, wrap);
        int[] ot = distribute(bands, otIntervals.isEmpty() ? regular : otIntervals, otTotal, wrap);
        for (int i = 0; i < bands.size(); i++) out.put(bands.get(i).code(), new Minutes(reg[i], ot[i]));
        return out;
    }

    /** Chia {@code total} phút cho các khung theo phần chồng với {@code intervals}; không chồng khung nào → toàn 0. */
    public static int[] distribute(List<Band> bands, List<int[]> intervals, int total) {
        return distribute(bands, intervals, total, true);
    }

    public static int[] distribute(List<Band> bands, List<int[]> intervals, int total, boolean wrap) {
        int n = bands.size();
        int[] result = new int[n];
        if (total <= 0) return result;
        long[] weight = new long[n];
        long all = 0;
        for (int i = 0; i < n; i++) {
            weight[i] = overlap(bands.get(i), intervals, wrap);
            all += weight[i];
        }
        if (all == 0) return result;
        // Chia theo tỉ lệ trên TOÀN BỘ khoảng giờ, không phải trên phần chồng khung: giờ nằm ngoài mọi khung vẫn là giờ thường
        // nhưng không được dồn sang khung nào (công thức tự trừ nếu cần).
        long span = sum(intervals);
        long[] rem = new long[n];
        int given = 0;
        for (int i = 0; i < n; i++) {
            long scaled = weight[i] * total;
            result[i] = (int) (scaled / span);
            rem[i] = scaled % span;
            given += result[i];
        }
        int target = (int) Math.min(total, (all * total + span / 2) / span);   // tổng phút các khung nhận
        for (int left = target - given; left > 0; left--) {   // phần dư lớn nhất lấy trước
            int best = -1;
            for (int i = 0; i < n; i++) if (weight[i] > 0 && (best < 0 || rem[i] > rem[best])) best = i;
            result[best]++;
            rem[best] = -1;
        }
        return result;
    }

    /** Số phút của {@code intervals} nằm trong khung (xét khung của ngày trước, ngày công và hai ngày sau). */
    static long overlap(Band b, List<int[]> intervals) {
        return overlap(b, intervals, true);
    }

    static long overlap(Band b, List<int[]> intervals, boolean wrap) {
        long sum = 0;
        for (int k = wrap ? -1 : 0; k <= (wrap ? 2 : 0); k++) {
            int s = b.start() + k * DAY, e = b.end() + k * DAY;
            for (int[] iv : intervals) {
                int a = Math.max(s, iv[0]), z = Math.min(e, iv[1]);
                if (a < z) sum += z - a;
            }
        }
        return sum;
    }

    private static int sum(List<int[]> iv) {
        int t = 0;
        for (int[] x : iv) t += x[1] - x[0];
        return t;
    }

    private static List<int[]> sorted(List<int[]> iv) {
        List<int[]> c = new ArrayList<>(iv);
        c.sort((x, y) -> Integer.compare(x[0], y[0]));
        return c;
    }

    /** {@code minutes} phút đầu tiên (theo thời gian) của các khoảng. */
    static List<int[]> takeHead(List<int[]> iv, int minutes) {
        List<int[]> r = new ArrayList<>();
        int left = minutes;
        for (int[] x : sorted(iv)) {
            if (left <= 0) break;
            int len = Math.min(left, x[1] - x[0]);
            r.add(new int[]{x[0], x[0] + len});
            left -= len;
        }
        return r;
    }

    /** {@code minutes} phút cuối cùng (theo thời gian) của các khoảng. */
    static List<int[]> takeTail(List<int[]> iv, int minutes) {
        List<int[]> r = new ArrayList<>();
        int left = minutes;
        List<int[]> s = sorted(iv);
        for (int i = s.size() - 1; i >= 0 && left > 0; i--) {
            int[] x = s.get(i);
            int len = Math.min(left, x[1] - x[0]);
            r.add(new int[]{x[1] - len, x[1]});
            left -= len;
        }
        return r;
    }
}
