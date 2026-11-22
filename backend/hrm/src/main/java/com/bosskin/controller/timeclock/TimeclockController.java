package com.bosskin.controller.timeclock;

import com.bosskin.util.AppJson;
import com.bosskin.dto.timeclock.TimeclockDTO;
import com.bosskin.entity.timeclock.TimeclockPunch;
import com.bosskin.entity.account.User;
import com.bosskin.dto.timeclock.TimeclockMapping;
import com.bosskin.service.timeclock.TimeclockGenericService;
import com.bosskin.service.timeclock.TimeclockPresets;
import com.bosskin.service.timeclock.TimeclockTemplates;
import com.bosskin.service.timeclock.TimeclockPullService;
import com.bosskin.service.timeclock.TimeclockService;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;

import java.time.LocalDate;
import java.util.List;
import com.bosskin.service.timeclock.TimeclockSyncLogService;
import com.bosskin.service.connector.ConnectorRuntime;

/**
 * Máy chấm công (V59). Xem: TIMECLOCK_VIEW (lượt quẹt lọc theo phạm vi phòng ban); thêm / sửa máy, gán mã chưa ánh xạ,
 * xử lý lại: TIMECLOCK_MANAGE (cần TIMECLOCK_VIEW trước; gán mã và xử lý lại còn cần xem được cả công ty).
 * Máy gửi dữ liệu qua cổng riêng {@link IclockController}, không qua đây.
 */
@RestController
@RequestMapping("/api/v1/timeclock")
@RequiredArgsConstructor
public class TimeclockController {

    private final TimeclockService service;
    private final TimeclockGenericService generic;
    private final com.bosskin.service.connector.ConnectorRuntime connector;
    private final com.bosskin.service.timeclock.TimeclockSyncLogService syncLogs;

    @GetMapping("/devices")
    public List<TimeclockDTO.DeviceResponse> devices(@AuthenticationPrincipal User user) {
        require(user, "TIMECLOCK_VIEW");
        return service.listDevices(user.getCompany().getId(), user.hasPermission("TIMECLOCK_MANAGE"));
    }

    @PostMapping("/devices")
    @ResponseStatus(HttpStatus.CREATED)
    public TimeclockDTO.DeviceResponse createDevice(@Valid @RequestBody TimeclockDTO.DeviceUpsert req, @AuthenticationPrincipal User user) {
        requireManage(user);
        return service.createDevice(user.getCompany().getId(), req, user.getId());
    }

    @PutMapping("/devices/{id}")
    public TimeclockDTO.DeviceResponse updateDevice(@PathVariable Long id, @Valid @RequestBody TimeclockDTO.DeviceUpsert req,
                                                    @AuthenticationPrincipal User user) {
        requireManage(user);
        return service.updateDevice(id, user.getCompany().getId(), req, user.getId());
    }

    @DeleteMapping("/devices/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteDevice(@PathVariable Long id, @AuthenticationPrincipal User user) {
        requireManage(user);
        service.deleteDevice(id, user.getCompany().getId());
    }

    @PostMapping("/devices/{id}/regenerate-token")
    public TimeclockDTO.DeviceResponse regenerateToken(@PathVariable Long id, @AuthenticationPrincipal User user) {
        requireManage(user);
        return service.regenerateToken(id, user.getCompany().getId());
    }

    /** Gọi ngay vào máy HTTP_PULL (không đợi chu kỳ): trả số lượt theo trạng thái; lỗi gọi → 502 kèm mã. */
    @PostMapping("/devices/{id}/poll")
    public TimeclockDTO.IngestResult poll(@PathVariable Long id, @AuthenticationPrincipal User user) {
        requireManage(user);
        return connector.syncNow(user, id);
    }

    /** Nhật ký đồng bộ của một máy (mới nhất trước). */
    @GetMapping("/devices/{id}/logs")
    public Page<TimeclockDTO.SyncLogResponse> logs(@PathVariable Long id, @RequestParam(defaultValue = "0") int page,
                                                   @RequestParam(defaultValue = "20") int size, @AuthenticationPrincipal User user) {
        require(user, "TIMECLOCK_VIEW");
        return syncLogs.page(user.getCompany().getId(), id, page, size);
    }

