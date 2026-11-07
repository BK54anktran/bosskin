package com.bosskin.aipack;

import com.bosskin.entity.User;
import com.bosskin.util.ExcelEntityDescriptor;
import com.bosskin.util.ExcelI18n;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Danh sách phần của gói: mỗi descriptor Excel thuộc {@link #PACK_TYPES} tự thành một phần ({@link DescriptorSection}) cộng các
 * phần riêng (bean {@link AiPackSection}). Thêm loại Excel vào {@code PACK_TYPES} (hoặc một bean mới) là gói tự có.
 */
@Component
public class AiPackRegistry {

    /** Loại Excel đưa vào gói → thứ tự (theo thứ tự nhập Excel: phòng ban → chức vụ → bậc lương → ca → … → nhân viên). */
    static final Map<String, Integer> PACK_TYPES = Map.ofEntries(
        Map.entry("department", 10), Map.entry("position", 20), Map.entry("salary_grade", 30), Map.entry("work_location", 35),
        Map.entry("shift", 40), Map.entry("shift_rotation", 45), Map.entry("document_type", 25), Map.entry("time_band", 48), Map.entry("salary_grade_band_rate", 49), Map.entry("work_calendar", 38), Map.entry("timeclock_device", 95), Map.entry("company_setting", 5), Map.entry("leave_accrual_rule", 52), Map.entry("leave_type", 50), Map.entry("formula_variable", 60), Map.entry("salary_formula", 70),
        Map.entry("employee", 80), Map.entry("timeclock_code", 83), Map.entry("shift_registration_round", 160), Map.entry("kpi_entry", 143), Map.entry("workflow_template", 150), Map.entry("kpi_target", 142), Map.entry("kpi_assignment", 141), Map.entry("kpi_set", 140), Map.entry("piece_entry", 132), Map.entry("piece_price", 131), Map.entry("piece_product", 130), Map.entry("holiday", 37), Map.entry("contract_allowance", 88), Map.entry("labor_contract", 87), Map.entry("job_history", 86), Map.entry("dependent", 85), Map.entry("leave_grant", 90), Map.entry("shift_assignment", 100),
        Map.entry("attendance", 110), Map.entry("payroll", 120));

    /** Loại có dữ liệu cá nhân / theo người: chỉ đưa dữ liệu thật vào gói khi người dùng tích "kèm dữ liệu cá nhân". */
    static final Set<String> PERSONAL_TYPES = Set.of("employee", "timeclock_code", "kpi_entry", "kpi_target", "kpi_assignment", "piece_entry", "contract_allowance", "labor_contract", "job_history", "dependent", "leave_grant", "shift_assignment", "attendance", "payroll");

    /**
     * Cột chứa cấu hình JSON lồng nhau (khoá cột). Trong gói AI hiện là đối tượng JSON (dễ đọc / dễ viết), trong Excel là chuỗi JSON:
     * AI gửi đối tượng hay chuỗi đều được nhận ({@link AiPackImportService}).
     */
    static final Set<String> JSON_COLUMNS = Set.of("tcDevice.mapping", "tcDevice.pull", "tcDevice.driverConfig");

    private final List<AiPackSection> all;
    private final Map<String, DescriptorSection> descriptorSections;
    private final Map<String, ExcelEntityDescriptor<?>> descriptors;

    public AiPackRegistry(List<ExcelEntityDescriptor<?>> descriptors, List<AiPackSection> custom, ExcelI18n i18n,
                          com.bosskin.service.UniversalExcelService excel) {
        this.descriptors = descriptors.stream().collect(Collectors.toMap(ExcelEntityDescriptor::type, d -> d, (a, b) -> a));
        List<AiPackSection> list = new ArrayList<>(custom);
        Map<String, DescriptorSection> byType = new java.util.LinkedHashMap<>();
        for (ExcelEntityDescriptor<?> d : descriptors) {
            Integer order = PACK_TYPES.get(d.type());
            if (order == null) continue;
            DescriptorSection s = new DescriptorSection(d, excel, i18n, order, DescriptorSection.featureOfType(d.type()));
            byType.put(d.type(), s);
            list.add(s);
        }
        list.sort(Comparator.comparingInt(AiPackSection::order));
        this.all = List.copyOf(list);
        this.descriptorSections = Map.copyOf(byType);
    }

    /** Phần có mặt cho người này, theo thứ tự; {@code scope} rỗng = tất cả. */
    public List<AiPackSection> sections(User user, Set<String> scope) {
        // Chọn công thức / biến thì danh mục biến và hàm đi kèm (AI không dùng được công thức nếu thiếu danh mục)
        boolean withCatalog = scope != null && (scope.contains("salary_formula") || scope.contains("formula_variable"));
        // Chọn máy chấm công thì mô tả cấu hình JSON (schema) đi kèm: AI không tạo / sửa được máy tuỳ chỉnh nếu thiếu
        boolean withTimeclock = scope != null && scope.contains("timeclock_device");
        return all.stream().filter(s -> s.available(user))
            .filter(s -> scope == null || scope.isEmpty() || scope.contains(s.key())
                || (withCatalog && "formula_catalog".equals(s.key()))
                || (withTimeclock && "timeclock_schema".equals(s.key()))).toList();
    }

    /** Loại Excel người này được nhập qua gói (đã tính tính năng + quyền). */
    public Set<String> importTypes(User user) {
        return all.stream().filter(s -> s.available(user)).flatMap(s -> s.importTypes().stream()).collect(Collectors.toSet());
    }

    DescriptorSection descriptorSection(String type) { return descriptorSections.get(type); }

    ExcelEntityDescriptor<?> descriptor(String type) { return descriptors.get(type); }
}
