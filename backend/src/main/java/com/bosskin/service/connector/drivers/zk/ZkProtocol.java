package com.bosskin.service.connector.drivers.zk;

import com.bosskin.service.connector.ConnectorException;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.time.DateTimeException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Giao thức nhị phân ZKTeco qua TCP cổng 4370 — phần thuần (khung gói, checksum, comm key, giờ, bản ghi), không đụng socket.
 *
 * <p>Viết độc lập theo mô tả giao thức; số lệnh và bố cục tham chiếu cách thư viện mã nguồn mở pyzk (GPLv2) đọc máy — KHÔNG sao chép mã của pyzk
 * (Bosskin không phát hành theo GPL). pyzk chỉ được dùng làm "người đọc độc lập" khi chạy test cục bộ trên máy giả (xem {@code tools/timeclock-mock}).
 * <b>Chưa kiểm chứng trên máy thật</b>: đời máy / firmware khác nhau có thể khác (mã hoá, kích thước bản ghi, mật khẩu).
 *
 * <p>Khung: 8 byte đầu TCP {@code 50 50 82 7D} + độ dài (uint32, little-endian) của gói bên trong; gói bên trong = 8 byte
 * {@code command, checksum, session_id, reply_id} (bốn uint16 little-endian) + dữ liệu.
 */
final class ZkProtocol {

    static final int MAGIC1 = 0x5050;
    static final int MAGIC2 = 0x7D82;
    static final int USHRT_MAX = 65535;

    static final int CMD_CONNECT = 1000;
    static final int CMD_EXIT = 1001;
    static final int CMD_AUTH = 1102;
    static final int CMD_GET_FREE_SIZES = 50;
    static final int CMD_ATTLOG_RRQ = 13;
    static final int CMD_PREPARE_DATA = 1500;
    static final int CMD_DATA = 1501;
    static final int CMD_FREE_DATA = 1502;
    static final int CMD_PREPARE_BUFFER = 1503;
    static final int CMD_READ_BUFFER = 1504;
    static final int CMD_ACK_OK = 2000;
    static final int CMD_ACK_ERROR = 2001;
    static final int CMD_ACK_DATA = 2002;
    static final int CMD_ACK_UNAUTH = 2005;

    private ZkProtocol() {}

    /** Gói bên trong đã tách. */
    record Frame(int command, int checksum, int session, int reply, byte[] payload) {}

    /** Bản ghi chấm công đã giải mã. {@code userId} là mã nhân viên trên máy (PIN). */
    record AttRecord(int uid, String userId, int status, int punch, LocalDateTime at) {}

    // ── Checksum ───────────────────────────────────────────────────────

    /** Tổng bù một 16-bit (cộng từng cặp byte little-endian, trừ 0xFFFF khi vượt), byte lẻ cộng thẳng, rồi lấy bù: {@code (-sum-1) mod 65535}. */
    static int checksum(byte[] data) {
        long sum = 0;
        int i = 0;
        for (; i + 1 < data.length; i += 2) {
            sum += (data[i] & 0xFF) | ((data[i + 1] & 0xFF) << 8);
            if (sum > USHRT_MAX) sum -= USHRT_MAX;
        }
        if (i < data.length) sum += data[i] & 0xFF;
        while (sum > USHRT_MAX) sum -= USHRT_MAX;
        long c = -sum - 1;
        while (c < 0) c += USHRT_MAX;
        return (int) c;
    }

    // ── Dựng gói ───────────────────────────────────────────────────────

    /**
     * Gói bên trong. Giống máy / thư viện tham chiếu: checksum tính với {@code reply} hiện tại, còn gói gửi đi mang {@code reply + 1}
     * (quay vòng ở 65535). Thiết bị thật có thể không kiểm tra checksum nên quy ước này là cách tương thích an toàn nhất.
     */
    static byte[] inner(int command, int session, int reply, byte[] payload) {
        ByteBuffer b = ByteBuffer.allocate(8 + payload.length).order(ByteOrder.LITTLE_ENDIAN);
        b.putShort((short) command).putShort((short) 0).putShort((short) session).putShort((short) reply).put(payload);
        int ck = checksum(b.array());
        int sentReply = nextReply(reply);
        b.putShort(2, (short) ck).putShort(6, (short) sentReply);
        return b.array();
    }

    static int nextReply(int reply) {
        int r = reply + 1;
        return r >= USHRT_MAX ? r - USHRT_MAX : r;
    }

    /** 8 byte đầu TCP + gói bên trong. */
    static byte[] tcp(byte[] inner) {
        ByteBuffer b = ByteBuffer.allocate(8 + inner.length).order(ByteOrder.LITTLE_ENDIAN);
        b.putShort((short) MAGIC1).putShort((short) MAGIC2).putInt(inner.length).put(inner);
        return b.array();
    }

    static Frame parseInner(byte[] inner) {
        if (inner.length < 8) throw new ConnectorException("protocol");
        ByteBuffer b = ByteBuffer.wrap(inner).order(ByteOrder.LITTLE_ENDIAN);
        byte[] payload = new byte[inner.length - 8];
        System.arraycopy(inner, 8, payload, 0, payload.length);
        return new Frame(b.getShort(0) & 0xFFFF, b.getShort(2) & 0xFFFF, b.getShort(4) & 0xFFFF, b.getShort(6) & 0xFFFF, payload);
    }

    // ── Comm key (mật khẩu máy) ────────────────────────────────────────

