package com.bosskin.service.voucher.template;

import com.bosskin.dto.voucher.TemplateDTO;
import com.bosskin.entity.voucher.FieldScope;
import com.bosskin.entity.voucher.FieldType;
import com.bosskin.util.AppJson;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Kiểm hợp lệ danh sách trường tuỳ chọn của mẫu phiếu (hàm thuần, không cần Spring / DB):
 * tối đa 20 trường đầu phiếu và 6 trường dòng; mã {@code [a-z0-9_]{1,30}} duy nhất trong mẫu; SELECT cần ít nhất một lựa chọn;
 * NUMBER có min ≤ max; chỉ trường đầu phiếu được lọc danh sách phiếu.
 */
public final class TemplateFieldValidator {

    public static final int MAX_HEADER_FIELDS = 20;
    public static final int MAX_LINE_FIELDS = 6;
    public static final Pattern CODE = Pattern.compile("[a-z0-9_]{1,30}");

    private TemplateFieldValidator() {}

    /** Kiểm toàn bộ danh sách; ném 400 với khoá lỗi dạng {@code error.warehouse.xxx|tham số}. */
    public static void validate(List<TemplateDTO.FieldDef> fields) {
        if (fields == null) return;
        int header = 0, line = 0;
        Set<String> codes = new HashSet<>();
        for (TemplateDTO.FieldDef f : fields) {
            String code = f.getCode() == null ? "" : f.getCode().trim();
            if (!CODE.matcher(code).matches()) throw invalid(code);
            if (f.getScope() == null) throw invalid(code);
            if (f.getLabel() == null || f.getLabel().isBlank() || f.getLabel().trim().length() > 60) throw invalid(code);
            if (f.getLabelEn() != null && f.getLabelEn().trim().length() > 60) throw invalid(code);
            if (!codes.add(code)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.warehouse.template_field_code_exists|" + code);
            if (f.getScope() == FieldScope.HEADER) header++; else line++;
            if (header > MAX_HEADER_FIELDS || line > MAX_LINE_FIELDS) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.warehouse.template_too_many_fields");
            }
            FieldType type = f.getFieldType() == null ? FieldType.TEXT : f.getFieldType();
            if (f.isFilterEnabled() && f.getScope() != FieldScope.HEADER) throw invalid(code);
            if (type == FieldType.SELECT) validateOptions(code, f.getOptions());
            if (type == FieldType.NUMBER && f.getMinValue() != null && f.getMaxValue() != null
                && f.getMinValue().compareTo(f.getMaxValue()) > 0) {
                throw invalid(code);
            }
        }
    }

    private static void validateOptions(String code, List<TemplateDTO.Option> options) {
        if (options == null || options.isEmpty()) throw invalid(code);
        Set<String> values = new HashSet<>();
        for (TemplateDTO.Option o : options) {
            if (o.getValue() == null || o.getValue().isBlank() || o.getValue().trim().length() > 60) throw invalid(code);
            if (o.getLabel() == null || o.getLabel().isBlank() || o.getLabel().trim().length() > 60) throw invalid(code);
            if (!values.add(o.getValue().trim())) throw invalid(code);
        }
    }

    /** Lựa chọn → JSON lưu cột {@code options} (null khi rỗng). */
    public static String optionsToJson(List<TemplateDTO.Option> options) {
        if (options == null || options.isEmpty()) return null;
        List<TemplateDTO.Option> clean = new ArrayList<>();
        for (TemplateDTO.Option o : options) {
            TemplateDTO.Option c = new TemplateDTO.Option();
            c.setValue(o.getValue().trim());
            c.setLabel(o.getLabel().trim());
            c.setLabelEn(o.getLabelEn() == null || o.getLabelEn().isBlank() ? null : o.getLabelEn().trim());
            clean.add(c);
        }
        return AppJson.MAPPER.writeValueAsString(clean);
    }

    /** JSON cột {@code options} → danh sách lựa chọn (rỗng nếu null hoặc hỏng). */
    public static List<TemplateDTO.Option> optionsFromJson(String json) {
        if (json == null || json.isBlank()) return new ArrayList<>();
        try {
            TemplateDTO.Option[] arr = AppJson.MAPPER.readValue(json, TemplateDTO.Option[].class);
            return new ArrayList<>(List.of(arr));
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    private static ResponseStatusException invalid(String code) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.warehouse.template_field_invalid|" + code);
    }
}
