package com.bosskin.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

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
 * {@code timeZone}: múi giờ của giờ trong dữ liệu khi giá trị không tự mang múi giờ — {@code COMPANY} (mặc định), {@code UTC},
 * tên IANA hoặc độ lệch ({@code +07:00}); giờ luôn được đổi về giờ địa phương của công ty.
 */
@Getter @Setter @NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class TimeclockMapping {
    public static final String JSON = "JSON";
    public static final String CSV = "CSV";
    public static final String QUERY = "QUERY";

    private String format;
    private String recordsPath;
    private String codeField;
    private String timeField;
    private String dateField;
    private String delimiter;
    private Boolean hasHeader;
    private String timeFormat;
    private String timeZone;
}
