package com.bosskin.it.attendance;

import com.bosskin.repository.employee.EmployeeRepository;
import com.bosskin.support.IntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** Bảng công theo ngày chỉ liệt kê người đang làm ở ngày đó (đã vào, chưa nghỉ). */
class DayViewEmploymentTest extends IntegrationTest {

    @Autowired EmployeeRepository employeeRepository;

    private static final LocalDate LEAVE = LocalDate.of(2026, 11, 20);

    private Set<Long> idsOn(String token, LocalDate day) {
        Set<Long> ids = new HashSet<>();
        api.get(token, "/api/v1/attendances/day-view?date=" + day).expectOk().body()
            .forEach(r -> ids.add(r.get("employeeId").asLong()));
        return ids;
    }

    @Test
    @DisplayName("Người đã nghỉ không hiện ở ngày sau ngày nghỉ, vẫn hiện đến hết ngày nghỉ; người chưa vào làm không hiện ở ngày trước ngày vào")
    void hidesEmployeesOutsideEmployment() {
        var c = fixture.standardCompany();
        var left = employeeRepository.findById(c.emp(6).id()).orElseThrow();
        left.setJoinDate(LocalDate.of(2026, 11, 13));
        left.setLeaveDate(LEAVE);
        employeeRepository.save(left);
        long id = left.getId();

        assertThat(idsOn(c.adminToken, LEAVE.minusDays(1))).contains(id);
        assertThat(idsOn(c.adminToken, LEAVE)).contains(id);
        assertThat(idsOn(c.adminToken, LEAVE.plusDays(1))).doesNotContain(id);
        assertThat(idsOn(c.adminToken, LocalDate.of(2026, 11, 12))).doesNotContain(id);
        // người khác không bị ảnh hưởng
        assertThat(idsOn(c.adminToken, LEAVE.plusDays(1))).contains(c.emp(5).id());
    }

    @Test
    @DisplayName("Báo cáo tổng hợp công tháng: người đã nghỉ trước đầu tháng không có dòng; người nghỉ giữa tháng vẫn có")
    void attendanceSummaryHidesLongGone() throws Exception {
        var c = fixture.standardCompany();
        var gone = employeeRepository.findById(c.emp(6).id()).orElseThrow();
        gone.setLeaveDate(LocalDate.of(2026, 10, 20));
        var midMonth = employeeRepository.findById(c.emp(7).id()).orElseThrow();
        midMonth.setLeaveDate(LocalDate.of(2026, 11, 10));
        employeeRepository.saveAll(java.util.List.of(gone, midMonth));

        byte[] xlsx = api.download(c.adminToken, "/api/v1/reports/attendance-summary?year=2026&month=11", "vi");
        StringBuilder all = new StringBuilder();
        try (var wb = new org.apache.poi.xssf.usermodel.XSSFWorkbook(new java.io.ByteArrayInputStream(xlsx))) {
            wb.getSheetAt(0).forEach(row -> row.forEach(cell -> all.append(cell.toString()).append('|')));
        }
        assertThat(all.toString()).doesNotContain(c.emp(6).code()).contains(c.emp(7).code()).contains(c.emp(5).code());
    }

    @Test
    @DisplayName("Lưới phân ca (/shifts/employees) không liệt kê người đã nghỉ việc")
    void shiftPickerHidesInactive() {
        var c = fixture.standardCompany();
        var gone = employeeRepository.findById(c.emp(6).id()).orElseThrow();
        gone.setStatus(com.bosskin.entity.employee.Employee.Status.INACTIVE);
        gone.setLeaveDate(LEAVE);
        employeeRepository.save(gone);

        Set<Long> ids = new HashSet<>();
        api.get(c.adminToken, "/api/v1/shifts/employees").expectOk().body()
            .forEach(r -> ids.add(r.get("id").asLong()));
        assertThat(ids).doesNotContain(gone.getId()).contains(c.emp(5).id());
    }
}
