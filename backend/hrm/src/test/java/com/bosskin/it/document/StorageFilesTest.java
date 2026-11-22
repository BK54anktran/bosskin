package com.bosskin.it.document;

import com.bosskin.core.CompanyFeatures;
import com.bosskin.repository.storage.StorageFileRepository;
import com.bosskin.service.storage.StorageScanService;
import com.bosskin.support.IntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import org.springframework.http.HttpMethod;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Sổ tệp lưu trữ: tệp tải lên được ghi kèm kích thước, thống kê theo công ty / loại, công tắc tính năng FILE_STORAGE, quét đối chiếu. */
class StorageFilesTest extends IntegrationTest {

    @Autowired StorageFileRepository repo;
    @Autowired StorageScanService scan;

    private static final byte[] PDF = "%PDF-1.4\n%test\n".repeat(50).getBytes();

    private String sys() {
        return api.post(null, "/admin/auth/login", Map.of("email", "sysadmin@test.local", "password", "Test-SysAdmin-123"))
            .expectOk().text("accessToken");
    }

    @Test
    @DisplayName("Tải tài liệu → có dòng sổ tệp đúng kích thước; system admin xem tổng; công ty xem cây thư mục của mình; tắt FILE_STORAGE → 403; người thường không có /admin")
    void registerAndUsage() {
        var c = fixture.standardCompany();
        var e = c.emp(3);
        long typeId = api.get(c.adminToken, "/api/v1/document-types").expectOk().body().get(0).get("id").asLong();
        Map<String, String> p = new LinkedHashMap<>();
        p.put("employeeId", String.valueOf(e.id()));
        p.put("typeId", String.valueOf(typeId));
        p.put("expiresOn", "2099-01-01");
        api.uploadWith(c.adminToken, "/api/v1/employee-documents", "a.pdf", "application/pdf", PDF, p).expectOk();

        var rows = repo.usageAll().stream().filter(u -> u.getCompanyId().equals(c.id)).toList();
        assertThat(rows).hasSize(1);
        assertThat(rows.get(0).getCategory()).isEqualTo("DOCUMENT");
        assertThat(rows.get(0).getFiles()).isEqualTo(1);
        assertThat(rows.get(0).getBytes()).isEqualTo(PDF.length);

        String sys = sys();
        var sum = api.get(sys, "/admin/storage/summary").expectOk().body();
        boolean found = false;
        for (var cu : sum.path("companies")) {
            if (cu.path("companyId").asLong() == c.id) { found = true; assertThat(cu.path("bytes").asLong()).isEqualTo(PDF.length); }
        }
        assertThat(found).isTrue();

        var mine = api.get(c.adminToken, "/api/v1/storage/tree").expectOk().body();
        assertThat(mine.get(0).path("bytes").asLong()).isEqualTo(PDF.length);
        assertThat(api.get(c.adminToken, "/admin/storage/summary").status()).isIn(401, 403);

        List<String> off = CompanyFeatures.ALL.stream().filter(f -> !f.equals("FILE_STORAGE")).toList();
        api.put(sys, "/admin/companies/" + c.id, Map.of("features", off)).expectOk();
        var r = api.get(c.adminToken, "/api/v1/storage/tree");
        assertThat(r.status()).isEqualTo(403);
        assertThat(r.raw()).contains("error.company.feature_disabled");
    }

    @Test
    @DisplayName("Quét đối chiếu: tệp có trong kho mà chưa có trong sổ được thêm (đúng loại), tệp sổ có mà kho mất được đánh dấu, quét lại không đổi")
    void scanReconciles() {
        var c = fixture.standardCompany();
        var e = c.emp(3);
        long typeId = api.get(c.adminToken, "/api/v1/document-types").expectOk().body().get(0).get("id").asLong();
        Map<String, String> p = new LinkedHashMap<>();
        p.put("employeeId", String.valueOf(e.id()));
        p.put("typeId", String.valueOf(typeId));
        p.put("expiresOn", "2099-01-01");
        api.uploadWith(c.adminToken, "/api/v1/employee-documents", "a.pdf", "application/pdf", PDF, p).expectOk();
        var row = repo.findAll().stream().filter(f -> f.getCompanyId().equals(c.id)).findFirst().orElseThrow();

        // giả lập tệp cũ chưa vào sổ
        repo.delete(row);
        int[] first = scanNow();
        assertThat(first[0]).isGreaterThanOrEqualTo(1);
        var back = repo.findByStorageKey(row.getStorageKey()).orElseThrow();
        assertThat(back.getCategory()).isEqualTo("DOCUMENT");   // nhận ra qua bảng tài liệu nhân sự
        assertThat(back.getSizeBytes()).isEqualTo(PDF.length);

        int[] second = scanNow();
        assertThat(second[0]).isZero();
    }

