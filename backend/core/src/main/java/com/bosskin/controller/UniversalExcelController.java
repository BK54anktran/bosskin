package com.bosskin.controller;

import com.bosskin.service.ExcelModulePermissions;

import com.bosskin.entity.ExcelHistory;
import com.bosskin.entity.User;
import com.bosskin.repository.ExcelHistoryRepository;
import com.bosskin.service.S3Service;
import com.bosskin.service.UniversalExcelService;
import com.bosskin.util.ExcelEntityDescriptor;
import com.bosskin.util.ExportRequest;
import com.bosskin.util.UniversalImportDiff;
import lombok.RequiredArgsConstructor;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/excel")
@RequiredArgsConstructor
public class UniversalExcelController {

    private final UniversalExcelService universalExcelService;
    private final ExcelHistoryRepository historyRepo;
    private final S3Service s3Service;
    private final com.bosskin.service.DocumentStorageService storage;
    private final com.bosskin.service.DeptScopeService deptScopeService;
    /** Định dạng nhập khác .xlsx do module cài (JSON gói AI…); không có bean nào thì chỉ nhận .xlsx. */
    private final java.util.List<com.bosskin.service.ExcelAltImport> altImports;

    private com.bosskin.service.ExcelAltImport altImportOf(byte[] bytes) {
        return altImports.stream().filter(a -> a.accepts(bytes)).findFirst().orElse(null);
    }

    @GetMapping("/search")
    public ResponseEntity<List<ExcelEntityDescriptor.PickItem>> search(
            @RequestParam String module,
            @RequestParam(defaultValue = "") String q,
            @AuthenticationPrincipal User user) {
        if (!user.can("excel.export") && !user.can("excel.import")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        }
        return ResponseEntity.ok(
            universalExcelService.searchForPick(user.getCompanyId(), user.getId(), module, q,
                ExcelModulePermissions.exportableTypes(user)));
    }

    @GetMapping("/meta")
    public ResponseEntity<Map<String, UniversalExcelService.ExportMeta>> meta(
            @AuthenticationPrincipal User user) {
        if (!user.can("excel.export") && !user.can("excel.import")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        }
        java.util.Set<String> visible = new java.util.HashSet<>(ExcelModulePermissions.exportableTypes(user));
        visible.addAll(ExcelModulePermissions.importableTypes(user));
        return ResponseEntity.ok(universalExcelService.getExportMeta(
                user.getCompanyId(), LocaleContextHolder.getLocale(), visible));
    }

    @PostMapping("/export")
    public ResponseEntity<byte[]> export(
            @RequestBody(required = false) ExportRequest req,
            @AuthenticationPrincipal User user) {
        if (!user.can("excel.export")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        }
        return universalExcelService.exportAll(
                user.getCompanyId(), user.getId(),
                LocaleContextHolder.getLocale(), req,
                ExcelModulePermissions.exportableTypes(user));
    }

    /** File mẫu để nhập dữ liệu ban đầu: chỉ tiêu đề cột nhập + sheet hướng dẫn. {@code types} trống = mọi module được nhập. */
    @GetMapping("/template")
    public ResponseEntity<byte[]> template(
            @RequestParam(required = false) List<String> types,
            @AuthenticationPrincipal User user) {
        if (!user.can("excel.import")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        }
        return universalExcelService.template(LocaleContextHolder.getLocale(), types,
            ExcelModulePermissions.importableTypes(user));
    }

    @PostMapping("/preview-import")
    public ResponseEntity<Map<String, List<UniversalImportDiff>>> previewImport(
            @RequestParam MultipartFile file,
            @RequestParam(required = false) String formulaEffectiveDate,
            @AuthenticationPrincipal User user) throws IOException {
        if (!user.can("excel.import")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        }
        com.bosskin.service.ExcelAltImport alt = altImportOf(file.getBytes());
        if (alt != null) {
            alt.require(user);
            return ResponseEntity.ok(alt.previewDiffs(user, new String(file.getBytes(), StandardCharsets.UTF_8),
                formulaEffectiveDate, LocaleContextHolder.getLocale()));
        }
        Map<String, List<UniversalImportDiff>> diffs =
                universalExcelService.previewImport(user.getCompanyId(), user.getId(), file.getBytes(),
                    ExcelModulePermissions.importableTypes(user));
        return ResponseEntity.ok(diffs);
    }

