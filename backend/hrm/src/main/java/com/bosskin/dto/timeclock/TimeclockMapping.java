package com.bosskin.dto.timeclock;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

/**
 * Cách đọc dữ liệu của máy chấm công loại chung (V60): công ty tự khai báo, không cần viết code cho từng hãng.
 * Một cấu hình dùng được cho cả dữ liệu máy đẩy qua HTTP lẫn file nhập.
 *
 * <ul>
 *   <li>{@code JSON}: {@code recordsPath} = đường dẫn tới mảng bản ghi (trống = gốc là mảng, hoặc một bản ghi);
 *       {@code codeField} / {@code timeField} / {@code dateField} = đường dẫn chấm ({@code a.b.0.c}) trong từng bản ghi.</li>
 *   <li>{@code CSV}: văn bản có dòng, ngăn cách bằng {@code delimiter} ({@code WS} = khoảng trắng / tab); các trường là tên cột
 *       ở dòng tiêu đề hoặc số thứ tự cột (từ 1) khi {@code hasHeader = false}. File Excel đọc sheet đầu như CSV.</li>
 *   <li>{@code QUERY}: máy gửi từng lượt qua tham số URL / form; các trường là tên tham số.</li>
 * </ul>
 *
 * {@code timeFormat}: {@code ISO} (có hoặc không có múi giờ, cho phép dấu cách thay chữ T), {@code EPOCH_S}, {@code EPOCH_MS},
 * hoặc mẫu {@code DateTimeFormatter} (vd. {@code dd/MM/yyyy HH:mm:ss}). Có {@code dateField} thì ghép "ngày giờ" rồi mới đọc.
 * Mở rộng để map được mọi dòng máy: {@code filters} (chỉ nhận bản ghi thoả TẤT CẢ điều kiện; bản ghi không thoả bị bỏ qua, không tính là lỗi),
 * {@code codeFallbackFields} (đường dẫn / cột dự phòng khi {@code codeField} trống), {@code codeStripLeadingZeros}, {@code codePrefix},
 * {@code codeSuffix} (đưa mã trên máy về đúng "Mã chấm công" của nhân viên). Không dùng biểu thức chính quy (cổng nhận dữ liệu công khai).
 * {@code timeZone}: múi giờ của giờ trong dữ liệu khi giá trị không tự mang múi giờ — {@code COMPANY} (mặc định), {@code UTC},
 * tên IANA hoặc độ lệch ({@code +07:00}); giờ luôn được đổi về giờ địa phương của công ty.
 */
@Getter @Setter @NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class TimeclockMapping {
    public static final String JSON = "JSON";
    public static final String CSV = "CSV";
    public static final String QUERY = "QUERY";
    /** XML: {@code recordsPath} = đường dẫn chấm tới phần tử lặp (gồm tên phần tử gốc), trường = đường dẫn chấm tới phần tử con hoặc {@code @thuộc_tính}. */
    public static final String XML = "XML";
    /** Văn bản tự do: {@code textLayout} FIXED (trường là khoảng ký tự {@code a-b}, từ 1) hoặc KEYVALUE (mỗi dòng gồm các cặp {@code khoá=giá trị} ngăn bởi {@code delimiter}). */
    public static final String TEXT = "TEXT";
    public static final String FIXED = "FIXED";
    public static final String KEYVALUE = "KEYVALUE";

    private String format;
    private String recordsPath;
    private String codeField;
    private String timeField;
    private String dateField;
    private String delimiter;
    private Boolean hasHeader;
    /** Chỉ dùng với {@code TEXT}: {@code FIXED} | {@code KEYVALUE} (mặc định). */
    private String textLayout;
    private String timeFormat;
    private String timeZone;
    private List<Filter> filters;
    private List<String> codeFallbackFields;
    private Boolean codeStripLeadingZeros;
    private String codePrefix;
    private String codeSuffix;

    /** Điều kiện lọc bản ghi: {@code op} = EQ | NE | IN | NOT_IN | EXISTS | NOT_EXISTS (so chữ không phân biệt hoa thường, đã bỏ khoảng trắng hai đầu). */
    @Getter @Setter @NoArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Filter {
        private String field;
        private String op;
        private String value;
        private List<String> values;
    }
}