    /**
     * Khoá gửi kèm lệnh AUTH từ mật khẩu máy và session: đảo thứ tự bit của mật khẩu 32 bit, cộng session, XOR "ZKSO", hoán đổi hai nửa 16 bit,
     * rồi XOR với {@code ticks} (trừ byte thứ ba lấy nguyên {@code ticks}).
     */
    static byte[] commKey(long key, int session, int ticks) {
        long k = 0;
        for (int i = 0; i < 32; i++) {
            k = (key & (1L << i)) != 0 ? (k << 1 | 1) : (k << 1);
        }
        k = (k + session) & 0xFFFFFFFFL;
        int x0 = (int) (k & 0xFF), x1 = (int) ((k >> 8) & 0xFF), x2 = (int) ((k >> 16) & 0xFF), x3 = (int) ((k >> 24) & 0xFF);
        int y0 = x0 ^ 'Z', y1 = x1 ^ 'K', y2 = x2 ^ 'S', y3 = x3 ^ 'O';
        int b = ticks & 0xFF;
        // hoán đổi hai nửa 16 bit: z = [y2, y3, y0, y1]
        return new byte[]{(byte) (y2 ^ b), (byte) (y3 ^ b), (byte) b, (byte) (y1 ^ b)};
    }

    // ── Giờ ────────────────────────────────────────────────────────────

    /** Giờ máy dạng số: mỗi tháng 31 ngày, mỗi năm 12 tháng, gốc năm 2000, không năm nhuận. Sai ngày (vd. 31/02) → {@code null}. */
    static LocalDateTime decodeTime(long t) {
        long second = t % 60;
        t /= 60;
        long minute = t % 60;
        t /= 60;
        long hour = t % 24;
        t /= 24;
        long day = t % 31 + 1;
        t /= 31;
        long month = t % 12 + 1;
        t /= 12;
        long year = t + 2000;
        try {
            return LocalDateTime.of((int) year, (int) month, (int) day, (int) hour, (int) minute, (int) second);
        } catch (DateTimeException e) {
            return null;
        }
    }

    static long encodeTime(LocalDateTime d) {
        return ((long) ((d.getYear() % 100) * 12 * 31 + (d.getMonthValue() - 1) * 31 + d.getDayOfMonth() - 1)) * 86400L
            + (d.getHour() * 60L + d.getMinute()) * 60L + d.getSecond();
    }

    // ── Bản ghi chấm công ──────────────────────────────────────────────

    /** Tiền tố 9 byte một số firmware chèn ở đầu dữ liệu 40 byte/bản ghi. */
    private static final byte[] PREFIX_40 = {(byte) 0xFF, '2', '5', '5', 0, 0, 0, 0, 0};

    /**
     * Giải mã dữ liệu {@code CMD_ATTLOG_RRQ} (đã gồm 4 byte kích thước đầu). Kích thước bản ghi = tổng / số bản ghi: 8 (uid, trạng thái, giờ, kiểu),
     * 16 (mã số 32 bit, giờ, trạng thái, kiểu, workcode) hoặc 40 (uid, mã 24 byte chữ, trạng thái, giờ, kiểu). Kích thước khác → {@code protocol}.
     * Dòng có giờ không hợp lệ hoặc mã rỗng bị bỏ và đếm vào {@code invalid[0]}.
     */
    static List<AttRecord> parseAttlog(byte[] data, int records, int maxRecords, int[] invalid) {
        List<AttRecord> out = new ArrayList<>();
        if (records <= 0 || data.length < 4) return out;
        ByteBuffer head = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);
        long total = head.getInt(0) & 0xFFFFFFFFL;
        if (total <= 0 || total > data.length - 4L) total = data.length - 4L;
        int size = (int) (total / records);
        if (size != 8 && size != 16 && size != 40) throw new ConnectorException("protocol");
        int pos = 4;
        if (size == 40 && data.length - pos >= PREFIX_40.length && startsWith(data, pos, PREFIX_40)) pos += PREFIX_40.length;
        int end = (int) Math.min(data.length, pos + total);
        ByteBuffer b = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);
        while (pos + size <= end && out.size() < maxRecords) {
            int uid, status, punch;
            String userId;
            long t;
            if (size == 8) {
                uid = b.getShort(pos) & 0xFFFF;
                status = data[pos + 2] & 0xFF;
                t = b.getInt(pos + 3) & 0xFFFFFFFFL;
                punch = data[pos + 7] & 0xFF;
                userId = Integer.toString(uid);
            } else if (size == 16) {
                long id = b.getInt(pos) & 0xFFFFFFFFL;
                t = b.getInt(pos + 4) & 0xFFFFFFFFL;
                status = data[pos + 8] & 0xFF;
                punch = data[pos + 9] & 0xFF;
                uid = 0;
                userId = Long.toString(id);
            } else {
                uid = b.getShort(pos) & 0xFFFF;
                int n = 0;
                while (n < 24 && data[pos + 2 + n] != 0) n++;
                userId = new String(data, pos + 2, n, StandardCharsets.UTF_8);
                status = data[pos + 26] & 0xFF;
                t = b.getInt(pos + 27) & 0xFFFFFFFFL;
                punch = data[pos + 31] & 0xFF;
            }
            pos += size;
            LocalDateTime at = decodeTime(t);
            if (at == null || userId.isBlank()) {
                invalid[0]++;
                continue;
            }
            out.add(new AttRecord(uid, userId.trim(), status, punch, at));
        }
        return out;
    }

    private static boolean startsWith(byte[] data, int pos, byte[] prefix) {
        for (int i = 0; i < prefix.length; i++) if (data[pos + i] != prefix[i]) return false;
        return true;
    }
}
