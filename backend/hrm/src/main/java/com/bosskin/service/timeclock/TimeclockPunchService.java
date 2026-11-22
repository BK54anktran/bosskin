package com.bosskin.service.timeclock;

import com.bosskin.entity.attendance.Attendance;
import com.bosskin.entity.company.Company;
import com.bosskin.entity.employee.Employee;
import com.bosskin.entity.timeclock.TimeclockDevice;
import com.bosskin.entity.timeclock.TimeclockPunch;
import com.bosskin.repository.attendance.AttendanceRepository;
import com.bosskin.repository.employee.EmployeeRepository;
import com.bosskin.repository.timeclock.TimeclockDeviceRepository;
import com.bosskin.repository.timeclock.TimeclockPunchRepository;
import com.bosskin.service.attendance.AttendancePunchService.ShiftTarget;
import com.bosskin.service.attendance.AttendancePunchService.Slot;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import com.bosskin.service.attendance.AttendancePunchService;
import com.bosskin.service.attendance.PeriodLockService;

/**
 * Lượt quẹt từ máy chấm công → dòng công (V59). Nhận một lượt, lưu thô, rồi ghép vào công bằng đúng luật chọn ca của
 * chấm công bằng app ({@link AttendancePunchService}). Hướng vào / ra của máy không được tin: có dòng công đang mở thì
 * là chấm ra, không thì chấm vào ca đang trong khung giờ.
 *
 * <p>Mỗi lượt chạy một giao dịch riêng (READ_COMMITTED, khoá dòng nhân viên): một dòng lỗi không làm hỏng cả lô, hai máy
 * đẩy cùng lúc không cùng ghi vào một dòng công. Lượt không ghi được không ném lỗi mà được lưu với trạng thái + lý do
 * để quản lý xem và xử lý lại.
 */
@Service
@RequiredArgsConstructor
public class TimeclockPunchService {

    /** Hai lượt cách nhau chưa tới ngần này giây của cùng nhân viên: lượt sau là quẹt lặp. */
    public static final int DEBOUNCE_SECONDS = 120;
    /** Giờ quẹt vượt giờ máy chủ quá ngần này phút bị từ chối (đồng hồ máy sai). */
    public static final int FUTURE_TOLERANCE_MINUTES = 5;

    private final TimeclockPunchRepository punchRepo;
    private final TimeclockDeviceRepository deviceRepo;
    private final EmployeeRepository employeeRepo;
    private final AttendanceRepository attendanceRepo;
    private final AttendancePunchService punchService;
    private final PeriodLockService periodLockService;
    private final Clock clock;

    /**
     * Một lượt quẹt đã chuẩn hoá từ bất kỳ nguồn nào (V62). {@code at} là giờ địa phương của công ty; các trường {@code source*} tuỳ chọn.
     */
    public record Incoming(String code, LocalDateTime at, String raw, String sourceRef, String sourceType, String sourceDevice) {
        public Incoming(String code, LocalDateTime at, String raw) { this(code, at, raw, null, null, null); }
    }

