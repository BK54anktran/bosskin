package com.bosskin.service;

import com.bosskin.core.CompanyFeatures;
import com.bosskin.entity.User;

import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Universal Excel (S8): ngoài quyền chung EXCEL_EXPORT / EXCEL_IMPORT, mỗi module
 * cần đúng quyền của module đó. Trước đây ai có EXCEL_EXPORT là xuất được cả bảng lương.
 *
 * Module chưa khai báo ở đây coi như không ai được xuất/nhập (đóng mặc định).
 */
public final class ExcelModulePermissions {

    private record Rule(String exportPerm, String importPerm) {}

    private static final Map<String, Rule> RULES = Map.ofEntries(
        Map.entry("employee",         new Rule("EMPLOYEE_VIEW",   "EMPLOYEE_CREATE")),
        Map.entry("department",       new Rule("DEPARTMENT_VIEW", "DEPARTMENT_MANAGE")),
        Map.entry("position",         new Rule("DEPARTMENT_VIEW", "POSITION_MANAGE")),
        Map.entry("shift",            new Rule("SHIFT_VIEW",      "SHIFT_MANAGE")),
        Map.entry("shift_assignment", new Rule("SHIFT_VIEW",      "SHIFT_MANAGE")),
        Map.entry("shift_rotation",   new Rule("SHIFT_VIEW",      "SHIFT_MANAGE")),
        Map.entry("dependent", new Rule("EMPLOYEE_VIEW", "EMPLOYEE_UPDATE")),
        Map.entry("job_history", new Rule("EMPLOYEE_VIEW", "EMPLOYEE_UPDATE")),
        Map.entry("labor_contract", new Rule("CONTRACT_VIEW", "CONTRACT_EDIT")),
        Map.entry("contract_allowance", new Rule("CONTRACT_VIEW", "CONTRACT_EDIT")),
        Map.entry("holiday", new Rule("CALENDAR_VIEW", "CALENDAR_MANAGE")),
        Map.entry("piece_product", new Rule("PIECE_MANAGE", "PIECE_MANAGE")),
        Map.entry("piece_price", new Rule("PIECE_MANAGE", "PIECE_MANAGE")),
        Map.entry("piece_entry", new Rule("PIECE_VIEW", "PIECE_EDIT")),
        Map.entry("kpi_set", new Rule("KPI_MANAGE", "KPI_MANAGE")),
        Map.entry("kpi_assignment", new Rule("KPI_MANAGE", "KPI_MANAGE")),
        Map.entry("kpi_target", new Rule("KPI_MANAGE", "KPI_MANAGE")),
        Map.entry("workflow_template", new Rule("WORKFLOW_MANAGE", "WORKFLOW_MANAGE")),
        Map.entry("role", new Rule("ROLE_MANAGE", "ROLE_MANAGE")),
        Map.entry("user_role", new Rule("USER_MANAGE", "USER_MANAGE")),
        Map.entry("kpi_entry", new Rule("KPI_VIEW", "KPI_VIEW")),
        Map.entry("shift_registration_round", new Rule("SHIFT_REGISTRATION_MANAGE", "SHIFT_REGISTRATION_MANAGE")),
        Map.entry("timeclock_code", new Rule("EMPLOYEE_VIEW", "EMPLOYEE_UPDATE")),
        Map.entry("document_type",    new Rule("EMPLOYEE_DOCUMENT_VIEW", "EMPLOYEE_DOCUMENT_EDIT")),
        Map.entry("leave_accrual_rule", new Rule("LEAVE_ACCRUAL_VIEW", "LEAVE_ACCRUAL_MANAGE")),
        Map.entry("company_setting",  new Rule("COMPANY_SETTING_MANAGE", "COMPANY_SETTING_MANAGE")),
        Map.entry("timeclock_device", new Rule("TIMECLOCK_VIEW", "TIMECLOCK_MANAGE")),
        Map.entry("work_calendar",    new Rule("CALENDAR_VIEW", "CALENDAR_MANAGE")),
        Map.entry("salary_grade_band_rate", new Rule("TIME_BAND_MANAGE", "TIME_BAND_MANAGE")),
        Map.entry("time_band",        new Rule("TIME_BAND_MANAGE", "TIME_BAND_MANAGE")),
        Map.entry("work_location",    new Rule("WORK_LOCATION_VIEW", "WORK_LOCATION_MANAGE")),
        Map.entry("attendance",       new Rule("ATTENDANCE_VIEW", "ATTENDANCE_MANAGE")),
        Map.entry("leave_type",       new Rule("LEAVE_TYPE_VIEW", "LEAVE_TYPE_MANAGE")),
        Map.entry("leave_grant",      new Rule("LEAVE_VIEW",      "LEAVE_GRANT_MANUAL")),
        Map.entry("payroll",          new Rule("PAYROLL_VIEW",    null)),
        Map.entry("salary_grade",     new Rule("PAYROLL_VIEW",    "PAYROLL_CREATE")),
        Map.entry("salary_formula",   new Rule("PAYROLL_VIEW",    "PAYROLL_CREATE")),
        Map.entry("formula_variable", new Rule("PAYROLL_VIEW",    "PAYROLL_CREATE"))
    );

