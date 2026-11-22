package com.bosskin.service.connector;

import com.bosskin.util.AppJson;
import com.bosskin.service.timeclock.TimeclockPunchService.Incoming;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Điểm mở rộng cho SDK của hãng: một driver mới chỉ cần implement {@link TimeclockDriver} và là một {@code @Component}; {@link DriverRegistry} tự nhận.
 * Test này dùng một driver mẫu (không phải SDK của hãng nào) để giữ hợp đồng của điểm mở rộng — xem docs/thiet-ke/may-cham-cong.md mục "Viết driver cho SDK của hãng".
 */
class DriverExtensionTest {

    /** Driver mẫu: "đọc" từ một danh sách trong bộ nhớ, như một SDK đã được bọc lại. */
    static class FakeSdkDriver implements TimeclockDriver {
        final List<Incoming> data;
        FakeSdkDriver(List<Incoming> data) { this.data = data; }
        @Override public String type() { return "FAKE_SDK"; }
        @Override public Mode mode() { return Mode.POLLING; }
        @Override public ObjectNode normalize(JsonNode config, Map<String, String> secrets) { return AppJson.MAPPER.createObjectNode(); }
        @Override public SyncResult poll(SyncContext ctx) {
            List<Incoming> fresh = data.stream().filter(i -> !i.at().isBefore(ctx.from())).toList();
            return new SyncResult(fresh, false, 0);
        }
        @Override public TestResult test(TestContext ctx) { return new TestResult(true, null, List.of(), data.size(), null); }
    }

    @Test
    @DisplayName("Driver mới tự vào danh bạ theo mã loại; mã trùng thì không khởi động; loại lạ bị từ chối")
    void registryDiscoversDrivers() {
        LocalDateTime t = LocalDateTime.of(2026, 11, 2, 8, 0);
        DriverRegistry reg = new DriverRegistry(List.of(new FakeSdkDriver(List.of(new Incoming("1001", t, "raw")))));
        assertThat(reg.find("FAKE_SDK")).isPresent();
        assertThat(reg.typesOf(TimeclockDriver.Mode.POLLING)).contains("FAKE_SDK");
        assertThat(reg.find("NOPE")).isEmpty();
        assertThatThrownBy(() -> reg.require("NOPE")).hasMessageContaining("vendor_invalid");
        assertThatThrownBy(() -> new DriverRegistry(List.of(new FakeSdkDriver(List.of()), new FakeSdkDriver(List.of())))).hasMessageContaining("FAKE_SDK");
        var r = reg.require("FAKE_SDK").poll(new TimeclockDriver.SyncContext(null, null, new TimeclockDriver.Secrets(Map.of()), null, java.time.ZoneId.of("UTC"),
            t.minusMinutes(5), t.plusMinutes(5), 100, System.nanoTime() + 1_000_000_000L));
        assertThat(r.punches()).extracting(Incoming::code).containsExactly("1001");
    }
}
