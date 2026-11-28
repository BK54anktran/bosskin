package com.bosskin.service.descriptor;

import com.bosskin.dto.setting.CompanySettingDTO;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * MỘT danh mục cài đặt công ty dạng khoá–giá trị cho Excel và gói AI (`nhóm.tên`, trùng tên trường của {@link CompanySettingDTO}).
 * Mỗi khoá khai báo: nhóm, kiểu, cách đọc từ cấu hình hiện tại, cách ghi lên bản {@code Upsert} và quyền riêng cần có (nếu có).
 * {@code aiWritable = false}: khoá nhạy cảm (tiền lương, thuế / bảo hiểm, múi giờ / tiền tệ, chế độ duyệt, công tắc tính năng) — chỉ nhập bằng
 * Excel (có xem trước), gói AI chỉ đọc. Thêm khoá mới = thêm một dòng ở đây + nhãn {@code setting.<khoá>} ở messages_*.properties.
 */
public final class CompanySettingKeys {

    public enum Kind { BOOL, INT, DECIMAL, TIME, TEXT }

    public record Key(String key, String group, Kind kind, Function<CompanySettingDTO.Response, Object> get,
                      BiConsumer<CompanySettingDTO.Upsert, String> set, String perm, boolean aiWritable, boolean nullable) {}

    public static final List<Key> ALL = new ArrayList<>();

    private CompanySettingKeys() {}

    public static Optional<Key> find(String key) {
        if (key == null) return Optional.empty();
        String k = key.trim();
        return ALL.stream().filter(x -> x.key().equalsIgnoreCase(k)).findFirst();
    }

    public static boolean aiWritable(String key) { return find(key).map(Key::aiWritable).orElse(false); }

    private static void add(String key, Kind kind, Function<CompanySettingDTO.Response, Object> get,
                            BiConsumer<CompanySettingDTO.Upsert, String> set, String perm, boolean ai, boolean nullable) {
        ALL.add(new Key(key, key.substring(0, key.indexOf('.')), kind, get, set, perm, ai, nullable));
    }

    // ── parse ────────────────────────────────────────────────────────────────

    static Boolean b(String v) {
        String s = v.trim().toLowerCase(java.util.Locale.ROOT);
        if (s.equals("true") || s.equals("1") || s.equals("x") || s.equals("yes") || s.equals("có") || s.equals("co")) return true;
        if (s.equals("false") || s.equals("0") || s.equals("no") || s.equals("không") || s.equals("khong")) return false;
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.company_setting.value_invalid");
    }

    static Integer i(String v) {
        if (v.trim().equals("-")) return null;
        try { return new BigDecimal(v.trim().replace(',', '.')).intValue(); }
        catch (NumberFormatException e) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.company_setting.value_invalid"); }
    }

    static BigDecimal d(String v) {
        if (v.trim().equals("-")) return null;
        try { return new BigDecimal(v.trim().replace(',', '.')); }
        catch (NumberFormatException e) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.company_setting.value_invalid"); }
    }

    static Double dbl(String v) { BigDecimal x = d(v); return x == null ? null : x.doubleValue(); }

    static LocalTime t(String v) {
        try { return LocalTime.parse(com.bosskin.util.TimeText.normalize(v.trim())); }
        catch (Exception e) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.company_setting.value_invalid"); }
    }

    // ── danh mục ─────────────────────────────────────────────────────────────

