package com.bosskin.entity.workflow;

import jakarta.persistence.*;
import lombok.*;

/** Người được duyệt đơn ở một bước (V52); chỉ giữ dòng của bước hiện tại và các bước đã qua. */
@Entity
@Table(name = "workflow_approvers")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class WorkflowApprover {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "request_id", nullable = false)
    private Long requestId;

    @Column(name = "step_index", nullable = false)
    private int stepIndex;

    @Column(name = "user_id", nullable = false)
    private Long userId;
}
