package com.bosskin.i18n;

import com.bosskin.service.notify.AlertService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.async.AsyncRequestNotUsableException;

import java.io.IOException;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

class ApiExceptionHandlerClientAbortTest {

    @Test
    @DisplayName("Client đóng kết nối giữa chừng (ô bản đồ bị huỷ): không trả 500, không báo cảnh báo vận hành")
    void clientAbortIsNotAnError() throws Exception {
        AlertService alerts = mock(AlertService.class);
        var handler = new ApiExceptionHandler(alerts);
        var req = new MockHttpServletRequest("GET", "/api/v1/map-tiles/10/812/483.png");

        ResponseEntity<Map<String, Object>> r1 = handler.handleOther(new AsyncRequestNotUsableException("ServletOutputStream failed to write: Broken pipe"), req);
        ResponseEntity<Map<String, Object>> r2 = handler.handleOther(new IOException("Connection reset by peer"), req);
        ResponseEntity<Map<String, Object>> r3 = handler.handleOther(new RuntimeException("x", new IOException("Broken pipe")), req);

        assertThat(r1).isNull();
        assertThat(r2).isNull();
        assertThat(r3).isNull();
        verifyNoInteractions(alerts);
    }

    @Test
    @DisplayName("Lỗi thật vẫn là 500 và vẫn báo")
    void realErrorStill500() throws Exception {
        AlertService alerts = mock(AlertService.class);
        var handler = new ApiExceptionHandler(alerts);
        var req = new MockHttpServletRequest("GET", "/api/v1/x");
        ResponseEntity<Map<String, Object>> r = handler.handleOther(new IllegalStateException("boom"), req);
        assertThat(r).isNotNull();
        assertThat(r.getStatusCode().value()).isEqualTo(500);
    }
}