    @PostMapping("/import")
    public ResponseEntity<byte[]> importAll(
            @RequestParam MultipartFile file,
            @RequestParam(required = false) String formulaEffectiveDate,
            @AuthenticationPrincipal User user) throws IOException {
        if (!user.can("excel.import")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        }
        com.bosskin.service.ExcelAltImport alt = altImportOf(file.getBytes());
        if (alt != null) {
            alt.require(user);
            return alt.applyImport(user, new String(file.getBytes(), StandardCharsets.UTF_8),
                formulaEffectiveDate, LocaleContextHolder.getLocale());
        }
        return universalExcelService.importAll(
                user.getCompanyId(), user.getId(),
                file.getBytes(),
                LocaleContextHolder.getLocale(),
                ExcelModulePermissions.importableTypes(user));
    }

    /** Thiết lập nhanh: dòng nhập tại chỗ (khoá cột → giá trị) của một module. */
    public record RowsRequest(String type, List<Map<String, String>> rows) {}

    @PostMapping("/rows/preview")
    public ResponseEntity<Map<String, List<UniversalImportDiff>>> previewRows(
            @RequestBody RowsRequest req,
            @AuthenticationPrincipal User user) {
        if (!user.can("excel.import")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        }
        var allowed = ExcelModulePermissions.importableTypes(user);
        byte[] file = universalExcelService.workbookFromRows(req.type(), req.rows(), LocaleContextHolder.getLocale(), allowed);
        return ResponseEntity.ok(universalExcelService.previewImport(user.getCompanyId(), user.getId(), file, allowed));
    }

    @PostMapping("/rows/import")
    public ResponseEntity<byte[]> importRows(
            @RequestBody RowsRequest req,
            @AuthenticationPrincipal User user) {
        if (!user.can("excel.import")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        }
        var allowed = ExcelModulePermissions.importableTypes(user);
        byte[] file = universalExcelService.workbookFromRows(req.type(), req.rows(), LocaleContextHolder.getLocale(), allowed);
        return universalExcelService.importAll(user.getCompanyId(), user.getId(), file, LocaleContextHolder.getLocale(), allowed);
    }

