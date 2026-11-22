package com.bosskin.entity.workflow;
import com.bosskin.entity.BaseEntity;


import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/** Một đơn theo quy trình tự tạo (V52). Giữ bản chụp mẫu lúc gửi để đổi mẫu không ảnh hưởng đơn đang chạy. */
@Entity
@Table(name = "workflow_requests")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class WorkflowRequest extends BaseEntity {

    public enum Status { PENDING, NEEDS_INFO, APPROVED, REJECTED, CANCELLED, ACTION_FAILED }

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "template_id", nullable = false)
    private Long templateId;

    @Column(name = "template_name", nullable = false, length = 120)
    private String templateName;

    @Column(name = "template_version", nullable = false)
    private int templateVersion;

    @Column(name = "fields_json", nullable = false, columnDefinition = "mediumtext")
    private String fieldsJson;

    @Column(name = "steps_json", nullable = false, columnDefinition = "mediumtext")
    private String stepsJson;

    @Column(name = "requester_user_id", nullable = false)
    private Long requesterUserId;

    @Column(name = "requester_employee_id")
    private Long requesterEmployeeId;

    @Column(name = "requester_name", nullable = false, length = 150)
    private String requesterName;

    @Column(name = "values_json", nullable = false, columnDefinition = "mediumtext")
    private String valuesJson;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private Status status = Status.PENDING;

    @Column(name = "current_step", nullable = false)
    @Builder.Default
    private int currentStep = 0;

    @Column(name = "finished_at")
    private LocalDateTime finishedAt;
}