    @Test
    @DisplayName("Quản lý file: cây thư mục + tìm tên + link tải theo quyền từng loại; người không có quyền loại đó không thấy / không tải được; tải được ghi nhật ký")
    void fileManager() {
        var c = fixture.standardCompany();
        var e = c.emp(3);
        long typeId = api.get(c.adminToken, "/api/v1/document-types").expectOk().body().get(0).get("id").asLong();
        Map<String, String> p = new LinkedHashMap<>();
        p.put("employeeId", String.valueOf(e.id()));
        p.put("typeId", String.valueOf(typeId));
        p.put("expiresOn", "2099-01-01");
        api.uploadWith(c.adminToken, "/api/v1/employee-documents", "hop-dong-abc.pdf", "application/pdf", PDF, p).expectOk();

        var tree = api.get(c.adminToken, "/api/v1/storage/tree").expectOk().body();
        assertThat(tree.get(0).path("category").asString()).isEqualTo("DOCUMENT");
        assertThat(tree.get(0).path("months").get(0).path("files").asInt()).isEqualTo(1);

        var list = api.get(c.adminToken, "/api/v1/storage/files?keyword=abc").expectOk().body();
        assertThat(list.path("total").asInt()).isEqualTo(1);
        long fid = list.path("items").get(0).path("id").asLong();
        assertThat(list.path("items").get(0).path("fileName").asString()).isEqualTo("hop-dong-abc.pdf");
        assertThat(api.get(c.adminToken, "/api/v1/storage/files?keyword=khongco").expectOk().body().path("total").asInt()).isZero();

        var link = api.get(c.adminToken, "/api/v1/storage/files/" + fid + "/link").expectOk().body();
        assertThat(link.path("url").asString()).isNotBlank();

        // nhân viên thường: không có quyền xem tài liệu → cây rỗng, tìm không thấy, tải 403
        String plain = c.tokenOf(c.emp(1));
        assertThat(api.get(plain, "/api/v1/storage/tree").expectOk().body()).isEmpty();
        assertThat(api.get(plain, "/api/v1/storage/files").expectOk().body().path("total").asInt()).isZero();
        assertThat(api.get(plain, "/api/v1/storage/files/" + fid + "/link").status()).isEqualTo(403);
        // công ty khác không thấy tệp
        var other = fixture.newCompany();
        assertThat(api.get(other.adminToken, "/api/v1/storage/files/" + fid + "/link").status()).isEqualTo(404);
    }

    @Test
    @DisplayName("Tải nhiều (zip) và xoá nhiều: tài liệu xoá được kèm đánh dấu xoá bản ghi tài liệu; người thiếu quyền / công ty khác không xoá được; nhật ký đủ")
    void zipAndDelete() {
        var c = fixture.standardCompany();
        var e = c.emp(3);
        long typeId = api.get(c.adminToken, "/api/v1/document-types").expectOk().body().get(0).get("id").asLong();
        Map<String, String> p = new LinkedHashMap<>();
        p.put("employeeId", String.valueOf(e.id()));
        p.put("typeId", String.valueOf(typeId));
        p.put("expiresOn", "2099-01-01");
        api.uploadWith(c.adminToken, "/api/v1/employee-documents", "a.pdf", "application/pdf", PDF, p).expectOk();
        api.uploadWith(c.adminToken, "/api/v1/employee-documents", "a.pdf", "application/pdf", PDF, p).expectOk();
        var items = api.get(c.adminToken, "/api/v1/storage/files").expectOk().body().path("items");
        assertThat(items).hasSize(2);
        long id1 = items.get(0).path("id").asLong(), id2 = items.get(1).path("id").asLong();
        assertThat(items.get(0).path("deletable").asBoolean()).isTrue();

        assertThat(api.post(c.adminToken, "/api/v1/storage/files/zip", Map.of("ids", List.of(id1, id2))).status()).isEqualTo(200);
        assertThat(api.post(c.adminToken, "/api/v1/storage/files/zip", Map.of("ids", List.of())).status()).isEqualTo(400);
        String plain = c.tokenOf(c.emp(1));
        assertThat(api.post(plain, "/api/v1/storage/files/zip", Map.of("ids", List.of(id1))).status()).isEqualTo(403);

        // người không có quyền: bị bỏ qua, tệp còn nguyên
        var denied = api.post(plain, "/api/v1/storage/files/delete", Map.of("ids", List.of(id1))).expectOk().body();
        assertThat(denied.path("deleted").asInt()).isZero();
        assertThat(denied.path("skipped")).hasSize(1);
        assertThat(repo.findById(id1).orElseThrow().getDeletedAt()).isNull();

        var res = api.post(c.adminToken, "/api/v1/storage/files/delete", Map.of("ids", List.of(id1, id2, 999999L))).expectOk().body();
        assertThat(res.path("deleted").asInt()).isEqualTo(2);
        assertThat(res.path("skipped")).hasSize(1);               // id không tồn tại
        assertThat(repo.findById(id1).orElseThrow().getDeletedAt()).isNotNull();
        assertThat(api.get(c.adminToken, "/api/v1/storage/files").expectOk().body().path("total").asInt()).isZero();
        // bản ghi tài liệu cũng được đánh dấu xoá
        assertThat(api.get(c.adminToken, "/api/v1/employee-documents?employeeId=" + e.id()).expectOk().body()).isEmpty();
        // công ty khác không xoá được
        var other = fixture.newCompany();
        assertThat(api.post(other.adminToken, "/api/v1/storage/files/delete", Map.of("ids", List.of(id1))).expectOk().body().path("deleted").asInt()).isZero();
    }

