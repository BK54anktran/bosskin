package com.bosskin.support;

import io.moquette.broker.Server;
import io.moquette.broker.config.IConfig;
import io.moquette.broker.config.MemoryConfig;
import io.moquette.broker.security.IAuthenticator;
import io.moquette.broker.security.PermitAllAuthorizatorPolicy;
import org.eclipse.paho.client.mqttv3.MqttClient;
import org.eclipse.paho.client.mqttv3.MqttMessage;
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence;

import java.io.IOException;
import java.net.ServerSocket;
import java.util.Collections;
import java.util.Properties;

/** Broker MQTT nhúng (Moquette) ở loopback cho test; có thể dừng / bật lại trên cùng cổng và bắt buộc tài khoản. */
public final class EmbeddedMqttBroker implements AutoCloseable {

    private final int port;
    private Server server;
    private final String user;
    private final String password;

    /** {@code user} null = ai cũng vào được. */
    public EmbeddedMqttBroker(String user, String password) throws IOException {
        try (ServerSocket s = new ServerSocket(0)) {
            this.port = s.getLocalPort();
        }
        this.user = user;
        this.password = password;
        start();
    }

    public int port() { return port; }

    public String url() { return "tcp://127.0.0.1:" + port; }

    public void start() throws IOException {
        Properties p = new Properties();
        p.setProperty(IConfig.HOST_PROPERTY_NAME, "127.0.0.1");
        p.setProperty(IConfig.PORT_PROPERTY_NAME, Integer.toString(port));
        p.setProperty(IConfig.PERSISTENCE_ENABLED_PROPERTY_NAME, "false");
        p.setProperty(IConfig.ALLOW_ANONYMOUS_PROPERTY_NAME, user == null ? "true" : "false");
        IAuthenticator auth = (client, u, pw) -> user == null || (user.equals(u) && pw != null && password.equals(new String(pw)));
        server = new Server();
        server.startServer(new MemoryConfig(p), Collections.emptyList(), null, auth, new PermitAllAuthorizatorPolicy());
    }

    public void stop() {
        if (server != null) {
            server.stopServer();
            server = null;
        }
    }

    /** Phát một tin QoS 1 bằng một client riêng. */
    public void publish(String topic, String payload) throws Exception {
        MqttClient c = new MqttClient(url(), "pub-" + System.nanoTime(), new MemoryPersistence());
        var o = new org.eclipse.paho.client.mqttv3.MqttConnectOptions();
        if (user != null) { o.setUserName(user); o.setPassword(password.toCharArray()); }
        c.connect(o);
        MqttMessage m = new MqttMessage(payload.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        m.setQos(1);
        c.publish(topic, m);
        c.disconnect();
        c.close();
    }

    @Override
    public void close() {
        stop();
    }
}
