package com.bosskin.service.notification;

import com.bosskin.entity.notification.FcmToken;
import com.bosskin.entity.account.User;
import com.bosskin.entity.notification.UserNotification;
import com.bosskin.repository.notification.FcmTokenRepository;
import com.bosskin.repository.notification.UserNotificationRepository;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import org.springframework.web.server.ResponseStatusException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Thông báo của tài khoản (V33): ghi MỘT bản vào hộp thư ở máy chủ (đăng nhập máy nào cũng xem được) rồi đẩy tới
 * tất cả thiết bị đã đăng ký của tài khoản đó (điện thoại, máy tính…).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PushService {

    /** Hộp thư giữ tối đa chừng này ngày. */
    private static final int KEEP_DAYS = 90;

    private final UserNotificationRepository inbox;
    private final FcmTokenRepository tokens;
    private final FcmService fcmService;
    private final ObjectMapper mapper;

    /** Cách đẩy riêng tới MỘT thiết bị (token) của một loại thông báo cần dạng FCM khác mặc định (vd. nút hành động, nhật ký gửi). */
    @FunctionalInterface
    public interface DeviceSender {
        void send(String fcmToken);
    }

    /** Thông báo cho một tài khoản, tôn trọng công tắc theo loại ({@code notifCategories}): tắt thì không ghi hộp thư cũng không đẩy. */
    public void notifyUser(User user, String type, String title, String body, Map<String, String> data) {
        if (!user.wantsNotification(type)) return;
        send(user.getId(), type, title, body, data, null);
    }

    /**
     * Cửa DUY NHẤT để có thông báo: ghi hộp thư rồi đẩy tới thiết bị đã đăng ký của tài khoản — hai việc không tách được, nên
     * thông báo nào có trong hộp thư cũng được đẩy về máy. Lõi chỉ vận chuyển; tiêu đề / nội dung do module dựng.
     * {@code sender} = null: gửi tin chung ({@link FcmService#sendSimple}); khác null: module tự dựng tin cho từng thiết bị và gửi qua {@link FcmGateway} (cổng này tự ghi nhật ký gửi).
     * Không kiểm công tắc theo loại (xem {@link #notifyUser}).
     */
    public void send(Long userId, String type, String title, String body, Map<String, String> data, DeviceSender sender) {
        record(userId, type, title, body, data);
        Map<String, String> payload = new HashMap<>(data != null ? data : Map.of());
        payload.put("type", type);
        for (String t : tokensOf(userId)) {
            if (sender != null) sender.send(t); else fcmService.sendSimple(userId, t, type, title, body, payload);
        }
    }

    /**
     * Thông báo thử của chính người dùng: gửi tới MỌI thiết bị của tài khoản, báo lỗi rõ cho người gọi (chưa có thiết bị, FCM từ chối),
     * thành công ít nhất một máy thì ghi một bản vào hộp thư.
     */
    public void sendTest(Long userId, String title, String body) {
        List<String> devices = tokensOf(userId);
        if (devices.isEmpty()) fcmService.sendTest(userId, null, title, body); // ném lỗi "chưa có thiết bị"
        ResponseStatusException last = null;
        int ok = 0;
        for (String token : devices) {
            try { fcmService.sendTest(userId, token, title, body); ok++; }
            catch (ResponseStatusException e) { last = e; }
        }
        if (ok == 0 && last != null) throw last;
        record(userId, "TEST", title, body, null);
    }

    /** Chỉ lưu hộp thư — riêng tư: ghi hộp thư mà không đẩy chỉ được đi qua {@link #send}. */
    private void record(Long userId, String type, String title, String body, Map<String, String> data) {
        String json = null;
        if (data != null && !data.isEmpty()) {
            try { json = mapper.writeValueAsString(data); } catch (JacksonException e) { /* bỏ data */ }
        }
        inbox.save(UserNotification.builder().userId(userId).type(type)
            .title(cut(title, 200)).body(cut(body, 1000)).data(json != null && json.length() <= 1000 ? json : null)
            .createdAt(com.bosskin.core.CompanyZone.now()).build());
    }

    private List<String> tokensOf(Long userId) {
        return tokens.findByUserId(userId).stream().map(FcmToken::getToken).toList();
    }

    /** Số thiết bị nhận thông báo đẩy tối đa của một tài khoản; vượt thì bỏ thiết bị lâu nhất chưa đăng ký lại. */
    static final int MAX_DEVICES = 5;

    /**
     * Đăng ký thiết bị nhận thông báo đẩy: một tài khoản có NHIỀU thiết bị (điện thoại, máy tính…), thông báo đẩy tới tất cả; đăng xuất
     * trên máy nào thì chỉ máy đó ngừng nhận ({@code AuthService.logout} gỡ token). Token từng thuộc tài khoản khác (máy dùng chung)
     * thì chuyển sang tài khoản này. Vượt {@link #MAX_DEVICES} thì bỏ thiết bị cũ nhất. Hộp thư dùng chung — đăng nhập máy nào cũng xem được.
     */
    @Transactional
    public void registerToken(Long userId, String token) {
        LocalDateTime now = com.bosskin.core.CompanyZone.now();
        var existing = tokens.findByToken(token);
        if (existing.isPresent() && existing.get().getUserId().equals(userId)) {
            existing.get().setUpdatedAt(now); // máy này đã có: chỉ ghi nhận còn dùng
            tokens.save(existing.get());
            return;
        }
        existing.ifPresent(t -> tokens.deleteByToken(token)); // token của tài khoản khác → chuyển sang tài khoản này
        tokens.save(FcmToken.builder().userId(userId).token(token).createdAt(now).updatedAt(now).build());
        List<FcmToken> mine = tokens.findByUserIdOrderByUpdatedAtAsc(userId);
        for (int i = 0; i < mine.size() - MAX_DEVICES; i++) tokens.deleteByToken(mine.get(i).getToken());
    }

    /** Dọn thông báo cũ hơn {@value #KEEP_DAYS} ngày. */
    @Scheduled(cron = "0 20 3 * * *")
    public void purgeOld() {
        int n = inbox.deleteOlderThan(com.bosskin.core.CompanyZone.now().minusDays(KEEP_DAYS));
        if (n > 0) log.info("Đã dọn {} thông báo cũ", n);
    }

    private static String cut(String s, int max) {
        return s == null ? "" : s.length() <= max ? s : s.substring(0, max);
    }
}
