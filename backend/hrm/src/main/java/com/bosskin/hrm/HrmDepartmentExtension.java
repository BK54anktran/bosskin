package com.bosskin.hrm;

import com.bosskin.core.DepartmentExtension;
import com.bosskin.dto.DepartmentDTO;
import com.bosskin.entity.HrmDepartmentSettings;
import com.bosskin.repository.HrmDepartmentSettingsRepository;
import com.bosskin.util.ExcelColumn;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Chấm công của phòng ban (vị trí, dung sai, làm tính giờ) gắn vào API / Excel phòng ban của lõi — logic chuyển nguyên từ
 * {@code DepartmentService} / {@code DepartmentController} của lõi (07/11/2026, P4).
 */
@Component
@RequiredArgsConstructor
public class HrmDepartmentExtension implements DepartmentExtension {

    private static final Set<Integer> ALLOWED_ROUNDING = Set.of(1, 5, 15, 30, 60);

    private final HrmDepartmentSettingsRepository repo;

    // ── JSON ────────────────────────────────────────────────────────────────

    @Override
    public Map<Long, Map<String, Object>> extrasOfCompany(Long companyId) {
        return repo.findByCompanyId(companyId).stream().collect(Collectors.toMap(HrmDepartmentSettings::getId, HrmDepartmentExtension::extras));
    }

