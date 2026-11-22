package com.bosskin.core;

import com.bosskin.entity.company.Company;
import com.bosskin.entity.setting.HrmCompanySettings;
import com.bosskin.repository.setting.HrmCompanySettingsRepository;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Cài đặt nhân sự của công ty. Lõi chỉ giữ danh tính + tính năng + múi giờ / tiền tệ của {@link Company}; các cột nhân sự ở
 * {@link HrmCompanySettings} (cùng bảng {@code companies}). Lớp này tra cài đặt theo công ty (qua bộ nhớ đệm của phiên JPA đang mở),
 * tính các cờ "hiệu lực" (cài đặt bật VÀ tính năng của công ty còn bật) và cài đặt các điểm mở rộng của lõi (công tắc, phản hồi công ty).
 */
@Component
public class HrmCompany implements CompanySwitches, CompanyResponseExtras, CompanyPurgeHook {

    private static volatile HrmCompanySettingsRepository repo;

    public HrmCompany(HrmCompanySettingsRepository repository) { repo = repository; }

    /** Cài đặt nhân sự của công ty (thực thể đang quản lý — sửa trong giao dịch sẽ được ghi). Công ty chưa lưu → bản mặc định tạm. */
    public static HrmCompanySettings of(Company company) {
        return of(company == null ? null : company.getId());
    }

    public static HrmCompanySettings of(Long companyId) {
        if (companyId == null || repo == null) return new HrmCompanySettings();
        return repo.findById(companyId).orElseGet(() -> {
            HrmCompanySettings s = new HrmCompanySettings();
            s.setId(companyId);
            return s;
        });
    }

    /** Sửa cài đặt nhân sự của công ty rồi ghi ngay (một giao dịch ngắn; trong giao dịch đang mở thì ghi cùng giao dịch đó). */
    public static void update(Company company, java.util.function.Consumer<HrmCompanySettings> change) {
        if (company == null || company.getId() == null || repo == null) return;
        HrmCompanySettings s = repo.findById(company.getId()).orElse(null);
        if (s == null) return;
        change.accept(s);
        repo.save(s);
    }

    // "Hiệu lực" = cài đặt đang bật VÀ tính năng của công ty còn bật. Cài đặt của tính năng tắt bị ẩn ở màn Cài đặt nên
    // không được áp lên người dùng (kẹt giá trị cũ không sửa được) và không được hưởng tính năng chưa đăng ký.
    public static boolean locationCheckActive(Company c) {
        return of(c).isLocationCheckEnabled() && c.hasFeature(CompanyFeatures.ATT_GEOFENCE);
    }

    /** V94: chặn chấm công khi sai IP (chỉ khi kiểm tra IP đang hoạt động). */
    public static boolean ipCheckEnforced(Company c) {
        return ipCheckActive(c) && of(c).isIpCheckEnforced();
    }

    /** V92: kiểm tra IP mạng khi chấm công (gắn cờ) — công tắc công ty + tính năng vị trí chấm công của công ty còn bật. */
    public static boolean ipCheckActive(Company c) {
        return of(c).isIpCheckEnabled() && c.hasFeature(CompanyFeatures.ATT_IP);
    }

    /** V101: xử lý ghi chú chấm công — system admin bật tính năng cho công ty + công ty còn cho ghi chú lúc chấm. */
    public static boolean punchNoteHandlingActive(Company c) {
        return of(c).isPunchNoteEnabled() && c.hasFeature(CompanyFeatures.ATT_NOTE_HANDLE);
    }

    public static boolean deviceBindingActive(Company c) {
        return of(c).isDeviceBindingEnabled() && c.hasFeature(CompanyFeatures.ATT_DEVICE);
    }

    public static boolean checkInWithoutShiftActive(Company c) {
        return of(c).isCheckInWithoutShift() && c.hasFeature(CompanyFeatures.ATT_NOSHIFT);
    }

