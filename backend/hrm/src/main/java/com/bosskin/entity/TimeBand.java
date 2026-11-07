package com.bosskin.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalTime;

/**
 * Khung giờ tính công của công ty (V38): giờ trong ngày [startTime, endTime), endTime ≤ startTime nghĩa là qua nửa đêm.
 * {@code code} là TÊN BIẾN công thức (không đổi sau khi tạo). Khung không xoá, chỉ ngừng dùng.
 */
@Entity
@Table(name = "time_bands")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class TimeBand extends BaseEntity {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    @Column(nullable = false, length = 30, updatable = false)
    private String code;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(name = "start_time", nullable = false)
    private LocalTime startTime;

    @Column(name = "end_time", nullable = false)
    private LocalTime endTime;

    @Column(name = "sort_order", nullable = false)
    @Builder.Default
    private int sortOrder = 0;

    @Column(nullable = false)
    @Builder.Default
    private boolean active = true;

    /** Phút bắt đầu trong ngày. */
    public int startMinute() { return startTime.getHour() * 60 + startTime.getMinute(); }

    /** Phút kết thúc; luôn &gt; startMinute (qua nửa đêm thì cộng 1440). */
    public int endMinute() {
        int e = endTime.getHour() * 60 + endTime.getMinute();
        return e <= startMinute() ? e + 1440 : e;
    }
}
