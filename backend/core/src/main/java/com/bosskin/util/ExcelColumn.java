package com.bosskin.util;

import java.util.function.BiConsumer;
import java.util.function.Function;

public class ExcelColumn<T> {

    public enum ColType { TEXT, MONEY, DECIMAL, INTEGER }

    private final String header;
    private final String headerKey;
    private final String columnKey;
    private final String group;
    private final boolean defaultVisible;
    private final boolean required;
    private final boolean hidden; // luôn export nhưng không hiện trong dialog chọn cột
    private final ColType colType;
    private final Function<T, Object> getter;
    private final BiConsumer<T, String> setter;
    /** Tiêu đề 2 tầng: ô tiêu đề chung của nhóm (null = cột không thuộc nhóm) và tiêu đề con. */
    private String headerGroup;
    private String subHeader;
    /** Ghi chú cột (chữ cố định, không dịch) hiện ở sheet Hướng dẫn của file mẫu; null = dùng khoá {@code excel.note.*}. */
    private String noteText;

    private ExcelColumn(String header, String headerKey, String columnKey, String group,
                        boolean defaultVisible, boolean required, boolean hidden, ColType colType,
                        Function<T, Object> getter, BiConsumer<T, String> setter) {
        this.header         = header;
        this.headerKey      = headerKey;
        this.columnKey      = columnKey != null ? columnKey
                            : (headerKey != null ? headerKey.replaceAll("^excel\\.col\\.", "") : header);
        this.group          = group;
        this.defaultVisible = defaultVisible;
        this.required       = required;
        this.hidden         = hidden;
        this.colType        = colType != null ? colType : ColType.TEXT;
        this.getter         = getter;
        this.setter         = setter;
    }

    // ── Literal (backward-compat) ─────────────────────────────────────────────

    public static <T> ExcelColumn<T> readOnly(String header, Function<T, Object> getter) {
        return new ExcelColumn<>(header, null, null, null, true, false, false, ColType.TEXT, getter, null);
    }

    /** Dấu nối nhóm và tiêu đề con khi cần một chuỗi duy nhất (khớp tên cột lúc nhập, tên cột trong hộp chọn). */
    public static final String GROUP_SEP = " – ";

    /**
     * Đặt cột vào một nhóm tiêu đề: file Excel có 2 tầng tiêu đề (ô nhóm gộp ngang trên các cột liền nhau cùng nhóm, tiêu đề con ở tầng dưới).
     * {@code header} của cột nên là {@code group + GROUP_SEP + sub} để khớp khi đọc lại.
     */
    public ExcelColumn<T> inGroup(String group, String sub) {
        this.headerGroup = group;
        this.subHeader = sub;
        return this;
    }

    public ExcelColumn<T> withNote(String note) {
        this.noteText = note == null || note.isBlank() ? null : note.trim();
        return this;
    }

    public String getNoteText() { return noteText; }

    public String getHeaderGroup() { return headerGroup; }
    public String getSubHeader() { return subHeader; }

    public static <T> ExcelColumn<T> of(String header,
                                        Function<T, Object> getter,
                                        BiConsumer<T, String> setter) {
        return new ExcelColumn<>(header, null, null, null, true, false, false, ColType.TEXT, getter, setter);
    }

    /** Tiêu đề cố định (không dịch, vd. tên cột do công ty đặt) với kiểu dữ liệu tuỳ chỉnh. */
    public static <T> ExcelColumn<T> of(String header, ColType colType,
                                        Function<T, Object> getter,
                                        BiConsumer<T, String> setter) {
        return new ExcelColumn<>(header, null, null, null, true, false, false, colType, getter, setter);
    }

    /** Tiêu đề cố định, đánh dấu bắt buộc (hiện dấu * ở file mẫu). */
    public static <T> ExcelColumn<T> required(String header, ColType colType,
                                              Function<T, Object> getter,
                                              BiConsumer<T, String> setter) {
        return new ExcelColumn<>(header, null, null, null, true, true, false, colType, getter, setter);
    }

