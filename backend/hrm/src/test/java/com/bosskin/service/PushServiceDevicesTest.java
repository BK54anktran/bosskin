package com.bosskin.service;

import com.bosskin.entity.notification.FcmToken;
import com.bosskin.repository.notification.FcmTokenRepository;
import com.bosskin.repository.notification.UserNotificationRepository;
import com.bosskin.service.notification.FcmService;
import com.bosskin.service.notification.PushService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/** Một tài khoản nhiều thiết bị nhận thông báo đẩy (V106); không cần Docker. */
class PushServiceDevicesTest {

    /** Kho token giả trong bộ nhớ. */
    final List<FcmToken> store = new ArrayList<>();
    FcmTokenRepository tokens = mock(FcmTokenRepository.class);
    PushService svc;
    long ids = 0;
    int clock = 0;

    @BeforeEach
    void setUp() {
        svc = new PushService(mock(UserNotificationRepository.class), tokens, mock(FcmService.class), new ObjectMapper());
        when(tokens.findByToken(anyString())).thenAnswer(i -> store.stream().filter(t -> t.getToken().equals(i.getArgument(0))).findFirst());
        when(tokens.save(any(FcmToken.class))).thenAnswer(i -> {
            FcmToken t = i.getArgument(0);
            if (t.getId() == null) { t.setId(++ids); store.add(t); }
            return t;
        });
        when(tokens.deleteByToken(anyString())).thenAnswer(i -> store.removeIf(t -> t.getToken().equals(i.getArgument(0))) ? 1 : 0);
        when(tokens.findByUserIdOrderByUpdatedAtAsc(any())).thenAnswer(i -> store.stream()
            .filter(t -> t.getUserId().equals(i.getArgument(0))).sorted(java.util.Comparator.comparing(FcmToken::getUpdatedAt)).toList());
    }

    private void reg(long user, String token) {
        svc.registerToken(user, token);
        // làm cho thời điểm ghi nhận tăng dần để thứ tự "cũ nhất" xác định
        store.stream().filter(t -> t.getToken().equals(token)).forEach(t -> t.setUpdatedAt(LocalDateTime.of(2026, 11, 23, 8, 0).plusMinutes(++clock)));
    }

    private List<String> of(long user) { return store.stream().filter(t -> t.getUserId().equals(user)).map(FcmToken::getToken).toList(); }

    @Test
    void secondDeviceIsAddedNotReplacing() {
        reg(1, "phone"); reg(1, "laptop");
        assertEquals(List.of("phone", "laptop"), of(1));
    }

    @Test
    void sameDeviceTwiceKeepsOneRow() {
        reg(1, "phone"); reg(1, "phone");
        assertEquals(List.of("phone"), of(1));
    }

    @Test
    void tokenMovesToTheOtherAccountOnSharedDevice() {
        reg(1, "shared"); reg(1, "phone");
        reg(2, "shared");
        assertEquals(List.of("phone"), of(1));
        assertEquals(List.of("shared"), of(2));
    }

    @Test
    void oldestDeviceDroppedBeyondTheLimit() {
        for (int i = 1; i <= 5; i++) reg(1, "d" + i);
        assertEquals(5, of(1).size());
        reg(1, "d6");
        assertEquals(List.of("d2", "d3", "d4", "d5", "d6"), of(1).stream().sorted().toList());
        assertFalse(of(1).contains("d1"));
    }
}
