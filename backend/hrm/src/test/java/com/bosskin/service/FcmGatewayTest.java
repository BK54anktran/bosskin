package com.bosskin.service;

import com.bosskin.entity.notification.FcmNotificationLog;
import com.bosskin.repository.notification.FcmTokenRepository;
import com.bosskin.service.notification.FcmGateway;
import com.bosskin.service.notification.FcmLogWriter;
import com.bosskin.service.notification.FcmService;
import com.google.firebase.messaging.FirebaseMessagingException;
import com.google.firebase.messaging.Message;
import com.google.firebase.messaging.MessagingErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/** Cổng FCM tự ghi nhật ký mọi lượt gửi, không phụ thuộc chức năng gọi (V108); không cần Docker / Firebase thật. */
class FcmGatewayTest {

    final List<FcmNotificationLog> written = new ArrayList<>();
    FcmTokenRepository tokens = mock(FcmTokenRepository.class);
    FcmLogWriter writer = mock(FcmLogWriter.class);
    boolean configured = true;
    FirebaseMessagingException failure;
    int transmitted;

    FcmGateway gateway;

    @BeforeEach
    void setUp() {
        doAnswer(i -> written.add(i.getArgument(0))).when(writer).write(any());
        gateway = new FcmGateway(tokens, writer) {
            @Override protected boolean configured() { return configured; }
            @Override protected String transmit(Message m) throws FirebaseMessagingException {
                transmitted++;
                if (failure != null) throw failure;
                return "projects/p/messages/abc123";
            }
        };
    }

    private static Message msg(String token) { return Message.builder().setToken(token).putData("k", "v").build(); }

    private static FirebaseMessagingException fcmError(MessagingErrorCode code) {
        FirebaseMessagingException e = mock(FirebaseMessagingException.class);
        when(e.getMessagingErrorCode()).thenReturn(code);
        when(e.getMessage()).thenReturn("fcm said " + code);
        return e;
    }

    @Test
    void successIsLoggedWithMessageIdAndTokenTailOnly() {
        String token = "aaaaaaaaaaaaaaaaaaaa1234567890abcdef";
        var r = gateway.send(7L, token, "SHIFT_REMINDER", "Sắp tới ca", Map.of("workDate", "2026-11-24"), () -> msg(token));
        assertTrue(r.ok());
        assertEquals(1, written.size());
        FcmNotificationLog row = written.get(0);
        assertEquals("SUCCESS", row.getStatus());
        assertEquals(7L, row.getUserId());
        assertEquals("SHIFT_REMINDER", row.getType());
        assertEquals("projects/p/messages/abc123", row.getMessageId());
        assertEquals("1234567890abcdef", row.getTokenTail()); // không lưu token đầy đủ
        assertEquals("{\"workDate\":\"2026-11-24\"}", row.getData());
        assertNotNull(row.getDurationMs());
    }

    @Test
    void deadTokenIsLoggedAndDropped() {
        failure = fcmError(MessagingErrorCode.UNREGISTERED);
        when(tokens.deleteByToken(anyString())).thenReturn(1);
        var r = gateway.send(7L, "tok-dead-0123456789", "CHECK_IN", "t", null, () -> msg("tok-dead-0123456789"));
        assertFalse(r.ok());
        assertEquals("UNREGISTERED", r.errorCode());
        FcmNotificationLog row = written.get(0);
        assertEquals("FAILED", row.getStatus());
        assertTrue(row.isTokenDropped());
        verify(tokens).deleteByToken("tok-dead-0123456789");
    }

    @Test
    void otherFcmErrorKeepsTokenButIsLogged() {
        failure = fcmError(MessagingErrorCode.QUOTA_EXCEEDED);
        gateway.send(7L, "tok-ok-0123456789012", "X", "t", null, () -> msg("tok-ok-0123456789012"));
        assertEquals("QUOTA_EXCEEDED", written.get(0).getErrorCode());
        assertFalse(written.get(0).isTokenDropped());
        verify(tokens, never()).deleteByToken(anyString());
    }

    @Test
    void notConfiguredIsLoggedAsSkippedWithoutCallingFcm() {
        configured = false;
        var r = gateway.send(7L, "tok", "X", "t", null, () -> { fail("không được dựng tin"); return null; });
        assertTrue(r.skipped());
        assertEquals(0, transmitted);
        assertEquals("NOT_CONFIGURED", written.get(0).getErrorCode());
    }

    @Test
    void blankTokenIsLoggedAsSkipped() {
        gateway.send(7L, " ", "X", "t", null, () -> { fail("không được dựng tin"); return null; });
        assertEquals(0, transmitted);
        assertEquals("NO_TOKEN", written.get(0).getErrorCode());
        assertNull(written.get(0).getTokenTail());
    }

    @Test
    void messageBuildErrorIsLoggedNotThrown() {
        var r = gateway.send(7L, "tok-0123456789012345", "X", "t", null, () -> { throw new IllegalArgumentException("bad message"); });
        assertEquals("FAILED", r.status());
        assertEquals("ERROR", r.errorCode());
        assertEquals(1, written.size());
    }

    @Test
    void logWriterFailureNeverBreaksSending() {
        doThrow(new IllegalStateException("db down")).when(writer).write(any());
        var r = gateway.send(7L, "tok-0123456789012345", "X", "t", null, () -> msg("tok-0123456789012345"));
        assertTrue(r.ok());
    }

    @Test
    void genericSendThroughFcmServiceIsLoggedToo() {
        FcmService svc = new FcmService(gateway);
        svc.sendSimple(9L, "tok-0123456789012345", "LEAVE_REQUEST", "Đơn mới", "nội dung", Map.of("route", "/leaves"));
        assertEquals(1, written.size());
        assertEquals("LEAVE_REQUEST", written.get(0).getType());
        assertEquals(9L, written.get(0).getUserId());
    }

    @Test
    void testSendReportsErrorsToCallerAndStillLogs() {
        configured = false;
        var ex = assertThrows(ResponseStatusException.class, () -> new FcmService(gateway).sendTest(9L, "tok", "t", "b"));
        assertEquals("error.notification.not_configured", ex.getReason());
        assertEquals("TEST", written.get(0).getType());

        configured = true;
        ex = assertThrows(ResponseStatusException.class, () -> new FcmService(gateway).sendTest(9L, null, "t", "b"));
        assertEquals("error.notification.no_device", ex.getReason());

        failure = fcmError(MessagingErrorCode.UNAVAILABLE);
        ex = assertThrows(ResponseStatusException.class, () -> new FcmService(gateway).sendTest(9L, "tok-0123456789012345", "t", "b"));
        assertEquals("error.notification.send_failed|UNAVAILABLE", ex.getReason());
        assertEquals(3, written.size());
    }
}
