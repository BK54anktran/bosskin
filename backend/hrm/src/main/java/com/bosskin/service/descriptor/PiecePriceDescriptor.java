package com.bosskin.service.descriptor;

import com.bosskin.dto.payroll.PieceDTO;
import com.bosskin.entity.payroll.PiecePrice;
import com.bosskin.entity.payroll.PieceProduct;
import com.bosskin.repository.company.CompanyRepository;
import com.bosskin.repository.payroll.PiecePriceRepository;
import com.bosskin.repository.payroll.PieceProductRepository;
import com.bosskin.repository.account.UserRepository;
import com.bosskin.service.payroll.PieceService;
import com.bosskin.util.ExcelColumn;
import com.bosskin.util.FilterDefinition;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Excel mốc đơn giá sản phẩm (V68): khoá = (mã sản phẩm, ngày hiệu lực). Giá ngày D = mốc lớn nhất ≤ D. Đổi giá của mốc có sẵn = xoá mốc rồi thêm
 * lại cùng ngày (cùng đường với màn hình, có nhật ký); mốc đã dùng tính lương của kỳ chưa khoá vẫn đổi được như ở màn hình. Sản phẩm phải có trước.
 */
@Component
@Order(131)
@RequiredArgsConstructor
public class PiecePriceDescriptor extends CatalogDescriptor<PiecePriceDescriptor.Row, PiecePrice> {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final PieceProductRepository productRepo;
    private final PiecePriceRepository priceRepo;
    private final PieceService service;
    private final UserRepository userRepo;
    private final CompanyRepository companyRepo;

    @Data
    public static class Row {
        private String productCode;
        private String productName;
        private String effectiveFrom;
        private String price;
    }

    @Override public String sheetKey() { return "excel.sheet.piece_price.list"; }
    @Override public String type()     { return "piece_price"; }

    @Override
    public List<ExcelColumn<Row>> columns() {
        return List.of(
            ExcelColumn.ofI18n("excel.col.piecePrice.productCode", r -> r.getProductCode(), (r, v) -> r.setProductCode(v)),
            ExcelColumn.readOnlyI18n("excel.col.piecePrice.productName", r -> r.getProductName()),
            ExcelColumn.ofI18n("excel.col.piecePrice.effectiveFrom", r -> r.getEffectiveFrom(), (r, v) -> r.setEffectiveFrom(v)),
            ExcelColumn.ofI18n("excel.col.piecePrice.price", ExcelColumn.ColType.MONEY, r -> r.getPrice(), (r, v) -> r.setPrice(v))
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
        List<PieceProduct> products = productRepo.findByCompanyIdOrderByNameAsc(companyId);
        Map<Long, PieceProduct> byId = products.stream().collect(Collectors.toMap(PieceProduct::getId, p -> p));
        return priceRepo.findByProductIdInOrderByEffectiveFromAsc(byId.keySet()).stream()
            .filter(x -> search.isEmpty() || byId.get(x.getProductId()).getCode().toLowerCase(Locale.ROOT).contains(search)
                || byId.get(x.getProductId()).getName().toLowerCase(Locale.ROOT).contains(search))
            .sorted(java.util.Comparator.comparing((PiecePrice x) -> byId.get(x.getProductId()).getCode()).thenComparing(PiecePrice::getEffectiveFrom))
            .map(x -> {
                Row r = new Row();
                r.setProductCode(byId.get(x.getProductId()).getCode());
                r.setProductName(byId.get(x.getProductId()).getName());
                r.setEffectiveFrom(x.getEffectiveFrom().format(DATE_FMT));
                r.setPrice(x.getPrice().stripTrailingZeros().toPlainString());
                return r;
            }).collect(Collectors.toList());
    }

    @Override public String getIdentifier(Row row) { return keyOf(row); }

    @Override
    protected String keyOf(Row row) {
        String d;
        try { d = row.getEffectiveFrom() == null ? "" : date(row.getEffectiveFrom()).toString(); } catch (ResponseStatusException e) { d = row.getEffectiveFrom(); }
        return (row.getProductCode() == null ? "" : row.getProductCode().trim().toUpperCase(Locale.ROOT)) + "|" + d;
    }

    @Override
    protected Map<String, PiecePrice> existing(Long companyId) {
        Map<Long, String> codes = productRepo.findByCompanyIdOrderByNameAsc(companyId).stream()
            .collect(Collectors.toMap(PieceProduct::getId, p -> p.getCode().toUpperCase(Locale.ROOT)));
        Map<String, PiecePrice> out = new HashMap<>();
        for (PiecePrice x : priceRepo.findByProductIdInOrderByEffectiveFromAsc(codes.keySet())) {
            out.put(codes.get(x.getProductId()) + "|" + x.getEffectiveFrom(), x);
        }
        return out;
    }

    @Override
    protected boolean enabled(Long companyId) {
        return companyRepo.findById(companyId).map(c -> com.bosskin.core.HrmCompany.pieceActive(c)).orElse(false);
    }

    @Override
    protected String missingField(Row row) {
        if (row.getProductCode() == null || row.getProductCode().isBlank()) return "error.piece.code_invalid";
        if (row.getEffectiveFrom() == null || row.getEffectiveFrom().isBlank()) return "error.piece.date_required";
        return null;
    }

    @Override
    protected String upsert(Long companyId, Row d, PiecePrice e, boolean dryRun) {
        PieceProduct p = product(companyId, d.getProductCode());
        LocalDate from = date(d.getEffectiveFrom());
        BigDecimal price;
        try { price = new BigDecimal(d.getPrice() == null ? "" : d.getPrice().trim()); }
        catch (NumberFormatException ex) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.piece.price_invalid"); }
        service.validatePrice(price);
        price = price.setScale(2, RoundingMode.HALF_UP);
        if (e != null && e.getPrice().compareTo(price) == 0) return "";
        String diff = e == null ? null : "excel.col.piecePrice.price:" + e.getPrice().stripTrailingZeros().toPlainString() + "→" + price.stripTrailingZeros().toPlainString();
        if (!dryRun) {
            var user = userRepo.findById(currentUserId()).orElseThrow();
            if (e != null) service.deletePrice(user, p.getId(), e.getId());
            PieceDTO.PriceUpsert u = new PieceDTO.PriceUpsert(from, price);
            service.addPrice(user, p.getId(), u);
        }
        return diff;
    }

    @Override
    protected void remove(Long companyId, PiecePrice e) {
        service.deletePrice(userRepo.findById(currentUserId()).orElseThrow(), e.getProductId(), e.getId());
    }

    private PieceProduct product(Long companyId, String code) {
        return productRepo.findByCompanyIdOrderByNameAsc(companyId).stream()
            .filter(p -> p.getCode().equalsIgnoreCase(code.trim())).findFirst()
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.piece.product_missing|" + code.trim()));
    }

    private static LocalDate date(String v) {
        String s = v.trim();
        try { return LocalDate.parse(s, DATE_FMT); } catch (Exception ignore) { /* thử ISO */ }
        try { return LocalDate.parse(s); } catch (Exception ignore) { /* sai */ }
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.dependent.invalid_date");
    }
}
