package com.bosskin.entity.attendance;

import com.bosskin.entity.BaseEntity;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * V101: một ghi chú lúc chấm công (lượt vào hoặc ra của một dòng công) đã được xử lý.
 * {@code noteSnapshot} = chữ ghi chú lúc xử lý; ghi chú đổi sau đó (chấm lại) thì dấu không còn áp.
 */
@Entity
@Table(name = "attendance_note_handlings")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class AttendanceNoteHandling extends BaseEntity {

    public enum Kind { CHECK_IN, CHECK_OUT }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "attendance_id", nullable = false)
    private Long attendanceId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Kind kind;

    @Column(name = "note_snapshot", nullable = false, length = 255)
    private String noteSnapshot;

    @Column(name = "handled_by_user_id", nullable = false)
    private Long handledByUserId;

    @Column(name = "handled_by_name", nullable = false, length = 150)
    private String handledByName;

    @Column(name = "handled_at", nullable = false)
    private LocalDateTime handledAt;

    @Column(name = "handle_note", length = 500)
    private String handleNote;
}
