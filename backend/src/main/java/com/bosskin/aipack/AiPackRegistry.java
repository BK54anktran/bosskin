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
    static final Map<String, Integer> PACK_TYPES = Map.of(
        "department", 10, "position", 20, "salary_grade", 30, "work_location", 35, "shift", 40,
        "leave_type", 50, "formula_variable", 60, "salary_formula", 70, "employee", 80);

    private final List<AiPackSection> all;
    private final Map<String, DescriptorSection> descriptorSections;
    private final Map<String, ExcelEntityDescriptor<?>> descriptors;

    public AiPackRegistry(List<ExcelEntityDescriptor<?>> descriptors, List<AiPackSection> custom, ExcelI18n i18n) {
        this.descriptors = descriptors.stream().collect(Collectors.toMap(ExcelEntityDescriptor::type, d -> d, (a, b) -> a));
        List<AiPackSection> list = new ArrayList<>(custom);
        Map<String, DescriptorSection> byType = new java.util.LinkedHashMap<>();
        for (ExcelEntityDescriptor<?> d : descriptors) {
            Integer order = PACK_TYPES.get(d.type());
            if (order == null || !d.importable()) continue;
            DescriptorSection s = new DescriptorSection(d, i18n, order, DescriptorSection.featureOfType(d.type()));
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
        return all.stream().filter(s -> s.available(user))
            .filter(s -> scope == null || scope.isEmpty() || scope.contains(s.key())
                || (withCatalog && "formula_catalog".equals(s.key()))).toList();
    }

    /** Loại Excel người này được nhập qua gói (đã tính tính năng + quyền). */
    public Set<String> importTypes(User user) {
        return all.stream().filter(s -> s.available(user)).flatMap(s -> s.importTypes().stream()).collect(Collectors.toSet());
    }

    DescriptorSection descriptorSection(String type) { return descriptorSections.get(type); }

    ExcelEntityDescriptor<?> descriptor(String type) { return descriptors.get(type); }
}