    /** Thử kết nối với cấu hình đang soạn (chưa lưu). Không ghi lượt quẹt nào; mã nhân viên trong xem trước đã che. */
    @PostMapping("/devices/test-connection")
    public TimeclockDTO.ConnectionTestResponse testConnection(@Valid @RequestBody TimeclockDTO.ConnectionTestRequest req,
                                                              @AuthenticationPrincipal User user) {
        requireManage(user);
        return service.testConnection(user.getCompany().getId(), req);
    }

    /** Mẫu cấu hình theo hãng (chọn mẫu, nhập vài trường). Chưa mẫu nào đối chiếu với máy thật. */
    @GetMapping("/templates")
    public List<TimeclockDTO.TemplateResponse> templates(@AuthenticationPrincipal User user) {
        requireManage(user);
        return TimeclockTemplates.all();
    }

    /** Mẫu cấu hình đọc dữ liệu có sẵn (chưa mẫu nào đối chiếu với máy thật). */
    @GetMapping("/mapping/presets")
    public List<TimeclockDTO.PresetResponse> presets(@AuthenticationPrincipal User user) {
        requireManage(user);
        return TimeclockPresets.all();
    }

    /** Thử cấu hình trên dữ liệu mẫu dán vào: chỉ đọc, không ghi gì. */
    @PostMapping("/mapping/test")
    public TimeclockDTO.MappingTestResponse testMapping(@Valid @RequestBody TimeclockDTO.MappingTestRequest req,
                                                        @AuthenticationPrincipal User user) {
        requireManage(user);
        return generic.test(user, req);
    }

    /** Xem trước nhập file (CSV / TXT / JSON / Excel .xlsx) — chưa ghi gì. {@code mapping} (JSON) trống = dùng cấu hình của máy. */
    @PostMapping(value = "/devices/{id}/preview-import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public TimeclockDTO.ImportPreview previewImport(@PathVariable Long id, @RequestParam("file") MultipartFile file,
                                                    @RequestParam(value = "mapping", required = false) String mapping,
                                                    @AuthenticationPrincipal User user) throws IOException {
        requireManage(user);
        return generic.previewImport(user, id, file.getBytes(), file.getOriginalFilename(), parseMapping(mapping));
    }

    @PostMapping(value = "/devices/{id}/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public TimeclockDTO.IngestResult importFile(@PathVariable Long id, @RequestParam("file") MultipartFile file,
                                                @RequestParam(value = "mapping", required = false) String mapping,
                                                @AuthenticationPrincipal User user) throws IOException {
        requireManage(user);
        return generic.importFile(user, id, file.getBytes(), file.getOriginalFilename(), parseMapping(mapping));
    }

    private static TimeclockMapping parseMapping(String json) {
        if (json == null || json.isBlank()) return null;
        try {
            return AppJson.MAPPER.readValue(json, TimeclockMapping.class);
        } catch (JacksonException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.mapping_invalid|json");
        }
    }

    @GetMapping("/punches")
    public Page<TimeclockDTO.PunchResponse> punches(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) TimeclockPunch.Status status,
            @RequestParam(required = false) Long deviceId,
            @RequestParam(required = false) Long employeeId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size,
            @AuthenticationPrincipal User user) {
        require(user, "TIMECLOCK_VIEW");
        return service.listPunches(user, from, to, status, deviceId, employeeId, page, size);
    }

    @GetMapping("/unmapped")
    public List<TimeclockDTO.UnmappedResponse> unmapped(@AuthenticationPrincipal User user) {
        requireManage(user);
        return service.unmapped(user);
    }

    @PostMapping("/unmapped/{code}/assign")
    public TimeclockDTO.ReprocessResult assign(@PathVariable String code, @Valid @RequestBody TimeclockDTO.AssignRequest req,
                                               @AuthenticationPrincipal User user) {
        requireManage(user);
        return service.assign(user, code, req.getEmployeeId());
    }

    @PostMapping("/punches/reprocess")
    public TimeclockDTO.ReprocessResult reprocess(@Valid @RequestBody TimeclockDTO.ReprocessRequest req, @AuthenticationPrincipal User user) {
        requireManage(user);
        return service.reprocess(user, req.getFrom(), req.getTo());
    }

    /** Quản lý cần có Xem trước, rồi mới tới Quản lý. */
    private static void requireManage(User user) {
        require(user, "TIMECLOCK_VIEW");
        require(user, "TIMECLOCK_MANAGE");
    }

    private static void require(User user, String permission) {
        if (user == null || !user.hasPermission(permission)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        }
    }
}
