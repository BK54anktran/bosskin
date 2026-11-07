package com.bosskin.service.connector.drivers.zk;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static com.bosskin.service.connector.drivers.zk.ZkProtocol.*;

/** Máy ZKTeco giả cho test (chỉ lắng nghe 127.0.0.1): hiểu đúng các lệnh chỉ-đọc mà driver dùng, và có các kiểu hỏng cố ý. */
public final class FakeZkServer implements AutoCloseable {

    public enum Fault { NONE, HANG_ON_CONNECT, BAD_MAGIC, ATTLOG_ERROR, DROP_MID_STREAM, BAD_RECORD_SIZE, GARBAGE_TIME, OVERSIZE_FRAME }

    public record Rec(String userId, LocalDateTime at) {}

    private final ServerSocket server;
    private final Thread thread;
    private volatile boolean closed;
    public final List<Rec> records = new ArrayList<>();
    public volatile Long password;          // null = máy không đặt mật khẩu
    public volatile boolean buffered = true; // false: máy đời cũ, từ chối đọc có bộ đệm
    public volatile int recordSize = 40;
    public volatile Fault fault = Fault.NONE;
    public final AtomicInteger connections = new AtomicInteger();
    public final AtomicInteger destructive = new AtomicInteger(); // số lệnh lạ / ghi mà client gửi (phải luôn 0)

    public FakeZkServer() throws IOException {
        server = new ServerSocket(0, 5, InetAddress.getLoopbackAddress());
        thread = new Thread(this::loop, "fake-zk");
        thread.setDaemon(true);
        thread.start();
    }

    public int port() { return server.getLocalPort(); }

    private void loop() {
        while (!closed) {
            try {
                Socket s = server.accept();
                connections.incrementAndGet();
                Thread t = new Thread(() -> serve(s), "fake-zk-conn");
                t.setDaemon(true);
                t.start();
            } catch (IOException e) {
                return;
            }
        }
    }

    private byte[] data() {
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        if (recordSize == 40) body.writeBytes(new byte[]{(byte) 0xFF, '2', '5', '5', 0, 0, 0, 0, 0});
        for (Rec r : records) {
            ByteBuffer b = ByteBuffer.allocate(recordSize).order(ByteOrder.LITTLE_ENDIAN);
            long t = fault == Fault.GARBAGE_TIME ? ((26L * 12 + 1) * 31 + 30) * 86400L : encodeTime(r.at());
            switch (recordSize) {
                case 8 -> b.putShort((short) Integer.parseInt(r.userId())).put((byte) 1).putInt((int) t).put((byte) 0);
                case 16 -> b.putInt(Integer.parseInt(r.userId())).putInt((int) t).put((byte) 1).put((byte) 0);
                case 40 -> {
                    b.putShort((short) 7);
                    byte[] id = r.userId().getBytes();
                    b.put(Arrays.copyOf(id, 24));
                    b.put((byte) 1).putInt((int) t).put((byte) 0);
                }
                default -> b.put(new byte[recordSize]);
            }
            body.writeBytes(b.array());
        }
        int total = body.size() - (recordSize == 40 ? 9 : 0);
        ByteBuffer out = ByteBuffer.allocate(4 + body.size()).order(ByteOrder.LITTLE_ENDIAN);
        out.putInt(total).put(body.toByteArray());
        return out.array();
    }

