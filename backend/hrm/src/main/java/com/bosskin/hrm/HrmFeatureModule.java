package com.bosskin.hrm;

import com.bosskin.core.CompanyFeatures.Feature;
import com.bosskin.core.CompanyModules;
import com.bosskin.core.FeatureModule;
import com.bosskin.core.FeatureRoutes;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static com.bosskin.core.CompanyFeatures.*;

/**
 * Tính năng, đường dẫn API và quy tắc mã quyền của module NHÂN SỰ (chấm công, ca, nghỉ phép, lương, hợp đồng, tài liệu, KPI, sản lượng,
 * quy trình, máy chấm công, báo cáo, Excel, gói AI). Đăng ký ở {@code META-INF/services/com.bosskin.core.FeatureModule}.
 * Module khác (bán hàng, kho, kế toán…) viết lớp tương tự cho mình, không sửa lõi.
 */
public class HrmFeatureModule implements FeatureModule {

    private static Feature f(String code, String group, String module, String... requires) {
        return new Feature(code, group, module, List.of(requires));
    }

    private static final List<Feature> FEATURES = List.of(
        f(ATT_SHEET, "ATTENDANCE", CompanyModules.ATTENDANCE),
        f(ATT_SELF, "ATTENDANCE", CompanyModules.ATTENDANCE, ATT_SHEET),
        f(ATT_GEOFENCE, "ATTENDANCE", CompanyModules.ATTENDANCE, ATT_SELF),
        f(ATT_DEVICE, "ATTENDANCE", CompanyModules.ATTENDANCE, ATT_SELF),
        f(ATT_NOSHIFT, "ATTENDANCE", CompanyModules.ATTENDANCE, ATT_SELF),
        f(ATT_REQUEST, "ATTENDANCE", CompanyModules.ATTENDANCE, ATT_SHEET),
        f(TIMECLOCK, "ATTENDANCE", CompanyModules.ATTENDANCE, ATT_SHEET),
        f(SHIFT_BASIC, "SHIFT", CompanyModules.SHIFT),
        f(SHIFT_ADVANCED, "SHIFT", CompanyModules.SHIFT, SHIFT_BASIC),
        f(SHIFT_ROTATION, "SHIFT", CompanyModules.SHIFT, SHIFT_BASIC),
        f(SHIFT_SWAP, "SHIFT", CompanyModules.SHIFT, SHIFT_BASIC),
        f(SHIFT_REGISTRATION, "SHIFT", CompanyModules.SHIFT, SHIFT_BASIC),
        f(SHIFT_REMINDER, "SHIFT", CompanyModules.SHIFT, SHIFT_BASIC),
        f(SHIFT_LOCATION, "SHIFT", CompanyModules.SHIFT, SHIFT_BASIC),
        f(CAL_WORKCAL, "CALENDAR", null),
        f(CAL_HOLIDAY, "CALENDAR", null),
        f(LEAVE_BASIC, "LEAVE", CompanyModules.LEAVE),
        f(LEAVE_BALANCE, "LEAVE", CompanyModules.LEAVE, LEAVE_BASIC),
        f(LEAVE_ACCRUAL, "LEAVE", CompanyModules.LEAVE, LEAVE_BALANCE),
        f(PAY_BASIC, "PAYROLL", CompanyModules.PAYROLL),
        f(PAY_FORMULA, "PAYROLL", CompanyModules.PAYROLL, PAY_BASIC),
        f(PAY_TAX_INS, "PAYROLL", CompanyModules.PAYROLL, PAY_BASIC),
        f(PAY_DEPENDENT, "PAYROLL", CompanyModules.PAYROLL, PAY_TAX_INS),
        f(PAY_EMPLOYER_COST, "PAYROLL", CompanyModules.PAYROLL, PAY_TAX_INS),
        f(TIME_BAND, "PAYROLL", CompanyModules.PAYROLL, PAY_FORMULA, ATT_SHEET),
        f(HR_CONTRACT, "HR", CompanyModules.CONTRACT),
        f(HR_CONTRACT_ALERT, "HR", CompanyModules.CONTRACT, HR_CONTRACT),
        f(HR_DOCUMENT, "HR", CompanyModules.DOCUMENT),
        f(HR_DOCUMENT_ALERT, "HR", CompanyModules.DOCUMENT, HR_DOCUMENT),
        f(HR_ORGCHART, "HR", null),
        f(HR_JOBHISTORY, "HR", null),
        f(HR_MANAGER_APPROVAL, "HR", null, HR_ORGCHART),
        f(WORKFLOW, "HR", null),
        f(KPI, "HR", null),
        f(PIECE, "ATTENDANCE", null, PAY_FORMULA),
        f(RPT_OVERVIEW, "REPORT", CompanyModules.REPORT),
        f(RPT_PAYROLL, "REPORT", CompanyModules.REPORT, PAY_BASIC),
        f(RPT_INSURANCE, "REPORT", CompanyModules.REPORT, PAY_DEPENDENT),
        f(DATA_EXCEL, "REPORT", null),
        f(AI_PACK, "REPORT", null, DATA_EXCEL));

