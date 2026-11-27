package com.bosskin.hrm;

import com.bosskin.core.CompanyFeatures;
import com.bosskin.core.CompanyFeatures.Feature;
import com.bosskin.core.CompanyModules;
import com.bosskin.core.FeatureModule;
import com.bosskin.core.FeatureRoutes;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.Collection;
import java.util.HashSet;
import java.util.Map;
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
        f(FACE_PUNCH, "ATTENDANCE", CompanyModules.ATTENDANCE, ATT_SELF),
        f(ATT_IP, "ATTENDANCE", CompanyModules.ATTENDANCE, ATT_SELF),
        f(ATT_NOTE_HANDLE, "ATTENDANCE", CompanyModules.ATTENDANCE, ATT_SHEET),
        f(SHIFT_BASIC, "SHIFT", CompanyModules.SHIFT),
        f(SHIFT_ADVANCED, "SHIFT", CompanyModules.SHIFT, SHIFT_BASIC),
        f(SHIFT_ROTATION, "SHIFT", CompanyModules.SHIFT, SHIFT_BASIC),
        f(SHIFT_SWAP, "SHIFT", CompanyModules.SHIFT, SHIFT_BASIC),
        f(SHIFT_REGISTRATION, "SHIFT", CompanyModules.SHIFT, SHIFT_BASIC),
        f(SHIFT_REMINDER, "SHIFT", CompanyModules.SHIFT, SHIFT_BASIC),
        f(WORK_LOCATION, "SHIFT", CompanyModules.SHIFT, SHIFT_BASIC),
        f(SHIFT_LOCATION, "SHIFT", CompanyModules.SHIFT, SHIFT_BASIC),
        f(CAL_WORKCAL, "SHIFT", null),
        f(CAL_HOLIDAY, "SHIFT", null),
        f(LEAVE_BASIC, "LEAVE", CompanyModules.LEAVE),
        f(LEAVE_BALANCE, "LEAVE", CompanyModules.LEAVE, LEAVE_BASIC),
        f(LEAVE_ACCRUAL, "LEAVE", CompanyModules.LEAVE, LEAVE_BALANCE),
        f(PAY_BASIC, "PAYROLL", CompanyModules.PAYROLL),
        f(PAY_BAND, "PAYROLL", CompanyModules.PAYROLL, PAY_BASIC),
        f(PAY_FORMULA, "PAYROLL", CompanyModules.PAYROLL, PAY_BASIC),
        f(PAY_TAX_INS, "PAYROLL", CompanyModules.PAYROLL, PAY_BASIC),
        f(PAY_DEPENDENT, "PAYROLL", CompanyModules.PAYROLL, PAY_TAX_INS),
        f(PAY_EMPLOYER_COST, "PAYROLL", CompanyModules.PAYROLL, PAY_TAX_INS),
        f(PIECE, "PAYROLL", null, PAY_FORMULA),
        f(HR_CONTRACT, "CONTRACT", CompanyModules.CONTRACT),
        f(HR_CONTRACT_ALERT, "CONTRACT", CompanyModules.CONTRACT, HR_CONTRACT),
        f(HR_DOCUMENT, "CONTRACT", CompanyModules.DOCUMENT),
        f(HR_DOCUMENT_ALERT, "CONTRACT", CompanyModules.DOCUMENT, HR_DOCUMENT),
        f(HR_ORGCHART, "ORG", null),
        f(HR_JOBHISTORY, "ORG", null),
        f(KPI, "ORG", null),
        f(WORKFLOW, "FLOW", null),
        f(CUSTOM_TABLE, "FLOW", null),
        f(HR_MANAGER_APPROVAL, "FLOW", null),
        f(RPT_OVERVIEW, "REPORT", CompanyModules.REPORT),
        f(RPT_PAYROLL, "REPORT", CompanyModules.REPORT, PAY_BASIC),
        f(RPT_INSURANCE, "REPORT", CompanyModules.REPORT, PAY_DEPENDENT),
        f(DATA_EXCEL, "REPORT", null),
        f(AI_PACK, "UTILITY", null, DATA_EXCEL),
        f(REMEMBER_LOGIN, "UTILITY", null),
        f(PDF_EXPORT, "UTILITY", null),
        f(FILE_STORAGE, "UTILITY", null));

    private static final List<FeatureRoutes.Route> ROUTES = List.of(
        // Tải PDF (phiếu lương, hợp đồng, bảng công): đứng ĐẦU bảng vì khớp theo thứ tự, mục cụ thể trước mục chung.
        // Quyền gốc (PAYROLL_VIEW, CONTRACT_VIEW, ATTENDANCE_*) vẫn do tính năng gốc quyết: tắt tính năng đó thì quyền bị bỏ.
        FeatureRoutes.any("/api/v1/payrolls/**/pdf", PDF_EXPORT),
        FeatureRoutes.any("/api/v1/payrolls/**/pdf-link", PDF_EXPORT),
        FeatureRoutes.any("/api/v1/payrolls/payslips-pdf", PDF_EXPORT),
        FeatureRoutes.any("/api/v1/payrolls/payslips-pdf-link", PDF_EXPORT),
        FeatureRoutes.any("/api/v1/contracts/**/pdf", PDF_EXPORT),
        FeatureRoutes.any("/api/v1/contracts/**/pdf-link", PDF_EXPORT),
        FeatureRoutes.any("/api/v1/attendances/**/timesheet-pdf", PDF_EXPORT),
        FeatureRoutes.any("/api/v1/attendances/**/timesheet-pdf-link", PDF_EXPORT),
        // Chấm công
        FeatureRoutes.any("/api/v1/attendances/my-ip", ATT_IP),
        FeatureRoutes.any("/api/v1/attendances/*/notes/*/handle", ATT_NOTE_HANDLE),
        FeatureRoutes.any("/api/v1/attendances/self/**", ATT_SELF),
        FeatureRoutes.any("/api/v1/attendance-requests/**", ATT_REQUEST),
        FeatureRoutes.any("/api/v1/timeclock/**", TIMECLOCK),
        FeatureRoutes.any("/api/v1/face/**", FACE_PUNCH),
        FeatureRoutes.any("/api/v1/attendance-periods/**", ATT_SHEET),
        FeatureRoutes.any("/api/v1/attendances/**", ATT_SHEET),
        FeatureRoutes.any("/api/v1/employees/*/locations/**", ATT_GEOFENCE),
        // Ca làm
        FeatureRoutes.any("/api/v1/shift-rotations/**", SHIFT_ROTATION),
        FeatureRoutes.any("/api/v1/shift-swaps/**", SHIFT_SWAP),
        FeatureRoutes.any("/api/v1/shift-registration-rounds/**", SHIFT_REGISTRATION),
        FeatureRoutes.any("/api/v1/shift-registrations/**", SHIFT_REGISTRATION),
        FeatureRoutes.any("/api/v1/work-locations/**", WORK_LOCATION),
        FeatureRoutes.any("/api/v1/reports/work-locations", SHIFT_LOCATION),
        FeatureRoutes.any("/api/v1/shifts/assignments/location", SHIFT_LOCATION),
        FeatureRoutes.any("/api/v1/shifts/assignments/*/location", SHIFT_LOCATION),
        FeatureRoutes.any("/api/v1/shifts/locations/direct", SHIFT_LOCATION),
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
        FeatureRoutes.any("/api/v1/salary-formulas/**", PAY_FORMULA),
        FeatureRoutes.any("/api/v1/formula-variables/**", PAY_FORMULA),
        FeatureRoutes.any("/api/v1/dependents/**", PAY_DEPENDENT),
        FeatureRoutes.any("/api/v1/payrolls/**", PAY_BASIC),
        FeatureRoutes.any("/api/v1/payroll/**", PAY_BASIC),
        // Khung giờ của bậc lương theo giờ: tính năng riêng, đứng TRƯỚC dòng chung của bậc lương (khớp theo thứ tự)
        FeatureRoutes.any("/api/v1/salary-grades/*/bands", PAY_BAND),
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
        FeatureRoutes.any("/api/v1/custom-tables/**", CUSTOM_TABLE),
        // Báo cáo & dữ liệu
        FeatureRoutes.any("/api/v1/reports/payroll-summary", RPT_PAYROLL),
        FeatureRoutes.any("/api/v1/reports/insured-employees", RPT_INSURANCE),
        FeatureRoutes.any("/api/v1/reports/dependents", RPT_INSURANCE),
        FeatureRoutes.any("/api/v1/reports/**", RPT_OVERVIEW),
        FeatureRoutes.any("/api/v1/ai-pack/**", AI_PACK),
        // Tài khoản & bảo mật
        FeatureRoutes.any("/api/v1/company/login-policy", REMEMBER_LOGIN),
        FeatureRoutes.any("/api/v1/profile/remember-login", REMEMBER_LOGIN),
        // Lưu trữ tệp: công ty xem dung lượng của mình
        FeatureRoutes.any("/api/v1/storage/**", FILE_STORAGE));

    @Override public String id() { return "HRM"; }

    /** Nhân sự là module gốc: công ty mới và công ty chưa chọn gì đều có. */
    @Override public boolean defaultEnabled() { return true; }

    @Override public int order() { return 100; }
    @Override public List<String> defaultOffFeatures() { return List.of(ATT_NOTE_HANDLE); }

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
        if (code.equals("WORK_LOCATION_ASSIGN")) return SHIFT_LOCATION;
        if (code.startsWith("WORK_LOCATION_")) return WORK_LOCATION;
        if (code.startsWith("WORKFLOW_")) return WORKFLOW;
        if (code.startsWith("KPI_")) return KPI;
        if (code.startsWith("PIECE_")) return PIECE;
        if (code.startsWith("CUSTOM_TABLE_")) return CUSTOM_TABLE;
        if (code.startsWith("TIMECLOCK_")) return TIMECLOCK;
        if (code.startsWith("FACE_")) return FACE_PUNCH;
        if (code.startsWith("STORAGE_")) return FILE_STORAGE;
        if (code.equals("SHIFT_SWAP_APPROVE")) return SHIFT_SWAP;
        if (code.equals("ATTENDANCE_REQUEST_APPROVE")) return ATT_REQUEST;
        if (code.equals("ATTENDANCE_NOTE_HANDLE")) return ATT_NOTE_HANDLE;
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

    /** Tham chiếu mã do sheet trước cùng file nhập tạo (trước đây gắn cứng ở UniversalExcelService của lõi). */
    @Override
    public Map<String, String[]> excelPendingRefs() {
        return Map.ofEntries(
            Map.entry("error.employee.not_found|", new String[]{"excel.sheet.employee.basic", "excel.col.employee.code"}),
            Map.entry("error.leaveGrant.leaveType_not_found|", new String[]{"excel.sheet.leave_type.list", "excel.col.leaveType.code"}),
            Map.entry("error.assignment.invalid_shift|", new String[]{"excel.sheet.shift.list", "excel.col.shift.code"}),
            Map.entry("error.work_location.not_found|", new String[]{"excel.sheet.work_location.list", "excel.col.workLocation.code"}),
            Map.entry("error.grade.not_found|", new String[]{"excel.sheet.salary_grade.list", "excel.col.grade.code"}),
            Map.entry("error.import.manager_not_found|", new String[]{"excel.sheet.employee.basic", "excel.col.employee.code"}),
            Map.entry("error.piece.product_missing|", new String[]{"excel.sheet.piece_product.list", "excel.col.pieceProduct.code"}),
            Map.entry("error.contract.import_employee_not_found|", new String[]{"excel.sheet.employee.basic", "excel.col.employee.code"}),
            Map.entry("error.contract.import_allowance_unknown|", new String[]{"excel.sheet.contract", "excel.col.contract.no"}),
            Map.entry("error.kpi.set_missing|", new String[]{"excel.sheet.kpi_set.list", "excel.col.kpiSet.code"}),
            Map.entry("~formula_variable_names", new String[]{"excel.sheet.formula_variable.list", "excel.col.variable.name"}));
    }

    /**
     * Loại dữ liệu Excel / gói AI của nhân sự: quyền xuất / nhập, tính năng, công tắc riêng của công ty. Trước đây nằm cứng ở
     * {@code ExcelModulePermissions} (hrm); khung Excel chung ở lõi chỉ gộp bảng của các module.
     */
    /** Mỗi bảng dữ liệu tuỳ biến là một loại Excel động {@code custom_table:<mã>} (bean {@code CustomTableExcelTypes}): xuất cần xem, nhập cần sửa dòng. */
    @Override
    public List<ExcelType> excelTypePrefixRules() {
        return List.of(new ExcelType("custom_table:", "CUSTOM_TABLE_VIEW", "CUSTOM_TABLE_EDIT", CompanyFeatures.CUSTOM_TABLE));
    }

    @Override
    public List<ExcelType> excelTypes() {
        return List.of(
            new ExcelType("employee", "EMPLOYEE_VIEW", "EMPLOYEE_CREATE", null),
            new ExcelType("department", "DEPARTMENT_VIEW", "DEPARTMENT_MANAGE", null),
            new ExcelType("position", "DEPARTMENT_VIEW", "POSITION_MANAGE", null),
            new ExcelType("shift", "SHIFT_VIEW", "SHIFT_MANAGE", CompanyFeatures.SHIFT_BASIC),
            new ExcelType("shift_assignment", "SHIFT_VIEW", "SHIFT_MANAGE", CompanyFeatures.SHIFT_BASIC),
            new ExcelType("shift_rotation", "SHIFT_VIEW", "SHIFT_MANAGE", CompanyFeatures.SHIFT_ROTATION),
            new ExcelType("dependent", "EMPLOYEE_VIEW", "EMPLOYEE_UPDATE", CompanyFeatures.PAY_DEPENDENT),
            new ExcelType("job_history", "EMPLOYEE_VIEW", "EMPLOYEE_UPDATE", CompanyFeatures.HR_JOBHISTORY),
            new ExcelType("labor_contract", "CONTRACT_VIEW", "CONTRACT_EDIT", CompanyFeatures.HR_CONTRACT),
            new ExcelType("contract_allowance", "CONTRACT_VIEW", "CONTRACT_EDIT", CompanyFeatures.HR_CONTRACT),
            new ExcelType("holiday", "CALENDAR_VIEW", "CALENDAR_MANAGE", CompanyFeatures.CAL_HOLIDAY),
            new ExcelType("piece_product", "PIECE_MANAGE", "PIECE_MANAGE", CompanyFeatures.PIECE, CompanyFeatures.PIECE),
            new ExcelType("piece_price", "PIECE_MANAGE", "PIECE_MANAGE", CompanyFeatures.PIECE, CompanyFeatures.PIECE),
            new ExcelType("piece_entry", "PIECE_VIEW", "PIECE_EDIT", CompanyFeatures.PIECE, CompanyFeatures.PIECE),
            new ExcelType("kpi_set", "KPI_MANAGE", "KPI_MANAGE", CompanyFeatures.KPI, CompanyFeatures.KPI),
            new ExcelType("kpi_assignment", "KPI_MANAGE", "KPI_MANAGE", CompanyFeatures.KPI, CompanyFeatures.KPI),
            new ExcelType("kpi_target", "KPI_MANAGE", "KPI_MANAGE", CompanyFeatures.KPI, CompanyFeatures.KPI),
            new ExcelType("workflow_template", "WORKFLOW_MANAGE", "WORKFLOW_MANAGE", CompanyFeatures.WORKFLOW, CompanyFeatures.WORKFLOW),
            new ExcelType("role", "ROLE_MANAGE", "ROLE_MANAGE", null),
            new ExcelType("user_role", "USER_MANAGE", "USER_MANAGE", null),
            new ExcelType("kpi_entry", "KPI_VIEW", "KPI_VIEW", CompanyFeatures.KPI, CompanyFeatures.KPI),
            new ExcelType("shift_registration_round", "SHIFT_REGISTRATION_MANAGE", "SHIFT_REGISTRATION_MANAGE", CompanyFeatures.SHIFT_REGISTRATION, CompanyFeatures.SHIFT_REGISTRATION),
            new ExcelType("timeclock_code", "EMPLOYEE_VIEW", "EMPLOYEE_UPDATE", CompanyFeatures.TIMECLOCK),
            new ExcelType("document_type", "EMPLOYEE_DOCUMENT_VIEW", "EMPLOYEE_DOCUMENT_EDIT", CompanyFeatures.HR_DOCUMENT),
            new ExcelType("leave_accrual_rule", "LEAVE_ACCRUAL_VIEW", "LEAVE_ACCRUAL_MANAGE", CompanyFeatures.LEAVE_ACCRUAL),
            new ExcelType("company_setting", "COMPANY_SETTING_MANAGE", "COMPANY_SETTING_MANAGE", null),
            new ExcelType("timeclock_device", "TIMECLOCK_VIEW", "TIMECLOCK_MANAGE", CompanyFeatures.TIMECLOCK),
            new ExcelType("work_calendar", "CALENDAR_VIEW", "CALENDAR_MANAGE", CompanyFeatures.CAL_WORKCAL),
            new ExcelType("work_location", "WORK_LOCATION_VIEW", "WORK_LOCATION_MANAGE", CompanyFeatures.WORK_LOCATION, CompanyFeatures.WORK_LOCATION),
            new ExcelType("attendance", "ATTENDANCE_VIEW", "ATTENDANCE_MANAGE", CompanyFeatures.ATT_SHEET),
            new ExcelType("leave_type", "LEAVE_TYPE_VIEW", "LEAVE_TYPE_MANAGE", CompanyFeatures.LEAVE_BASIC),
            new ExcelType("leave_grant", "LEAVE_VIEW", "LEAVE_GRANT_MANUAL", CompanyFeatures.LEAVE_BALANCE),
            new ExcelType("payroll", "PAYROLL_VIEW", null, CompanyFeatures.PAY_BASIC),
            new ExcelType("leave_request", "LEAVE_VIEW", null, CompanyFeatures.LEAVE_BASIC),
            new ExcelType("attendance_request", "ATTENDANCE_VIEW", null, CompanyFeatures.ATT_REQUEST),
            new ExcelType("timeclock_punch", "TIMECLOCK_VIEW", null, CompanyFeatures.TIMECLOCK),
            new ExcelType("salary_grade", "PAYROLL_VIEW", "PAYROLL_CREATE", CompanyFeatures.PAY_BASIC),
            new ExcelType("salary_grade_band", "PAYROLL_VIEW", "PAYROLL_CREATE", CompanyFeatures.PAY_BAND),
            new ExcelType("salary_formula", "PAYROLL_VIEW", "PAYROLL_CREATE", CompanyFeatures.PAY_FORMULA),
            new ExcelType("formula_variable", "PAYROLL_VIEW", "PAYROLL_CREATE", CompanyFeatures.PAY_FORMULA)
        );
    }

    /** Excel chung của lõi chỉ dùng được với nhân sự khi tính năng DATA_EXCEL bật (trước đây là dòng /api/v1/excel/** trong bảng đường dẫn). */
    @Override
    public String excelGateFeature() { return DATA_EXCEL; }

    /** ATTENDANCE_VIEW / LEAVE_VIEW là quyền tiên quyết của module, giới hạn phạm vi "chỉ mình tôi". */
    @Override
    public Set<String> defaultEmployeePermissions() {
        return Set.of("ATTENDANCE_VIEW", "ATTENDANCE_SELF", "LEAVE_VIEW", "LEAVE_REQUEST_CREATE", "SHIFT_REGISTRATION_SELF",
            "WORKFLOW_SUBMIT", "KPI_SELF", "PIECE_SELF", "CUSTOM_TABLE_SELF", "FACE_SELF");
    }

    @Override
    public Set<String> defaultSelfOnlyViewPermissions() { return Set.of("ATTENDANCE_VIEW", "LEAVE_VIEW"); }


    @Override
    public List<String> notificationCategories() {
        return List.of("REQUEST_RESULT", "PAYROLL", "SHIFT_CHANGED", "SHIFT_REGISTRATION",
            "TEAM_APPROVAL", "CONTRACT_EXPIRING", "DOCUMENT_EXPIRING", "PROFILE_EDIT", "WORKFLOW", "PIECE");
    }
}
