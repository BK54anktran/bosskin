package com.bosskin.it.excel;

import com.bosskin.entity.excel.ExcelHistory;
import com.bosskin.repository.excel.ExcelHistoryRepository;
import com.bosskin.service.storage.S3Service;
import com.bosskin.support.IntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.http.HttpMethod;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/** File đã xuất: người tạo + người cùng công ty đủ quyền (quyền xuất từng loại, xem cả công ty, dữ liệu nhạy cảm) tải lại được. */
class ExcelHistoryDownloadTest extends IntegrationTest {

    @MockitoBean S3Service s3;
    @Autowired ExcelHistoryRepository historyRepo;

    private static final byte[] FILE = {1, 2, 3, 4};

    private long roleWith(com.bosskin.support.Fixture.TestCompany c, String name, List<String> perms, Map<String, List<Long>> deptScopes) {
        Map<String, Object> body = new java.util.LinkedHashMap<>();
        body.put("name", name); body.put("description", "test"); body.put("permissions", perms); body.put("roleViewAllCompany", true);
        if (deptScopes != null) body.put("deptScopes", deptScopes);
        return api.post(c.adminToken, "/api/v1/roles", body).expectOk().id();
    }

    private String loginAs(com.bosskin.support.Fixture.TestCompany c, int emp, long roleId) {
        api.put(c.adminToken, "/api/v1/users/" + c.emp(emp).userId() + "/roles", Map.of("roleIds", List.of(roleId))).expectOk();
        return c.tokenOf(c.emp(emp));
    }

    /** Số tệp người dùng thấy ở màn Quản lý file — phải khớp quy tắc tải lại của màn Xuất / Nhập Excel. */
    private int fileManagerCount(String token) {
        return api.get(token, "/api/v1/storage/files").expectOk().body().path("total").asInt();
    }

    private boolean listed(String token, long historyId) {
        var r = api.get(token, "/api/v1/excel/history?type=EXPORT&size=100");
        if (!r.ok()) return false;
        for (var it : r.body().path("items")) if (it.path("id").asLong() == historyId) return true;
        return false;
    }

    @Test
    @DisplayName("Tải lại file xuất: người tạo, người đủ quyền cùng công ty được; thiếu quyền / bị giới hạn phòng ban / công ty khác thì không")
    void downloadRules() {
        when(s3.uploadRaw(any(), any(), any(), any())).thenReturn("http://localhost:9/bosskin-test/excel-history/x.xlsx");
        when(s3.keyFromUrl(any())).thenReturn("excel-history/x.xlsx");
        when(s3.downloadAsBytes(any())).thenReturn(FILE);

        var c = fixture.standardCompany();
        api.call(HttpMethod.POST, c.adminToken, "/api/v1/excel/export", Map.of("types", List.of("employee"))).expectOk();
        long hid = api.get(c.adminToken, "/api/v1/excel/history?type=EXPORT&size=5").body().path("items").get(0).path("id").asLong();
        String dl = "/api/v1/excel/history/" + hid + "/download";

        // người tạo
        assertThat(api.download(c.adminToken, dl)).isEqualTo(FILE);
        assertThat(fileManagerCount(c.adminToken)).isEqualTo(1);

        // link ký: chỉ khi kho tệp là S3; test chạy kho local nên 409 và app quay về /download
        assertThat(api.get(c.adminToken, "/api/v1/excel/history/" + hid + "/link").status()).isEqualTo(409);

        // đủ quyền: xuất excel + xem nhân viên (cả công ty) + dữ liệu nhạy cảm
        long full = roleWith(c, "Xuất đủ", List.of("EXCEL_EXPORT", "EMPLOYEE_VIEW", "EMPLOYEE_SENSITIVE_VIEW"), null);
        String tFull = loginAs(c, 4, full);
        assertThat(api.download(tFull, dl)).isEqualTo(FILE);
        assertThat(listed(tFull, hid)).isTrue();
        assertThat(fileManagerCount(tFull)).isEqualTo(1);

        // bị giới hạn phòng ban ở quyền xem nhân viên → không tải được, không thấy trong lịch sử
        long kt = c.departments.get("KT");
        long scoped = roleWith(c, "Xuất phòng KT", List.of("EXCEL_EXPORT", "EMPLOYEE_VIEW", "EMPLOYEE_SENSITIVE_VIEW"), Map.of("EMPLOYEE_VIEW", List.of(kt)));
        String tScoped = loginAs(c, 5, scoped);
        assertThat(api.get(tScoped, dl).status()).isEqualTo(403);
        assertThat(listed(tScoped, hid)).isFalse();
        assertThat(fileManagerCount(tScoped)).isZero();

        // thiếu quyền xem dữ liệu nhạy cảm
        long noSens = roleWith(c, "Xuất không nhạy cảm", List.of("EXCEL_EXPORT", "EMPLOYEE_VIEW"), null);
        String tNoSens = loginAs(c, 6, noSens);
        assertThat(api.get(tNoSens, dl).status()).isEqualTo(403);
        assertThat(fileManagerCount(tNoSens)).isZero();

        // có quyền xuất Excel nhưng không xem được nhân viên
        long noView = roleWith(c, "Chỉ xuất", List.of("EXCEL_EXPORT"), null);
        String tNoView = loginAs(c, 7, noView);
        assertThat(api.get(tNoView, dl).status()).isEqualTo(403);
        assertThat(fileManagerCount(tNoView)).isZero();

        // nhân viên thường
        assertThat(api.get(c.tokenOf(c.emp(8)), dl).status()).isEqualTo(403);
        assertThat(fileManagerCount(c.tokenOf(c.emp(8)))).isZero();

        // công ty khác (admin đủ quyền) không tải được
        var other = fixture.newCompany();
        assertThat(api.get(other.adminToken, dl).status()).isEqualTo(403);
    }

    @Test
    @DisplayName("Lịch sử: file cũ nằm ngoài 500 dòng gần nhất vẫn hiện và phân trang đúng")
    void historyPagingBeyondWindow() {
        var c = fixture.standardCompany();
        long full = roleWith(c, "Xuất đủ 2", List.of("EXCEL_EXPORT", "EMPLOYEE_VIEW", "EMPLOYEE_SENSITIVE_VIEW"), null);
        String tFull = loginAs(c, 4, full);
        Long adminUserId = userIdOfAdmin(c);
        for (int i = 0; i < 650; i++) {
            historyRepo.save(ExcelHistory.builder().companyId(c.id).userId(adminUserId).type(ExcelHistory.HistoryType.EXPORT)
                .module("employee").filename("f" + i + ".xlsx").fileUrl("http://localhost:9/bosskin-test/x/f" + i + ".xlsx").build());
        }
        var first = api.get(tFull, "/api/v1/excel/history?type=EXPORT&page=0&size=20");
        assertThat(first.body().path("total").asLong()).isEqualTo(650);
        var last = api.get(tFull, "/api/v1/excel/history?type=EXPORT&page=32&size=20"); // 650 = 32 trang đủ + 10
        assertThat(last.body().path("items")).hasSize(10);
    }

    @Autowired com.bosskin.repository.account.UserRepository users;

    private Long userIdOfAdmin(com.bosskin.support.Fixture.TestCompany c) {
        return users.findByEmail(c.adminEmail).orElseThrow().getId();
    }
}