    private static final List<FeatureRoutes.Route> ROUTES = List.of(
        // Chấm công
        FeatureRoutes.any("/api/v1/attendances/recalculate-bands", TIME_BAND),
        FeatureRoutes.any("/api/v1/attendances/self/**", ATT_SELF),
        FeatureRoutes.any("/api/v1/attendance-requests/**", ATT_REQUEST),
        FeatureRoutes.any("/api/v1/timeclock/**", TIMECLOCK),
        FeatureRoutes.any("/api/v1/attendance-periods/**", ATT_SHEET),
        FeatureRoutes.any("/api/v1/attendances/**", ATT_SHEET),
        FeatureRoutes.any("/api/v1/employees/*/locations/**", ATT_GEOFENCE),
        // Ca làm
        FeatureRoutes.any("/api/v1/shift-rotations/**", SHIFT_ROTATION),
        FeatureRoutes.any("/api/v1/shift-swaps/**", SHIFT_SWAP),
        FeatureRoutes.any("/api/v1/shift-registration-rounds/**", SHIFT_REGISTRATION),
        FeatureRoutes.any("/api/v1/shift-registrations/**", SHIFT_REGISTRATION),
        FeatureRoutes.any("/api/v1/work-locations/**", SHIFT_LOCATION),
        FeatureRoutes.any("/api/v1/reports/work-locations", SHIFT_LOCATION),
        FeatureRoutes.any("/api/v1/shifts/assignments/location", SHIFT_LOCATION),
        FeatureRoutes.any("/api/v1/shifts/assignments/*/location", SHIFT_LOCATION),
        FeatureRoutes.any("/api/v1/shifts/**", SHIFT_BASIC),
        // Lịch & ngày lễ (xem lịch hiệu lực /work-calendars/view luôn đọc được: lưới ca, bảng công dùng để tô ngày nghỉ)
        FeatureRoutes.any("/api/v1/work-calendars/view", null),
        FeatureRoutes.any("/api/v1/work-calendars/**", CAL_WORKCAL),
        FeatureRoutes.any("/api/v1/holidays/**", CAL_HOLIDAY),
        // Nghỉ phép
        FeatureRoutes.any("/api/v1/leaves/accrual-rules/**", LEAVE_ACCRUAL),
        FeatureRoutes.any("/api/v1/leaves/grants/**", LEAVE_BALANCE),
        FeatureRoutes.any("/api/v1/leaves/ledger", LEAVE_BALANCE),
        FeatureRoutes.any("/api/v1/leaves/**", LEAVE_BASIC),
        // Tính lương
        FeatureRoutes.any("/api/v1/time-bands/**", TIME_BAND),
        FeatureRoutes.any("/api/v1/salary-grades/*/band-rates", TIME_BAND),
        FeatureRoutes.any("/api/v1/salary-formulas/**", PAY_FORMULA),
        FeatureRoutes.any("/api/v1/formula-variables/**", PAY_FORMULA),
        FeatureRoutes.any("/api/v1/dependents/**", PAY_DEPENDENT),
        FeatureRoutes.any("/api/v1/payrolls/**", PAY_BASIC),
        FeatureRoutes.any("/api/v1/payroll/**", PAY_BASIC),
        FeatureRoutes.any("/api/v1/salary-grades/**", PAY_BASIC),
        FeatureRoutes.any("/api/v1/salary-histories/**", PAY_BASIC),
        // Nhân sự mở rộng
        FeatureRoutes.any("/api/v1/contracts/expiring", HR_CONTRACT_ALERT),
        FeatureRoutes.any("/api/v1/contracts/**", HR_CONTRACT),
        FeatureRoutes.any("/api/v1/employee-documents/expiring", HR_DOCUMENT_ALERT),
        FeatureRoutes.any("/api/v1/employee-documents/missing", HR_DOCUMENT_ALERT),
        FeatureRoutes.any("/api/v1/document-types/**", HR_DOCUMENT),
        FeatureRoutes.any("/api/v1/employee-documents/**", HR_DOCUMENT),
        FeatureRoutes.any("/api/v1/org-chart", HR_ORGCHART),
        FeatureRoutes.any("/api/v1/employees/*/job-histories", HR_JOBHISTORY),
        FeatureRoutes.any("/api/v1/employees/job-histories/**", HR_JOBHISTORY),
        FeatureRoutes.any("/api/v1/team-approvals/**", HR_MANAGER_APPROVAL),
        FeatureRoutes.any("/api/v1/workflows/**", WORKFLOW),
        FeatureRoutes.any("/api/v1/kpi/**", KPI),
        FeatureRoutes.any("/api/v1/piece/**", PIECE),
        // Báo cáo & dữ liệu
        FeatureRoutes.any("/api/v1/reports/payroll-summary", RPT_PAYROLL),
        FeatureRoutes.any("/api/v1/reports/insured-employees", RPT_INSURANCE),
        FeatureRoutes.any("/api/v1/reports/dependents", RPT_INSURANCE),
        FeatureRoutes.any("/api/v1/reports/**", RPT_OVERVIEW),
        FeatureRoutes.any("/api/v1/excel/**", DATA_EXCEL),
        FeatureRoutes.any("/api/v1/ai-pack/**", AI_PACK));