    private static Map<String, Object> extras(HrmDepartmentSettings s) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("checkInLatitude", s.getCheckInLatitude());
        m.put("checkInLongitude", s.getCheckInLongitude());
        m.put("checkInRadiusMeters", s.getCheckInRadiusMeters());
        m.put("checkInToleranceMinutes", s.getCheckInToleranceMinutes());
        m.put("checkOutToleranceMinutes", s.getCheckOutToleranceMinutes());
        m.put("roundingCheckInMinutes", s.getRoundingCheckInMinutes());
        m.put("roundingCheckOutMinutes", s.getRoundingCheckOutMinutes());
        m.put("roundingWorkMinutes", s.getRoundingWorkMinutes());
        m.put("allowedIps", s.getAllowedIps());
        return m;
    }

    // ── Tạo / sửa theo API ──────────────────────────────────────────────────

    private HrmDepartmentSettings settings(Long departmentId) {
        return repo.findById(departmentId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.department.not_found"));
    }

    private static Double dbl(Object v) { return v instanceof Number n ? n.doubleValue() : null; }

    private static Integer integer(Object v) { return v instanceof Number n ? n.intValue() : null; }

    @Override
    public void validateRequest(Map<String, Object> req, boolean create) {
        validateTolerance(integer(req.get("checkInToleranceMinutes")));
        validateTolerance(integer(req.get("checkOutToleranceMinutes")));
        validateRounding(integer(req.get("roundingCheckInMinutes")));
        validateRounding(integer(req.get("roundingCheckOutMinutes")));
        validateRounding(integer(req.get("roundingWorkMinutes")));
        if (req.get("allowedIps") instanceof String ips) normalizeIps(ips);
    }

    @Override
    public void applyRequest(Long departmentId, Map<String, Object> req, boolean create) {
        HrmDepartmentSettings s = settings(departmentId);
        if (create) {
            s.setCheckInLatitude(dbl(req.get("checkInLatitude")));
            s.setCheckInLongitude(dbl(req.get("checkInLongitude")));
            Integer radius = integer(req.get("checkInRadiusMeters"));
            s.setCheckInRadiusMeters(radius != null ? radius : 100);
            s.setCheckInToleranceMinutes(validateTolerance(integer(req.get("checkInToleranceMinutes"))));
            s.setCheckOutToleranceMinutes(validateTolerance(integer(req.get("checkOutToleranceMinutes"))));
            s.setRoundingCheckInMinutes(validateRounding(integer(req.get("roundingCheckInMinutes"))));
            s.setRoundingCheckOutMinutes(validateRounding(integer(req.get("roundingCheckOutMinutes"))));
            s.setRoundingWorkMinutes(validateRounding(integer(req.get("roundingWorkMinutes"))));
            if (req.get("allowedIps") instanceof String ips) s.setAllowedIps(normalizeIps(ips));
        } else {
            s.setCheckInLatitude(dbl(req.get("checkInLatitude")));
            s.setCheckInLongitude(dbl(req.get("checkInLongitude")));
            Integer radius = integer(req.get("checkInRadiusMeters"));
            if (radius != null) s.setCheckInRadiusMeters(radius);
            // V92: có khoá allowedIps (kể cả rỗng) = ghi đè danh sách IP của phòng; thiếu khoá = giữ nguyên
            if (req.containsKey("allowedIps")) s.setAllowedIps(req.get("allowedIps") instanceof String ips ? normalizeIps(ips) : null);
            if (Boolean.TRUE.equals(req.get("attendanceSettingsSet"))) {
                // true = ghi đè cả 5 giá trị chấm công (null = bỏ, dùng của phòng cha / công ty)
                s.setCheckInToleranceMinutes(validateTolerance(integer(req.get("checkInToleranceMinutes"))));
                s.setCheckOutToleranceMinutes(validateTolerance(integer(req.get("checkOutToleranceMinutes"))));
                s.setRoundingCheckInMinutes(validateRounding(integer(req.get("roundingCheckInMinutes"))));
                s.setRoundingCheckOutMinutes(validateRounding(integer(req.get("roundingCheckOutMinutes"))));
                s.setRoundingWorkMinutes(validateRounding(integer(req.get("roundingWorkMinutes"))));
            } else {
                // thiếu cờ = giữ như cũ cho app cũ: chỉ ghi giá trị gửi lên
                if (integer(req.get("checkInToleranceMinutes")) != null) s.setCheckInToleranceMinutes(validateTolerance(integer(req.get("checkInToleranceMinutes"))));
                if (integer(req.get("checkOutToleranceMinutes")) != null) s.setCheckOutToleranceMinutes(validateTolerance(integer(req.get("checkOutToleranceMinutes"))));
                if (integer(req.get("roundingCheckInMinutes")) != null) s.setRoundingCheckInMinutes(validateRounding(integer(req.get("roundingCheckInMinutes"))));
                if (integer(req.get("roundingCheckOutMinutes")) != null) s.setRoundingCheckOutMinutes(validateRounding(integer(req.get("roundingCheckOutMinutes"))));
                if (integer(req.get("roundingWorkMinutes")) != null) s.setRoundingWorkMinutes(validateRounding(integer(req.get("roundingWorkMinutes"))));
            }
        }
        repo.save(s);
    }

    // ── Excel ───────────────────────────────────────────────────────────────

    private static ExcelColumn<DepartmentDTO.ImportRow> in(String key, String field) {
        return ExcelColumn.ofI18n(key, r -> r.extra(field), (r, v) -> r.putExtra(field, v));
    }

    private static ExcelColumn<DepartmentDTO.FlatItem> out(String key, String field) {
        return ExcelColumn.readOnlyI18n(key, r -> {
            Object v = r.getExtras() == null ? null : r.getExtras().get(field);
            return v == null ? "" : v;
        });
    }

    @Override
    public List<ExcelColumn<DepartmentDTO.ImportRow>> importColumns() {
        return List.of(
            in("excel.col.department.latitude", "checkInLatitude"),
            in("excel.col.department.longitude", "checkInLongitude"),
            in("excel.col.department.radius", "checkInRadiusMeters"),
            in("excel.col.department.checkInTolerance", "checkInToleranceMinutes"),
            in("excel.col.department.checkOutTolerance", "checkOutToleranceMinutes"),
            in("excel.col.department.roundingCheckIn", "roundingCheckInMinutes"),
            in("excel.col.department.roundingCheckOut", "roundingCheckOutMinutes"),
            in("excel.col.department.roundingWork", "roundingWorkMinutes"),
            in("excel.col.department.allowedIps", "allowedIps"));
    }

    @Override
    public List<ExcelColumn<DepartmentDTO.FlatItem>> exportColumns() {
        return List.of(
            out("excel.col.department.latitude", "checkInLatitude"),
            out("excel.col.department.longitude", "checkInLongitude"),
            out("excel.col.department.radius", "checkInRadiusMeters"),
            out("excel.col.department.checkInTolerance", "checkInToleranceMinutes"),
            out("excel.col.department.checkOutTolerance", "checkOutToleranceMinutes"),
            out("excel.col.department.roundingCheckIn", "roundingCheckInMinutes"),
            out("excel.col.department.roundingCheckOut", "roundingCheckOutMinutes"),
            out("excel.col.department.roundingWork", "roundingWorkMinutes"),
            out("excel.col.department.allowedIps", "allowedIps"));
    }

    // ── Xem trước / áp dụng nhập ────────────────────────────────────────────

    private static String str(Object val) { return val == null ? "" : val.toString(); }

    private static String ipText(String ips) { return ips == null ? "" : ips.replace("\n", ", "); }

    private static void addChange(List<DepartmentDTO.FieldChange> list, String field, String oldVal, String newVal) {
        String o = oldVal == null ? "" : oldVal.trim();
        String n = newVal == null ? "" : newVal.trim();
        if (!o.equals(n)) list.add(DepartmentDTO.FieldChange.builder().field(field).oldValue(o).newValue(n).build());
    }

    private static Map<String, String> display(String lat, String lng, String radius) {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("latitude", lat);
        m.put("longitude", lng);
        m.put("radiusMeters", radius);
        return m;
    }

    @Override
    public ImportPreview previewImport(Long departmentId, Map<String, String> row, boolean delete) {
        if (departmentId == null) {   // dòng tạo mới
            return new ImportPreview(display(row.get("checkInLatitude"), row.get("checkInLongitude"), row.get("checkInRadiusMeters")), List.of());
        }
        HrmDepartmentSettings dept = settings(departmentId);
        if (delete) {
            return new ImportPreview(display(str(dept.getCheckInLatitude()), str(dept.getCheckInLongitude()),
                str(dept.getCheckInRadiusMeters() == 0 ? null : dept.getCheckInRadiusMeters())), List.of());
        }
        List<DepartmentDTO.FieldChange> changes = new ArrayList<>();
        String lat = row.get("checkInLatitude"), lng = row.get("checkInLongitude"), radius = row.get("checkInRadiusMeters");
        addChange(changes, com.bosskin.i18n.AppText.msg("import.field.latitude"), str(dept.getCheckInLatitude()), lat);
        addChange(changes, com.bosskin.i18n.AppText.msg("import.field.longitude"), str(dept.getCheckInLongitude()), lng);
        // Chỉ so sánh bán kính khi ít nhất 1 phía có tọa độ thực sự (không phải empty)
        boolean dbHasLocation = dept.getCheckInLatitude() != null;
        boolean rowHasLocation = lat != null && !lat.isBlank();
        if (dbHasLocation || rowHasLocation) {
            addChange(changes, com.bosskin.i18n.AppText.msg("import.field.radius"), str(dept.getCheckInRadiusMeters()), radius);
        }
        addChange(changes, com.bosskin.i18n.AppText.msg("import.field.checkInTolerance"), str(dept.getCheckInToleranceMinutes()),
            str(cellValue(row.get("checkInToleranceMinutes"), dept.getCheckInToleranceMinutes(), false)));
        addChange(changes, com.bosskin.i18n.AppText.msg("import.field.checkOutTolerance"), str(dept.getCheckOutToleranceMinutes()),
            str(cellValue(row.get("checkOutToleranceMinutes"), dept.getCheckOutToleranceMinutes(), false)));
        addChange(changes, com.bosskin.i18n.AppText.msg("import.field.roundingCheckIn"), str(dept.getRoundingCheckInMinutes()),
            str(cellValue(row.get("roundingCheckInMinutes"), dept.getRoundingCheckInMinutes(), true)));
        addChange(changes, com.bosskin.i18n.AppText.msg("import.field.roundingCheckOut"), str(dept.getRoundingCheckOutMinutes()),
            str(cellValue(row.get("roundingCheckOutMinutes"), dept.getRoundingCheckOutMinutes(), true)));
        addChange(changes, com.bosskin.i18n.AppText.msg("import.field.roundingWork"), str(dept.getRoundingWorkMinutes()),
            str(cellValue(row.get("roundingWorkMinutes"), dept.getRoundingWorkMinutes(), true)));
        addChange(changes, com.bosskin.i18n.AppText.msg("import.field.allowedIps"), ipText(dept.getAllowedIps()),
            ipText(ipCell(row.get("allowedIps"), dept.getAllowedIps())));
        return new ImportPreview(display(null, null, null), changes);
    }

    @Override
    public void applyImport(Long departmentId, Map<String, String> row) {
        HrmDepartmentSettings dept = settings(departmentId);
        String lat = row.get("checkInLatitude"), lng = row.get("checkInLongitude"), radius = row.get("checkInRadiusMeters");
        if (lat != null && !lat.isBlank()) {
            try { dept.setCheckInLatitude(Double.parseDouble(lat)); } catch (NumberFormatException ignored) {}
        }
        if (lng != null && !lng.isBlank()) {
            try { dept.setCheckInLongitude(Double.parseDouble(lng)); } catch (NumberFormatException ignored) {}
        }
        if (radius != null && !radius.isBlank()) {
            try { dept.setCheckInRadiusMeters(Integer.parseInt(radius)); } catch (NumberFormatException ignored) {}
        }
        dept.setCheckInToleranceMinutes(cellValue(row.get("checkInToleranceMinutes"), dept.getCheckInToleranceMinutes(), false));
        dept.setCheckOutToleranceMinutes(cellValue(row.get("checkOutToleranceMinutes"), dept.getCheckOutToleranceMinutes(), false));
        dept.setRoundingCheckInMinutes(cellValue(row.get("roundingCheckInMinutes"), dept.getRoundingCheckInMinutes(), true));
        dept.setRoundingCheckOutMinutes(cellValue(row.get("roundingCheckOutMinutes"), dept.getRoundingCheckOutMinutes(), true));
        dept.setRoundingWorkMinutes(cellValue(row.get("roundingWorkMinutes"), dept.getRoundingWorkMinutes(), true));
        dept.setAllowedIps(ipCell(row.get("allowedIps"), dept.getAllowedIps()));
        repo.save(dept);
    }

    /** Ô chấm công của file: trống = giữ nguyên (trả {@code current}), "-" = bỏ (null), còn lại = số đã kiểm. */
    private Integer cellValue(String cell, Integer current, boolean rounding) {
        if (cell == null || cell.isBlank()) return current;
        String v = cell.trim();
        if ("-".equals(v)) return null;
        int n;
        try { n = Integer.parseInt(v); }
        catch (NumberFormatException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                rounding ? "error.department.rounding_invalid" : "error.department.tolerance_invalid");
        }
        return rounding ? validateRounding(n) : validateTolerance(n);
    }

    /** Danh sách IP của phòng: kiểm + chuẩn hoá (rỗng → null); sai → 400 với mã {@code error.ip.*}. */
    private static String normalizeIps(String raw) {
        try { return com.bosskin.core.IpRules.normalize(raw); }
        catch (IllegalArgumentException e) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage()); }
    }

    /** Ô IP của file: trống = giữ nguyên, "-" = xoá (dùng của phòng cha / công ty), còn lại = danh sách đã kiểm. */
    private static String ipCell(String cell, String current) {
        if (cell == null || cell.isBlank()) return current;
        if ("-".equals(cell.trim())) return null;
        return normalizeIps(cell);
    }

    private Integer validateRounding(Integer value) {
        if (value == null) return null;
        if (!ALLOWED_ROUNDING.contains(value)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.department.rounding_invalid");
        return value;
    }

    private Integer validateTolerance(Integer value) {
        if (value == null) return null;
        if (value < 0) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.department.tolerance_invalid");
        return value;
    }
}
