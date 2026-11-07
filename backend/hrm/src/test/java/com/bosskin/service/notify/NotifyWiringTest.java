package com.bosskin.service.notify;

import com.bosskin.service.mail.MailService;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.MapPropertySource;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** Spring tự nhận mọi kênh và đọc đúng khoá cấu hình (cùng tên với application.yml / biến môi trường). Không cần CSDL. */
class NotifyWiringTest {

    @Import({EmailNotifyChannel.class, DiscordNotifyChannel.class, NotifyService.class})
    static class Cfg {
        @Bean MailService mail() {
            return new MailService() {
                @Override public boolean available() { return true; }
                @Override public void send(String to, String subject, String body) { }
            };
        }
    }

    private static AnnotationConfigApplicationContext ctx(Map<String, Object> props) {
        AnnotationConfigApplicationContext c = new AnnotationConfigApplicationContext();
        c.getEnvironment().getPropertySources().addFirst(new MapPropertySource("t", props));
        c.register(Cfg.class);
        c.refresh();
        return c;
    }

    @Test
    void nothingConfiguredMeansNoChannels() {
        try (var c = ctx(Map.of())) {
            assertEquals(List.of(), c.getBean(NotifyService.class).activeChannels("trial-request"));
        }
    }

    @Test
    void configuredChannelsAreDiscoveredAndRoutable() {
        Map<String, Object> p = Map.of("app.notify.email.to", "a@x.com", "app.notify.discord.webhook-url", "https://discord.com/api/webhooks/1/abc");
        try (var c = ctx(p)) {
            NotifyService s = c.getBean(NotifyService.class);
            assertEquals(List.of("email", "discord"), s.activeChannels("trial-request"));
        }
        try (var c = ctx(Map.of("app.notify.email.to", "a@x.com", "app.notify.discord.webhook-url", "https://discord.com/api/webhooks/1/abc",
            "app.notify.routes.trial-request", "discord"))) {
            assertEquals(List.of("discord"), c.getBean(NotifyService.class).activeChannels("trial-request"));
        }
    }

    @Test
    void trialExpiringTopicUsesItsOwnDiscordWebhookEvenWithoutDefault() {
        try (var c = ctx(Map.of("app.notify.discord.webhooks.trial-expiring", "https://discord.com/api/webhooks/2/xyz",
            "app.notify.routes.trial-expiring", "discord"))) {
            NotifyService s = c.getBean(NotifyService.class);
            assertEquals(List.of("discord"), s.activeChannels("trial-expiring"));
            assertEquals(List.of(), s.activeChannels("trial-request"), "không có webhook mặc định");
        }
    }
}