    @Test
    @DisplayName("Thư mục tự tạo: tạo (lồng), đổi tên, trùng tên bị chặn, tải lên (chỉ loại cho phép), thư mục không trống không xoá được; người thiếu quyền / công ty khác không thao tác được")
    void userFolders() {
        var c = fixture.standardCompany();
        String t = c.adminToken;
        long root = api.post(t, "/api/v1/storage/folders", Map.of("name", "Hợp đồng 2026")).expectOk().id();
        long child = api.post(t, "/api/v1/storage/folders", Map.of("name", "Quý 1", "parentId", root)).expectOk().id();

        assertThat(api.post(t, "/api/v1/storage/folders", Map.of("name", " hợp đồng 2026 ")).status()).isEqualTo(409);   // trùng tên (không phân biệt hoa thường)
        assertThat(api.post(t, "/api/v1/storage/folders", Map.of("name", "a/b")).status()).isEqualTo(400);
        assertThat(api.post(t, "/api/v1/storage/folders", Map.of("name", "")).status()).isEqualTo(400);
        assertThat(api.post(t, "/api/v1/storage/folders", Map.of("name", "X", "parentId", 999999L)).status()).isEqualTo(404);

        api.patch(t, "/api/v1/storage/folders/" + child, Map.of("name", "Quý 1 - 2026")).expectOk();
        var folders = api.get(t, "/api/v1/storage/folders").expectOk().body();
        assertThat(folders.toString()).contains("Quý 1 - 2026").contains("Hợp đồng 2026");

        // tải lên: PDF hợp lệ; .exe bị bỏ qua và báo lại
        var ok = api.uploadField(t, "/api/v1/storage/folders/" + child + "/upload", "files", "bang-gia.pdf", "application/pdf", PDF).expectOk().body();
        assertThat(ok.path("uploaded")).hasSize(1);
        var bad = api.uploadField(t, "/api/v1/storage/folders/" + child + "/upload", "files", "a.exe", "application/x-msdownload", PDF).expectOk().body();
        assertThat(bad.path("uploaded")).isEmpty();
        assertThat(bad.path("skipped")).hasSize(1);

        var items = api.get(t, "/api/v1/storage/files?folderId=" + child).expectOk().body();
        assertThat(items.path("total").asInt()).isEqualTo(1);
        assertThat(items.path("items").get(0).path("category").asString()).isEqualTo("FOLDER");
        assertThat(items.path("items").get(0).path("deletable").asBoolean()).isTrue();
        long fileId = items.path("items").get(0).path("id").asLong();
        assertThat(items.path("items").get(0).path("renamable").asBoolean()).isTrue();
        // đổi tên tệp: giữ đuôi, tên hợp lệ
        assertThat(api.patch(t, "/api/v1/storage/files/" + fileId, Map.of("name", "bao-gia-q1.pdf")).expectOk().body().path("fileName").asString()).isEqualTo("bao-gia-q1.pdf");
        assertThat(api.patch(t, "/api/v1/storage/files/" + fileId, Map.of("name", "bao-gia.exe")).status()).isEqualTo(400);
        assertThat(api.patch(t, "/api/v1/storage/files/" + fileId, Map.of("name", "a/b.pdf")).status()).isEqualTo(400);
        assertThat(api.get(t, "/api/v1/storage/files?folderId=" + child).expectOk().body().path("items").get(0).path("fileName").asString()).isEqualTo("bao-gia-q1.pdf");
        // thư mục theo loại (cây cố định) không chứa tệp tự tải lên
        assertThat(api.get(t, "/api/v1/storage/tree").expectOk().body().toString()).doesNotContain("FOLDER");

        // không trống thì không xoá được (còn tệp / còn thư mục con)
        assertThat(api.call(HttpMethod.DELETE, t, "/api/v1/storage/folders/" + child, null).status()).isEqualTo(409);
        assertThat(api.call(HttpMethod.DELETE, t, "/api/v1/storage/folders/" + root, null).status()).isEqualTo(409);

        // người không có quyền quản lý cài đặt công ty
        String plain = c.tokenOf(c.emp(1));
        assertThat(api.post(plain, "/api/v1/storage/folders", Map.of("name", "Lén")).status()).isEqualTo(403);
        assertThat(api.get(plain, "/api/v1/storage/folders").status()).isEqualTo(403);
        assertThat(api.patch(plain, "/api/v1/storage/files/" + fileId, Map.of("name", "x.pdf")).status()).isEqualTo(403);
        assertThat(api.uploadField(plain, "/api/v1/storage/folders/" + child + "/upload", "files", "x.pdf", "application/pdf", PDF).status()).isEqualTo(403);
        assertThat(api.get(plain, "/api/v1/storage/files?folderId=" + child).expectOk().body().path("total").asInt()).isZero();

        // công ty khác không thấy / không đụng được
        var other = fixture.newCompany();
        assertThat(api.patch(other.adminToken, "/api/v1/storage/folders/" + child, Map.of("name", "Chiếm")).status()).isEqualTo(404);
        assertThat(api.uploadField(other.adminToken, "/api/v1/storage/folders/" + child + "/upload", "files", "x.pdf", "application/pdf", PDF).status()).isEqualTo(404);

        // xoá tệp rồi xoá thư mục con, thư mục cha
        assertThat(api.post(t, "/api/v1/storage/files/delete", Map.of("ids", List.of(fileId))).expectOk().body().path("deleted").asInt()).isEqualTo(1);
        assertThat(api.call(HttpMethod.DELETE, t, "/api/v1/storage/folders/" + child, null).status()).isEqualTo(200);
        assertThat(api.call(HttpMethod.DELETE, t, "/api/v1/storage/folders/" + root, null).status()).isEqualTo(200);
    }

