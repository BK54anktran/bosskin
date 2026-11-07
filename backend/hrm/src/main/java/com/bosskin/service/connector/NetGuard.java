package com.bosskin.service.connector;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.net.ssl.SNIHostName;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.List;

/**
 * Chính sách mạng cho MỌI kết nối do server chủ động thực hiện ra ngoài (HTTP, WebSocket, MQTT, ZK TCP…) — một chỗ duy nhất (chống SSRF).
 *
 * <p>Luôn chặn: link-local (gồm metadata đám mây 169.254.x), multicast, 0.0.0.0 / 0.x. Loopback / mạng riêng (RFC 1918, 100.64/10, fc00::/7) chỉ
 * cho phép khi {@code app.timeclock.pull.allow-private=true} (server cùng mạng với máy). MỌI địa chỉ DNS trả về đều phải hợp lệ.
 *
 * <p><b>Chống DNS rebinding</b>: với socket thô ({@link #connect}, {@link #connectTls}, {@link GuardedSocket}) địa chỉ đã kiểm được GHIM vào kết nối
 * (không phân giải lại), nên chống được rebinding thật sự. {@code java.net.http} (HTTP, WebSocket) không ghim được trên Java 17: chỉ kiểm lại ở
 * mỗi lần kết nối / kết nối lại — còn một khe hở rất nhỏ giữa lúc kiểm và lúc kết nối.
 */
@Component
public class NetGuard {

    @Value("${app.timeclock.pull.allow-private:false}")
    private boolean allowPrivate;

    public boolean allowed(InetAddress a) {
        if (a.isAnyLocalAddress() || a.isMulticastAddress() || a.isLinkLocalAddress()) return false;
        byte[] b = a.getAddress();
        if (b.length == 4 && b[0] == 0) return false;
        boolean internal = a.isLoopbackAddress() || a.isSiteLocalAddress()
            || (b.length == 4 && (b[0] & 0xFF) == 100 && (b[1] & 0xC0) == 64)      // 100.64.0.0/10
            || (b.length == 16 && (b[0] & 0xFE) == 0xFC);                            // fc00::/7
        return !internal || allowPrivate;
    }

    /** Phân giải tên máy; mọi địa chỉ phải được phép. Trả danh sách đã kiểm (không rỗng). */
    public List<InetAddress> resolve(String host) {
        if (host == null || host.isBlank()) throw new ConnectorException("url");
        InetAddress[] all;
        try {
            all = InetAddress.getAllByName(host);
        } catch (UnknownHostException e) {
            throw new ConnectorException("dns", e);
        }
        List<InetAddress> ok = new ArrayList<>();
        for (InetAddress a : all) {
            if (!allowed(a)) throw new ConnectorException("blocked_address");
            ok.add(a);
        }
        if (ok.isEmpty()) throw new ConnectorException("dns");
        return ok;
    }

    /** Kiểm đích của một URI (kết nối bằng thư viện không ghim được địa chỉ). */
    public void check(java.net.URI uri) {
        resolve(uri.getHost());
    }

    /** Socket UDP đã "kết nối" tới địa chỉ đã kiểm (chỉ nhận gói từ đúng máy đó, không nhận gói của nơi khác gửi tới). */
    public java.net.DatagramSocket udp(String host, int port, int timeoutMs) {
        java.net.InetAddress target = resolve(host).get(0);
        try {
            java.net.DatagramSocket s = new java.net.DatagramSocket();
            s.setSoTimeout(timeoutMs);
            s.connect(target, port);
            return s;
        } catch (java.net.SocketException e) {
            throw new ConnectorException("connect", e);
        }
    }

    /** Socket TCP thô, địa chỉ đã kiểm được ghim vào kết nối. */
    public Socket connect(String host, int port, int timeoutMs) {
        ConnectorException last = new ConnectorException("connect");
        for (InetAddress a : resolve(host)) {
            Socket s = new Socket();
            try {
                s.connect(new InetSocketAddress(a, port), timeoutMs);
                s.setSoTimeout(timeoutMs);
                s.setTcpNoDelay(true);
                return s;
            } catch (SocketTimeoutException e) {
                closeQuietly(s);
                last = new ConnectorException("timeout", e);
            } catch (IOException e) {
                closeQuietly(s);
                last = new ConnectorException("connect", e);
            }
        }
        throw last;
    }

    /** TLS trên socket đã ghim: SNI + kiểm tên máy theo chứng chỉ (HTTPS). */
    public SSLSocket connectTls(String host, int port, int timeoutMs) {
        Socket plain = connect(host, port, timeoutMs);
        try {
            SSLSocket tls = (SSLSocket) ((SSLSocketFactory) SSLSocketFactory.getDefault()).createSocket(plain, host, port, true);
            SSLParameters p = tls.getSSLParameters();
            p.setEndpointIdentificationAlgorithm("HTTPS");
            try {
                p.setServerNames(List.of(new SNIHostName(host)));
            } catch (IllegalArgumentException ignored) {
                // host là địa chỉ IP: không có SNI
            }
            tls.setSSLParameters(p);
            tls.setSoTimeout(timeoutMs);
            tls.startHandshake();
            return tls;
        } catch (IOException e) {
            closeQuietly(plain);
            throw new ConnectorException("tls", e);
        }
    }

    /** Socket cho thư viện bên thứ ba (Paho MQTT…): mỗi lần {@code connect} đều kiểm lại đích và ghim địa chỉ. */
    public javax.net.SocketFactory guardedFactory() {
        return new javax.net.SocketFactory() {
            @Override public Socket createSocket() { return new GuardedSocket(NetGuard.this); }
            @Override public Socket createSocket(String h, int p) throws IOException { Socket s = createSocket(); s.connect(new InetSocketAddress(h, p)); return s; }
            @Override public Socket createSocket(String h, int p, InetAddress la, int lp) throws IOException { return createSocket(h, p); }
            @Override public Socket createSocket(InetAddress a, int p) throws IOException { Socket s = createSocket(); s.connect(new InetSocketAddress(a, p)); return s; }
            @Override public Socket createSocket(InetAddress a, int p, InetAddress la, int lp) throws IOException { return createSocket(a, p); }
        };
    }

    static final class GuardedSocket extends Socket {
        private final NetGuard guard;
        GuardedSocket(NetGuard guard) { this.guard = guard; }

        @Override
        public void connect(java.net.SocketAddress endpoint, int timeout) throws IOException {
            if (!(endpoint instanceof InetSocketAddress isa)) throw new IOException("unsupported address");
            String host = isa.isUnresolved() ? isa.getHostString() : isa.getAddress().getHostAddress();
            ConnectorException last = new ConnectorException("connect");
            for (InetAddress a : guard.resolve(host)) {
                try {
                    super.connect(new InetSocketAddress(a, isa.getPort()), timeout);
                    return;
                } catch (IOException e) {
                    last = new ConnectorException("connect", e);
                }
            }
            throw new IOException(last.code(), last);
        }
    }

    private static void closeQuietly(Socket s) {
        try { s.close(); } catch (IOException ignored) { /* đã đóng */ }
    }
}
