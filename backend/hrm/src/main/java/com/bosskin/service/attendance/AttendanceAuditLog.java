package com.bosskin.service.attendance;

import com.bosskin.audit.AuditService;
import com.bosskin.entity.attendance.Attendance;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Nhật ký thao tác trên bảng công (một nơi ghi để các service Chấm công cùng dạng). */
@Component
@RequiredArgsConstructor
public class AttendanceAuditLog {

    private final AuditService audit;

    public void log(String action, Attendance att, Object detail) {
        audit.log(action).entity("ATTENDANCE", att.getId())
            .summary(att.getEmployee().getFullName() + " · " + att.getDate()
                + (att.getStatus() != null ? " · " + att.getStatus() : ""))
            .detail(detail != null ? detail : AuditService.map(
                "employeeId", att.getEmployee().getId(), "date", att.getDate(), "status", att.getStatus(),
                "dayHours", att.getSnapDayHours(), "dayOt", att.getSnapDayOt(),
                "nightHours", att.getSnapNightHours(), "nightOt", att.getSnapNightOt()))
            .save();
    }
}
