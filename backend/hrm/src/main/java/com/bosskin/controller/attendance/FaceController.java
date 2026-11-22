package com.bosskin.controller.attendance;

import com.bosskin.core.CompanyFeatures;
import com.bosskin.dto.attendance.FaceDTO;
import com.bosskin.entity.employee.Employee;
import com.bosskin.entity.account.User;
import com.bosskin.repository.employee.EmployeeRepository;
import com.bosskin.service.company.DeptScopeService;
import com.bosskin.service.attendance.FaceService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import com.bosskin.service.timeclock.PunchPhotoService;

/** Mẫu khuôn mặt chấm công (V89). API KHÔNG bao giờ trả vector. */
@RestController
@RequestMapping("/api/v1/face")
@RequiredArgsConstructor
public class FaceController {

    private final FaceService faceService;
    private final EmployeeRepository employeeRepository;

    private Employee self(User user) {
        if (user == null || user.getEmployeeId() == null)
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "error.user.employee_not_linked");
        return employeeRepository.findById(user.getEmployeeId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.employee.not_found"));
    }

    private static void need(User user, String perm) {
        if (user == null || !user.hasPermission(perm))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
    }

    @GetMapping("/me")
    public FaceDTO.Status status(@AuthenticationPrincipal User user) {
        need(user, "FACE_SELF");
        return faceService.status(self(user));
    }

    @PutMapping("/me")
    public FaceDTO.Status enroll(@AuthenticationPrincipal User user, @RequestBody FaceDTO.EnrollRequest req) {
        need(user, "FACE_SELF");
        return faceService.enroll(self(user), req);
    }

    @DeleteMapping("/me")
    public ResponseEntity<Void> deleteMine(@AuthenticationPrincipal User user) {
        need(user, "FACE_SELF");
        faceService.delete(self(user), "self");
        return ResponseEntity.noContent().build();
    }

    /** Quản lý xoá mẫu của nhân viên khác (cần xem được nhân viên đó theo phạm vi phòng ban). */
    @DeleteMapping("/{employeeId}")
    public ResponseEntity<Void> deleteOf(@AuthenticationPrincipal User user, @PathVariable Long employeeId) {
        need(user, "FACE_MANAGE");
        CompanyFeatures.require(user, CompanyFeatures.FACE_PUNCH);
        Employee e = employeeRepository.findByIdAndCompanyId(employeeId, user.getCompany().getId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.employee.not_found"));
        var scope = deptScope.resolvedScopes(user.getId(), "ATTENDANCE_VIEW");
        if (!scope.isEmpty() && !scope.contains(e.getDepartment().getId()))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        faceService.delete(e, "manager");
        return ResponseEntity.noContent().build();
    }

    /** Link ký (5 phút) tới ảnh chụp lúc chấm công (V91). Cần FACE_MANAGE + xem được nhân viên đó. */
    @GetMapping("/photos/{attendanceId}")
    public com.bosskin.dto.storage.StorageLinkDTO photo(@AuthenticationPrincipal User user, @PathVariable Long attendanceId,
                                                @RequestParam(defaultValue = "in") String type) {
        return punchPhotoService.link(user, attendanceId, !"out".equals(type));
    }

    private final DeptScopeService deptScope;
    private final com.bosskin.service.timeclock.PunchPhotoService punchPhotoService;
}
