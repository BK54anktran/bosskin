package com.bosskin.support;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

/** Máy chủ WebSocket tối giản cho test (loopback): bắt tay RFC 6455, nhận khung có mặt nạ, gửi khung văn bản, trả pong. */
public final class FakeWsServer implements AutoCloseable {

    private final ServerSocket server;
    private volatile boolean closed;
    private final List<Socket> clients = new CopyOnWriteArrayList<>();
    public final List<String> received = new CopyOnWriteArrayList<>();
    public final List<String> authHeaders = new CopyOnWriteArrayList<>();
    public final AtomicInteger connections = new AtomicInteger();
    public final AtomicInteger pings = new AtomicInteger();
    /** Từ chối bắt tay với mã HTTP này (0 = cho qua). */
    public volatile int rejectWith = 0;
    /** Không trả pong cho ping (giả lập mạng chết im lặng). */
    public volatile boolean silent = false;

    public FakeWsServer() throws IOException {
        server = new ServerSocket(0, 5, InetAddress.getLoopbackAddress());
        Thread t = new Thread(() -> {
            while (!closed) {
                try {
                    Socket s = server.accept();
                    connections.incrementAndGet();
                    Thread c = new Thread(() -> serve(s), "fake-ws-conn");
                    c.setDaemon(true);
                    c.start();
                } catch (IOException e) {
                    return;
                }
            }
        }, "fake-ws");
        t.setDaemon(true);
        t.start();
    }

    public int port() { return server.getLocalPort(); }

    public String url() { return "ws://127.0.0.1:" + port() + "/events"; }

    public int clientCount() { return (int) clients.stream().filter(s -> !s.isClosed()).count(); }

    private void serve(Socket s) {
        try (s) {
            DataInputStream in = new DataInputStream(s.getInputStream());
            OutputStream out = s.getOutputStream();
            StringBuilder head = new StringBuilder();
            int b;
            while (!head.toString().endsWith("\r\n\r\n") && (b = in.read()) >= 0) head.append((char) b);
            String key = null;
            for (String line : head.toString().split("\r\n")) {
                String l = line.toLowerCase();
                if (l.startsWith("sec-websocket-key:")) key = line.substring(18).trim();
                if (l.startsWith("authorization:")) authHeaders.add(line.substring(14).trim());
            }
            if (rejectWith != 0) {
                out.write(("HTTP/1.1 " + rejectWith + " X\r\nContent-Length: 0\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
                out.flush();
                return;
            }
            String accept = Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-1").digest((key + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11").getBytes(StandardCharsets.US_ASCII)));
            out.write(("HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Accept: " + accept + "\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
            out.flush();
            clients.add(s);
            while (true) {
                int b0 = in.readUnsignedByte(), b1 = in.readUnsignedByte();
                int op = b0 & 0x0F;
                long len = b1 & 0x7F;
                if (len == 126) len = in.readUnsignedShort(); else if (len == 127) len = in.readLong();
                byte[] mask = new byte[4];
                if ((b1 & 0x80) != 0) in.readFully(mask);
                byte[] data = new byte[(int) len];
                in.readFully(data);
                for (int i = 0; i < data.length; i++) data[i] ^= mask[i % 4];
                if (op == 1) received.add(new String(data, StandardCharsets.UTF_8));
                else if (op == 9) { pings.incrementAndGet(); if (!silent) frame(out, 10, data); }
                else if (op == 8) { frame(out, 8, data); return; }
            }
        } catch (Exception ignored) {
            // kết nối đóng
        }
    }

    private static synchronized void frame(OutputStream out, int op, byte[] data) throws IOException {
        ByteArrayOutputStream f = new ByteArrayOutputStream();
        f.write(0x80 | op);
        if (data.length < 126) f.write(data.length);
        else { f.write(126); f.write(data.length >> 8); f.write(data.length & 0xFF); }
        f.write(data);
        out.write(f.toByteArray());
        out.flush();
    }

    /** Gửi một tin văn bản cho mọi client đang kết nối. */
    public void send(String text) {
        for (Socket s : clients) {
            try {
                if (!s.isClosed()) frame(s.getOutputStream(), 1, text.getBytes(StandardCharsets.UTF_8));
            } catch (IOException ignored) {
                // client đã đóng
            }
        }
    }

    /** Cắt đứt mọi kết nối đột ngột (không gửi khung đóng). */
    public void dropAll() {
        for (Socket s : clients) {
            try {
                s.close();
            } catch (IOException ignored) {
                // đã đóng
            }
        }
        clients.clear();
    }

    @Override
    public void close() {
        closed = true;
        dropAll();
        try {
            server.close();
        } catch (IOException ignored) {
            // đã đóng
        }
    }
}
