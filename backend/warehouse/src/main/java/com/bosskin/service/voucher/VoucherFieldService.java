package com.bosskin.service.voucher;

import com.bosskin.dto.voucher.VoucherDTO;
import com.bosskin.entity.voucher.FieldScope;
import com.bosskin.entity.voucher.FieldType;
import com.bosskin.service.warehouse.WhAccess;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.util.*;

/**
 * Trường tuỳ chọn của phiếu (chụp từ mẫu lúc lập): đọc định nghĩa, đọc / ghi giá trị đầu phiếu và trên dòng, kiểm bắt buộc / kiểu / khoảng.
 * Chỉ ghi nhận thông tin, không ảnh hưởng tồn, giá vốn hay cảnh báo.
 */
@Service
@RequiredArgsConstructor
public class VoucherFieldService {

    private final JdbcTemplate jdbc;
    private final NamedParameterJdbcTemplate named;
    private final ObjectMapper mapper;

    public record Def(long id, FieldScope scope, String code, String label, String labelEn, FieldType type, boolean required,
                      List<VoucherDTO.Option> options, BigDecimal min, BigDecimal max, boolean showInPrint, boolean filterEnabled, int sortOrder) {}

    public List<Def> defs(long docId) {
        return jdbc.query("SELECT id, scope, code, label, label_en, field_type, required, options, min_value, max_value, show_in_print, filter_enabled, sort_order "
            + "FROM wh_document_fields WHERE document_id = ? ORDER BY scope, sort_order, id", (rs, i) -> new Def(
            rs.getLong("id"), FieldScope.valueOf(rs.getString("scope")), rs.getString("code"), rs.getString("label"), rs.getString("label_en"),
            FieldType.valueOf(rs.getString("field_type")), rs.getBoolean("required"), parseOptions(rs.getString("options")),
            rs.getBigDecimal("min_value"), rs.getBigDecimal("max_value"), rs.getBoolean("show_in_print"), rs.getBoolean("filter_enabled"), rs.getInt("sort_order")), docId);
    }

    public List<VoucherDTO.FieldDef> toDtos(List<Def> defs) {
        List<VoucherDTO.FieldDef> out = new ArrayList<>(defs.size());
        for (Def d : defs) {
            out.add(VoucherDTO.FieldDef.builder().id(d.id()).scope(d.scope().name()).code(d.code()).label(d.label()).labelEn(d.labelEn())
                .fieldType(d.type().name()).required(d.required()).options(d.options()).minValue(d.min()).maxValue(d.max())
                .showInPrint(d.showInPrint()).filterEnabled(d.filterEnabled()).sortOrder(d.sortOrder()).build());
        }
        return out;
    }

    private List<VoucherDTO.Option> parseOptions(String json) {
        if (json == null || json.isBlank()) return List.of();
        try {
            List<VoucherDTO.Option> out = new ArrayList<>();
            for (JsonNode n : mapper.readTree(json)) {
                out.add(new VoucherDTO.Option(text(n, "value"), text(n, "label"), text(n, "labelEn")));
            }
            return out;
        } catch (Exception e) {
            return List.of();
        }
    }

    private static String text(JsonNode n, String k) { return n.hasNonNull(k) ? n.get(k).asString() : null; }

    // ───── Đọc giá trị ─────

    /** Giá trị đầu phiếu theo mã trường. */
    public Map<String, Object> headerValues(long docId) {
        Map<String, Object> out = new LinkedHashMap<>();
        jdbc.query("SELECT f.code, f.field_type, v.value_text, v.value_number, v.value_date, v.value_bool FROM wh_document_field_values v "
            + "JOIN wh_document_fields f ON f.id = v.field_id WHERE v.document_id = ? AND v.line_id IS NULL", rs -> {
            out.put(rs.getString("code"), read(rs.getString("field_type"), rs.getString("value_text"), rs.getBigDecimal("value_number"),
                rs.getDate("value_date"), (Boolean) rs.getObject("value_bool")));
        }, docId);
        return out;
    }

    /** Giá trị trường dòng theo id dòng. */
    public Map<Long, Map<String, Object>> lineValues(long docId, Collection<Long> lineIds) {
        Map<Long, Map<String, Object>> out = new HashMap<>();
        if (lineIds.isEmpty()) return out;
        named.query("SELECT v.line_id, f.code, f.field_type, v.value_text, v.value_number, v.value_date, v.value_bool FROM wh_document_field_values v "
                + "JOIN wh_document_fields f ON f.id = v.field_id WHERE v.document_id = :doc AND v.line_id IN (:ids)",
            new MapSqlParameterSource("doc", docId).addValue("ids", lineIds), rs -> {
                out.computeIfAbsent(rs.getLong("line_id"), k -> new LinkedHashMap<>()).put(rs.getString("code"),
                    read(rs.getString("field_type"), rs.getString("value_text"), rs.getBigDecimal("value_number"), rs.getDate("value_date"), (Boolean) rs.getObject("value_bool")));
            });
        return out;
    }

