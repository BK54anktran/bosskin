package com.bosskin.service.item;

import com.bosskin.dto.item.ItemDTO;
import com.bosskin.entity.item.CodeType;
import com.bosskin.service.warehouse.WhAccess;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/** Quy tắc thuần (không cần DB) cho hàng, mã phụ và định mức: chuẩn hoá mã, kiểm dữ liệu, khoá nhận diện mã phụ. */
public final class ItemRules {

    private ItemRules() {}

    /** Mã hàng / mã kho: chữ hoa, số, gạch; 1–30 ký tự, bắt đầu bằng chữ hoặc số. */
    public static final Pattern CODE = Pattern.compile("[A-Z0-9][A-Z0-9_.-]{0,29}");

    /** Chuẩn hoá mã nhập vào (cắt khoảng trắng, chữ hoa) và kiểm dạng hợp lệ; sai thì 400 với khoá {@code errorKey}. */
    public static String normalizeCode(String raw, String errorKey) {
        String c = raw == null ? "" : raw.trim().toUpperCase(Locale.ROOT);
        if (!CODE.matcher(c).matches()) throw WhAccess.bad(errorKey);
        return c;
    }

    /** Chuỗi bắt buộc, đã cắt khoảng trắng, không dài quá {@code max}. */
    public static String requireText(String raw, int max, String errorKey) {
        String s = raw == null ? "" : raw.trim();
        if (s.isEmpty() || s.length() > max) throw WhAccess.bad(errorKey);
        return s;
    }

    /** Chuỗi tuỳ chọn: trống → null, quá dài → lỗi {@code errorKey}. */
    public static String optionalText(String raw, int max, String errorKey) {
        if (raw == null) return null;
        String s = raw.trim();
        if (s.isEmpty()) return null;
        if (s.length() > max) throw WhAccess.bad(errorKey);
        return s;
    }

    /** Số tuỳ chọn không âm. */
    public static BigDecimal nonNegative(BigDecimal v, String errorKey) {
        if (v == null) return null;
        if (v.signum() < 0) throw WhAccess.bad(errorKey);
        return v;
    }

    /** Khoá nhận diện mã phụ (chữ thường): mã vạch duy nhất cả công ty, mã nhà cung cấp duy nhất theo (nhà cung cấp, mã). */
    public static String codeKey(CodeType type, String supplier, String code) {
        String sup = type == CodeType.BARCODE ? "" : (supplier == null ? "" : supplier.trim().toLowerCase(Locale.ROOT));
        return type + "|" + sup + "|" + code.trim().toLowerCase(Locale.ROOT);
    }

    /**
     * Kiểm và chuẩn hoá danh sách mã phụ của một hàng: loại bắt buộc, mã ≤ 64 ký tự, mã nhà cung cấp phải có tên nhà cung cấp,
     * mã vạch bỏ tên nhà cung cấp, không trùng nhau trong danh sách. Trả danh sách mới (bản sao đã chuẩn hoá).
     */
    public static List<ItemDTO.CodeDTO> validateCodes(List<ItemDTO.CodeDTO> in) {
        List<ItemDTO.CodeDTO> out = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        if (in == null) return out;
        for (ItemDTO.CodeDTO c : in) {
            String code = c.getCode() == null ? "" : c.getCode().trim();
            if (c.getCodeType() == null || code.isEmpty() || code.length() > 64) {
                throw WhAccess.bad("error.warehouse.code_alias_invalid|" + code);
            }
            String supplier = optionalText(c.getSupplier(), 120, "error.warehouse.code_alias_invalid|" + code);
            if (c.getCodeType() == CodeType.SUPPLIER && supplier == null) {
                throw WhAccess.bad("error.warehouse.supplier_required|" + code);
            }
            if (c.getCodeType() == CodeType.BARCODE) supplier = null;
            if (!seen.add(codeKey(c.getCodeType(), supplier, code))) {
                throw WhAccess.bad("error.warehouse.code_alias_exists|" + code);
            }
            ItemDTO.CodeDTO n = new ItemDTO.CodeDTO();
            n.setCodeType(c.getCodeType());
            n.setCode(code);
            n.setSupplier(supplier);
            n.setNote(optionalText(c.getNote(), 255, "error.warehouse.code_alias_invalid|" + code));
            out.add(n);
        }
        return out;
    }

    /** Hai danh sách thành phần định mức: không trùng vật tư, số lượng > 0. Ném lỗi theo mã vật tư (do {@code codeOf} tra). */
    public static void validateBomLines(List<ItemDTO.BomLineRequest> lines, java.util.function.Function<Long, String> codeOf) {
        Set<Long> seen = new HashSet<>();
        for (ItemDTO.BomLineRequest l : lines) {
            if (l.getItemId() == null) throw WhAccess.bad("error.warehouse.item_not_found");
            if (l.getQuantity() == null || l.getQuantity().signum() <= 0) throw WhAccess.bad("error.warehouse.quantity_invalid");
            if (!seen.add(l.getItemId())) throw WhAccess.bad("error.warehouse.bom_duplicate|" + codeOf.apply(l.getItemId()));
        }
    }
}
