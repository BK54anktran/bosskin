package com.bosskin.controller.excel;

import com.bosskin.service.excel.ExcelModulePermissions;

import com.bosskin.entity.excel.ExcelHistory;
import com.bosskin.entity.account.User;
import com.bosskin.repository.excel.ExcelHistoryRepository;
import com.bosskin.service.storage.S3Service;
import com.bosskin.service.excel.UniversalExcelService;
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
import com.bosskin.service.company.DeptScopeService;
import com.bosskin.service.storage.DocumentStorageService;
import com.bosskin.service.excel.ExcelAltImport;
import com.bosskin.service.excel.ExcelHistoryAccess;

@RestController
@RequestMapping("/api/v1/excel")
@RequiredArgsConstructor
public class UniversalExcelController {

    private final UniversalExcelService universalExcelService;
    private final ExcelHistoryRepository historyRepo;
    private final S3Service s3Service;
    private final com.bosskin.service.storage.DocumentStorageService storage;
    private final com.bosskin.service.company.DeptScopeService deptScopeService;
    private final com.bosskin.service.excel.ExcelHistoryAccess historyAccess;
    /** Định dạng nhập khác .xlsx do module cài (JSON gói AI…); không có bean nào thì chỉ nhận .xlsx. */
    private final java.util.List<com.bosskin.service.excel.ExcelAltImport> altImports;

    private com.bosskin.service.excel.ExcelAltImport altImportOf(byte[] bytes) {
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
                universalExcelService.exportableTypes(user)));
    }

    @GetMapping("/meta")
    public ResponseEntity<Map<String, UniversalExcelService.ExportMeta>> meta(
            @AuthenticationPrincipal User user) {
        if (!user.can("excel.export") && !user.can("excel.import")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        }
        java.util.Set<String> visible = new java.util.HashSet<>(universalExcelService.exportableTypes(user));
        visible.addAll(universalExcelService.importableTypes(user));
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
                universalExcelService.exportableTypes(user));
    }

    /** File mẫu để nhập dữ liệu ban đầu: chỉ tiêu đề cột nhập + sheet hướng dẫn. {@code types} trống = mọi module được nhập. */
    @GetMapping("/template")
    public ResponseEntity<byte[]> template(
            @RequestParam(required = false) List<String> types,
            @AuthenticationPrincipal User user) {
        if (!user.can("excel.import")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        }
        return universalExcelService.template(user.getCompanyId(), LocaleContextHolder.getLocale(), types,
            universalExcelService.importableTypes(user));
    }

    @PostMapping("/preview-import")
    public ResponseEntity<Map<String, List<UniversalImportDiff>>> previewImport(
            @RequestParam MultipartFile file,
            @RequestParam(required = false) String formulaEffectiveDate,
            @AuthenticationPrincipal User user) throws IOException {
        if (!user.can("excel.import")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        }
        com.bosskin.service.excel.ExcelAltImport alt = altImportOf(file.getBytes());
        if (alt != null) {
            alt.require(user);
            return ResponseEntity.ok(alt.previewDiffs(user, new String(file.getBytes(), StandardCharsets.UTF_8),
                formulaEffectiveDate, LocaleContextHolder.getLocale()));
        }
        Map<String, List<UniversalImportDiff>> diffs =
                universalExcelService.previewImport(user.getCompanyId(), user.getId(), file.getBytes(),
                    universalExcelService.importableTypes(user));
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
        com.bosskin.service.excel.ExcelAltImport alt = altImportOf(file.getBytes());
        if (alt != null) {
            alt.require(user);
            return alt.applyImport(user, new String(file.getBytes(), StandardCharsets.UTF_8),
                formulaEffectiveDate, LocaleContextHolder.getLocale());
        }
        return universalExcelService.importAll(
                user.getCompanyId(), user.getId(),
                file.getBytes(),
                LocaleContextHolder.getLocale(),
                universalExcelService.importableTypes(user));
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
        var allowed = universalExcelService.importableTypes(user);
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
        var allowed = universalExcelService.importableTypes(user);
        byte[] file = universalExcelService.workbookFromRows(req.type(), req.rows(), LocaleContextHolder.getLocale(), allowed);
        return universalExcelService.importAll(user.getCompanyId(), user.getId(), file, LocaleContextHolder.getLocale(), allowed);
    }

    /**
     * Link ký tạm (5 phút) để trình duyệt tải thẳng file đã xuất từ S3, server không phải chuyển tiếp file.
     * Cùng điều kiện quyền với {@code /download}; kho không phải S3 (local / chưa cấu hình) → 409, app tải qua {@code /download}.
     */
    @GetMapping("/history/{id}/link")
    public com.bosskin.dto.storage.StorageLinkDTO historyLink(@PathVariable Long id, @AuthenticationPrincipal User user) {
        ExcelHistory entry = requireDownloadable(id, user);
        if (storage.mode() != com.bosskin.service.storage.DocumentStorageService.Mode.S3) {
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

    private boolean canDownloadHistory(User user, ExcelHistory entry) { return historyAccess.canDownload(user, entry); }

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
