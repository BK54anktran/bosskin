package com.bosskin.entity.timeclock;
import com.bosskin.entity.BaseEntity;
import com.bosskin.entity.company.Company;
import com.bosskin.entity.employee.Employee;


import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Lượt quẹt thô từ máy chấm công (V59). Giữ lại mọi lượt để xử lý lại khi gán mã / mở khoá kỳ; không xoá.
 * {@code punchedAt} là giờ địa phương của công ty (máy gửi giờ không kèm múi giờ).
 */
@Entity
@Table(name = "timeclock_punches")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class TimeclockPunch extends BaseEntity {

    /** APPLIED: đã ghi vào dòng công; DUPLICATE: quẹt lặp; UNMAPPED: mã chưa gán cho nhân viên; REJECTED: không ghi được (reason). */
    public enum Status { APPLIED, DUPLICATE, UNMAPPED, REJECTED }

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "device_id", nullable = false)
    private TimeclockDevice device;

    @Column(nullable = false, length = 32)
    private String code;

    @Column(name = "punched_at", nullable = false)
    private LocalDateTime punchedAt;

    @Column(length = 255)
    private String raw;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "employee_id")
    private Employee employee;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status;

    /** Mã lỗi {@code error.timeclock.*} khi bị từ chối. */
    @Column(length = 60)
    private String reason;

    @Column(name = "attendance_id")
    private Long attendanceId;

    /** V62: mã bản ghi do nguồn cấp (nếu có) — chống trùng không chỉ dựa vào giờ. */
    @Column(name = "source_ref", length = 64)
    private String sourceRef;

    /** V62: loại sự kiện nguồn (chỉ tham khảo; hướng vào / ra của máy không được tin). */
    @Column(name = "source_type", length = 20)
    private String sourceType;

    /** V62: mã thiết bị nguồn khi một nguồn gộp nhiều máy. */
    @Column(name = "source_device", length = 64)
    private String sourceDevice;
}