    private static Object read(String type, String text, BigDecimal number, Date date, Boolean bool) {
        return switch (type) {
            case "NUMBER" -> number;
            case "DATE" -> date == null ? null : date.toLocalDate().toString();
            case "BOOLEAN" -> bool;
            default -> text;
        };
    }

    // ───── Ghi giá trị ─────

    /** Ghi giá trị ({@code lineId} null = đầu phiếu): trường lạ / sai kiểu / ngoài khoảng / ngoài lựa chọn → error.warehouse.field_invalid|nhãn; rỗng = xoá. */
    public void save(long companyId, long docId, Long lineId, Map<String, Object> values) {
        if (values == null || values.isEmpty()) return;
        FieldScope scope = lineId == null ? FieldScope.HEADER : FieldScope.LINE;
        Map<String, Def> byCode = new HashMap<>();
        for (Def d : defs(docId)) if (d.scope() == scope) byCode.put(d.code(), d);
        for (Map.Entry<String, Object> e : values.entrySet()) {
            Def d = byCode.get(e.getKey());
            if (d == null) throw WhAccess.bad("error.warehouse.field_invalid|" + e.getKey());
            Object v = e.getValue();
            if (v == null || (v instanceof String s && s.isBlank())) {
                jdbc.update("DELETE FROM wh_document_field_values WHERE field_id = ? AND line_key = ?", d.id(), lineId == null ? 0L : lineId);
                continue;
            }
            String text = null;
            BigDecimal number = null;
            LocalDate date = null;
            Boolean bool = null;
            try {
                switch (d.type()) {
                    case NUMBER -> {
                        number = v instanceof Number n ? new BigDecimal(n.toString()) : new BigDecimal(v.toString().trim());
                        if ((d.min() != null && number.compareTo(d.min()) < 0) || (d.max() != null && number.compareTo(d.max()) > 0)) throw new IllegalArgumentException();
                    }
                    case DATE -> date = LocalDate.parse(v.toString().trim());
                    case BOOLEAN -> bool = v instanceof Boolean b ? b : Boolean.parseBoolean(v.toString());
                    case SELECT -> {
                        text = v.toString();
                        String t = text;
                        if (d.options().stream().noneMatch(o -> Objects.equals(o.getValue(), t))) throw new IllegalArgumentException();
                    }
                    default -> {
                        text = v.toString().trim();
                        if (text.length() > 255) throw new IllegalArgumentException();
                    }
                }
            } catch (RuntimeException ex) {
                throw WhAccess.bad("error.warehouse.field_invalid|" + d.label());
            }
            jdbc.update("INSERT INTO wh_document_field_values (company_id, document_id, line_id, field_id, value_text, value_number, value_date, value_bool) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?) ON DUPLICATE KEY UPDATE value_text = VALUES(value_text), value_number = VALUES(value_number), "
                + "value_date = VALUES(value_date), value_bool = VALUES(value_bool)",
                companyId, docId, lineId, d.id(), text, number, date == null ? null : Date.valueOf(date), bool);
        }
    }

    /** Trước khi ghi sổ: trường bắt buộc đầu phiếu phải có giá trị; trường bắt buộc trên dòng phải có ở MỌI dòng đã nhập số lượng. */
    public void requireFilled(long docId, Collection<Long> countedLineIds) {
        List<Def> defs = defs(docId);
        Map<String, Object> header = headerValues(docId);
        for (Def d : defs) {
            if (d.scope() == FieldScope.HEADER && d.required() && header.get(d.code()) == null) {
                throw WhAccess.bad("error.warehouse.field_required|" + d.label());
            }
        }
        List<Def> lineReq = defs.stream().filter(d -> d.scope() == FieldScope.LINE && d.required()).toList();
        if (lineReq.isEmpty() || countedLineIds.isEmpty()) return;
        Map<Long, Map<String, Object>> values = lineValues(docId, countedLineIds);
        for (Long lid : countedLineIds) {
            Map<String, Object> vals = values.getOrDefault(lid, Map.of());
            for (Def d : lineReq) if (vals.get(d.code()) == null) throw WhAccess.bad("error.warehouse.field_required|" + d.label());
        }
    }
}
