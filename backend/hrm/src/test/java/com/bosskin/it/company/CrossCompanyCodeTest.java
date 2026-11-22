package com.bosskin.it.company;

import com.bosskin.support.Fixture;
import com.bosskin.support.IntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Mã danh mục chỉ duy nhất trong từng công ty: hai công ty dùng chung mã được, trong cùng công ty thì 409 (không phân biệt hoa thường). */
class CrossCompanyCodeTest extends IntegrationTest {

    private int createPosition(Fixture.TestCompany c, String code) {
        return api.post(c.adminToken, "/api/v1/positions", Map.of("name", "Chuc vu " + code, "code", code)).status();
    }

    private int createDepartment(Fixture.TestCompany c, String code) {
        return api.post(c.adminToken, "/api/v1/departments", Map.of("name", "Phong " + code, "code", code)).status();
    }

    private int createShift(Fixture.TestCompany c, String code) {
        return api.post(c.adminToken, "/api/v1/shifts", Map.of("code", code, "name", "Ca " + code, "startTime", "08:00", "endTime", "17:00")).status();
    }

    private int createLeaveType(Fixture.TestCompany c, String code) {
        return api.post(c.adminToken, "/api/v1/leaves/types", Map.of("code", code, "name", "Phep " + code, "unit", "DAY",
            "deductPerDay", 1, "paid", true, "active", true)).status();
    }

    private int createGrade(Fixture.TestCompany c, String code) {
        return api.post(c.adminToken, "/api/v1/salary-grades", Map.of("code", code, "name", "Bac " + code, "payType", "DAILY", "baseRate", 100000)).status();
    }

    @Test
    @DisplayName("Phòng ban / chức vụ / ca / loại phép / bậc lương: công ty khác dùng cùng mã được, cùng công ty thì 409 kể cả khác hoa thường")
    void codesAreScopedToCompany() {
        var a = fixture.newCompany();
        var b = fixture.newCompany();

        assertThat(createDepartment(a, "DUP")).isIn(200, 201);
        assertThat(createDepartment(b, "DUP")).as("công ty khác").isIn(200, 201);
        assertThat(createDepartment(a, "dup")).as("cùng công ty, khác hoa thường").isEqualTo(409);

        assertThat(createPosition(a, "DUP")).isIn(200, 201);
        assertThat(createPosition(b, "DUP")).as("công ty khác").isIn(200, 201);
        assertThat(createPosition(a, "dup")).as("cùng công ty").isEqualTo(409);

        assertThat(createShift(a, "DUP")).isIn(200, 201);
        assertThat(createShift(b, "DUP")).as("công ty khác").isIn(200, 201);
        assertThat(createShift(a, "dup")).as("cùng công ty").isEqualTo(409);

        assertThat(createLeaveType(a, "DUP")).isIn(200, 201);
        assertThat(createLeaveType(b, "DUP")).as("công ty khác").isIn(200, 201);
        assertThat(createLeaveType(a, "dup")).as("cùng công ty").isEqualTo(409);

        assertThat(createGrade(a, "DUP")).isIn(200, 201);
        assertThat(createGrade(b, "DUP")).as("công ty khác").isIn(200, 201);
        assertThat(createGrade(a, "dup")).as("cùng công ty").isEqualTo(409);
    }
}
