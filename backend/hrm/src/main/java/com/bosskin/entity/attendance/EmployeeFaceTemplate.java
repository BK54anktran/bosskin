package com.bosskin.entity.attendance;
import com.bosskin.entity.BaseEntity;


import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Mẫu khuôn mặt của nhân viên (V89) — dữ liệu sinh trắc học. {@code template} là vector đặc trưng đã mã hoá AES-GCM
 * bằng khoá riêng {@code FACE_SECRET} (không dùng {@code JWT_SECRET}); {@code keyId} cho biết khoá nào đã mã hoá để xoay khoá.
 * Không bao giờ trả ra API / nhật ký / Excel. Xoá cứng khi người dùng xoá, nhân viên nghỉ việc hoặc công ty bị xoá.
 */
@Entity
@Table(name = "employee_face_templates")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class EmployeeFaceTemplate extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "employee_id", nullable = false)
    private Long employeeId;

    @Column(name = "template", nullable = false, columnDefinition = "TEXT")
    private String template;

    @Column(name = "key_id", nullable = false, length = 20)
    private String keyId;

    @Column(name = "model_version", nullable = false, length = 40)
    private String modelVersion;

    @Column(name = "consent_at", nullable = false)
    private LocalDateTime consentAt;

    @Column(name = "consent_version", nullable = false, length = 20)
    private String consentVersion;
}
