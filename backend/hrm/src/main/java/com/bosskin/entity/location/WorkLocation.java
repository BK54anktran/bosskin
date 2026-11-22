package com.bosskin.entity.location;
import com.bosskin.entity.BaseEntity;
import com.bosskin.entity.company.Company;


import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;

/** Địa điểm làm việc của công ty (V35): nhà, kho, cửa hàng, công trình… — gắn vào phân ca. */
@Entity
@Table(name = "work_locations")
@SQLDelete(sql = "UPDATE work_locations SET deleted = true WHERE id = ?")
@SQLRestriction("deleted = false")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class WorkLocation extends BaseEntity {

    public enum Type { OFFICE, WAREHOUSE, SITE, HOME, OTHER }

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    @Column(nullable = false, length = 20)
    private String code;

    @Column(nullable = false, length = 100)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private Type type = Type.OTHER;

    @Column(length = 255)
    private String address;

    private Double latitude;

    private Double longitude;

    /** Bán kính vùng chấm công quanh toạ độ (mét); chỉ có nghĩa khi có toạ độ. */
    @Column(name = "radius_meters", nullable = false)
    @Builder.Default
    private int radiusMeters = 100;

    @Column(length = 7)
    private String color;

    @Column(length = 255)
    private String note;

    /** V83: địa điểm nhập trực tiếp tại ca (không thuộc danh mục: ẩn khỏi danh sách, Excel, đánh dấu địa điểm đã lưu). */
    @Column(name = "direct_entry", nullable = false)
    @Builder.Default
    private boolean directEntry = false;

    @Column(nullable = false)
    @Builder.Default
    private boolean active = true;

    /** Mã hiển thị: địa điểm nhập trực tiếp không có mã (mã nội bộ chỉ để gộp trùng). */
    public String displayCode() {
        return directEntry ? null : code;
    }

    @Column(nullable = false)
    @Builder.Default
    private boolean deleted = false;
}