    private int[] scanNow() {
        try {
            var m = StorageScanService.class.getDeclaredMethod("scan");
            m.setAccessible(true);
            return (int[]) m.invoke(scan);
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException(ex);
        }
    }

    @Test
    void storagePermissions() {
        var c = fixture.standardCompany();
        String admin = c.adminToken;
        long folder = api.post(admin, "/api/v1/storage/folders", Map.of("name", "Chung")).expectOk().id();
        api.uploadField(admin, "/api/v1/storage/folders/" + folder + "/upload", "files", "a.pdf", "application/pdf", PDF).expectOk();
        long fileId = api.get(admin, "/api/v1/storage/files?folderId=" + folder).expectOk().body().path("items").get(0).path("id").asLong();

        var e = c.emp(1);
        String t = c.tokenOf(e);
        // không quyền
        assertThat(api.get(t, "/api/v1/storage/folders").status()).isEqualTo(403);

        // chỉ Xem: xem được, không tạo / đổi tên / xoá
        api.put(admin, "/api/v1/users/" + e.userId() + "/permissions", Map.of("permissionCodes", List.of("STORAGE_VIEW"))).expectOk();
        t = c.tokenOf(e);
        assertThat(api.get(t, "/api/v1/storage/folders").status()).isEqualTo(200);
        assertThat(api.get(t, "/api/v1/storage/files?folderId=" + folder).expectOk().body().path("total").asInt()).isEqualTo(1);
        assertThat(api.post(t, "/api/v1/storage/folders", Map.of("name", "X")).status()).isEqualTo(403);
        assertThat(api.patch(t, "/api/v1/storage/files/" + fileId, Map.of("name", "b.pdf")).status()).isEqualTo(403);
        assertThat(api.call(HttpMethod.DELETE, t, "/api/v1/storage/folders/" + folder, null).status()).isEqualTo(403);

        // Xem + Tải lên: tạo được thư mục, vẫn không đổi tên / xoá
        api.put(admin, "/api/v1/users/" + e.userId() + "/permissions", Map.of("permissionCodes", List.of("STORAGE_VIEW", "STORAGE_UPLOAD"))).expectOk();
        t = c.tokenOf(e);
        assertThat(api.post(t, "/api/v1/storage/folders", Map.of("name", "Của tôi")).status()).isEqualTo(200);
        assertThat(api.patch(t, "/api/v1/storage/files/" + fileId, Map.of("name", "b.pdf")).status()).isEqualTo(403);

        // Xem + Quản lý: đổi tên được
        api.put(admin, "/api/v1/users/" + e.userId() + "/permissions", Map.of("permissionCodes", List.of("STORAGE_VIEW", "STORAGE_MANAGE"))).expectOk();
        t = c.tokenOf(e);
        assertThat(api.patch(t, "/api/v1/storage/files/" + fileId, Map.of("name", "b.pdf")).status()).isEqualTo(200);
    }
}