    /**
     * Như {@link #ingest(Long, Incoming)} cho nguồn chỉ có mã + giờ + chuỗi gốc. Có giao dịch riêng: lời gọi nội bộ bên dưới
     * không đi qua proxy nên không tự mở giao dịch.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW, isolation = Isolation.READ_COMMITTED)
    public TimeclockPunch.Status ingest(Long deviceId, String code, LocalDateTime at, String raw) {
        return ingest(deviceId, new Incoming(code, at, raw));
    }

    /**
     * Nhận một lượt từ máy. Trả null nếu lượt này (máy, mã, giờ — hoặc máy, mã bản ghi nguồn) đã có: nguồn gửi lại thì bỏ qua, không đổi gì.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW, isolation = Isolation.READ_COMMITTED)
    public TimeclockPunch.Status ingest(Long deviceId, Incoming in) {
        String code = in.code();
        LocalDateTime at = in.at();
        TimeclockDevice device = deviceRepo.findById(deviceId).orElse(null);
        if (device == null) return null;
        String ref = clip(in.sourceRef(), 64);
        if (punchRepo.existsByDeviceIdAndCodeAndPunchedAt(deviceId, code, at)) return null;
        if (ref != null && punchRepo.existsByDeviceIdAndSourceRef(deviceId, ref)) return null;
        Company company = device.getCompany();
        String raw = in.raw();
        TimeclockPunch p = TimeclockPunch.builder()
            .company(company).device(device).code(code).punchedAt(at)
            .raw(raw == null ? null : raw.substring(0, Math.min(raw.length(), 255)))
            .sourceRef(ref).sourceType(clip(in.sourceType(), 20)).sourceDevice(clip(in.sourceDevice(), 64))
            .status(TimeclockPunch.Status.REJECTED).build();
        if (beforeAccept(p)) {
            reject(p, "before_accept_from");
        } else {
            Employee emp = employeeRepo.findByCompanyIdAndTimeclockCode(company.getId(), code).orElse(null);
            if (emp == null) {
                p.setStatus(TimeclockPunch.Status.UNMAPPED);
            } else {
                p = punchRepo.save(p);   // cần id để loại chính nó khi dò quẹt lặp
                apply(p, emp, company);
            }
        }
        punchRepo.save(p);
        if (device.getLastPunchAt() == null || at.isAfter(device.getLastPunchAt())) {
            device.setLastPunchAt(at);
            deviceRepo.save(device);
        }
        return p.getStatus();
    }

    /**
     * Xử lý lại một lượt chưa ghi được (bị từ chối hoặc chưa gán mã) — sau khi gán mã, mở khoá kỳ, bổ sung ca…
     * Trả trạng thái mới; null nếu lượt không còn ở trạng thái xử lý lại được.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW, isolation = Isolation.READ_COMMITTED)
    public TimeclockPunch.Status reprocess(Long punchId) {
        TimeclockPunch p = punchRepo.findById(punchId).orElse(null);
        if (p == null || (p.getStatus() != TimeclockPunch.Status.REJECTED && p.getStatus() != TimeclockPunch.Status.UNMAPPED)) {
            return null;
        }
        Company company = p.getCompany();
        Employee emp = employeeRepo.findByCompanyIdAndTimeclockCode(company.getId(), p.getCode()).orElse(null);
        if (beforeAccept(p)) {
            reject(p, "before_accept_from");   // đọc lại ngày nhận của máy: hạ ngày này rồi xử lý lại thì lịch sử mới được ghi
        } else if (emp == null) {
            p.setEmployee(null);
            p.setStatus(TimeclockPunch.Status.UNMAPPED);
            p.setReason(null);
        } else {
            apply(p, emp, company);
        }
        punchRepo.save(p);
        return p.getStatus();
    }

    private static String clip(String v, int max) {
        return v == null || v.isBlank() ? null : v.trim().substring(0, Math.min(v.trim().length(), max));
    }

    private void apply(TimeclockPunch p, Employee emp, Company company) {
        p.setEmployee(emp);
        employeeRepo.lockById(emp.getId());   // nối tiếp các lượt cùng nhân viên từ nhiều máy / nhiều lô
        LocalDateTime at = p.getPunchedAt();
        if (emp.getStatus() == Employee.Status.INACTIVE) { reject(p, "employee_inactive"); return; }
        if (at.isAfter(LocalDateTime.now(clock).plusMinutes(FUTURE_TOLERANCE_MINUTES))) { reject(p, "time_in_future"); return; }
        if (punchRepo.existsAppliedNear(emp.getId(), p.getId() == null ? -1L : p.getId(),
                at.minusSeconds(DEBOUNCE_SECONDS - 1), at.plusSeconds(DEBOUNCE_SECONDS - 1))) {
            p.setStatus(TimeclockPunch.Status.DUPLICATE);
            p.setReason(null);
            return;
        }
        ShiftTarget target = punchService.findCheckOutTarget(emp, company, at);
        boolean isOut = target != null;
        if (target == null) target = punchService.findCheckInTarget(emp, company, at);
        if (target == null) { reject(p, noTargetReason(emp, company, at)); return; }
        Attendance att = target.attendance();
        if (att.isApproved()) { reject(p, "already_approved"); return; }
        // Quẹt sát sau lúc chấm vào (kể cả chấm vào bằng app hoặc máy khác) là quẹt lặp, không phải chấm ra
        if (isOut && att.getCheckIn() != null && at.isBefore(att.getCheckIn().plusSeconds(DEBOUNCE_SECONDS))) {
            p.setStatus(TimeclockPunch.Status.DUPLICATE);
            p.setReason(null);
            return;
        }
        if (periodLockService.isLocked(company.getId(), att.getDate())) { reject(p, "period_locked"); return; }
        if (isOut) {
            att.setCheckOut(at);
        } else {
            att.setCheckIn(at);
            att.setStatus(punchService.checkInStatus(emp, target, at));
        }
        att = attendanceRepo.save(att);
        p.setStatus(TimeclockPunch.Status.APPLIED);
        p.setReason(null);
        p.setAttendanceId(att.getId());
    }

    /** Vì sao không chọn được ca / dòng công cho lượt này. */
    private String noTargetReason(Employee emp, Company company, LocalDateTime at) {
        List<Slot> slots = punchService.candidateSlots(emp, company, at.toLocalDate());
        if (slots.isEmpty()) return "no_shift";
        for (Slot sl : slots) {
            if (at.isBefore(sl.checkInFrom()) || at.isAfter(sl.checkOutTo())) continue;
            Attendance existing = punchService.findExistingAttendance(emp, sl.workDate(), sl.sa());
            if (existing != null && existing.getCheckIn() != null && existing.getCheckOut() != null) return "already_punched";
        }
        return "outside_window";
    }

    /** Lượt quẹt trước ngày máy bắt đầu nhận dữ liệu (đọc từ máy mỗi lần, nên đổi ngày nhận rồi xử lý lại là có hiệu lực). */
    private static boolean beforeAccept(TimeclockPunch p) {
        return p.getPunchedAt().toLocalDate().isBefore(p.getDevice().getAcceptFrom());
    }

    private static void reject(TimeclockPunch p, String reason) {
        p.setStatus(TimeclockPunch.Status.REJECTED);
        p.setReason("error.timeclock." + reason);
        p.setAttendanceId(null);
    }
}