    private ExcelModulePermissions() {}

    /** Mã quyền xem của loại dữ liệu khi xuất (null nếu loại không xuất được). */
    public static String exportPermission(String type) {
        Rule r = RULES.get(type);
        return r == null ? null : r.exportPerm();
    }

    public static boolean canExport(User user, String type) {
        Rule r = RULES.get(type);
        return r != null && r.exportPerm() != null && user.hasPermission(r.exportPerm()) && enabled(user, type);
    }

    public static boolean canImport(User user, String type) {
        Rule r = RULES.get(type);
        return r != null && r.importPerm() != null && user.hasPermission(r.importPerm()) && enabled(user, type);
    }

    /** Tính năng của công ty (core/CompanyFeatures) mà loại dữ liệu thuộc về; null = chức năng lõi, luôn có. */
    public static String featureOf(String type) {
        return switch (type) {
            case "work_location" -> CompanyFeatures.SHIFT_LOCATION;
            case "shift", "shift_assignment" -> CompanyFeatures.SHIFT_BASIC;
            case "shift_rotation" -> CompanyFeatures.SHIFT_ROTATION;
            case "dependent" -> CompanyFeatures.PAY_DEPENDENT;
            case "job_history" -> CompanyFeatures.HR_JOBHISTORY;
            case "labor_contract", "contract_allowance" -> CompanyFeatures.HR_CONTRACT;
            case "holiday" -> CompanyFeatures.CAL_HOLIDAY;
            case "piece_product", "piece_price", "piece_entry" -> CompanyFeatures.PIECE;
            case "kpi_set", "kpi_assignment", "kpi_target", "kpi_entry" -> CompanyFeatures.KPI;
            case "workflow_template" -> CompanyFeatures.WORKFLOW;
            case "shift_registration_round" -> CompanyFeatures.SHIFT_REGISTRATION;
            case "document_type" -> CompanyFeatures.HR_DOCUMENT;
            case "time_band", "salary_grade_band_rate" -> CompanyFeatures.TIME_BAND;
            case "work_calendar" -> CompanyFeatures.CAL_WORKCAL;
            case "timeclock_device", "timeclock_code" -> CompanyFeatures.TIMECLOCK;
            case "leave_accrual_rule" -> CompanyFeatures.LEAVE_ACCRUAL;
            case "leave_type" -> CompanyFeatures.LEAVE_BASIC;
            case "salary_grade" -> CompanyFeatures.PAY_BASIC;   // khớp FeatureRoutes: /api/v1/salary-grades/** thuộc PAY_BASIC
            case "formula_variable", "salary_formula" -> CompanyFeatures.PAY_FORMULA;
            case "attendance" -> CompanyFeatures.ATT_SHEET;
            case "payroll" -> CompanyFeatures.PAY_BASIC;
            case "leave_grant" -> CompanyFeatures.LEAVE_BALANCE;
            default -> null;
        };
    }

    /**
     * Loại dữ liệu đang dùng được ở công ty của người này: tính năng (system admin bật) còn bật VÀ, với tính năng có công tắc riêng
     * của công ty (KPI, sản phẩm, quy trình, khung giờ, địa điểm, đăng ký lịch), công tắc đó cũng bật. Tắt thì không hiện, không xuất, không nhập.
     */
    public static boolean enabled(User user, String type) {
        String f = featureOf(type);
        if (f != null && user.isFeatureDisabled(f)) return false;
        return switch (type) {
            case "kpi_set", "kpi_assignment", "kpi_target", "kpi_entry" -> !user.isSwitchOff(CompanyFeatures.KPI);
            case "piece_product", "piece_price", "piece_entry" -> !user.isSwitchOff(CompanyFeatures.PIECE);
            case "workflow_template" -> !user.isSwitchOff(CompanyFeatures.WORKFLOW);
            case "time_band", "salary_grade_band_rate" -> !user.isSwitchOff(CompanyFeatures.TIME_BAND);
            case "work_location" -> !user.isSwitchOff(CompanyFeatures.SHIFT_LOCATION);
            case "shift_registration_round" -> !user.isSwitchOff(CompanyFeatures.SHIFT_REGISTRATION);
            default -> true;
        };
    }

    public static Set<String> exportableTypes(User user) {
        return RULES.keySet().stream().filter(t -> canExport(user, t)).collect(Collectors.toSet());
    }

    public static Set<String> importableTypes(User user) {
        return RULES.keySet().stream().filter(t -> canImport(user, t)).collect(Collectors.toSet());
    }
}
