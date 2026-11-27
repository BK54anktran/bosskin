package com.bosskin.core;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Tính năng của công ty (V26): system admin bật / tắt từng tính năng, mịn hơn 7 gói của V24 ({@link CompanyModules}).
 * Lưu danh sách tính năng TẮT ở companies.disabled_features (NULL = bật hết). Phần nền (nhân viên, phòng ban, phân quyền,
 * cài đặt, tổng quan, nhật ký, bảo mật) luôn có và không nằm trong danh mục.
 *
 * <p>Chặn theo ba lớp: (1) {@link #filter} bỏ mã quyền gắn riêng với tính năng tắt; (2) {@link FeatureRoutes} + interceptor trả
 * 403 {@code error.company.feature_disabled} cho API của tính năng; (3) hành vi trong nghiệp vụ / job nền kiểm {@link #require}
 * hoặc {@code User.isFeatureDisabled}. FE nhận {@code features} lúc đăng nhập / làm mới token.
 *
 * <p>Tương thích V24: mỗi tính năng thuộc tối đa một gói cũ ({@link Feature#module()}); gói cũ coi là bật khi tính năng gốc
 * của nó bật ({@link #modulesOf}), để app điện thoại đã cài (chỉ đọc {@code modules}) tiếp tục chạy.
 */
public final class CompanyFeatures {

    /** @param group nhóm hiển thị; @param module gói V24 tương ứng (null = trước đây thuộc phần lõi); @param requires phải bật kèm. */
    public record Feature(String code, String group, String module, List<String> requires) {}

    /**
     * Mã các tính năng đã biết (chuỗi hằng). Danh mục + đường dẫn + quy tắc quyền của chúng nằm ở module khai báo
     * (hiện {@code HrmFeatureModule}); các hằng này còn ở lõi chỉ vì {@code Company} / {@code User} (entity lõi) vẫn có công tắc cũ của nhân sự.
     * Module mới tự khai báo hằng của mình, không thêm vào đây.
     */
    public static final String ATT_SHEET = "ATT_SHEET", ATT_SELF = "ATT_SELF", ATT_GEOFENCE = "ATT_GEOFENCE",
        ATT_DEVICE = "ATT_DEVICE", ATT_NOSHIFT = "ATT_NOSHIFT", ATT_REQUEST = "ATT_REQUEST", TIMECLOCK = "TIMECLOCK", FACE_PUNCH = "FACE_PUNCH", ATT_IP = "ATT_IP", ATT_NOTE_HANDLE = "ATT_NOTE_HANDLE",
        SHIFT_BASIC = "SHIFT_BASIC", SHIFT_ADVANCED = "SHIFT_ADVANCED", SHIFT_ROTATION = "SHIFT_ROTATION",
        SHIFT_SWAP = "SHIFT_SWAP", SHIFT_REGISTRATION = "SHIFT_REGISTRATION", SHIFT_REMINDER = "SHIFT_REMINDER",
        SHIFT_LOCATION = "SHIFT_LOCATION", WORK_LOCATION = "WORK_LOCATION", WORKFLOW = "WORKFLOW", KPI = "KPI", PIECE = "PIECE", CUSTOM_TABLE = "CUSTOM_TABLE", AI_PACK = "AI_PACK", REMEMBER_LOGIN = "REMEMBER_LOGIN", PDF_EXPORT = "PDF_EXPORT", FILE_STORAGE = "FILE_STORAGE",
        CAL_WORKCAL = "CAL_WORKCAL", CAL_HOLIDAY = "CAL_HOLIDAY",
        LEAVE_BASIC = "LEAVE_BASIC", LEAVE_BALANCE = "LEAVE_BALANCE", LEAVE_ACCRUAL = "LEAVE_ACCRUAL",
        PAY_BASIC = "PAY_BASIC", PAY_BAND = "PAY_BAND", PAY_FORMULA = "PAY_FORMULA", PAY_TAX_INS = "PAY_TAX_INS",
        PAY_DEPENDENT = "PAY_DEPENDENT", PAY_EMPLOYER_COST = "PAY_EMPLOYER_COST",
        HR_CONTRACT = "HR_CONTRACT", HR_CONTRACT_ALERT = "HR_CONTRACT_ALERT", HR_DOCUMENT = "HR_DOCUMENT",
        HR_DOCUMENT_ALERT = "HR_DOCUMENT_ALERT", HR_ORGCHART = "HR_ORGCHART", HR_JOBHISTORY = "HR_JOBHISTORY",
        HR_MANAGER_APPROVAL = "HR_MANAGER_APPROVAL",
        RPT_OVERVIEW = "RPT_OVERVIEW", RPT_PAYROLL = "RPT_PAYROLL", RPT_INSURANCE = "RPT_INSURANCE", DATA_EXCEL = "DATA_EXCEL";

    /**
     * Danh mục gộp từ mọi {@link FeatureModule} (thứ tự module rồi thứ tự trong module = thứ tự hiển thị). Lõi không tự khai báo tính năng nào.
     * Tính năng đầu tiên của mỗi gói cũ (V24) là tính năng gốc của gói đó.
     */
    public static final List<Feature> CATALOG = FeatureModules.all().stream()
        .flatMap(m -> m.features().stream()).toList();

    /** Tính năng tắt sẵn cho công ty mới (gộp từ mọi module). */
    public static final List<String> DEFAULT_OFF = FeatureModules.all().stream()
        .flatMap(m -> m.defaultOffFeatures().stream()).toList();

    public static final List<String> ALL = CATALOG.stream().map(Feature::code).toList();

    private static final Map<String, Feature> BY_CODE = CATALOG.stream()
        .collect(Collectors.toUnmodifiableMap(Feature::code, x -> x));

    private CompanyFeatures() {}

    // ===== Công tắc cấp module (V74) =====

    /** Thông tin một module cho màn system admin. */
    public record ModuleInfo(String id, boolean defaultEnabled, List<String> features) {}

    /** Mọi module tìm thấy, theo thứ tự gộp. */
    public static List<ModuleInfo> modules() { return modulesOf(FeatureModules.all()); }

    static List<ModuleInfo> modulesOf(List<FeatureModule> modules) {
        return modules.stream().map(m -> new ModuleInfo(m.id(), m.defaultEnabled(),
            m.features().stream().map(Feature::code).toList())).toList();
    }

    /** Chuỗi lưu DB → tập module BẬT. NULL / rỗng = các module bật mặc định; mã lạ bị bỏ. */
    public static Set<String> enabledModuleIds(String stored) { return enabledModuleIds(stored, modules()); }

    static Set<String> enabledModuleIds(String stored, List<ModuleInfo> modules) {
        if (stored == null || stored.isBlank()) {
            return modules.stream().filter(ModuleInfo::defaultEnabled).map(ModuleInfo::id)
                .collect(Collectors.toUnmodifiableSet());
        }
        Set<String> known = modules.stream().map(ModuleInfo::id).collect(Collectors.toSet());
        return Arrays.stream(stored.split(",")).map(String::trim).filter(known::contains)
            .collect(Collectors.toUnmodifiableSet());
    }

    /** Danh sách module BẬT gửi lên → chuỗi lưu DB (theo thứ tự module). Mã lạ → 400 error.company.module_invalid|mã. */
    public static String formatModules(Collection<String> enabled) { return formatModules(enabled, modules()); }

    static String formatModules(Collection<String> enabled, List<ModuleInfo> modules) {
        Set<String> known = modules.stream().map(ModuleInfo::id).collect(Collectors.toSet());
        Set<String> on = new HashSet<>();
        for (String m : enabled) {
            String k = m == null ? "" : m.trim().toUpperCase();
            if (!known.contains(k)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.company.module_invalid|" + m);
            }
            on.add(k);
        }
        String s = modules.stream().map(ModuleInfo::id).filter(on::contains).collect(Collectors.joining(","));
        return s.isEmpty() ? "-" : s;   // "-" = chủ ý không bật module nào (khác NULL = mặc định)
    }

    /** Mọi tính năng của các module KHÔNG nằm trong tập bật (coi như tắt hết). */
    public static Set<String> featuresOfDisabledModules(Set<String> enabledModules) {
        return featuresOfDisabledModules(enabledModules, modules());
    }

    static Set<String> featuresOfDisabledModules(Set<String> enabledModules, List<ModuleInfo> modules) {
        return modules.stream().filter(m -> !enabledModules.contains(m.id()))
            .flatMap(m -> m.features().stream()).collect(Collectors.toUnmodifiableSet());
    }

    public static boolean exists(String code) { return code != null && BY_CODE.containsKey(code); }

    /** Tính năng gốc của gói cũ (ATTENDANCE → ATT_SHEET…); null nếu không phải gói cũ. */
    public static String baseOf(String module) {
        for (Feature x : CATALOG) if (Objects.equals(x.module(), module)) return x.code();
        return null;
    }

    /**
     * Mã quyền → tính năng sở hữu riêng mã đó (null = phần lõi / dùng chung nhiều tính năng). Quyền chung kiểu "tôi là nhân viên"
     * (ATTENDANCE_SELF, dùng cả cho phiếu lương và đổi ca) thuộc tính năng gốc của gói, không thuộc ATT_SELF.
     */
    public static String featureOfPermission(String code) {
        if (code == null) return null;
        for (FeatureModule m : FeatureModules.all()) {
            String feature = m.featureOfPermission(code);
            if (feature != null) return feature;
        }
        return null;
    }

    /** Bộ chuỗi (ResourceBundle) của mọi module, theo thứ tự module — {@code AppText} nạp sau bộ chung {@code messages}. */
    public static List<String> messageBundles() {
        return FeatureModules.all().stream().flatMap(m -> m.messageBundles().stream()).distinct().toList();
    }

    /** Tham chiếu mã "do sheet trước cùng file tạo" gộp từ mọi module (xem {@link FeatureModule#excelPendingRefs()}). */
    public static java.util.Map<String, String[]> excelPendingRefs() {
        java.util.Map<String, String[]> out = new java.util.LinkedHashMap<>();
        for (FeatureModule m : FeatureModules.all()) out.putAll(m.excelPendingRefs());
        return out;
    }

    /** Bộ chuỗi Excel của mọi module — nạp sau bộ chung {@code excel}. */
    public static List<String> excelBundles() {
        return FeatureModules.all().stream().flatMap(m -> m.excelBundles().stream()).distinct().toList();
    }

    /** Loại dữ liệu Excel của mọi module (cùng mã trùng nhau → ném lỗi lúc nạp để khỏi im lặng sai). */
    public static java.util.Map<String, FeatureModule.ExcelType> excelTypes() {
        return ExcelTypesHolder.ALL;
    }

    /** Tính năng cổng Excel của module sở hữu loại dữ liệu này (null = module không có cổng, hoặc loại chưa khai báo). */
    public static String excelGateOf(String type) {
        String g = ExcelTypesHolder.GATES.get(type);
        if (g != null || type == null) return g;
        for (java.util.Map.Entry<String, String> e : ExcelTypesHolder.PREFIX_GATES.entrySet()) {
            if (type.startsWith(e.getKey())) return e.getValue();
        }
        return null;
    }

    /** Quy tắc của một loại Excel: khai báo đúng mã, hoặc loại động khớp tiền tố ({@link FeatureModule#excelTypePrefixRules()}). */
    public static FeatureModule.ExcelType excelRuleOf(String type) {
        if (type == null) return null;
        FeatureModule.ExcelType t = ExcelTypesHolder.ALL.get(type);
        if (t != null) return t;
        for (FeatureModule.ExcelType p : ExcelTypesHolder.PREFIXES) {
            if (type.startsWith(p.type())) return p;
        }
        return null;
    }

    private static final class ExcelTypesHolder {
        static final java.util.Map<String, FeatureModule.ExcelType> ALL;
        /** Loại dữ liệu → tính năng cổng của module sở hữu (chỉ các loại có cổng). */
        static final java.util.Map<String, String> GATES;
        /** Mã các module có ít nhất một loại dữ liệu Excel. */
        static final Set<String> OWNERS;
        /** Quy tắc cho loại động theo tiền tố mã, và cổng Excel của module khai báo chúng. */
        static final List<FeatureModule.ExcelType> PREFIXES;
        static final java.util.Map<String, String> PREFIX_GATES;

        static {
            List<FeatureModule.ExcelType> prefixes = new java.util.ArrayList<>();
            java.util.Map<String, String> prefixGates = new java.util.HashMap<>();
            java.util.Map<String, FeatureModule.ExcelType> all = new java.util.LinkedHashMap<>();
            java.util.Map<String, String> gates = new java.util.HashMap<>();
            Set<String> owners = new HashSet<>();
            for (FeatureModule m : FeatureModules.all()) {
                String gate = m.excelGateFeature();
                for (FeatureModule.ExcelType t : m.excelTypes()) {
                    if (all.putIfAbsent(t.type(), t) != null)
                        throw new IllegalStateException("Loại dữ liệu Excel trùng giữa các module: " + t.type());
                    owners.add(m.id());
                    if (gate != null) gates.put(t.type(), gate);
                }
            }
            for (FeatureModule m : FeatureModules.all()) {
                for (FeatureModule.ExcelType t : m.excelTypePrefixRules()) {
                    prefixes.add(t);
                    owners.add(m.id());
                    if (m.excelGateFeature() != null) prefixGates.put(t.type(), m.excelGateFeature());
                }
            }
            PREFIXES = java.util.Collections.unmodifiableList(prefixes);
            PREFIX_GATES = java.util.Collections.unmodifiableMap(prefixGates);
            ALL = java.util.Collections.unmodifiableMap(all);
            GATES = java.util.Collections.unmodifiableMap(gates);
            OWNERS = java.util.Collections.unmodifiableSet(owners);
        }
    }

    /** Đường dẫn của khung Excel chung ở lõi (không thuộc riêng tính năng của module nào). */
    public static final String EXCEL_PATH = "/api/v1/excel/**";

    /**
     * Công ty có dùng được khung Excel chung không: ít nhất một module ĐANG BẬT có loại dữ liệu Excel và cổng riêng của module
     * ({@link FeatureModule#excelGateFeature()}) còn bật hoặc không có.
     */
    public static boolean excelAccessible(Set<String> enabledModules, java.util.function.Predicate<String> featureDisabled) {
        return excelAccessible(FeatureModules.all(), m -> ExcelTypesHolder.OWNERS.contains(m.id()), enabledModules, featureDisabled);
    }

    static boolean excelAccessible(List<FeatureModule> modules, Set<String> enabledModules, java.util.function.Predicate<String> featureDisabled) {
        return excelAccessible(modules, m -> !m.excelTypes().isEmpty(), enabledModules, featureDisabled);
    }

    private static boolean excelAccessible(List<FeatureModule> modules, java.util.function.Predicate<FeatureModule> hasTypes,
                                           Set<String> enabledModules, java.util.function.Predicate<String> featureDisabled) {
        for (FeatureModule m : modules) {
            if (!enabledModules.contains(m.id()) || !hasTypes.test(m)) continue;
            String gate = m.excelGateFeature();
            if (gate == null || !featureDisabled.test(gate)) return true;
        }
        return false;
    }

    /** Quyền cấp sẵn cho vai trò mặc định "Nhân viên" (gộp mọi module). */
    public static Set<String> defaultEmployeePermissions() {
        return FeatureModules.all().stream().flatMap(m -> m.defaultEmployeePermissions().stream()).collect(Collectors.toUnmodifiableSet());
    }

    /** Quyền {@code *_VIEW} của vai trò mặc định chỉ có phạm vi "chỉ mình tôi". */
    public static Set<String> defaultSelfOnlyViewPermissions() {
        return FeatureModules.all().stream().flatMap(m -> m.defaultSelfOnlyViewPermissions().stream()).collect(Collectors.toUnmodifiableSet());
    }

    /**
     * Bỏ quyền phụ thuộc mà quyền cha ({@code permissions.required_rule}) không có trong tập, lặp tới khi ổn định (cha của cha cũng tính).
     * {@code requiredRules}: mã quyền → mã quyền cha (null = không phụ thuộc).
     */
    public static Set<String> dropUnmetDependencies(Set<String> codes, java.util.Map<String, String> requiredRules) {
        Set<String> result = new java.util.HashSet<>(codes);
        boolean changed = true;
        while (changed) {
            changed = result.removeIf(c -> {
                String parent = requiredRules.get(c);
                return parent != null && !result.contains(parent);
            });
        }
        return result;
    }

    /** Mã loại thông báo có công tắc (gộp mọi module, giữ thứ tự, bỏ trùng). */
    public static List<String> notificationCategories() {
        return FeatureModules.all().stream().flatMap(m -> m.notificationCategories().stream()).distinct().toList();
    }

    private static final org.springframework.util.AntPathMatcher PATHS = new org.springframework.util.AntPathMatcher();

    /** Module sở hữu đường dẫn API này (theo {@link FeatureModule#apiPrefixes()}); null = phần nền hoặc chưa module nào nhận. */
    public static String moduleOfPath(String path) {
        if (path == null) return null;
        for (FeatureModule m : FeatureModules.all())
            for (String pattern : m.apiPrefixes()) if (PATHS.match(pattern, path)) return m.id();
        return null;
    }

    /** Module sở hữu mã quyền này (theo {@link FeatureModule#permissionPrefixes()}); null = phần nền / chưa module nào nhận. */
    public static String moduleOfPermission(String code) {
        if (code == null) return null;
        for (FeatureModule m : FeatureModules.all())
            for (String prefix : m.permissionPrefixes()) if (code.startsWith(prefix)) return m.id();
        return null;
    }

    /** Bỏ quyền thuộc module công ty chưa bật (mặc định từ chối, không cần tính năng nào khai báo). */
    public static Set<String> filterByModules(Set<String> permissionCodes, Set<String> enabledModules) {
        return permissionCodes.stream()
            .filter(code -> { String m = moduleOfPermission(code); return m == null || enabledModules.contains(m); })
            .collect(Collectors.toSet());
    }

    /** Kiểm lúc khởi động / test: tiền tố đường dẫn và mã quyền không được giao nhau giữa các module; ném IllegalStateException nếu trùng. */
    public static void checkModulePrefixes() {
        java.util.Map<String, String> seen = new java.util.HashMap<>();
        for (FeatureModule m : FeatureModules.all()) {
            for (String p : m.apiPrefixes()) claim(seen, "api:" + p, m.id());
            for (String p : m.permissionPrefixes()) claim(seen, "perm:" + p, m.id());
        }
        for (String a : seen.keySet())
            for (String b : seen.keySet())
                if (!a.equals(b) && a.substring(0, a.indexOf(':')).equals(b.substring(0, b.indexOf(':')))
                        && !seen.get(a).equals(seen.get(b)) && overlaps(a, b))
                    throw new IllegalStateException("Tiền tố của hai module giao nhau: " + a + " (" + seen.get(a) + ") ~ " + b + " (" + seen.get(b) + ")");
    }

    /** Kiểm lúc khởi động: tiền tố đường dẫn / quyền không giao nhau, mã loại Excel không trùng giữa các module (lỗi sớm, không đợi request đầu). */
    public static void checkModuleRegistry() {
        checkModulePrefixes();
        excelTypes();
    }

    private static void claim(java.util.Map<String, String> seen, String key, String module) {
        String prev = seen.putIfAbsent(key, module);
        if (prev != null && !prev.equals(module)) throw new IllegalStateException("Tiền tố trùng giữa hai module: " + key);
    }

    private static boolean overlaps(String a, String b) {
        String x = a.substring(a.indexOf(':') + 1).replace("**", ""), y = b.substring(b.indexOf(':') + 1).replace("**", "");
        return x.startsWith(y) || y.startsWith(x);
    }

    /** Chuỗi lưu DB → tập tính năng đang tắt (mã lạ bị bỏ). */
    public static Set<String> parse(String stored) {
        if (stored == null || stored.isBlank()) return Set.of();
        return Arrays.stream(stored.split(",")).map(String::trim).filter(BY_CODE::containsKey)
            .collect(Collectors.toUnmodifiableSet());
    }

    /** Tập tính năng tắt → chuỗi lưu DB theo thứ tự danh mục (rỗng → NULL = bật hết). */
    public static String format(Collection<String> disabled) {
        String s = ALL.stream().filter(disabled::contains).collect(Collectors.joining(","));
        return s.isEmpty() ? null : s;
    }

    /**
     * Đóng tập tính năng tắt theo quan hệ "cần": tính năng nào có tính năng cần đang tắt thì coi như tắt (lặp tới khi hết thay đổi).
     * Việc kiểm khi ghi ({@link #disabledFromEnabled}) chỉ chặn dữ liệu mới; hàm này giữ đúng cả với dữ liệu cũ / mã thêm sau.
     */
    public static Set<String> closeOverRequires(Set<String> disabled) {
        Set<String> out = new HashSet<>(disabled);
        boolean changed = true;
        while (changed) {
            changed = false;
            for (Feature x : CATALOG) {
                if (out.contains(x.code())) continue;
                for (String need : x.requires()) {
                    if (out.contains(need)) { out.add(x.code()); changed = true; break; }
                }
            }
        }
        return out;
    }

    /** Bỏ các quyền thuộc tính năng đang tắt. */
    public static Set<String> filter(Set<String> permissionCodes, Set<String> disabled) {
        if (disabled.isEmpty()) return permissionCodes;
        return permissionCodes.stream()
            .filter(code -> { String x = featureOfPermission(code); return x == null || !disabled.contains(x); })
            .collect(Collectors.toSet());
    }

    /**
     * Danh sách tính năng BẬT gửi lên → tập tính năng TẮT. Mã lạ → error.company.feature_invalid|mã; bật tính năng mà tắt
     * tính năng nó cần → error.company.feature_requires|tính năng|cần; tự chấm công cần Ca làm cơ bản hoặc chấm khi không có ca
     * → error.company.feature_requires_any|ATT_SELF|SHIFT_BASIC|ATT_NOSHIFT.
     */
    public static Set<String> disabledFromEnabled(Collection<String> enabled) {
        Set<String> on = new HashSet<>();
        for (String code : enabled) {
            String k = code == null ? "" : code.trim().toUpperCase();
            if (!BY_CODE.containsKey(k)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.company.feature_invalid|" + code);
            }
            on.add(k);
        }
        for (Feature x : CATALOG) {
            if (!on.contains(x.code())) continue;
            for (String need : x.requires()) {
                if (!on.contains(need)) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "error.company.feature_requires|" + x.code() + "|" + need);
                }
            }
        }
        for (FeatureModule m : FeatureModules.all()) m.validateEnabled(on);
        return ALL.stream().filter(c -> !on.contains(c)).collect(Collectors.toSet());
    }

    /** Tương thích gói cũ (V24): danh sách gói BẬT gửi lên → tập tính năng TẮT (do các module tự tính). */
    public static Set<String> disabledFromModules(Collection<String> enabledModules) {
        Set<String> out = new HashSet<>();
        for (FeatureModule m : FeatureModules.all()) out.addAll(m.disabledFromLegacyModules(enabledModules));
        return out;
    }

    public static List<String> enabledOf(Set<String> disabled) {
        return ALL.stream().filter(c -> !disabled.contains(c)).toList();
    }

    /** Gói cũ đang bật (cho app đã cài chỉ đọc {@code modules}), gộp từ các module. */
    public static List<String> modulesOf(Set<String> disabled) {
        List<String> out = new ArrayList<>();
        for (FeatureModule m : FeatureModules.all()) out.addAll(m.legacyModulesOf(disabled));
        return out;
    }

    public static void require(com.bosskin.entity.company.Company company, String feature) {
        if (company != null && company.disabledFeatureSet().contains(feature)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.company.feature_disabled");
        }
    }

    public static void require(com.bosskin.entity.account.User user, String feature) {
        if (user != null && user.isFeatureDisabled(feature)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.company.feature_disabled");
        }
    }
}
