package com.bosskin.service.timeclock;

import com.bosskin.core.CompanyFeatures;
import com.bosskin.core.HrmCompany;
import com.bosskin.core.PunchPhotoCodec;
import com.bosskin.dto.storage.StorageLinkDTO;
import com.bosskin.entity.attendance.Attendance;
import com.bosskin.entity.company.Company;
import com.bosskin.entity.employee.Employee;
import com.bosskin.entity.account.User;
import com.bosskin.repository.attendance.AttendanceRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import com.bosskin.service.company.DeptScopeService;
import com.bosskin.service.storage.DocumentStorageService;
import com.bosskin.service.attendance.FaceService;
import com.bosskin.service.storage.StorageNames;

/**
 * Ảnh chụp lúc chấm công bằng khuôn mặt (V91, mức 1). Ảnh lưu ở kho tệp riêng tư (loại {@link #CATEGORY}), dòng công chỉ giữ khoá tệp;
 * chỉ người có FACE_MANAGE và xem được nhân viên đó (phạm vi phòng ban của ATTENDANCE_VIEW) lấy được link ký; mỗi lần xem ghi nhật ký.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PunchPhotoService {

    public static final String CATEGORY = "ATT_PHOTO";

    private final DocumentStorageService storage;
    private final AttendanceRepository attendanceRepository;
    private final DeptScopeService deptScopeService;
    private final FaceService faceService;
    private final com.bosskin.audit.AuditService audit;

    /** Công ty đang lưu ảnh: chấm công khuôn mặt đang dùng + công tắc ảnh bật. */
    public boolean active(Company company) {
        return faceService.active(company) && HrmCompany.of(company).isPunchPhotoEnabled();
    }

    /**
     * Lưu ảnh gửi kèm lượt chấm; trả khoá tệp hoặc null (công ty không bật / không gửi ảnh). Ảnh sai định dạng / quá lớn → 400.
     * Lỗi kho tệp (S3) không chặn chấm công: ghi log, bỏ ảnh.
     */
    public String save(Employee employee, User user, String photoBase64, boolean in) {
        Company company = employee.getCompany();
        if (photoBase64 == null || !active(company)) return null;
        byte[] jpeg = PunchPhotoCodec.decode(photoBase64);
        if (jpeg == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.punch_photo.invalid");
        try {
            return storage.store(company.getId(), jpeg, com.bosskin.service.storage.StorageNames.build("punch", employee.getEmployeeCode(), com.bosskin.core.CompanyZone.now(), in ? "in" : "out", "jpg"), "image/jpeg",
                CATEGORY, user == null ? null : user.getId());
        } catch (RuntimeException e) {
            log.warn("Không lưu được ảnh chấm công của nhân viên {}: {}", employee.getId(), e.getClass().getSimpleName());
            return null;
        }
    }

    /** Link ký (5 phút) tới ảnh lượt chấm vào ({@code in}) hoặc ra. */
    @Transactional
    public StorageLinkDTO link(User user, Long attendanceId, boolean in) {
        if (user == null || !user.hasPermission("FACE_MANAGE"))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        CompanyFeatures.require(user, CompanyFeatures.FACE_PUNCH);
        Attendance a = attendanceRepository.findByIdAndCompanyId(attendanceId, user.getCompany().getId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.attendance.not_found"));
        var scope = deptScopeService.resolvedScopes(user.getId(), "ATTENDANCE_VIEW");
        if (!scope.isEmpty() && !scope.contains(a.getEmployee().getDepartment().getId()))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        String key = in ? a.getCheckInPhotoKey() : a.getCheckOutPhotoKey();
        if (key == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "error.punch_photo.not_found");
        audit.log("ATT_PHOTO_VIEW").entity("ATTENDANCE", a.getId()).summary(a.getEmployee().getEmployeeCode() + "|" + (in ? "in" : "out")).save();
        return storage.link(key, "punch.jpg", "image/jpeg");
    }
}
