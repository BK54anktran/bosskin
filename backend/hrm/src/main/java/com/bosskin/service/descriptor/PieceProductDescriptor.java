package com.bosskin.service.descriptor;

import com.bosskin.dto.payroll.PieceDTO;
import com.bosskin.entity.payroll.PieceProduct;
import com.bosskin.entity.account.User;
import com.bosskin.repository.company.CompanyRepository;
import com.bosskin.repository.payroll.PieceProductRepository;
import com.bosskin.repository.account.UserRepository;
import com.bosskin.service.payroll.PieceService;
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

/** Excel sản phẩm của lương theo sản phẩm (V68): mã không đổi; đã có sản lượng thì không xoá (ngừng dùng). Ghi qua {@link PieceService}. */
@Component
@Order(130)
@RequiredArgsConstructor
public class PieceProductDescriptor extends CatalogDescriptor<PieceProductDescriptor.Row, PieceProduct> {

    private final PieceProductRepository repo;
    private final PieceService service;
    private final UserRepository userRepo;
    private final CompanyRepository companyRepo;

    @Data
    public static class Row {
        private String code;
        private String name;
        private String unit;
        private String active;
    }

    @Override public String sheetKey() { return "excel.sheet.piece_product.list"; }
    @Override public String type()     { return "piece_product"; }

    @Override
    public List<ExcelColumn<Row>> columns() {
        return List.of(
            ExcelColumn.ofI18n("excel.col.pieceProduct.code",   r -> r.getCode(),   (r, v) -> r.setCode(v)),
            ExcelColumn.ofI18n("excel.col.pieceProduct.name",   r -> r.getName(),   (r, v) -> r.setName(v)),
            ExcelColumn.ofI18n("excel.col.pieceProduct.unit",   r -> r.getUnit(),   (r, v) -> r.setUnit(v)),
            ExcelColumn.ofI18n("excel.col.pieceProduct.active", r -> r.getActive(), (r, v) -> r.setActive(v))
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
        return repo.findByCompanyIdOrderByNameAsc(companyId).stream()
            .filter(p -> search.isEmpty() || p.getCode().toLowerCase(Locale.ROOT).contains(search) || p.getName().toLowerCase(Locale.ROOT).contains(search))
            .map(p -> {
                Row r = new Row();
                r.setCode(p.getCode());
                r.setName(p.getName());
                r.setUnit(p.getUnit());
                r.setActive(String.valueOf(p.isActive()));
                return r;
            }).collect(Collectors.toList());
    }

    @Override public String getIdentifier(Row row) { return row.getCode() == null ? "" : row.getCode().trim().toUpperCase(Locale.ROOT); }
    @Override protected String keyOf(Row row) { return getIdentifier(row); }

    @Override
    protected Map<String, PieceProduct> existing(Long companyId) {
        return repo.findByCompanyIdOrderByNameAsc(companyId).stream()
            .collect(Collectors.toMap(p -> p.getCode().toUpperCase(Locale.ROOT), p -> p, (a, b) -> a));
    }

    @Override
    protected boolean enabled(Long companyId) {
        return companyRepo.findById(companyId).map(c -> com.bosskin.core.HrmCompany.pieceActive(c)).orElse(false);
    }

    @Override
    protected String missingField(Row row) {
        if (row.getCode() == null || row.getCode().isBlank()) return "error.piece.code_invalid";
        return null;
    }

    @Override
    protected String upsert(Long companyId, Row d, PieceProduct e, boolean dryRun) {
        String name = d.getName() == null || d.getName().isBlank() ? (e == null ? null : e.getName()) : d.getName().trim();
        String unit = d.getUnit() == null || d.getUnit().isBlank() ? (e == null ? null : e.getUnit()) : d.getUnit().trim();
        service.validateProductFields(name, unit);
        if (e == null) service.validateNewProduct(companyId, d.getCode());
        Boolean active = d.getActive() == null || d.getActive().isBlank() ? null : bool(d.getActive());
        String diff = null;
        if (e != null) {
            List<String> parts = new ArrayList<>();
            if (!e.getName().equals(name)) parts.add("name: " + e.getName() + " → " + name);
            if (!e.getUnit().equals(unit)) parts.add("unit: " + e.getUnit() + " → " + unit);
            if (active != null && e.isActive() != active) parts.add("active: " + e.isActive() + " → " + active);
            diff = String.join(" | ", parts);
            if (diff.isEmpty()) return "";
        }
        if (!dryRun) {
            User user = userRepo.findById(currentUserId()).orElseThrow();
            PieceDTO.ProductUpsert u = new PieceDTO.ProductUpsert();
            u.setCode(d.getCode().trim()); u.setName(name); u.setUnit(unit); u.setActive(active);
            if (e == null) service.createProduct(user, u); else service.updateProduct(user, e.getId(), u);
        }
        return diff;
    }

    @Override
    protected void checkRemove(Long companyId, PieceProduct e) { service.checkProductDeletable(e.getId()); }

    @Override
    protected void remove(Long companyId, PieceProduct e) {
        service.deleteProduct(userRepo.findById(currentUserId()).orElseThrow(), e.getId());
    }

    private static boolean bool(String v) {
        String s = v.trim().toLowerCase(Locale.ROOT);
        return s.equals("true") || s.equals("1") || s.equals("x") || s.equals("yes") || s.equals("có") || s.equals("co");
    }
}