    public static boolean shiftRegistrationActive(Company c) {
        return of(c).isShiftRegistrationEnabled() && c.hasFeature(CompanyFeatures.SHIFT_REGISTRATION);
    }

    /** V55: công tắc công ty + tính năng WORKFLOW (system admin) đều bật. */
    public static boolean workflowActive(Company c) {
        return of(c).isWorkflowEnabled() && c.hasFeature(CompanyFeatures.WORKFLOW);
    }

    /** V65: công tắc công ty + tính năng KPI (system admin) đều bật. */
    public static boolean kpiActive(Company c) {
        return of(c).isKpiEnabled() && c.hasFeature(CompanyFeatures.KPI);
    }

    /** V68: công tắc công ty + tính năng PIECE (system admin) đều bật. */
    public static boolean pieceActive(Company c) {
        return of(c).isPieceEnabled() && c.hasFeature(CompanyFeatures.PIECE);
    }

    /** V82: quản lý địa điểm (menu + danh mục): công tắc công ty + tính năng SHIFT_LOCATION đều bật. */
    public static boolean workLocationsActive(Company c) {
        return of(c).isWorkLocationsEnabled() && c.hasFeature(CompanyFeatures.WORK_LOCATION);
    }

    /** Gắn địa điểm vào ca (vùng chấm công, hiển thị, báo cáo): độc lập với quản lý địa điểm — tắt danh mục thì nhập địa điểm trực tiếp tại ca. */
    public static boolean shiftLocationActive(Company c) {
        return of(c).isShiftLocationEnabled() && c.hasFeature(CompanyFeatures.SHIFT_LOCATION);
    }

    /** Chế độ duyệt hiệu lực: tính năng duyệt 2 cấp tắt → duyệt theo quyền như thường (tránh đơn kẹt chờ quản lý). */
    public static HrmCompanySettings.ApprovalMode effectiveApprovalMode(Company c) {
        return c.hasFeature(CompanyFeatures.HR_MANAGER_APPROVAL) ? of(c).getApprovalMode() : HrmCompanySettings.ApprovalMode.PERMISSION;
    }

    // ── Điểm mở rộng của lõi ────────────────────────────────────────────────

    /** Công tắc của công ty đang TẮT (mặc định tắt: KPI, sản phẩm, khung giờ, địa điểm…) — tên theo mã tính năng tương ứng. */
    @Override
    public Set<String> inactiveOf(Long companyId) {
        HrmCompanySettings s = of(companyId);
        Set<String> off = new HashSet<>();
        if (!s.isKpiEnabled()) off.add(CompanyFeatures.KPI);
        if (!s.isPieceEnabled()) off.add(CompanyFeatures.PIECE);
        if (!s.isWorkflowEnabled()) off.add(CompanyFeatures.WORKFLOW);
        if (!s.isWorkLocationsEnabled()) off.add(CompanyFeatures.WORK_LOCATION);
        if (!s.isShiftLocationEnabled()) off.add(CompanyFeatures.SHIFT_LOCATION);
        if (!s.isShiftRegistrationEnabled()) off.add(CompanyFeatures.SHIFT_REGISTRATION);
        return off;
    }

    /** Trường nhân sự trong phản hồi công ty của lõi (giữ nguyên khoá JSON). */
    @Override
    public Map<String, Object> extrasOf(Long companyId) {
        Map<String, Object> m = new HashMap<>();
        m.put("selfAttendanceEnabled", of(companyId).isSelfAttendanceEnabled());
        return m;
    }

    /** Xoá dữ liệu công ty hết hạn: dòng công ty ở lại nên ẩn danh nốt toạ độ chấm công của công ty. */
    @Override
    public java.util.List<String> anonymizeSql(long companyId) {
        return java.util.List.of("UPDATE `companies` SET `check_in_latitude` = NULL, `check_in_longitude` = NULL WHERE `id` = " + companyId);
    }
}