    /**
     * Link ký tạm (5 phút) để trình duyệt tải thẳng file đã xuất từ S3, server không phải chuyển tiếp file.
     * Cùng điều kiện quyền với {@code /download}; kho không phải S3 (local / chưa cấu hình) → 409, app tải qua {@code /download}.
     */
    @GetMapping("/history/{id}/link")
    public com.bosskin.dto.StorageLinkDTO historyLink(@PathVariable Long id, @AuthenticationPrincipal User user) {
        ExcelHistory entry = requireDownloadable(id, user);
        if (storage.mode() != com.bosskin.service.DocumentStorageService.Mode.S3) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "error.excel.link_unavailable");
        }
        String key = s3Service.keyFromUrl(entry.getFileUrl());
        if (!key.startsWith("excel-history/") || key.contains("..")) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "error.excel.history_no_file");
        }
        return storage.link(key, entry.getFilename(), "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
    }

    private ExcelHistory requireDownloadable(Long id, User user) {
        if (!user.can("excel.export") && !user.can("excel.import")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        }
        ExcelHistory entry = historyRepo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.excel.history_not_found"));
        // Tệp xuất có thể chứa dữ liệu (lương, ngân hàng...) mà người khác không đủ quyền module / phạm vi để xem: chỉ người tạo tải lại được
        if (!canDownloadHistory(user, entry)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        }
        if (entry.getFileUrl() == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "error.excel.history_no_file");
        }
        return entry;
    }

    @GetMapping("/history/{id}/download")
    public ResponseEntity<byte[]> downloadHistory(
            @PathVariable Long id,
            @AuthenticationPrincipal User user) {
        ExcelHistory entry = requireDownloadable(id, user);
        byte[] bytes = s3Service.downloadAsBytes(s3Service.keyFromUrl(entry.getFileUrl()));
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType(
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"));
        headers.setContentDisposition(ContentDisposition.attachment()
                .filename(entry.getFilename(), StandardCharsets.UTF_8)
                .build());
        return ResponseEntity.ok().headers(headers).body(bytes);
    }

    /**
     * Người tạo luôn tải lại được. Người khác cùng công ty tải được file XUẤT khi có đủ quyền: quyền xuất của MỌI loại dữ liệu trong file,
     * được xem cả công ty (không bị giới hạn phòng ban) ở từng loại, và với dữ liệu nhân viên phải có quyền xem dữ liệu nhạy cảm
     * (file có thể do người xem được CCCD / tài khoản ngân hàng xuất). Nhập / báo cáo: chỉ người tạo.
     */
    private boolean canDownloadHistory(User user, ExcelHistory entry) {
        if (!user.getCompanyId().equals(entry.getCompanyId())) return false;
        if (user.getId() != null && user.getId().equals(entry.getUserId())) return true;
        if (entry.getType() != ExcelHistory.HistoryType.EXPORT || entry.getModule() == null || !user.can("excel.export")) return false;
        for (String type : entry.getModule().split(",")) {
            type = type.trim();
            String perm = ExcelModulePermissions.exportPermission(type);
            if (perm == null || !ExcelModulePermissions.canExport(user, type)) return false;
            if (!deptScopeService.resolvedScopes(user.getId(), perm).isEmpty()) return false;
            if ("employee".equals(type) && !user.hasPermission(com.bosskin.core.SensitiveData.PERMISSION)) return false;
        }
        return true;
    }

    public record HistoryPageResponse(List<HistoryResponse> items, long total) {}

    @GetMapping("/history")
    public ResponseEntity<HistoryPageResponse> history(
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String module,
            @RequestParam(required = false) String dateFrom,
            @RequestParam(required = false) String dateTo,
            @RequestParam(defaultValue = "0")  int page,
            @RequestParam(defaultValue = "10") int size,
            @AuthenticationPrincipal User user) {
        if (!user.can("excel.export") && !user.can("excel.import")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        }
        LocalDate from = dateFrom != null && !dateFrom.isBlank() ? LocalDate.parse(dateFrom) : null;
        LocalDate to   = dateTo   != null && !dateTo.isBlank()   ? LocalDate.parse(dateTo)   : null;
        UniversalExcelService.HistoryPage result =
            universalExcelService.getHistoryPaged(user.getCompanyId(), user.getId(), type, module, from, to, page, size, h -> canDownloadHistory(user, h));
        List<HistoryResponse> items = result.items().stream()
            .map(hw -> HistoryResponse.from(hw.history(), hw.performedBy()))
            .toList();
        return ResponseEntity.ok(new HistoryPageResponse(items, result.total()));
    }

    public record HistoryResponse(
            Long id,
            String type,
            String module,
            String filename,
            String fileUrl,
            Integer okCount,
            Integer errorCount,
            Integer skipCount,
            String createdAt,
            String performedBy) {

        private static final DateTimeFormatter FMT =
                DateTimeFormatter.ISO_LOCAL_DATE_TIME;

        static HistoryResponse from(ExcelHistory h, String performedBy) {
            return new HistoryResponse(
                    h.getId(),
                    h.getType().name(),
                    h.getModule(),
                    h.getFilename(),
                    h.getFileUrl(),
                    h.getOkCount(),
                    h.getErrorCount(),
                    h.getSkipCount(),
                    h.getCreatedAt() != null ? h.getCreatedAt().format(FMT) : null,
                    performedBy);
        }
    }
}
