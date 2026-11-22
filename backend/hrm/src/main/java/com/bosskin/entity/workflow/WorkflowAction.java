package com.bosskin.entity.workflow;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/** Lịch sử xử lý của đơn quy trình (V52): gửi, duyệt, từ chối, yêu cầu bổ sung, gửi lại, huỷ. */
@Entity
@Table(name = "workflow_actions")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class WorkflowAction {

    public enum Type { SUBMIT, APPROVE, REJECT, REQUEST_INFO, RESUBMIT, CANCEL, ACTION_DONE, ACTION_FAILED }

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "request_id", nullable = false)
    private Long requestId;

    @Column(name = "step_index", nullable = false)
    private int stepIndex;

    @Column(name = "actor_user_id", nullable = false)
    private Long actorUserId;

    @Column(name = "actor_name", nullable = false, length = 150)
    private String actorName;

    @Enumerated(EnumType.STRING)
    @Column(name = "action", nullable = false, length = 20)
    private Type action;

    @Column(length = 1000)
    private String note;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;
}
