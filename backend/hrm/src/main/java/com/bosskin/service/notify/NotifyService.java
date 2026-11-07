package com.bosskin.service.notify;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import jakarta.annotation.PreDestroy;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * Cửa duy nhất để báo tin cho quản trị viên: {@code publish(NotifyMessage)} → chọn kênh theo chủ đề → gửi.
 * <ul>
 *   <li>Định tuyến: {@code app.notify.routes.<chủ-đề>} (env {@code NOTIFY_ROUTES_<CHỦ_ĐỀ>}), danh sách mã kênh cách nhau bằng dấu phẩy;
 *       không đặt thì dùng {@code app.notify.default-channels} (mặc định {@code email,discord}). Kênh chưa cấu hình tự bị bỏ qua.</li>
 *   <li>Không bao giờ ném lỗi và không chặn nơi gọi: gửi ở luồng riêng (hàng đợi giới hạn), mỗi kênh một khối bắt lỗi riêng — lỗi chỉ ghi log.
 *       Tắt luồng riêng bằng {@code app.notify.async=false} (dùng khi thử).</li>
 *   <li>{@link #publishAfterCommit}: đang trong giao dịch thì chờ commit xong mới gửi (rollback thì không báo).</li>
 * </ul>
 */
@Service
public class NotifyService {

    private static final Logger log = LoggerFactory.getLogger(NotifyService.class);

    private final List<NotifyChannel> channels;
    private final Environment env;
    private final boolean async;
    private final ThreadPoolExecutor pool;

    public NotifyService(List<NotifyChannel> channels, Environment env, @Value("${app.notify.async:true}") boolean async) {
        this.channels = channels;
        this.env = env;
        this.async = async;
        this.pool = new ThreadPoolExecutor(1, 2, 30, TimeUnit.SECONDS, new ArrayBlockingQueue<>(100), r -> {
            Thread t = new Thread(r, "notify");
            t.setDaemon(true);
            return t;
        }, new ThreadPoolExecutor.AbortPolicy());
    }

    /** Mã các kênh sẽ dùng cho chủ đề này (đã lọc kênh chưa cấu hình). Để kiểm tra / hiển thị. */
    public List<String> activeChannels(String topic) {
        return resolve(topic).stream().map(NotifyChannel::id).toList();
    }

    public void publish(NotifyMessage message) {
        try {
            List<NotifyChannel> targets = resolve(message.topic());
            if (targets.isEmpty()) return;
            if (!async) { deliver(targets, message); return; }
            pool.execute(() -> deliver(targets, message));
        } catch (RejectedExecutionException e) {
            log.warn("Thông báo '{}' bị bỏ: hàng đợi gửi đầy", message.topic());
        } catch (RuntimeException e) {
            log.warn("Thông báo '{}' không gửi được: {}", message.topic(), e.getClass().getSimpleName());
        }
    }

    public void publishAfterCommit(NotifyMessage message) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override public void afterCommit() { publish(message); }
            });
        } else {
            publish(message);
        }
    }

    private void deliver(List<NotifyChannel> targets, NotifyMessage message) {
        for (NotifyChannel c : targets) {
            try {
                c.send(message);
            } catch (Exception e) {
                // chỉ ghi loại lỗi: thông điệp lỗi của thư viện HTTP có thể kèm địa chỉ webhook (bí mật)
                log.warn("Kênh '{}' gửi thông báo '{}' lỗi: {}", c.id(), message.topic(), e.getClass().getSimpleName());
            }
        }
    }

    private List<NotifyChannel> resolve(String topic) {
        String key = "app.notify.routes." + (topic == null ? "" : topic.toLowerCase(Locale.ROOT));
        String route = env.getProperty(key);
        if (route == null || route.isBlank()) route = env.getProperty("app.notify.default-channels", "email,discord");
        List<String> ids = Arrays.stream(route.split("[,;]")).map(s -> s.trim().toLowerCase(Locale.ROOT)).filter(s -> !s.isEmpty()).toList();
        return channels.stream().filter(c -> ids.contains(c.id()) && c.available(topic)).toList();
    }

    @PreDestroy
    void shutdown() { pool.shutdown(); }
}