    /** Tiêu đề cố định, luôn xuất ra file nhưng không hiện trong hộp chọn cột (vd. cột ID dùng để nhập lại). */
    public static <T> ExcelColumn<T> hidden(String header,
                                            Function<T, Object> getter,
                                            BiConsumer<T, String> setter) {
        return new ExcelColumn<>(header, null, null, null, true, false, true, ColType.TEXT, getter, setter);
    }

    // ── i18n ─────────────────────────────────────────────────────────────────

    public static <T> ExcelColumn<T> readOnlyI18n(String headerKey, Function<T, Object> getter) {
        return new ExcelColumn<>(null, headerKey, null, null, true, false, false, ColType.TEXT, getter, null);
    }

    public static <T> ExcelColumn<T> readOnlyI18n(String headerKey, String group,
                                                   Function<T, Object> getter) {
        return new ExcelColumn<>(null, headerKey, null, group, true, false, false, ColType.TEXT, getter, null);
    }

    /** readOnly với ColType tuỳ chỉnh (MONEY, DECIMAL, INTEGER). */
    public static <T> ExcelColumn<T> readOnlyI18n(String headerKey, String group,
                                                   ColType colType, Function<T, Object> getter) {
        return new ExcelColumn<>(null, headerKey, null, group, true, false, false, colType, getter, null);
    }

    /** Hidden: luôn export ra file nhưng không hiện trong dialog chọn cột. */
    public static <T> ExcelColumn<T> hiddenI18n(String headerKey, Function<T, Object> getter) {
        return new ExcelColumn<>(null, headerKey, null, null, true, false, true, ColType.TEXT, getter, null);
    }

    /** Hidden importable: luôn export + đọc khi import nhưng không hiện trong dialog. */
    public static <T> ExcelColumn<T> hiddenI18n(String headerKey, Function<T, Object> getter,
                                                 BiConsumer<T, String> setter) {
        return new ExcelColumn<>(null, headerKey, null, null, true, false, true, ColType.TEXT, getter, setter);
    }

    public static <T> ExcelColumn<T> ofI18n(String headerKey,
                                             Function<T, Object> getter,
                                             BiConsumer<T, String> setter) {
        return new ExcelColumn<>(null, headerKey, null, null, true, false, false, ColType.TEXT, getter, setter);
    }

    public static <T> ExcelColumn<T> ofI18n(String headerKey, ColType colType,
                                             Function<T, Object> getter,
                                             BiConsumer<T, String> setter) {
        return new ExcelColumn<>(null, headerKey, null, null, true, false, false, colType, getter, setter);
    }

    public static <T> ExcelColumn<T> ofI18n(String headerKey, String group,
                                             boolean defaultVisible, boolean required,
                                             Function<T, Object> getter,
                                             BiConsumer<T, String> setter) {
        return new ExcelColumn<>(null, headerKey, null, group, defaultVisible, required, false, ColType.TEXT, getter, setter);
    }

    public static <T> ExcelColumn<T> ofI18n(String headerKey, String group, boolean defaultVisible,
                                             Function<T, Object> getter,
                                             BiConsumer<T, String> setter) {
        return new ExcelColumn<>(null, headerKey, null, group, defaultVisible, false, false, ColType.TEXT, getter, setter);
    }

    // ── Accessors ─────────────────────────────────────────────────────────────

    public String getHeader()         { return header; }
    public String getHeaderKey()      { return headerKey; }
    public String getColumnKey()      { return columnKey; }
    public String getGroup()          { return group; }
    public boolean isDefaultVisible() { return defaultVisible; }
    public boolean isRequired()       { return required; }
    public boolean isHidden()         { return hidden; }
    public ColType getColType()       { return colType; }
    public boolean isI18n()           { return headerKey != null; }
    public Object getValue(T row)     { return getter.apply(row); }
    public boolean isImportable()     { return setter != null; }

    public void applyValue(T row, String rawValue) {
        if (setter != null) setter.accept(row, rawValue);
    }
}
