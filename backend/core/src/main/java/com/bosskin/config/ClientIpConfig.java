package com.bosskin.config;

import com.bosskin.util.ClientIp;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;

/** Nạp cấu hình cho {@link ClientIp}: có tin X-Forwarded-For không (mặc định KHÔNG) và sau bao nhiêu lớp proxy. */
@Configuration
public class ClientIpConfig {

    @Value("${app.client-ip.trust-forwarded-for:false}")
    private boolean trustForwardedFor;
    @Value("${app.client-ip.trusted-hops:1}")
    private int trustedHops;

    @PostConstruct
    void apply() {
        ClientIp.configure(trustForwardedFor, trustedHops);
    }
}
