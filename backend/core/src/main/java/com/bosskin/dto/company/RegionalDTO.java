package com.bosskin.dto.company;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Cài đặt khu vực của công ty (dùng chung mọi module): tiền tệ + múi giờ. Trường null khi gửi lên = giữ nguyên. */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RegionalDTO {
    /** Mã ISO 4217 trong {@code core/CompanyCurrency} (VND, USD, THB…). */
    private String currencyCode;
    /** Múi giờ IANA (Asia/Ho_Chi_Minh…). */
    private String timezone;
}
