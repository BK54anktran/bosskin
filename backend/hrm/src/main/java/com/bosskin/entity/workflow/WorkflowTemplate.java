package com.bosskin.entity.workflow;
import com.bosskin.entity.BaseEntity;


import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;

/** Mẫu đơn do công ty tự dựng (V52): các ô nhập + chuỗi duyệt, lưu JSON (xem {@code WorkflowDTO.FieldDef / StepDef}). */
@Entity
@Table(name = "workflow_templates")
@SQLDelete(sql = "UPDATE workflow_templates SET deleted = true WHERE id = ?")
@SQLRestriction("deleted = false")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class WorkflowTemplate extends BaseEntity {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(length = 500)
    private String description;

    @Column(name = "fields_json", nullable = false, columnDefinition = "mediumtext")
    private String fieldsJson;

    @Column(name = "steps_json", nullable = false, columnDefinition = "mediumtext")
    private String stepsJson;

    @Column(nullable = false)
    @Builder.Default
    private boolean active = true;

    /** JSON mảng id vai trò được gửi đơn / được xem đơn; NULL hoặc rỗng = không giới hạn thêm. */
    @Column(name = "submit_role_ids", length = 500)
    private String submitRoleIds;

    @Column(name = "view_role_ids", length = 500)
    private String viewRoleIds;

    /** Tăng mỗi lần sửa; đơn đã gửi giữ bản mẫu cũ. */
    @Column(nullable = false)
    @Builder.Default
    private int version = 1;

    @Column(nullable = false)
    @Builder.Default
    private boolean deleted = false;

    @Column(name = "created_by")
    private Long createdBy;
}