    private void serve(Socket s) {
        try (s) {
            DataInputStream in = new DataInputStream(s.getInputStream());
            OutputStream out = s.getOutputStream();
            int session = 0x2A2A;
            boolean authed = password == null;
            if (fault == Fault.HANG_ON_CONNECT) {
                Thread.sleep(30_000);
                return;
            }
            while (true) {
                byte[] head = new byte[8];
                in.readFully(head);
                int len = ByteBuffer.wrap(head).order(ByteOrder.LITTLE_ENDIAN).getInt(4);
                byte[] inner = new byte[len];
                in.readFully(inner);
                Frame f = parseInner(inner);
                int reply = f.reply();
                switch (f.command()) {
                    case CMD_CONNECT -> {
                        if (fault == Fault.BAD_MAGIC) {
                            out.write(new byte[]{1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12});
                            return;
                        }
                        if (fault == Fault.OVERSIZE_FRAME) {
                            ByteBuffer b = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN);
                            b.putShort((short) MAGIC1).putShort((short) MAGIC2).putInt(Integer.MAX_VALUE);
                            out.write(b.array());
                            return;
                        }
                        send(out, authed ? CMD_ACK_OK : CMD_ACK_UNAUTH, session, reply, new byte[0]);
                    }
                    case CMD_AUTH -> {
                        boolean ok = password != null && Arrays.equals(f.payload(), commKey(password, session, 50));
                        authed = ok;
                        send(out, ok ? CMD_ACK_OK : CMD_ACK_UNAUTH, session, reply, new byte[0]);
                    }
                    case CMD_GET_FREE_SIZES -> {
                        if (!authed) { send(out, CMD_ACK_UNAUTH, session, reply, new byte[0]); break; }
                        ByteBuffer b = ByteBuffer.allocate(80).order(ByteOrder.LITTLE_ENDIAN);
                        b.putInt(8 * 4, records.size());
                        send(out, CMD_ACK_OK, session, reply, b.array());
                    }
                    case CMD_PREPARE_BUFFER -> {
                        if (!authed) { send(out, CMD_ACK_UNAUTH, session, reply, new byte[0]); break; }
                        if (!buffered) { send(out, CMD_ACK_ERROR, session, reply, new byte[0]); break; }
                        ByteBuffer b = ByteBuffer.allocate(5).order(ByteOrder.LITTLE_ENDIAN);
                        b.put((byte) 0).putInt(data().length);
                        send(out, CMD_ACK_OK, session, reply, b.array());
                    }
                    case CMD_READ_BUFFER -> {
                        ByteBuffer rq = ByteBuffer.wrap(f.payload()).order(ByteOrder.LITTLE_ENDIAN);
                        int start = rq.getInt(0), size = rq.getInt(4);
                        byte[] d = data();
                        sendStream(out, session, reply, Arrays.copyOfRange(d, start, Math.min(d.length, start + size)), false);
                    }
                    case CMD_FREE_DATA -> send(out, CMD_ACK_OK, session, reply, new byte[0]);
                    case CMD_ATTLOG_RRQ -> {
                        if (!authed) { send(out, CMD_ACK_UNAUTH, session, reply, new byte[0]); break; }
                        if (fault == Fault.ATTLOG_ERROR) { send(out, CMD_ACK_ERROR, session, reply, new byte[0]); break; }
                        sendStream(out, session, reply, data(), fault == Fault.DROP_MID_STREAM);
                    }
                    case CMD_EXIT -> {
                        send(out, CMD_ACK_OK, session, reply, new byte[0]);
                        return;
                    }
                    default -> {
                        destructive.incrementAndGet();
                        send(out, CMD_ACK_ERROR, session, reply, new byte[0]);
                    }
                }
            }
        } catch (IOException | InterruptedException ignored) {
            // client đóng kết nối
        }
    }

    private static void send(OutputStream out, int cmd, int session, int reply, byte[] payload) throws IOException {
        out.write(tcp(inner(cmd, session, reply, payload)));
        out.flush();
    }

    /** PREPARE_DATA(kích thước) → các khung DATA (cắt 2 khúc) → ACK_OK. {@code dropAfterFirst}: đóng kết nối sau khúc đầu. */
    private void sendStream(OutputStream out, int session, int reply, byte[] d, boolean dropAfterFirst) throws IOException {
        ByteBuffer p = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN);
        p.putInt(d.length);
        send(out, CMD_PREPARE_DATA, session, reply, p.array());
        int half = Math.max(1, d.length / 2);
        send(out, CMD_DATA, session, reply, Arrays.copyOfRange(d, 0, half));
        if (dropAfterFirst) throw new IOException("drop");
        if (half < d.length) send(out, CMD_DATA, session, reply, Arrays.copyOfRange(d, half, d.length));
        send(out, CMD_ACK_OK, session, reply, new byte[0]);
    }

    @Override
    public void close() {
        closed = true;
        try {
            server.close();
        } catch (IOException ignored) {
            // đã đóng
        }
    }
}
