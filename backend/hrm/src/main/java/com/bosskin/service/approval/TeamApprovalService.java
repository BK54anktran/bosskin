package com.bosskin.service.approval;

import com.bosskin.audit.AuditService;
import com.bosskin.dto.approval.TeamApprovalDTO;
import com.bosskin.entity.company.Company;
import com.bosskin.entity.employee.Employee;
import com.bosskin.entity.account.User;
import com.bosskin.repository.company.CompanyRepository;
import com.bosskin.repository.employee.EmployeeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import com.bosskin.service.attendance.AttendanceRequestService;
import com.bosskin.service.leave.LeaveService;
import com.bosskin.service.shift.ShiftSwapService;

/**
 * Bước K — quản lý trực tiếp duyệt bước 1 đơn nghỉ / sửa công / đổi ca của cấp dưới.
 * Không cần quyền duyệt: quyền đến từ quan hệ quản lý (employees.manager_id) khi công ty bật MANAGER_THEN_HR.
 * HR (người có quyền duyệt + phạm vi) duyệt cuối như cũ.
 */
@Service
@RequiredArgsConstructor
public class TeamApprovalService {

    public enum Kind { LEAVE, ATTENDANCE, SWAP }

    private final EmployeeRepository employeeRepository;
    private final CompanyRepository companyRepository;
    private final LeaveService leaveService;
    private final AttendanceRequestService attendanceRequestService;
    private final ShiftSwapService shiftSwapService;
    private final ManagerApprovalService managerApproval;
    private final AuditService audit;

    @Transactional(readOnly = true)
    public TeamApprovalDTO.Response list(User user) {
        boolean enabled = enabled(user);
        List<Long> reports = reportIds(user);
        if (!enabled || reports.isEmpty()) {
            return TeamApprovalDTO.Response.builder().enabled(enabled).reportCount(reports.size())
                .leaves(List.of()).attendances(List.of()).swaps(List.of()).build();
        }
        // V26: tính năng công ty đang tắt → bỏ loại đơn đó
        java.util.Set<String> off = companyRepository.findById(user.getCompany().getId())
            .map(com.bosskin.entity.company.Company::disabledFeatureSet).orElse(java.util.Set.of());
        return TeamApprovalDTO.Response.builder()
            .enabled(true).reportCount(reports.size())
            .leaves(off.contains(com.bosskin.core.CompanyFeatures.LEAVE_BASIC) ? List.of() : leaveService.pendingForEmployees(reports).stream()
                .filter(r -> r.getManagerApprovedAt() == null).toList())
            .attendances(off.contains(com.bosskin.core.CompanyFeatures.ATT_REQUEST) ? List.of() : attendanceRequestService.pendingForEmployees(reports).stream()
                .filter(r -> r.getManagerApprovedAt() == null).toList())
            .swaps(off.contains(com.bosskin.core.CompanyFeatures.SHIFT_SWAP) ? List.of() : shiftSwapService.pendingForEmployees(reports).stream()
                .filter(r -> r.getManagerApprovedAt() == null).toList())
            .build();
    }

    @Transactional(readOnly = true)
    public TeamApprovalDTO.Count count(User user) {
        TeamApprovalDTO.Response r = list(user);
        return TeamApprovalDTO.Count.builder().enabled(r.isEnabled()).reportCount(r.getReportCount())
            .count(r.getLeaves().size() + r.getAttendances().size() + r.getSwaps().size()).build();
    }

    @Transactional
    public Object process(User user, String kindStr, Long id, boolean approve, String note) {
        Kind kind = parseKind(kindStr);
        com.bosskin.core.CompanyFeatures.require(companyRepository.findById(user.getCompany().getId()).orElse(null), switch (kind) {
            case LEAVE -> com.bosskin.core.CompanyFeatures.LEAVE_BASIC;
            case ATTENDANCE -> com.bosskin.core.CompanyFeatures.ATT_REQUEST;
            case SWAP -> com.bosskin.core.CompanyFeatures.SHIFT_SWAP;
        });
        Object result = switch (kind) {
            case LEAVE -> approve ? leaveService.managerApprove(id, user, note) : leaveService.managerReject(id, user, note);
            case ATTENDANCE -> approve ? attendanceRequestService.managerApprove(id, user, note)
                : attendanceRequestService.managerReject(id, user, note);
            case SWAP -> approve ? shiftSwapService.managerApprove(user, id, note) : shiftSwapService.managerReject(user, id, note);
        };
        String entity = switch (kind) {
            case LEAVE -> "LEAVE_REQUEST";
            case ATTENDANCE -> "ATTENDANCE_REQUEST";
            case SWAP -> "SHIFT_SWAP";
        };
        audit.log(approve ? "MANAGER_APPROVE" : "MANAGER_REJECT").entity(entity, id)
            .summary(kind.name() + " #" + id)
            .detail(AuditService.map("kind", kind.name(), "note", note))
            .save();
        return result;
    }

    private boolean enabled(User user) {
        Company c = companyRepository.findById(user.getCompanyId()).orElse(null);
        return managerApproval.enabled(c);
    }

    private List<Long> reportIds(User user) {
        if (user.getEmployeeId() == null) return List.of();
        return employeeRepository.findDirectReports(user.getEmployeeId()).stream().map(Employee::getId).toList();
    }

    private static Kind parseKind(String s) {
        try {
            return Kind.valueOf(s.toUpperCase());
        } catch (RuntimeException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.approval.kind_invalid");
        }
    }
}
