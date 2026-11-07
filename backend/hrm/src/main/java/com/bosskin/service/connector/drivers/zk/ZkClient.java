package com.bosskin.service.connector.drivers.zk;

import com.bosskin.service.connector.ConnectorException;
import com.bosskin.service.connector.drivers.zk.ZkProtocol.Frame;

import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

import static com.bosskin.service.connector.drivers.zk.ZkProtocol.*;

/**
 * Một phiên đọc máy ZKTeco qua TCP (chỉ ĐỌC: kết nối, xác thực, lấy số bản ghi, lấy bản ghi chấm công, thoát). Không bao giờ gửi lệnh xoá, ghi,
 * tắt / bật máy. Mọi lần đọc đều có thời gian chờ; kích thước gói và tổng dữ liệu đều có trần.
 */
final class ZkClient implements AutoCloseable {

    static final int MAX_FRAME = 1_048_576;
    static final int MAX_CHUNK = 0xFFC0;

    private final Socket socket;
    private final InputStream in;
    private final OutputStream out;
    private final long deadlineNanos;
    private int session = 0;
    private int reply = USHRT_MAX - 1;

    ZkClient(Socket socket, long deadlineNanos) {
        this.socket = socket;
        this.deadlineNanos = deadlineNanos;
        try {
            this.in = socket.getInputStream();
            this.out = socket.getOutputStream();
        } catch (IOException e) {
            throw new ConnectorException("connect", e);
        }
    }

    // ── Gói ────────────────────────────────────────────────────────────

    private void checkDeadline() {
        if (System.nanoTime() > deadlineNanos) throw new ConnectorException("timeout");
    }

    private void readFully(byte[] buf) {
        int off = 0;
        try {
            while (off < buf.length) {
                checkDeadline();
                int n = in.read(buf, off, buf.length - off);
                if (n < 0) throw new EOFException();
                off += n;
            }
        } catch (SocketTimeoutException e) {
            throw new ConnectorException("timeout", e);
        } catch (IOException e) {
            throw new ConnectorException("connect", e);
        }
    }

    /** Đọc một khung TCP: 8 byte đầu (magic + độ dài) rồi đúng ngần ấy byte. Magic sai / độ dài ngoài khoảng → {@code protocol}. */
    Frame readFrame() {
        byte[] head = new byte[8];
        readFully(head);
        ByteBuffer h = ByteBuffer.wrap(head).order(ByteOrder.LITTLE_ENDIAN);
        long len = h.getInt(4) & 0xFFFFFFFFL;
        if ((h.getShort(0) & 0xFFFF) != MAGIC1 || (h.getShort(2) & 0xFFFF) != MAGIC2 || len < 8 || len > MAX_FRAME) {
            throw new ConnectorException("protocol");
        }
        byte[] inner = new byte[(int) len];
        readFully(inner);
        return parseInner(inner);
    }

    /** Gửi một lệnh và đọc khung trả lời đầu tiên. Số reply lấy theo máy phản hồi. */
    Frame send(int command, byte[] payload) {
        byte[] pkt = tcp(inner(command, session, reply, payload));
        try {
            checkDeadline();
            out.write(pkt);
            out.flush();
        } catch (IOException e) {
            throw new ConnectorException("connect", e);
        }
        Frame f = readFrame();
        reply = f.reply();
        return f;
    }

    // ── Phiên ──────────────────────────────────────────────────────────

    /** Kết nối; máy đòi mật khẩu (ACK_UNAUTH) thì xác thực bằng {@code commKey}. Sai / thiếu mật khẩu → {@code auth}. */
    void connect(String commKey) {
        Frame r = send(CMD_CONNECT, new byte[0]);
        session = r.session();
        if (r.command() == CMD_ACK_UNAUTH) {
            if (commKey == null || commKey.isBlank()) throw new ConnectorException("auth");
            long key;
            try {
                key = Long.parseLong(commKey.trim());
            } catch (NumberFormatException e) {
                throw new ConnectorException("auth");
            }
            Frame a = send(CMD_AUTH, commKey(key, session, 50));
            if (a.command() != CMD_ACK_OK) throw new ConnectorException("auth");
        } else if (r.command() != CMD_ACK_OK) {
            throw new ConnectorException(r.command() == CMD_ACK_ERROR ? "device_error" : "protocol");
        }
    }

    /** Số bản ghi chấm công đang lưu trên máy (lệnh lấy dung lượng: 20 số nguyên 32 bit, phần tử thứ 8). */
    int readRecordCount() {
        Frame f = send(CMD_GET_FREE_SIZES, new byte[0]);
        if (!isOk(f.command()) || f.payload().length < 80) throw new ConnectorException("protocol");
        return ByteBuffer.wrap(f.payload()).order(ByteOrder.LITTLE_ENDIAN).getInt(8 * 4);
    }