    @Override public String id() { return "HRM"; }

    /** Nhân sự là module gốc: công ty mới và công ty chưa chọn gì đều có. */
    @Override public boolean defaultEnabled() { return true; }

    @Override public int order() { return 100; }

    @Override public List<Feature> features() { return FEATURES; }

    @Override public List<FeatureRoutes.Route> routes() { return ROUTES; }

    /**
     * Mã quyền → tính năng sở hữu riêng mã đó (null = phần lõi / dùng chung nhiều tính năng). Quyền chung kiểu "tôi là nhân viên"
     * (ATTENDANCE_SELF, dùng cả cho phiếu lương và đổi ca) thuộc tính năng gốc của gói, không thuộc ATT_SELF.
     */
    @Override
    public String featureOfPermission(String code) {
        if (code.startsWith("EMPLOYEE_DOCUMENT_")) return HR_DOCUMENT;
        if (code.startsWith("SHIFT_REGISTRATION_")) return SHIFT_REGISTRATION;
        if (code.startsWith("WORK_LOCATION_")) return SHIFT_LOCATION;
        if (code.startsWith("WORKFLOW_")) return WORKFLOW;
        if (code.startsWith("KPI_")) return KPI;
        if (code.startsWith("PIECE_")) return PIECE;
        if (code.startsWith("TIME_BAND_")) return TIME_BAND;
        if (code.startsWith("TIMECLOCK_")) return TIMECLOCK;
        if (code.equals("SHIFT_SWAP_APPROVE")) return SHIFT_SWAP;
        if (code.equals("ATTENDANCE_REQUEST_APPROVE")) return ATT_REQUEST;
        if (code.startsWith("LEAVE_ACCRUAL_")) return LEAVE_ACCRUAL;
        if (code.equals("LEAVE_GRANT_MANUAL")) return LEAVE_BALANCE;
        String module = CompanyModules.moduleOf(code);
        return module == null ? null : baseOf(module);
    }

    /** Tự chấm công cần Ca làm cơ bản hoặc chấm khi không có ca → error.company.feature_requires_any|ATT_SELF|SHIFT_BASIC|ATT_NOSHIFT. */
    @Override
    public void validateEnabled(Set<String> on) {
        if (on.contains(ATT_SELF) && !on.contains(SHIFT_BASIC) && !on.contains(ATT_NOSHIFT)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "error.company.feature_requires_any|" + ATT_SELF + "|" + SHIFT_BASIC + "|" + ATT_NOSHIFT);
        }
    }

    /** Gói cũ tắt ⇒ mọi tính năng con tắt; phần lõi cũ giữ bật. */
    @Override
    public Set<String> disabledFromLegacyModules(Collection<String> enabledModules) {
        Set<String> disabledModules = new HashSet<>(CompanyModules.disabledFromEnabled(enabledModules));
        return FEATURES.stream().filter(x -> x.module() != null && disabledModules.contains(x.module()))
            .map(Feature::code).collect(Collectors.toSet());
    }

    /** Gói cũ đang bật = tính năng gốc của gói còn bật. */
    @Override
    public List<String> legacyModulesOf(Set<String> disabled) {
        return CompanyModules.ALL.stream().filter(m -> !disabled.contains(baseOf(m))).toList();
    }
}