    static {
        var A = (Function<CompanySettingDTO.Response, CompanySettingDTO.AttendanceSetting>) CompanySettingDTO.Response::getAttendance;
        // Chấm công
        add("attendance.dayNightMode", Kind.BOOL, r -> r.getAttendance().isDayNightMode(), (u, v) -> u.getAttendance().setDayNightMode(b(v)), null, true, false);
        add("attendance.otEnabled", Kind.BOOL, r -> r.getAttendance().isOtEnabled(), (u, v) -> u.getAttendance().setOtEnabled(b(v)), null, true, false);
        add("attendance.dayStartTime", Kind.TIME, r -> r.getAttendance().getDayStartTime(), (u, v) -> u.getAttendance().setDayStartTime(t(v)), null, true, false);
        add("attendance.dayEndTime", Kind.TIME, r -> r.getAttendance().getDayEndTime(), (u, v) -> u.getAttendance().setDayEndTime(t(v)), null, true, false);
        add("attendance.locationCheckEnabled", Kind.BOOL, r -> r.getAttendance().isLocationCheckEnabled(), (u, v) -> u.getAttendance().setLocationCheckEnabled(b(v)), null, true, false);
        add("attendance.deviceBindingEnabled", Kind.BOOL, r -> r.getAttendance().isDeviceBindingEnabled(), (u, v) -> u.getAttendance().setDeviceBindingEnabled(b(v)), null, true, false);
        add("attendance.checkInWithoutShift", Kind.BOOL, r -> r.getAttendance().isCheckInWithoutShift(), (u, v) -> u.getAttendance().setCheckInWithoutShift(b(v)), null, true, false);
        add("attendance.showPunchLocation", Kind.BOOL, r -> r.getAttendance().isShowPunchLocation(), (u, v) -> u.getAttendance().setShowPunchLocation(b(v)), null, true, false);
        add("attendance.punchNoteEnabled", Kind.BOOL, r -> r.getAttendance().isPunchNoteEnabled(), (u, v) -> u.getAttendance().setPunchNoteEnabled(b(v)), null, true, false);
        add("attendance.manualPresentEnabled", Kind.BOOL, r -> r.getAttendance().isManualPresentEnabled(), (u, v) -> u.getAttendance().setManualPresentEnabled(b(v)), null, true, false);
        add("attendance.gpsMaxAccuracyMeters", Kind.INT, r -> r.getAttendance().getGpsMaxAccuracyMeters(), (u, v) -> u.getAttendance().setGpsMaxAccuracyMeters(i(v)), null, true, false);
        add("attendance.facePunchEnabled", Kind.BOOL, r -> r.getAttendance().isFacePunchEnabled(), (u, v) -> u.getAttendance().setFacePunchEnabled(b(v)), null, false, false);
        add("attendance.faceRequired", Kind.BOOL, r -> r.getAttendance().isFaceRequired(), (u, v) -> u.getAttendance().setFaceRequired(b(v)), null, false, false);
        add("attendance.punchPhotoEnabled", Kind.BOOL, r -> r.getAttendance().isPunchPhotoEnabled(), (u, v) -> u.getAttendance().setPunchPhotoEnabled(b(v)), null, false, false);
        add("attendance.punchPhotoDays", Kind.INT, r -> r.getAttendance().getPunchPhotoDays(), (u, v) -> u.getAttendance().setPunchPhotoDays(i(v)), null, false, false);
        add("attendance.faceMatchThreshold", Kind.DECIMAL, r -> r.getAttendance().getFaceMatchThreshold(), (u, v) -> u.getAttendance().setFaceMatchThreshold(dbl(v)), null, false, false);
        add("attendance.faceOnMismatch", Kind.TEXT, r -> r.getAttendance().getFaceOnMismatch(), (u, v) -> u.getAttendance().setFaceOnMismatch(v.trim().toUpperCase()), null, false, false);
        add("attendance.ipCheckEnforced", Kind.BOOL, r -> r.getAttendance().isIpCheckEnforced(), (u, v) -> u.getAttendance().setIpCheckEnforced(b(v)), null, false, false);
        add("attendance.ipCheckEnabled", Kind.BOOL, r -> r.getAttendance().isIpCheckEnabled(), (u, v) -> u.getAttendance().setIpCheckEnabled(b(v)), null, false, false);
        add("attendance.allowedIps", Kind.TEXT, r -> r.getAttendance().getAllowedIps(), (u, v) -> u.getAttendance().setAllowedIps(v.trim().equals("-") ? "" : v), null, false, true);
        add("attendance.noShiftMaxSessionHours", Kind.DECIMAL, r -> r.getAttendance().getNoShiftMaxSessionHours(), (u, v) -> u.getAttendance().setNoShiftMaxSessionHours(dbl(v)), null, true, true);
        add("attendance.noShiftMaxCountedHours", Kind.DECIMAL, r -> r.getAttendance().getNoShiftMaxCountedHours(), (u, v) -> u.getAttendance().setNoShiftMaxCountedHours(dbl(v)), null, true, true);
        add("attendance.checkInLatitude", Kind.DECIMAL, r -> r.getAttendance().getCheckInLatitude(), (u, v) -> u.getAttendance().setCheckInLatitude(dbl(v)), null, true, true);
        add("attendance.checkInLongitude", Kind.DECIMAL, r -> r.getAttendance().getCheckInLongitude(), (u, v) -> u.getAttendance().setCheckInLongitude(dbl(v)), null, true, true);
        add("attendance.checkInRadiusMeters", Kind.INT, r -> r.getAttendance().getCheckInRadiusMeters(), (u, v) -> u.getAttendance().setCheckInRadiusMeters(i(v)), null, true, false);
        add("attendance.checkInBeforeMinutes", Kind.INT, r -> r.getAttendance().getCheckInBeforeMinutes(), (u, v) -> u.getAttendance().setCheckInBeforeMinutes(i(v)), null, true, false);
        add("attendance.checkInAfterMinutes", Kind.INT, r -> r.getAttendance().getCheckInAfterMinutes(), (u, v) -> u.getAttendance().setCheckInAfterMinutes(i(v)), null, true, false);
        add("attendance.checkOutBeforeMinutes", Kind.INT, r -> r.getAttendance().getCheckOutBeforeMinutes(), (u, v) -> u.getAttendance().setCheckOutBeforeMinutes(i(v)), null, true, false);
        add("attendance.checkOutAfterMinutes", Kind.INT, r -> r.getAttendance().getCheckOutAfterMinutes(), (u, v) -> u.getAttendance().setCheckOutAfterMinutes(i(v)), null, true, false);
        add("attendance.checkInToleranceMinutes", Kind.INT, r -> r.getAttendance().getCheckInToleranceMinutes(), (u, v) -> u.getAttendance().setCheckInToleranceMinutes(i(v)), null, true, true);
        add("attendance.checkOutToleranceMinutes", Kind.INT, r -> r.getAttendance().getCheckOutToleranceMinutes(), (u, v) -> u.getAttendance().setCheckOutToleranceMinutes(i(v)), null, true, true);
        add("attendance.roundingCheckInMinutes", Kind.INT, r -> r.getAttendance().getRoundingCheckInMinutes(), (u, v) -> u.getAttendance().setRoundingCheckInMinutes(i(v)), null, true, true);
        add("attendance.roundingCheckOutMinutes", Kind.INT, r -> r.getAttendance().getRoundingCheckOutMinutes(), (u, v) -> u.getAttendance().setRoundingCheckOutMinutes(i(v)), null, true, true);
        add("attendance.roundingWorkMinutes", Kind.INT, r -> r.getAttendance().getRoundingWorkMinutes(), (u, v) -> u.getAttendance().setRoundingWorkMinutes(i(v)), null, true, true);
        // Nghỉ phép, hợp đồng
        add("leaves.hoursPerDay", Kind.DECIMAL, r -> r.getLeaves().getHoursPerDay(), (u, v) -> u.getLeaves().setHoursPerDay(d(v)), null, true, false);
        add("contract.expiryWarningDays", Kind.INT, r -> r.getContract().getExpiryWarningDays(), (u, v) -> u.getContract().setExpiryWarningDays(i(v)), null, true, false);
        // Lương — nhạy cảm: AI chỉ đọc
        add("payroll.standardWorkDays", Kind.INT, r -> r.getPayroll().getStandardWorkDays(), (u, v) -> u.getPayroll().setStandardWorkDays(i(v)), null, false, false);
        add("payroll.payrollCutoffDay", Kind.INT, r -> r.getPayroll().getPayrollCutoffDay(), (u, v) -> u.getPayroll().setPayrollCutoffDay(i(v)), null, false, false);
        add("payroll.minWageRegion", Kind.INT, r -> r.getPayroll().getMinWageRegion(), (u, v) -> u.getPayroll().setMinWageRegion(i(v)), null, false, false);
        add("payroll.standardDaysFromCalendar", Kind.BOOL, r -> r.getPayroll().isStandardDaysFromCalendar(), (u, v) -> u.getPayroll().setStandardDaysFromCalendar(b(v)), null, false, false);
        add("payroll.employerSocialPercent", Kind.DECIMAL, r -> r.getPayroll().getEmployerSocialPercent(), (u, v) -> u.getPayroll().setEmployerSocialPercent(d(v)), "PAYROLL_VIEW", false, false);
        add("payroll.employerHealthPercent", Kind.DECIMAL, r -> r.getPayroll().getEmployerHealthPercent(), (u, v) -> u.getPayroll().setEmployerHealthPercent(d(v)), "PAYROLL_VIEW", false, false);
        add("payroll.employerUnemploymentPercent", Kind.DECIMAL, r -> r.getPayroll().getEmployerUnemploymentPercent(), (u, v) -> u.getPayroll().setEmployerUnemploymentPercent(d(v)), "PAYROLL_VIEW", false, false);
        // Khu vực, duyệt
        add("regional.currencyCode", Kind.TEXT, r -> r.getRegional().getCurrencyCode(), (u, v) -> u.getRegional().setCurrencyCode(v.trim()), null, false, false);
        add("regional.timezone", Kind.TEXT, r -> r.getRegional().getTimezone(), (u, v) -> u.getRegional().setTimezone(v.trim()), null, false, false);
        add("approval.mode", Kind.TEXT, r -> r.getApproval().getMode(), (u, v) -> u.getApproval().setMode(v.trim()), null, false, false);
        // Công tắc tính năng
        add("shiftRegistration.enabled", Kind.BOOL, r -> r.getShiftRegistration().isEnabled(), (u, v) -> u.getShiftRegistration().setEnabled(b(v)), null, true, false);
        add("workLocations.enabled", Kind.BOOL, r -> r.getWorkLocations().isEnabled(), (u, v) -> u.getWorkLocations().setEnabled(b(v)), null, true, false);
        add("shiftLocation.enabled", Kind.BOOL, r -> r.getShiftLocation().isEnabled(), (u, v) -> u.getShiftLocation().setEnabled(b(v)), null, true, false);
        add("workflow.enabled", Kind.BOOL, r -> r.getWorkflow().isEnabled(), (u, v) -> u.getWorkflow().setEnabled(b(v)), null, true, false);
        add("kpi.enabled", Kind.BOOL, r -> r.getKpi().isEnabled(), (u, v) -> u.getKpi().setEnabled(b(v)), "KPI_MANAGE", false, false);
        add("piece.enabled", Kind.BOOL, r -> r.getPiece().isEnabled(), (u, v) -> u.getPiece().setEnabled(b(v)), "PIECE_MANAGE", false, false);
    }

