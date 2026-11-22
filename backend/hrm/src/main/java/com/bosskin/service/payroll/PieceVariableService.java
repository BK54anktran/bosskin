package com.bosskin.service.payroll;

import com.bosskin.core.PieceCalc;
import com.bosskin.entity.company.Company;
import com.bosskin.entity.payroll.PieceProduct;
import com.bosskin.repository.company.CompanyRepository;
import com.bosskin.repository.payroll.PieceProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;

/**
 * Tên biến công thức lương sinh ra từ lương theo sản phẩm (V68): bốn biến cố định + {@code PIECE_<MÃ>_QTY|PAY} cho mọi sản phẩm
 * chưa xoá (kể cả ngừng dùng, công thức đã lưu vẫn hợp lệ). Tách riêng để kiểm tra công thức dùng được mà không vòng phụ thuộc với {@link PieceService}.
 * Tiền tố {@code PIECE_} dành riêng: biến Global / mã khung giờ không được bắt đầu bằng nó.
 */
@Service
@RequiredArgsConstructor
public class PieceVariableService {

    private final PieceProductRepository products;
    private final CompanyRepository companies;

    @Transactional(readOnly = true)
    public Set<String> names(Long companyId) {
        return PieceCalc.variableNames(products.findByCompanyIdOrderByNameAsc(companyId).stream().map(PieceProduct::getCode).toList());
    }

    /** Tên biến → ghi chú ngắn cho tab Biến số; chỉ khi công ty bật lương theo sản phẩm. */
    @Transactional(readOnly = true)
    public Map<String, String[]> info(Long companyId, BiFunction<String, Object[], String> text) {
        Map<String, String[]> out = new LinkedHashMap<>();
        if (!companies.findById(companyId).map(com.bosskin.core.HrmCompany::pieceActive).orElse(false)) return out;
        out.put(PieceCalc.PAY, new String[]{text.apply("var.desc.piece.pay", new Object[0])});
        out.put(PieceCalc.PAY_OFFDAY, new String[]{text.apply("var.desc.piece.offday", new Object[0])});
        out.put(PieceCalc.PAY_HOLIDAY, new String[]{text.apply("var.desc.piece.holiday", new Object[0])});
        out.put(PieceCalc.COEF, new String[]{text.apply("var.desc.piece.coef", new Object[0])});
        for (PieceProduct p : products.findByCompanyIdOrderByNameAsc(companyId)) {
            out.put("PIECE_" + p.getCode() + "_QTY", new String[]{text.apply("var.desc.piece.qty", new Object[]{p.getName()})});
            out.put("PIECE_" + p.getCode() + "_PAY", new String[]{text.apply("var.desc.piece.amount", new Object[]{p.getName()})});
        }
        return out;
    }
}