    /**
     * Dữ liệu chấm công thô (gồm 4 byte kích thước đầu). Thử đọc có bộ đệm theo từng khối (máy đời mới); máy không hỗ trợ thì đọc một lệnh.
     * {@code maxBytes}: trần tổng dữ liệu; vượt → {@code too_large}.
     */
    byte[] readAttlog(int maxBytes) {
        byte[] viaBuffer = readBuffered(maxBytes);
        if (viaBuffer != null) return viaBuffer;
        Frame first = send(CMD_ATTLOG_RRQ, new byte[0]);
        if (first.command() == CMD_ACK_ERROR) throw new ConnectorException("device_error");
        return collect(first, maxBytes);
    }

    /** {@code null} nếu máy không hỗ trợ đọc có bộ đệm. */
    private byte[] readBuffered(int maxBytes) {
        ByteBuffer p = ByteBuffer.allocate(11).order(ByteOrder.LITTLE_ENDIAN);
        p.put((byte) 1).putShort((short) CMD_ATTLOG_RRQ).putInt(0).putInt(0);
        Frame r = send(CMD_PREPARE_BUFFER, p.array());
        if (r.command() == CMD_DATA) return r.payload();
        if (r.command() != CMD_ACK_OK || r.payload().length < 5) return null;
        long size = ByteBuffer.wrap(r.payload()).order(ByteOrder.LITTLE_ENDIAN).getInt(1) & 0xFFFFFFFFL;
        if (size > maxBytes) throw new ConnectorException("too_large");
        ByteArrayOutputStream all = new ByteArrayOutputStream((int) size);
        for (long start = 0; start < size; start += MAX_CHUNK) {
            int n = (int) Math.min(MAX_CHUNK, size - start);
            all.writeBytes(readChunk(start, n));
        }
        send(CMD_FREE_DATA, new byte[0]);
        return all.toByteArray();
    }

    private byte[] readChunk(long start, int size) {
        ConnectorException last = new ConnectorException("protocol");
        for (int attempt = 0; attempt < 3; attempt++) {
            ByteBuffer p = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN);
            p.putInt((int) start).putInt(size);
            Frame f = send(CMD_READ_BUFFER, p.array());
            try {
                byte[] data = collect(f, size + 64);
                if (data.length == size) return data;
                last = new ConnectorException("protocol");
            } catch (ConnectorException e) {
                if (!"protocol".equals(e.code())) throw e;
                last = e;
            }
        }
        throw last;
    }

    /**
     * Thu dữ liệu của một lệnh: hoặc một khung CMD_DATA, hoặc CMD_PREPARE_DATA (kích thước ở 4 byte đầu) theo sau là các khung CMD_DATA đủ ngần ấy byte
     * rồi khung ACK_OK. Khung là đơn vị đọc nên không phụ thuộc cách TCP cắt gói.
     */
    private byte[] collect(Frame first, int maxBytes) {
        if (first.command() == CMD_DATA) {
            if (first.payload().length > maxBytes) throw new ConnectorException("too_large");
            return first.payload();
        }
        if (first.command() == CMD_ACK_OK && first.payload().length == 0) return new byte[0];
        if (first.command() != CMD_PREPARE_DATA || first.payload().length < 4) throw new ConnectorException("protocol");
        long size = ByteBuffer.wrap(first.payload()).order(ByteOrder.LITTLE_ENDIAN).getInt(0) & 0xFFFFFFFFL;
        if (size > maxBytes) throw new ConnectorException("too_large");
        ByteArrayOutputStream acc = new ByteArrayOutputStream((int) size);
        while (acc.size() < size) {
            Frame d = readFrame();
            if (d.command() != CMD_DATA) throw new ConnectorException("protocol");
            if (acc.size() + (long) d.payload().length > size) throw new ConnectorException("protocol");
            acc.writeBytes(d.payload());
        }
        Frame ack = readFrame();
        if (ack.command() != CMD_ACK_OK) throw new ConnectorException("protocol");
        return acc.toByteArray();
    }

    private static boolean isOk(int command) {
        return command == CMD_ACK_OK || command == CMD_PREPARE_DATA || command == CMD_DATA;
    }

    @Override
    public void close() {
        try {
            // Thoát lịch sự; máy không trả lời cũng không sao.
            out.write(tcp(inner(CMD_EXIT, session, reply, new byte[0])));
            out.flush();
        } catch (IOException ignored) {
            // đã đóng
        }
        try {
            socket.close();
        } catch (IOException ignored) {
            // đã đóng
        }
    }
}
