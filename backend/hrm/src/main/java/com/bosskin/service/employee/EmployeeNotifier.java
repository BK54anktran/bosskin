package com.bosskin.service.employee;

import com.bosskin.entity.employee.Employee;
import com.bosskin.i18n.AppText;
import com.bosskin.repository.account.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Map;
import com.bosskin.service.notification.PushService;

/**
 * Báo kết quả xử lý (duyệt / từ chối / phát hành…) cho nhân viên bằng ngôn ngữ của họ.
 * Lỗi gửi chỉ ghi log, không làm hỏng nghiệp vụ gọi nó.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class EmployeeNotifier {

    private final UserRepository userRepository;
    private final PushService pushService;

    /** {@code key} → {@code push.<key>.title} / {@code push.<key>.body}; {@code args} điền vào phần nội dung. */
    public void notify(Employee employee, String type, String key, Map<String, String> data, Object... args) {
        if (employee == null) return;
        try {
            userRepository.findByEmployeeId(employee.getId())
                .filter(com.bosskin.entity.account.User::isEnabled)
                .ifPresent(u -> {
                    var loc = AppText.localeOf(u.getLanguage());
                    pushService.notifyUser(u, type, AppText.msgIn(loc, "push." + key + ".title"),
                        AppText.msgIn(loc, "push." + key + ".body", args),
                        com.bosskin.hrm.NotificationRoutes.withRoute(type, data));
                });
        } catch (RuntimeException ex) {
            log.warn("Không gửi được thông báo {} cho nhân viên {}: {}", type, employee.getId(), ex.getMessage());
        }
    }
}
