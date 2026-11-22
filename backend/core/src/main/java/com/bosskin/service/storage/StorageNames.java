package com.bosskin.service.storage;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Quy ước TÊN HIỂN THỊ của tệp do hệ thống tự sinh (ảnh đính kèm lượt ghi, ảnh đại diện…), ghi ở sổ tệp {@code storage_files.file_name} và dùng làm tên khi tải về:
 * <pre>&lt;loại&gt;_&lt;đối tượng&gt;_&lt;yyyyMMdd-HHmmss&gt;[_&lt;chi tiết&gt;].&lt;đuôi&gt;</pre>
 * Ví dụ {@code punch_TEST00007_20261119-173045_in.jpg}, {@code avatar_12_20261119-173045.png}. Chỉ chữ / số ASCII, '-' và '_' (không dấu cách, không dấu tiếng Việt)
 * nên sắp theo tên thì gom theo loại rồi theo đối tượng rồi theo thời gian. Khoá lưu trong kho vẫn là UUID (không đổi). Tệp do NGƯỜI DÙNG tải lên
 * (tài liệu, chứng từ, thư mục công ty) giữ tên gốc của người dùng.
 */
public final class StorageNames {

    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

    private StorageNames() {}

    /** @param kind loại (chữ thường), @param subject mã đối tượng (mã người hoặc bản ghi sở hữu…), @param detail chi tiết tuỳ chọn (in / out…), @param ext đuôi không có dấu chấm */
    public static String build(String kind, String subject, LocalDateTime at, String detail, String ext) {
        StringBuilder sb = new StringBuilder(clean(kind, "file").toLowerCase(Locale.ROOT))
            .append('_').append(clean(subject, "na"))
            .append('_').append(at.format(STAMP));
        String d = clean(detail, "");
        if (!d.isEmpty()) sb.append('_').append(d);
        return sb.append('.').append(extOf(ext)).toString();
    }

    /** Đuôi (không có dấu chấm) lấy từ tên tệp gốc có dấu chấm; chỉ nhận chữ / số ≤ 5 ký tự, không thì {@code fallback}. */
    public static String extOf(String fileNameOrExt, String fallback) {
        String s = fileNameOrExt == null ? "" : fileNameOrExt.trim();
        int dot = s.lastIndexOf('.');
        String e = dot >= 0 ? s.substring(dot + 1).toLowerCase(Locale.ROOT) : "";
        return e.matches("[a-z0-9]{1,5}") ? e : fallback;
    }

    /** Đuôi đã tách sẵn (không có dấu chấm): chỉ nhận chữ / số ≤ 5 ký tự, không thì {@code bin}. */
    private static String extOf(String ext) {
        String e = ext == null ? "" : ext.trim().toLowerCase(Locale.ROOT);
        return e.matches("[a-z0-9]{1,5}") ? e : "bin";
    }

    private static String clean(String s, String fallback) {
        if (s == null) return fallback;
        String c = s.replaceAll("[^A-Za-z0-9-]", "");
        if (c.length() > 40) c = c.substring(0, 40);
        return c.isEmpty() ? fallback : c;
    }
}
