package com.bosskin.service.descriptor;

import com.bosskin.core.CompanyFeatures;
import com.bosskin.dto.document.DocumentDTO;
import com.bosskin.entity.document.DocumentType;
import com.bosskin.repository.company.CompanyRepository;
import com.bosskin.repository.document.DocumentTypeRepository;
import com.bosskin.service.document.DocumentService;
import com.bosskin.util.ExcelColumn;
import com.bosskin.util.FilterDefinition;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/** Excel loại tài liệu nhân sự (V18): mã duy nhất trong công ty, "bắt buộc" / "có hạn" là true/false. Chỉ danh mục, không có file tài liệu. */
@Component
@Order(25)
@RequiredArgsConstructor
public class DocumentTypeDescriptor extends CatalogDescriptor<DocumentTypeDescriptor.Row, DocumentType> {

    private final DocumentTypeRepository repo;
    private final DocumentService service;
    private final CompanyRepository companyRepo;

    @Data
    public static class Row {
        private String code;
        private String name;
        private String required;
        private String hasExpiry;
        private String sortOrder;
    }

    @Override public String sheetKey() { return "excel.sheet.document_type.list"; }
    @Override public String type()     { return "document_type"; }

    @Override
    public List<ExcelColumn<Row>> columns() {
        return List.of(
            ExcelColumn.ofI18n("excel.col.docType.code",      r -> r.getCode(),      (r, v) -> r.setCode(v)),
            ExcelColumn.ofI18n("excel.col.docType.name",      r -> r.getName(),      (r, v) -> r.setName(v)),
            ExcelColumn.ofI18n("excel.col.docType.required",  r -> r.getRequired(),  (r, v) -> r.setRequired(v)),
            ExcelColumn.ofI18n("excel.col.docType.hasExpiry", r -> r.getHasExpiry(), (r, v) -> r.setHasExpiry(v)),
            ExcelColumn.ofI18n("excel.col.docType.sortOrder", r -> r.getSortOrder(), (r, v) -> r.setSortOrder(v))
        );
    }

    @Override public Row newRow() { return new Row(); }

    @Override
    public List<FilterDefinition> filterDefinitions(Long companyId) {
        return List.of(FilterDefinition.text("search", "filter.search"));
    }

    @Override
    public List<Row> loadForExport(Long companyId, Long userId, Map<String, String> filters) {
        if (!enabled(companyId)) return List.of();
        String search = filters.getOrDefault("search", "").trim().toLowerCase(Locale.ROOT);
        return repo.findByCompanyIdAndDeletedFalseOrderBySortOrderAscNameAsc(companyId).stream()
            .filter(t -> search.isEmpty() || t.getCode().toLowerCase(Locale.ROOT).contains(search)
                || t.getName().toLowerCase(Locale.ROOT).contains(search))
            .map(t -> {
                Row r = new Row();
                r.setCode(t.getCode());
                r.setName(t.getName());
                r.setRequired(String.valueOf(t.isRequired()));
                r.setHasExpiry(String.valueOf(t.isHasExpiry()));
                r.setSortOrder(String.valueOf(t.getSortOrder()));
                return r;
            }).collect(Collectors.toList());
    }

    @Override public String getIdentifier(Row row) { return row.getCode() == null ? "" : row.getCode().trim().toUpperCase(Locale.ROOT); }
    @Override protected String keyOf(Row row) { return getIdentifier(row); }

    @Override
    protected Map<String, DocumentType> existing(Long companyId) {
        return repo.findByCompanyIdAndDeletedFalseOrderBySortOrderAscNameAsc(companyId).stream()
            .collect(Collectors.toMap(t -> t.getCode().toUpperCase(Locale.ROOT), t -> t, (a, b) -> a));
    }

    @Override
    protected boolean enabled(Long companyId) {
        return companyRepo.findById(companyId).map(c -> c.hasFeature(CompanyFeatures.HR_DOCUMENT)).orElse(false);
    }

    @Override
    protected String missingField(Row row) {
        if (row.getCode() == null || row.getCode().isBlank()) return "error.document.type_code_invalid";
        if (row.getName() == null || row.getName().isBlank()) return "error.document.type_name_required";
        return null;
    }

    @Override
    protected String upsert(Long companyId, Row d, DocumentType e, boolean dryRun) {
        DocumentDTO.TypeUpsert u = new DocumentDTO.TypeUpsert();
        u.setCode(d.getCode().trim());
        u.setName(d.getName().trim());
        u.setRequired(bool(d.getRequired(), e != null && e.isRequired()));
        u.setHasExpiry(bool(d.getHasExpiry(), e != null && e.isHasExpiry()));
        u.setSortOrder(d.getSortOrder() == null || d.getSortOrder().isBlank() ? Integer.valueOf(e == null ? 0 : e.getSortOrder())
            : (int) Math.round(Double.parseDouble(d.getSortOrder().trim())));
        String diff = null;
        if (e != null) {
            List<String> parts = new ArrayList<>();
            if (!e.getName().equals(u.getName())) parts.add("name: " + e.getName() + " → " + u.getName());
            if (e.isRequired() != u.isRequired()) parts.add("required: " + e.isRequired() + " → " + u.isRequired());
            if (e.isHasExpiry() != u.isHasExpiry()) parts.add("hasExpiry: " + e.isHasExpiry() + " → " + u.isHasExpiry());
            if (u.getSortOrder() != null && e.getSortOrder() != u.getSortOrder()) parts.add("sortOrder");
            diff = String.join(" | ", parts);
            if (diff.isEmpty()) return "";
        }
        if (!dryRun) {
            if (e == null) service.createType(companyId, u); else service.updateType(companyId, e.getId(), u);
        }
        return diff;
    }

    @Override
    protected void remove(Long companyId, DocumentType e) { service.deleteType(companyId, e.getId()); }

    private static boolean bool(String v, boolean def) {
        if (v == null || v.isBlank()) return def;
        String s = v.trim().toLowerCase(Locale.ROOT);
        return s.equals("true") || s.equals("1") || s.equals("x") || s.equals("yes") || s.equals("có") || s.equals("co");
    }
}
