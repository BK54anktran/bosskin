package com.bosskin.dto.company;

import lombok.Getter;
import lombok.Setter;

/**
 * System admin sửa thông tin công ty. Mã công ty không đổi được: gửi {@code code} khác mã hiện tại
 * → 400 error.company.code_immutable (gửi đúng mã cũ hoặc bỏ trống thì bỏ qua).
 */
@Getter @Setter
public class UpdateCompanyRequest {
    private String name;
    private String code;
    private String domain;
    private String address;
    private String phone;
    private String companyEmail;
    /** V57: ACTIVE (đang sử dụng) | TRIAL (dùng thử). Không gửi = giữ nguyên. */
    private com.bosskin.entity.company.Company.Plan plan;
    /** V57: ngày hết hạn dùng thử (còn dùng được hết ngày đó); chỉ có nghĩa khi TRIAL. Gửi plan=TRIAL mà không có ngày → giữ ngày cũ. */
    private java.time.LocalDate trialExpiresAt;
    /** V79: ngày sử dụng đến (chỉ có nghĩa khi ACTIVE); chỉ ghi khi {@link #activeUntilSet} = true (null = xoá ngày). */
    private java.time.LocalDate activeUntil;
    private boolean activeUntilSet;
    /** V26: tính năng BẬT (core/CompanyFeatures.ALL); không gửi = giữ nguyên. Ưu tiên hơn {@code modules}. */
    private java.util.List<String> features;
    /** V74: module BẬT (mã module, vd. HRM, SALES); không gửi = giữ nguyên. */
    private java.util.List<String> appModules;
    /** V24 (tương thích): gói chức năng BẬT; chỉ dùng khi không gửi {@code features}. */
    private java.util.List<String> modules;
    /** V117: số bảng dữ liệu tuỳ biến tối đa (0–200); không gửi = giữ nguyên. */
    private Integer customTableLimit;
}
