package com.bosskin.support;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.containers.MySQLContainer;

/**
 * Lớp cha cho integration test: Spring context đầy đủ + MySQL 8 thật (Testcontainers)
 * + toàn bộ migration Flyway.
 *
 * Container được khởi động một lần cho cả lượt chạy test (singleton) để test nhanh.
 * Mỗi test tự tạo công ty riêng qua {@link Fixture}, nên các test không đụng dữ liệu nhau
 * và không cần dọn DB.
 *
 * Cần Docker. Trên GitHub Actions (ubuntu-latest) Docker có sẵn.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({Fixture.class, Api.class, IntegrationTest.TestClockConfig.class})
public abstract class IntegrationTest {

    /**
     * Không có Docker (phiên cloud…): chạy với MySQL 8 có sẵn bằng {@code -Dit.db.url=jdbc:mysql://… -Dit.db.username=… -Dit.db.password=…}
     * (CSDL trống hoặc đã migrate bằng đúng bộ migration này). Không đặt = Testcontainers như cũ (CI).
     */
    private static final String EXTERNAL_URL = System.getProperty("it.db.url");

    static final MySQLContainer<?> MYSQL = EXTERNAL_URL != null ? null : new MySQLContainer<>("mysql:8.0")
        .withDatabaseName("bosskin")
        .withUrlParam("serverTimezone", "Asia/Ho_Chi_Minh")
        .withUrlParam("allowPublicKeyRetrieval", "true")
        .withUrlParam("useSSL", "false");

    static {
        // Như BosskinApplication.main — máy chạy test (CI) thường để UTC, createdAt sẽ lệch 7 giờ so với clock nghiệp vụ
        java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("Asia/Ho_Chi_Minh"));
        if (MYSQL != null) MYSQL.start();
    }

    @org.springframework.test.context.DynamicPropertySource
    static void datasource(org.springframework.test.context.DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", () -> MYSQL != null ? MYSQL.getJdbcUrl() : EXTERNAL_URL);
        r.add("spring.datasource.username", () -> MYSQL != null ? MYSQL.getUsername() : System.getProperty("it.db.username", "root"));
        r.add("spring.datasource.password", () -> MYSQL != null ? MYSQL.getPassword() : System.getProperty("it.db.password", ""));
    }

    @Autowired
    protected Fixture fixture;

    @Autowired
    protected Api api;

    /** Giả lập giờ cho nghiệp vụ chấm công: {@code clock.set(LocalDateTime.of(...))}. */
    @Autowired
    protected MutableClock clock;

    @org.junit.jupiter.api.BeforeEach
    void resetClock() {
        clock.reset();
    }

    @Autowired
    private org.springframework.context.ApplicationContext testContext;

    /**
     * Một lượt chạy có NHIỀU Spring context (lớp test có @TestPropertySource / @Import riêng). Vài lớp tiện ích giữ bean ở biến
     * static (bean của context tạo SAU CÙNG); test của context khác sẽ tra dữ liệu qua phiên JPA của context kia →
     * thực thể rời phiên, {@code LazyInitializationException} tuỳ thứ tự chạy. Gắn lại về context của test đang chạy.
     */
    @org.junit.jupiter.api.BeforeEach
    void rebindStaticHolders() {
        new com.bosskin.core.UserEmployees(testContext.getBean(com.bosskin.repository.EmployeeRepository.class));
        new com.bosskin.core.HrmCompany(testContext.getBean(com.bosskin.repository.HrmCompanySettingsRepository.class));
    }

    @org.springframework.boot.test.context.TestConfiguration
    static class TestClockConfig {
        @org.springframework.context.annotation.Bean
        @org.springframework.context.annotation.Primary
        MutableClock mutableClock() {
            return new MutableClock();
        }
    }
}
