package com.bosskin.controller.customtable;

import com.bosskin.dto.customtable.CustomTableDTO;
import com.bosskin.entity.account.User;
import com.bosskin.service.customtable.CustomRecordService;
import com.bosskin.service.customtable.CustomTableService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Bảng dữ liệu tuỳ biến (mini database). Quyền kiểm trong service (CUSTOM_TABLE_VIEW / EDIT / SELF / MANAGE + quyền theo bảng),
 * tính năng công ty CUSTOM_TABLE do FeatureRouteInterceptor chặn.
 */
@RestController
@RequestMapping("/api/v1/custom-tables")
@RequiredArgsConstructor
public class CustomTableController {

    private final CustomTableService tables;
    private final CustomRecordService records;

    @GetMapping
    public List<CustomTableDTO.TableResponse> list(@AuthenticationPrincipal User user) { return tables.list(user); }

    @GetMapping("/menu")
    public List<CustomTableDTO.MenuItem> menu(@AuthenticationPrincipal User user) { return tables.menu(user); }

    @GetMapping("/options/employees")
    public CustomTableDTO.EmployeeOptionPage employeeOptions(@AuthenticationPrincipal User user,
                                                             @RequestParam(required = false) String keyword,
                                                             @RequestParam(defaultValue = "0") int page,
                                                             @RequestParam(defaultValue = "20") int size,
                                                             @RequestParam(required = false) List<Long> ids) {
        return records.employeeOptions(user, keyword, page, size, ids);
    }

    @PostMapping
    public ResponseEntity<CustomTableDTO.TableResponse> create(@AuthenticationPrincipal User user, @RequestBody CustomTableDTO.TableUpsert body) {
        return ResponseEntity.status(HttpStatus.CREATED).body(tables.create(user, body));
    }

    @GetMapping("/{code}")
    public CustomTableDTO.TableResponse get(@AuthenticationPrincipal User user, @PathVariable String code) { return tables.get(user, code); }

    @PutMapping("/{code}")
    public CustomTableDTO.TableResponse update(@AuthenticationPrincipal User user, @PathVariable String code, @RequestBody CustomTableDTO.TableUpsert body) {
        return tables.update(user, code, body);
    }

    @DeleteMapping("/{code}")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal User user, @PathVariable String code) {
        tables.delete(user, code);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{code}/records")
    public CustomTableDTO.RecordPage listRecords(@AuthenticationPrincipal User user, @PathVariable String code,
                                                 @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                                 @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                                 @RequestParam(required = false) Long employeeId,
                                                 @RequestParam(required = false) Long departmentId,
                                                 @RequestParam(required = false) String keyword,
                                                 @RequestParam(defaultValue = "0") int page,
                                                 @RequestParam(defaultValue = "50") int size,
                                                 @RequestParam Map<String, String> all) {
        // bộ lọc theo cột: col.<khoá cột>=giá trị (vd. col.c4=Bảo hành); kiểu được lọc: nhân viên, phòng ban, lựa chọn, đúng-sai, chữ
        Map<String, String> cols = new java.util.LinkedHashMap<>();
        all.forEach((k, v) -> { if (k.startsWith("col.")) cols.put(k.substring(4), v); });
        return records.list(user, code, from, to, employeeId, departmentId, keyword, cols, page, size);
    }

    @PostMapping("/{code}/records")
    public ResponseEntity<CustomTableDTO.RecordResponse> createRecord(@AuthenticationPrincipal User user, @PathVariable String code,
                                                                      @RequestBody CustomTableDTO.RecordUpsert body) {
        return ResponseEntity.status(HttpStatus.CREATED).body(records.create(user, code, body.getValues()));
    }

    /** Nhập / sửa nhiều dòng bằng JSON trong một lần (MCP dùng: một lần xác nhận cho cả lô, tối đa 500 dòng). */
    @PostMapping("/{code}/records/bulk")
    public Map<String, Integer> bulk(@AuthenticationPrincipal User user, @PathVariable String code,
                                     @RequestBody CustomTableDTO.BulkRequest body) {
        return records.bulk(user, code, body.getRows());
    }

    @PutMapping("/{code}/records/{id}")
    public CustomTableDTO.RecordResponse updateRecord(@AuthenticationPrincipal User user, @PathVariable String code, @PathVariable Long id,
                                                      @RequestBody CustomTableDTO.RecordUpsert body) {
        return records.update(user, code, id, body.getValues());
    }

    @DeleteMapping("/{code}/records/{id}")
    public ResponseEntity<Void> deleteRecord(@AuthenticationPrincipal User user, @PathVariable String code, @PathVariable Long id) {
        records.delete(user, code, id);
        return ResponseEntity.noContent().build();
    }
}