    /** Bản {@code Upsert} đầy đủ = cấu hình hiện tại (cập nhật chỉ chồng các khoá được gửi lên, không để khoá nào bị tắt vì thiếu). */
    public static CompanySettingDTO.Upsert toUpsert(CompanySettingDTO.Response r) {
        var a = r.getAttendance();
        var au = new CompanySettingDTO.AttendanceUpsert();
        au.setDayNightMode(a.isDayNightMode()); au.setOtEnabled(a.isOtEnabled());
        au.setDayStartTime(a.getDayStartTime()); au.setDayEndTime(a.getDayEndTime());
        au.setLocationCheckEnabled(a.isLocationCheckEnabled()); au.setDeviceBindingEnabled(a.isDeviceBindingEnabled());
        au.setCheckInWithoutShift(a.isCheckInWithoutShift()); au.setShowPunchLocation(a.isShowPunchLocation());
        au.setPunchNoteEnabled(a.isPunchNoteEnabled()); au.setManualPresentEnabled(a.isManualPresentEnabled()); au.setGpsMaxAccuracyMeters(a.getGpsMaxAccuracyMeters());
        au.setFacePunchEnabled(a.isFacePunchEnabled()); au.setFaceRequired(a.isFaceRequired()); au.setPunchPhotoEnabled(a.isPunchPhotoEnabled()); au.setPunchPhotoDays(a.getPunchPhotoDays()); au.setFaceMatchThreshold(a.getFaceMatchThreshold()); au.setFaceOnMismatch(a.getFaceOnMismatch());
        au.setIpCheckEnabled(a.isIpCheckEnabled()); au.setIpCheckEnforced(a.isIpCheckEnforced()); au.setAllowedIps(a.getAllowedIps());
        au.setNoShiftLimitsSet(true);
        au.setNoShiftMaxSessionHours(a.getNoShiftMaxSessionHours()); au.setNoShiftMaxCountedHours(a.getNoShiftMaxCountedHours());
        au.setCheckInLatitude(a.getCheckInLatitude()); au.setCheckInLongitude(a.getCheckInLongitude());
        au.setCheckInRadiusMeters(a.getCheckInRadiusMeters());
        au.setCheckInBeforeMinutes(a.getCheckInBeforeMinutes()); au.setCheckInAfterMinutes(a.getCheckInAfterMinutes());
        au.setCheckOutBeforeMinutes(a.getCheckOutBeforeMinutes()); au.setCheckOutAfterMinutes(a.getCheckOutAfterMinutes());
        au.setCheckInToleranceMinutes(a.getCheckInToleranceMinutes()); au.setCheckOutToleranceMinutes(a.getCheckOutToleranceMinutes());
        au.setRoundingSet(true);
        au.setRoundingCheckInMinutes(a.getRoundingCheckInMinutes()); au.setRoundingCheckOutMinutes(a.getRoundingCheckOutMinutes());
        au.setRoundingWorkMinutes(a.getRoundingWorkMinutes());
        var p = r.getPayroll();
        var pu = new CompanySettingDTO.PayrollUpsert();
        pu.setStandardWorkDays(p.getStandardWorkDays()); pu.setPayrollCutoffDay(p.getPayrollCutoffDay());
        pu.setMinWageRegion(p.getMinWageRegion()); pu.setStandardDaysFromCalendar(p.isStandardDaysFromCalendar());
        pu.setEmployerSocialPercent(p.getEmployerSocialPercent()); pu.setEmployerHealthPercent(p.getEmployerHealthPercent());
        pu.setEmployerUnemploymentPercent(p.getEmployerUnemploymentPercent());
        var u = new CompanySettingDTO.Upsert();
        u.setAttendance(au);
        u.setLeaves(new CompanySettingDTO.LeaveUpsert(r.getLeaves().getHoursPerDay()));
        u.setPayroll(pu);
        u.setApproval(new CompanySettingDTO.ApprovalUpsert(r.getApproval().getMode()));
        u.setContract(new CompanySettingDTO.ContractUpsert(r.getContract().getExpiryWarningDays()));
        u.setShiftRegistration(new CompanySettingDTO.ShiftRegistrationSetting(r.getShiftRegistration().isEnabled()));
        u.setShiftLocation(new CompanySettingDTO.ShiftLocationSetting(r.getShiftLocation().isEnabled()));
        u.setWorkLocations(new CompanySettingDTO.WorkLocationsSetting(r.getWorkLocations().isEnabled()));
        u.setWorkflow(new CompanySettingDTO.WorkflowSetting(r.getWorkflow().isEnabled()));
        u.setKpi(new CompanySettingDTO.KpiSetting(r.getKpi().isEnabled()));
        u.setPiece(new CompanySettingDTO.PieceSetting(r.getPiece().isEnabled()));
        u.setRegional(new CompanySettingDTO.RegionalSetting(r.getRegional().getCurrencyCode(), r.getRegional().getTimezone()));
        return u;
    }
}
