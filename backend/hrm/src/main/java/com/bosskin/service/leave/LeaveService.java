package com.bosskin.service.leave;
import com.bosskin.entity.company.Company;
import com.bosskin.entity.account.User;
import com.bosskin.entity.employee.Employee;
import com.bosskin.entity.leave.LeaveGrant;
import com.bosskin.entity.leave.LeaveRequest;
import com.bosskin.entity.leave.LeaveType;
import com.bosskin.entity.shift.ShiftAssignment;
import com.bosskin.repository.company.CompanyRepository;
import com.bosskin.repository.attendance.AttendanceRepository;
import com.bosskin.repository.employee.EmployeeRepository;
import com.bosskin.repository.leave.LeaveGrantRepository;
import com.bosskin.repository.leave.LeaveLedgerEntryRepository;
import com.bosskin.repository.leave.LeaveRequestRepository;
import com.bosskin.repository.leave.LeaveTypeRepository;
import com.bosskin.repository.shift.ShiftAssignmentRepository;


import com.bosskin.dto.leave.LeaveDTO;
import com.bosskin.entity.*;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.*;
import java.util.stream.Collectors;
import com.bosskin.service.company.DeptScopeService;
import com.bosskin.service.employee.EmployeeNotifier;
import com.bosskin.service.approval.ManagerApprovalService;
import com.bosskin.service.attendance.PeriodLockService;
import com.bosskin.service.calendar.WorkCalendarService;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class LeaveService {

    private final LeaveBalanceService balance;
    private final LeaveTypeService types;
    private final LeaveAccrualService accrual;
    private final EmployeeNotifier employeeNotifier;
    private final LeaveTypeRepository leaveTypeRepository;
    private final PeriodLockService periodLockService;
    private final LeaveGrantRepository leaveGrantRepository;
    private final LeaveLedgerEntryRepository ledgerRepository;
    private final LeaveRequestRepository leaveRequestRepository;
    private final EmployeeRepository employeeRepository;
    private final CompanyRepository companyRepository;
    private final DeptScopeService deptScopeService;
    private final AttendanceRepository attendanceRepository;
    private final ShiftAssignmentRepository shiftAssignmentRepository;
    private final WorkCalendarService workCalendarService;
    private final ManagerApprovalService managerApproval;

    @PersistenceContext
    private EntityManager entityManager;

    public List<LeaveDTO.LeaveRequestResponse> getRequests(User user, String statusStr, Long departmentId) {
        LeaveRequest.Status status = statusStr == null || statusStr.isBlank() ? null : LeaveRequest.Status.valueOf(statusStr.toUpperCase());
        Set<Long> selectedDeptScope = null;
        if (departmentId != null) {
            selectedDeptScope = deptScopeService.expandDepartmentsWithDescendants(Set.of(departmentId));
            if (selectedDeptScope.isEmpty()) return List.of();
        }

        List<LeaveRequest> requests;
        if (isManager(user)) {
            requests = leaveRequestRepository.findByCompanyAndStatus(user.getCompanyId(), status);
        } else {
            Employee self = getEmployeeOrThrow(user);
            if (selectedDeptScope != null && (self.getDepartment() == null || !selectedDeptScope.contains(self.getDepartment().getId()))) {
                return List.of();
            }
            requests = leaveRequestRepository.findByEmployeeIdOrderByCreatedAtDesc(self.getId()).stream()
                .filter(r -> status == null || r.getStatus() == status)
                .toList();
        }

        requests = filterByLeaveViewScope(requests, user, selectedDeptScope);
        // Chỉ trả đơn cha hoặc đơn đơn lẻ (không trả đơn con riêng)
        return requests.stream()
            .filter(r -> r.getParent() == null)
            .map(this::toLeaveRequestResponse).toList();
    }

    /** Như {@link #getRequests} nhưng lọc, tìm kiếm và phân trang ở DB (F9). */
    @Transactional(readOnly = true)
    public com.bosskin.dto.PageResponse<LeaveDTO.LeaveRequestResponse> searchRequests(
            User user, String statusStr, Long departmentId, String q, int page, int size) {
        LeaveRequest.Status status = statusStr == null || statusStr.isBlank() ? null : LeaveRequest.Status.valueOf(statusStr.toUpperCase());
        var pageable = org.springframework.data.domain.PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 200));

        Long employeeId = null;
        if (!isManager(user)) employeeId = getEmployeeOrThrow(user).getId();

        Set<Long> scope = deptScopeService.resolvedScopes(user.getId(), "LEAVE_VIEW");
        if (scope.contains(DeptScopeService.SCOPE_SELF_ONLY)) {
            Long mine = employeeRepository.findByUserIdFetch(user.getId()).map(Employee::getId).orElse(null);
            if (mine == null || (employeeId != null && !employeeId.equals(mine))) {
                return com.bosskin.dto.PageResponse.of(org.springframework.data.domain.Page.empty(pageable));
            }
            employeeId = mine;
        }
        Set<Long> deptIds = scope.stream().filter(id -> id > 0).collect(Collectors.toSet());
        boolean anyDept = deptIds.isEmpty();
        if (departmentId != null) {
            Set<Long> selected = new java.util.HashSet<>(deptScopeService.expandDepartmentsWithDescendants(Set.of(departmentId)));
            if (!anyDept) selected.retainAll(deptIds);
            deptIds = selected;
            anyDept = false;
        }
        if (!anyDept && deptIds.isEmpty()) {
            return com.bosskin.dto.PageResponse.of(org.springframework.data.domain.Page.empty(pageable));
        }
        String like = q == null || q.isBlank() ? null : "%" + q.trim().toLowerCase() + "%";
        var result = leaveRequestRepository.searchPage(user.getCompanyId(), status, employeeId,
                anyDept, anyDept ? Set.of(-1L) : deptIds, like, pageable);
        return com.bosskin.dto.PageResponse.of(result.map(this::toLeaveRequestResponse));
    }

    @Transactional
    public LeaveDTO.LeaveRequestResponse createRequest(User user, LeaveDTO.CreateLeaveRequest req) {
        Employee emp;
        if (req.getEmployeeId() != null) {
            emp = employeeRepository.findByIdAndCompanyId(req.getEmployeeId(), user.getCompanyId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.employee.not_found"));
            Long selfEmployeeId = user.getEmployeeId();
            boolean isSelf = selfEmployeeId != null && selfEmployeeId.equals(emp.getId());
            if (!isSelf) {
                requirePermission(user, "LEAVE_REQUEST_CREATE_FOR_OTHERS");
                requireLeaveViewScope(user, emp);
            }
        } else {
            emp = getEmployeeOrThrow(user);
        }

        LeaveType type = leaveTypeRepository.findByIdAndCompanyIdAndDeletedFalse(req.getLeaveTypeId(), user.getCompanyId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.leave_type.not_found"));
        if (!type.isActive()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.leave_type.inactive");
        }
        // L12: loại tính theo ngày xin theo khoảng ngày, loại tính theo giờ xin theo khoảng giờ
        LeaveRequest.Mode expectedMode = type.getUnit() == LeaveType.Unit.HOUR
            ? LeaveRequest.Mode.HOUR_RANGE : LeaveRequest.Mode.DAY_RANGE;
        if (req.getMode() != expectedMode) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.leave.mode_mismatch");
        }

        if (req.getToDate().isBefore(req.getFromDate())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.date.range_invalid");
        }
        periodLockService.requireOpen(emp.getCompany().getId(), req.getFromDate(), req.getToDate());
        requireNoOverlap(emp.getId(), req);
        BigDecimal hpdReq = balance.loadHoursPerDay(user.getCompanyId());
        boolean isHourType = type.getUnit() == LeaveType.Unit.HOUR;
        boolean isMultiDay = !req.getFromDate().equals(req.getToDate());

        if (isMultiDay) {
            var group = createGroupRequest(user, emp, type, req, hpdReq, isHourType);
            notifyManager(emp, req);
            return group;
        }

        BigDecimal requestedAmount = calculateRequestedAmount(req, type);
        // L11: NV có lịch ca quanh ngày xin nghỉ mà ngày đó không có ca → không có gì để nghỉ
        Map<LocalDate, List<ShiftAssignment>> schedule = scheduleAround(emp.getId(), req.getFromDate(), req.getToDate());
        if (!schedule.isEmpty() && !schedule.containsKey(req.getFromDate())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.leave.no_shift_days");
        }
        // Bước J: ngày lễ / nghỉ bù không cần xin nghỉ
        if (workCalendarService.view(emp.getCompany().getId(), req.getFromDate(), req.getFromDate())
                .isHolidayOff(req.getFromDate())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.leave.holiday|" + req.getFromDate());
        }
        if (req.getMode() == LeaveRequest.Mode.HOUR_RANGE && req.getFromTime() != null && req.getToTime() != null
                && req.getToTime().isAfter(req.getFromTime())) {
            requestedAmount = hoursExcludingBreaks(req.getFromTime(), req.getToTime(),
                schedule.getOrDefault(req.getFromDate(), List.of()));
            if (requestedAmount.signum() <= 0) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.leave.within_break");
            }
        }
        if (balance.usesBalance(type, emp)) { // L8: loại không trừ quỹ thì không kiểm/trừ số dư
            List<LeaveGrant> usable = leaveGrantRepository.findUsableGrantsForType(emp.getId(), type.getId(), req.getFromDate());
            BigDecimal available = usable.stream()
                .map(g -> isHourType ? balance.availableHours(g, hpdReq) : balance.availableDays(g, hpdReq))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
            if (available.compareTo(requestedAmount) < 0) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.leave.insufficient_balance");
            }
        }

        LeaveRequest request = LeaveRequest.builder()
            .company(companyRef(user.getCompanyId()))
            .employee(emp)
            .leaveType(type)
            .mode(req.getMode())
            .fromDate(req.getFromDate())
            .toDate(req.getToDate())
            .fromTime(req.getFromTime())
            .toTime(req.getToTime())
            .requestedAmount(requestedAmount)
            .reason(req.getReason())
            .build();
        request = leaveRequestRepository.save(request);
        if (balance.usesBalance(type, emp)) {
            balance.deductWithLedger(request, emp, isHourType, requestedAmount, hpdReq);
        }
        notifyManager(emp, req);
        return saveAndReload(request, user.getCompanyId());
    }

    /** Bước K: báo quản lý trực tiếp khi công ty bật chế độ quản lý duyệt trước. */
    private void notifyManager(Employee emp, LeaveDTO.CreateLeaveRequest req) {
        managerApproval.notifyManager(emp, "LEAVE", "push.leave.title", "push.leave.body",
            emp.getFullName(), req.getFromDate() + (req.getToDate().equals(req.getFromDate()) ? "" : " – " + req.getToDate()));
    }

    @Transactional
    public LeaveDTO.LeaveRequestResponse approveRequest(Long id, User admin, LeaveDTO.ProcessLeaveRequest body) {
        requirePermission(admin, "LEAVE_REQUEST_APPROVE");
        Long companyId = admin.getCompanyId();
        LeaveRequest request = getRequestOrThrow(id, companyId);
        periodLockService.requireOpen(companyId, request.getFromDate(), request.getToDate());
        requireLeaveViewScope(admin, request.getEmployee());
        if (admin.getEmployeeId() != null && admin.getEmployeeId().equals(request.getEmployee().getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.leave.cannot_process_own");
        }
        if (request.getStatus() != LeaveRequest.Status.PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "error.request.not_pending");
        }
        managerApproval.beforeFinalApprove(admin, request.getEmployee(), request);
        // Nếu là đơn cha (group), approve tất cả đơn con PENDING
        if (!request.getChildren().isEmpty()) {
            for (LeaveRequest child : request.getChildren()) {
                if (child.getStatus() == LeaveRequest.Status.PENDING) {
                    child.setStatus(LeaveRequest.Status.APPROVED);
                    child.setAdminNote(body != null ? body.getAdminNote() : null);
                    child.setProcessedBy(com.bosskin.security.SysAdminImpersonateUser.persistedOrNull(admin));
                    child.setProcessedAt(com.bosskin.core.CompanyZone.now());
                    leaveRequestRepository.save(child);
                }
            }
        }
        request.setStatus(LeaveRequest.Status.APPROVED);
        request.setAdminNote(body != null ? body.getAdminNote() : null);
        request.setProcessedBy(com.bosskin.security.SysAdminImpersonateUser.persistedOrNull(admin));
        request.setProcessedAt(com.bosskin.core.CompanyZone.now());
        employeeNotifier.notify(request.getEmployee(), "REQUEST_RESULT", "leaveApproved", java.util.Map.of("kind", "LEAVE"), leavePeriod(request));
        return saveAndReload(request, companyId);
    }

    private static String leavePeriod(LeaveRequest r) {
        return r.getFromDate().equals(r.getToDate()) ? r.getFromDate().toString() : r.getFromDate() + " – " + r.getToDate();
    }

    @Transactional
    public LeaveDTO.LeaveRequestResponse rejectRequest(Long id, User admin, LeaveDTO.ProcessLeaveRequest body) {
        requirePermission(admin, "LEAVE_REQUEST_APPROVE");
        Long companyId = admin.getCompanyId();
        LeaveRequest request = getRequestOrThrow(id, companyId);
        periodLockService.requireOpen(companyId, request.getFromDate(), request.getToDate());
        requireLeaveViewScope(admin, request.getEmployee());
        if (admin.getEmployeeId() != null && admin.getEmployeeId().equals(request.getEmployee().getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.leave.cannot_process_own");
        }
        if (request.getStatus() != LeaveRequest.Status.PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "error.request.not_pending");
        }
        return doReject(request, admin, body != null ? body.getAdminNote() : null, companyId);
    }

    /** Từ chối + hoàn phép (dùng chung cho HR và quản lý trực tiếp). */
    private LeaveDTO.LeaveRequestResponse doReject(LeaveRequest request, User admin, String note, Long companyId) {
        BigDecimal hpd = balance.loadHoursPerDay(companyId);
        // Nếu là đơn cha, reject + hoàn phép từng đơn con PENDING
        if (!request.getChildren().isEmpty()) {
            for (LeaveRequest child : request.getChildren()) {
                if (child.getStatus() == LeaveRequest.Status.PENDING) {
                    balance.refundBalance(child, hpd);
                    child.setStatus(LeaveRequest.Status.REJECTED);
                    child.setAdminNote(note);
                    child.setProcessedBy(com.bosskin.security.SysAdminImpersonateUser.persistedOrNull(admin));
                    child.setProcessedAt(com.bosskin.core.CompanyZone.now());
                    leaveRequestRepository.save(child);
                }
            }
        } else {
            balance.refundBalance(request, hpd);
        }
        request.setStatus(LeaveRequest.Status.REJECTED);
        employeeNotifier.notify(request.getEmployee(), "REQUEST_RESULT", "leaveRejected", java.util.Map.of("kind", "LEAVE"), leavePeriod(request));
        request.setAdminNote(note);
        request.setProcessedBy(com.bosskin.security.SysAdminImpersonateUser.persistedOrNull(admin));
        request.setProcessedAt(com.bosskin.core.CompanyZone.now());
        return saveAndReload(request, companyId);
    }

    /** Bước K: quản lý trực tiếp duyệt bước 1 (HR duyệt cuối sau). */
    @Transactional
    public LeaveDTO.LeaveRequestResponse managerApprove(Long id, User manager, String note) {
        LeaveRequest request = getRequestOrThrow(id, manager.getCompanyId());
        managerApproval.requireManagerCanProcess(manager, request.getEmployee(), request,
            request.getStatus() == LeaveRequest.Status.PENDING && request.getParent() == null);
        managerApproval.mark(request, manager, note);
        return saveAndReload(request, manager.getCompanyId());
    }

    /** Bước K: quản lý trực tiếp từ chối → đơn bị từ chối, hoàn phép như HR từ chối. */
    @Transactional
    public LeaveDTO.LeaveRequestResponse managerReject(Long id, User manager, String note) {
        Long companyId = manager.getCompanyId();
        LeaveRequest request = getRequestOrThrow(id, companyId);
        managerApproval.requireManagerCanProcess(manager, request.getEmployee(), request,
            request.getStatus() == LeaveRequest.Status.PENDING && request.getParent() == null);
        periodLockService.requireOpen(companyId, request.getFromDate(), request.getToDate());
        request.setManagerNote(note != null && !note.isBlank() ? note.trim() : null);
        return doReject(request, manager, note, companyId);
    }

    @Transactional(readOnly = true)
    public List<LeaveDTO.LeaveRequestResponse> pendingForEmployees(java.util.Collection<Long> employeeIds) {
        if (employeeIds.isEmpty()) return List.of();
        return leaveRequestRepository.findPendingForEmployees(employeeIds).stream()
            .map(this::toLeaveRequestResponse).toList();
    }

    @Transactional
    public LeaveDTO.LeaveRequestResponse cancelRequest(Long id, User user) {
        Long companyId = user.getCompanyId();
        LeaveRequest request = getRequestOrThrow(id, companyId);
        periodLockService.requireOpen(companyId, request.getFromDate(), request.getToDate());
        // L9: chủ đơn chỉ huỷ được đơn đang chờ; huỷ đơn đã duyệt cần quyền duyệt phép + phạm vi.
        // Kỳ đã khoá thì không huỷ được (kiểm ở trên). Trước đây xác định admin theo tên vai trò.
        boolean isOwner = user.getEmployeeId() != null
            && user.getEmployeeId().equals(request.getEmployee().getId());
        boolean canProcess = user.hasPermission("LEAVE_REQUEST_APPROVE");
        if (canProcess && !isOwner) {
            requireLeaveViewScope(user, request.getEmployee());
        } else if (isOwner) {
            if (request.getStatus() != LeaveRequest.Status.PENDING && !canProcess) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "error.leave.cancel_only_pending");
            }
        } else {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.request.cancel_forbidden");
        }
        if (request.getStatus() == LeaveRequest.Status.CANCELLED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "error.request.already_cancelled");
        }
        BigDecimal hpd = balance.loadHoursPerDay(companyId);
        // Nếu là đơn cha, cancel từng đơn con và unapprove attendance nếu cần
        if (!request.getChildren().isEmpty()) {
            for (LeaveRequest child : request.getChildren()) {
                if (child.getStatus() != LeaveRequest.Status.CANCELLED) {
                    if (child.getStatus() != LeaveRequest.Status.REJECTED) {
                        balance.refundBalance(child, hpd);
                    }
                    unapproveAttendanceForLeave(child);
                    child.setStatus(LeaveRequest.Status.CANCELLED);
                    child.setProcessedAt(com.bosskin.core.CompanyZone.now());
                    leaveRequestRepository.save(child);
                }
            }
        } else {
            if (request.getStatus() != LeaveRequest.Status.REJECTED) {
                balance.refundBalance(request, hpd);
            }
            unapproveAttendanceForLeave(request);
        }
        request.setStatus(LeaveRequest.Status.CANCELLED);
        request.setProcessedAt(com.bosskin.core.CompanyZone.now());
        return saveAndReload(request, companyId);
    }

    private void unapproveAttendanceForLeave(LeaveRequest lr) {
        for (LocalDate d = lr.getFromDate(); !d.isAfter(lr.getToDate()); d = d.plusDays(1)) {
            for (var att : attendanceRepository.findByEmployeeIdAndDate(lr.getEmployee().getId(), d)) {
                    if (att.isApproved()) {
                        att.setApproved(false);
                        att.setApprovedAt(null);
                        att.setApprovedBy(null);
                        att.setSnapActualHours(null);
                        att.setSnapDayHours(null);
                        att.setSnapDayOt(null);
                        att.setSnapNightHours(null);
                        att.setSnapNightOt(null);
                        attendanceRepository.save(att);
                    }
            }
        }
    }

    @Transactional
    public LeaveDTO.LeaveRequestResponse updateApplied(Long id, User admin, boolean applied) {
        requirePermission(admin, "LEAVE_REQUEST_APPROVE");
        Long companyId = admin.getCompanyId();
        LeaveRequest request = getRequestOrThrow(id, companyId);
        periodLockService.requireOpen(companyId, request.getFromDate(), request.getToDate());
        requireLeaveViewScope(admin, request.getEmployee());
        if (admin.getEmployeeId() != null && admin.getEmployeeId().equals(request.getEmployee().getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.leave.cannot_process_own");
        }
        if (request.getStatus() != LeaveRequest.Status.APPROVED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "error.request.not_approved");
        }
        request.setApplied(applied);
        return saveAndReload(request, companyId);
    }

    @Transactional
    public LeaveDTO.LeaveGrantResponse createManualGrant(User admin, LeaveDTO.ManualGrantRequest req) {
        requirePermission(admin, "LEAVE_GRANT_MANUAL");
        Long companyId = admin.getCompanyId();
        Employee employee = employeeRepository.findByIdAndCompanyId(req.getEmployeeId(), companyId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.employee.not_found"));
        requireLeaveViewScope(admin, employee);
        LeaveType leaveType = null;
        if (req.getLeaveTypeId() != null) {
            leaveType = leaveTypeRepository.findByIdAndCompanyIdAndDeletedFalse(req.getLeaveTypeId(), companyId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.leave_type.not_found"));
        }

        if (req.getGrantDays() == null && req.getGrantHours() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.leave.amount_required");
        }
        LocalDate grantedAt = req.getGrantedAt() != null ? req.getGrantedAt() : com.bosskin.core.CompanyZone.today();
        LocalDate validFrom = req.getValidFrom();
        LocalDate validTo = req.getValidTo();
        if (req.getExpireAfterDays() != null) {
            validFrom = validFrom != null ? validFrom : grantedAt;
            validTo = validFrom.plusDays(req.getExpireAfterDays());
        }
        if (validFrom != null && validTo != null && validTo.isBefore(validFrom)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.leave.validity_invalid");
        }

        LeaveGrant grant = LeaveGrant.builder()
            .company(companyRef(companyId))
            .employee(employee)
            .leaveType(leaveType)
            .source(LeaveGrant.Source.MANUAL)
            .grantDays(req.getGrantDays() != null ? req.getGrantDays().setScale(2, RoundingMode.HALF_UP) : null)
            .grantHours(req.getGrantHours() != null ? req.getGrantHours().setScale(2, RoundingMode.HALF_UP) : null)
            .grantedAt(grantedAt)
            .validFrom(validFrom)
            .validTo(validTo)
            .note(req.getNote())
            .build();
        balance.normalizeGrantAmount(grant, balance.loadHoursPerDay(companyId));
        return balance.toLeaveGrantResponse(leaveGrantRepository.save(grant));
    }

    public List<LeaveDTO.LeaveGrantResponse> getGrants(User user, Long employeeId, Long leaveTypeId, Long departmentId) {
        requirePermission(user, "LEAVE_VIEW");
        Set<Long> selectedDeptScope = null;
        if (departmentId != null) {
            selectedDeptScope = deptScopeService.expandDepartmentsWithDescendants(Set.of(departmentId));
            if (selectedDeptScope.isEmpty()) return List.of();
        }
        List<LeaveGrant> grants = leaveGrantRepository.findForCompany(user.getCompanyId(), employeeId, leaveTypeId);
        Set<Long> scope = deptScopeService.resolvedScopes(user.getId(), "LEAVE_VIEW");
        boolean selfOnly = scope.contains(DeptScopeService.SCOPE_SELF_ONLY);
        Set<Long> deptScope = scope.stream().filter(id -> id > 0).collect(Collectors.toSet());
        Long myEmpId = selfOnly ? employeeRepository.findByUserIdFetch(user.getId())
            .map(Employee::getId).orElse(null) : null;
        final Set<Long> finalSelectedDeptScope = selectedDeptScope;
        return grants.stream()
            .filter(g -> g.getEmployee() != null)
            .filter(g -> {
                if (selfOnly) return myEmpId != null && myEmpId.equals(g.getEmployee().getId());
                if (deptScope.isEmpty()) return true;
                return g.getEmployee().getDepartment() != null
                    && deptScope.contains(g.getEmployee().getDepartment().getId());
            })
            .filter(g -> finalSelectedDeptScope == null
                || (g.getEmployee().getDepartment() != null
                    && finalSelectedDeptScope.contains(g.getEmployee().getDepartment().getId())))
            .map(balance::toLeaveGrantResponse)
            .toList();
    }

    private LeaveDTO.LeaveRequestResponse createGroupRequest(
        User user, Employee emp, LeaveType type,
        LeaveDTO.CreateLeaveRequest req, BigDecimal hpd, boolean isHourType
    ) {
        // Tính tổng amount toàn group để check balance trước
        // Ca đêm xuyên ngày (toTime < fromTime): số ca = toDate - fromDate (không +1)
        boolean isNightShift = req.getMode() == LeaveRequest.Mode.HOUR_RANGE
            && req.getFromTime() != null && req.getToTime() != null
            && req.getToTime().isBefore(req.getFromTime());
        // L11: chỉ tính ngày có ca. NV đã được xếp ca trong khoảng này → bỏ ngày không có ca (T7, CN, ngày nghỉ);
        // chưa xếp ca ngày nào → giữ cách tính theo lịch như cũ.
        Map<LocalDate, List<ShiftAssignment>> schedule = scheduleAround(emp.getId(), req.getFromDate(), req.getToDate());
        // Bước J: không tính ngày lễ / nghỉ bù
        var calendar = workCalendarService.view(emp.getCompany().getId(), req.getFromDate(), req.getToDate());
        java.util.List<LocalDate> leaveDays = new java.util.ArrayList<>();
        for (LocalDate d = req.getFromDate(); !d.isAfter(req.getToDate()); d = d.plusDays(1)) {
            if ((schedule.isEmpty() || schedule.containsKey(d)) && !calendar.isHolidayOff(d)) leaveDays.add(d);
        }
        if (leaveDays.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.leave.no_shift_days");
        }
        long totalDays = leaveDays.size();
        BigDecimal amountPerDay;
        if (req.getMode() == LeaveRequest.Mode.HOUR_RANGE
                && req.getFromTime() != null && req.getToTime() != null) {
            // Số giờ mỗi ngày = khoảng fromTime→toTime
            long minutes = java.time.Duration.between(req.getFromTime(), req.getToTime()).toMinutes();
            if (minutes <= 0) {
                // Ca đêm xuyên ngày (vd 22:00→06:00): chỉ cho phép khi nhiều ngày
                if (req.getFromDate().equals(req.getToDate())) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.time.end_before_start");
                }
                minutes += 1440; // +24h
            }
            amountPerDay = BigDecimal.valueOf(minutes).divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP);
        } else {
            amountPerDay = isHourType ? hpd : BigDecimal.ONE;
        }
        // Nghỉ theo giờ trong ngày: mỗi ngày trừ phần trùng giờ nghỉ giữa ca của ngày đó
        boolean sameDayHours = req.getMode() == LeaveRequest.Mode.HOUR_RANGE && req.getFromTime() != null
            && req.getToTime() != null && req.getToTime().isAfter(req.getFromTime());
        Map<LocalDate, BigDecimal> dayAmounts = new LinkedHashMap<>();
        for (LocalDate d : leaveDays) {
            dayAmounts.put(d, sameDayHours
                ? hoursExcludingBreaks(req.getFromTime(), req.getToTime(), schedule.getOrDefault(d, List.of()))
                : amountPerDay);
        }
        BigDecimal totalAmount = dayAmounts.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        if (totalAmount.signum() <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.leave.within_break");
        }

        List<LeaveGrant> usable = balance.usesBalance(type, emp)
            ? leaveGrantRepository.findUsableGrantsForType(emp.getId(), type.getId(), req.getFromDate())
            : List.of();
        BigDecimal available = usable.stream()
            .map(g -> isHourType ? balance.availableHours(g, hpd) : balance.availableDays(g, hpd))
            .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (balance.usesBalance(type, emp) && available.compareTo(totalAmount) < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.leave.insufficient_balance");
        }

        // Tạo đơn cha (không trừ phép, chỉ là group)
        LeaveRequest parent = LeaveRequest.builder()
            .company(companyRef(user.getCompanyId()))
            .employee(emp)
            .leaveType(type)
            .mode(req.getMode())
            .fromDate(req.getFromDate())
            .toDate(req.getToDate())
            .fromTime(req.getFromTime())
            .toTime(req.getToTime())
            .requestedAmount(totalAmount)
            .reason(req.getReason())
            .build();
        parent = leaveRequestRepository.save(parent);

        // Trừ tổng phép 1 lần cho toàn group, ghi sổ theo đơn cha (L13)
        if (balance.usesBalance(type, emp)) {
            balance.deductWithLedger(parent, emp, isHourType, totalAmount, hpd);
        }

        // Tạo đơn con cho từng ngày/ca
        for (LocalDate d : leaveDays) {
            LocalDate childToDate = isNightShift ? d.plusDays(1) : d;
            LeaveRequest child = LeaveRequest.builder()
                .company(companyRef(user.getCompanyId()))
                .employee(emp)
                .leaveType(type)
                .mode(req.getMode())
                .fromDate(d)
                .toDate(childToDate)
                .fromTime(req.getFromTime())
                .toTime(req.getToTime())
                .requestedAmount(dayAmounts.get(d))
                .reason(req.getReason())
                .parent(parent)
                .build();
            leaveRequestRepository.save(child);
        }

        return saveAndReload(parent, user.getCompanyId());
    }

    /** Lịch ca của NV từ 7 ngày trước đến 7 ngày sau khoảng xin nghỉ, theo ngày (rỗng = chưa xếp ca). */
    private Map<LocalDate, List<ShiftAssignment>> scheduleAround(Long employeeId, LocalDate from, LocalDate to) {
        return shiftAssignmentRepository.findByEmployeeAndDateRange(employeeId, from.minusDays(7), to.plusDays(7))
            .stream().collect(Collectors.groupingBy(ShiftAssignment::getWorkDate));
    }

    /** Số giờ từ {@code from} đến {@code to} trừ phần trùng giờ nghỉ giữa ca của các ca trong ngày. */
    static BigDecimal hoursExcludingBreaks(LocalTime from, LocalTime to, List<ShiftAssignment> shifts) {
        long minutes = java.time.Duration.between(from, to).toMinutes();
        for (ShiftAssignment sa : shifts) {
            LocalTime bs = sa.effectiveBreakStart(), be = sa.effectiveBreakEnd();
            if (bs == null || be == null || !be.isAfter(bs)) continue;
            LocalTime os = from.isAfter(bs) ? from : bs;
            LocalTime oe = to.isBefore(be) ? to : be;
            if (oe.isAfter(os)) minutes -= java.time.Duration.between(os, oe).toMinutes();
        }
        return BigDecimal.valueOf(Math.max(0, minutes)).divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP);
    }

    private BigDecimal calculateRequestedAmount(LeaveDTO.CreateLeaveRequest req, LeaveType type) {
        BigDecimal hoursPerDay = resolveHoursPerDay(type.getCompany());
        if (req.getMode() == LeaveRequest.Mode.DAY_RANGE) {
            long days = java.time.temporal.ChronoUnit.DAYS.between(req.getFromDate(), req.getToDate()) + 1;
            if (days <= 0) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.date.range_invalid");
            if (type.getUnit() == LeaveType.Unit.DAY) {
                return BigDecimal.valueOf(days);
            }
            return BigDecimal.valueOf(days).multiply(hoursPerDay).setScale(2, RoundingMode.HALF_UP);
        }
        if (req.getFromDate() == null || req.getToDate() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.date.range_invalid");
        }
        if (req.getFromTime() == null || req.getToTime() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.time.range_invalid");
        }
        var start = java.time.LocalDateTime.of(req.getFromDate(), req.getFromTime());
        var end = java.time.LocalDateTime.of(req.getToDate(), req.getToTime());
        if (!end.isAfter(start)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.time.range_invalid");
        }
        long minutes = java.time.Duration.between(start, end).toMinutes();
        return BigDecimal.valueOf(minutes).divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP);
    }

    private BigDecimal resolveHoursPerDay(Company company) {
        if (company == null || company.getId() == null) {
            return BigDecimal.valueOf(8);
        }
        Company c = companyRepository.findById(company.getId()).orElse(company);
        BigDecimal v = com.bosskin.core.HrmCompany.of(c).getLeaveHoursPerDay();
        if (v == null || v.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.valueOf(8);
        }
        return v;
    }

    private List<LeaveRequest> filterByLeaveViewScope(List<LeaveRequest> requests, User user, Set<Long> selectedDeptScope) {
        if (requests == null || requests.isEmpty()) return List.of();
        Set<Long> scope = deptScopeService.resolvedScopes(user.getId(), "LEAVE_VIEW");
        boolean selfOnly = scope.contains(DeptScopeService.SCOPE_SELF_ONLY);
        Set<Long> deptScope = scope.stream().filter(id -> id > 0).collect(Collectors.toSet());
        Long myEmpId = selfOnly ? employeeRepository.findByUserIdFetch(user.getId())
            .map(Employee::getId).orElse(null) : null;
        return requests.stream()
            .filter(r -> r.getEmployee() != null)
            .filter(r -> {
                if (selfOnly) return myEmpId != null && myEmpId.equals(r.getEmployee().getId());
                if (deptScope.isEmpty()) return true;
                return r.getEmployee().getDepartment() != null
                    && deptScope.contains(r.getEmployee().getDepartment().getId());
            })
            .filter(r -> selectedDeptScope == null
                || (r.getEmployee().getDepartment() != null
                    && selectedDeptScope.contains(r.getEmployee().getDepartment().getId())))
            .toList();
    }

    /** L13 — sổ trừ/hoàn phép của một nhân viên (mới nhất trước). Nhân viên luôn xem được sổ của mình. */
    @Transactional(readOnly = true)
    public List<LeaveDTO.LedgerEntryResponse> getLedger(User user, Long employeeId) {
        Employee emp = employeeRepository.findByIdAndCompanyId(employeeId, user.getCompanyId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.employee.not_found"));
        boolean self = user.getEmployeeId() != null && user.getEmployeeId().equals(emp.getId());
        if (!self) {
            requirePermission(user, "LEAVE_VIEW");
            requireLeaveViewScope(user, emp);
        }
        return ledgerRepository.findByEmployee(user.getCompanyId(), emp.getId()).stream()
            .map(e -> LeaveDTO.LedgerEntryResponse.builder()
                .id(e.getId())
                .kind(e.getKind().name())
                .grantId(e.getGrant().getId())
                .grantLeaveTypeName(e.getGrant().getLeaveType() != null ? e.getGrant().getLeaveType().getName() : null)
                .grantedAt(e.getGrant().getGrantedAt())
                .requestId(e.getRequest().getId())
                .requestLeaveTypeName(e.getRequest().getLeaveType().getName())
                .requestFromDate(e.getRequest().getFromDate())
                .requestToDate(e.getRequest().getToDate())
                .days(e.getDays())
                .hours(e.getHours())
                .createdAt(e.getCreatedAt())
                .build())
            .toList();
    }

    private void requireLeaveViewScope(User user, Employee employee) {
        if (employee == null || employee.getDepartment() == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        }
        Set<Long> scope = deptScopeService.resolvedScopes(user.getId(), "LEAVE_VIEW");
        if (!scope.isEmpty() && !scope.contains(employee.getDepartment().getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        }
    }

    private boolean isManager(User user) {
        return user.hasPermission("LEAVE_REQUEST_APPROVE") || user.hasPermission("LEAVE_ACCRUAL_MANAGE") || user.hasPermission("LEAVE_GRANT_MANUAL");
    }

    private void requirePermission(User user, String perm) {
        if (user == null || !user.hasPermission(perm)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        }
    }

    private Employee getEmployeeOrThrow(User user) {
        return employeeRepository.findByUserIdFetch(user.getId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.user.employee_not_linked"));
    }

    private LeaveRequest getRequestOrThrow(Long id, Long companyId) {
        return leaveRequestRepository.findByIdAndCompanyId(id, companyId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.request.not_found"));
    }

    private LeaveDTO.LeaveRequestResponse saveAndReload(LeaveRequest request, Long companyId) {
        leaveRequestRepository.save(request);
        entityManager.flush();
        entityManager.detach(request);
        return toLeaveRequestResponse(getRequestOrThrow(request.getId(), companyId));
    }

    private LeaveDTO.LeaveRequestResponse toLeaveRequestResponse(LeaveRequest r) {
        Employee e = r.getEmployee();
        LeaveType t = r.getLeaveType();
        return LeaveDTO.LeaveRequestResponse.builder()
            .id(r.getId())
            .employeeId(e.getId())
            .employeeCode(e.getEmployeeCode())
            .employeeName(e.getFullName())
            .departmentId(e.getDepartment() != null ? e.getDepartment().getId() : null)
            .departmentName(e.getDepartment() != null ? e.getDepartment().getName() : null)
            .leaveTypeId(t.getId())
            .leaveTypeName(t.getName())
            .leaveUnit(t.getUnit())
            .mode(r.getMode())
            .fromDate(r.getFromDate())
            .toDate(r.getToDate())
            .fromTime(r.getFromTime())
            .toTime(r.getToTime())
            .requestedAmount(r.getRequestedAmount())
            .status(r.getStatus())
            .applied(r.isApplied())
            .reason(r.getReason())
            .adminNote(r.getAdminNote())
            .processedByName(r.getProcessedBy() != null
                ? com.bosskin.core.UserEmployees.fullNameOf(r.getProcessedBy()) : null)
            .createdAt(r.getCreatedAt())
            .processedAt(r.getProcessedAt())
            .managerApprovedAt(r.getManagerApprovedAt())
            .managerApprovedByName(r.getManagerApprovedBy() != null
                ? com.bosskin.core.UserEmployees.fullNameOf(r.getManagerApprovedBy()) : null)
            .managerNote(r.getManagerNote())
            .awaitingManagerName(managerApproval.awaitingManager(e, r, r.getStatus() == LeaveRequest.Status.PENDING)
                ? managerApproval.managerOf(e).getFullName() : null)
            .parentId(r.getParent() != null ? r.getParent().getId() : null)
            .children(r.getChildren() == null || r.getChildren().isEmpty() ? List.of()
                : r.getChildren().stream().map(this::toLeaveRequestChildResponse).toList())
            .build();
    }

    private LeaveDTO.LeaveRequestResponse toLeaveRequestChildResponse(LeaveRequest r) {
        Employee e = r.getEmployee();
        LeaveType t = r.getLeaveType();
        return LeaveDTO.LeaveRequestResponse.builder()
            .id(r.getId())
            .employeeId(e.getId())
            .leaveTypeId(t.getId())
            .leaveTypeName(t.getName())
            .leaveUnit(t.getUnit())
            .mode(r.getMode())
            .fromDate(r.getFromDate())
            .toDate(r.getToDate())
            .requestedAmount(r.getRequestedAmount())
            .status(r.getStatus())
            .applied(r.isApplied())
            .parentId(r.getParent() != null ? r.getParent().getId() : null)
            .children(List.of())
            .build();
    }

    private Company companyRef(Long id) {
        Company c = new Company();
        c.setId(id);
        return c;
    }

    /**
     * L11: không cho 2 đơn nghỉ (đang chờ hoặc đã duyệt) chồng ngày của cùng nhân viên.
     * Hai đơn theo giờ trong cùng một ngày được phép nếu khung giờ không giao nhau.
     */
    private void requireNoOverlap(Long employeeId, LeaveDTO.CreateLeaveRequest req) {
        for (LeaveRequest other : leaveRequestRepository.findByEmployeeIdOrderByCreatedAtDesc(employeeId)) {
            if (other.getStatus() != LeaveRequest.Status.PENDING && other.getStatus() != LeaveRequest.Status.APPROVED) continue;
            if (other.getFromDate().isAfter(req.getToDate()) || other.getToDate().isBefore(req.getFromDate())) continue;
            boolean bothHourSameDay = other.getMode() == LeaveRequest.Mode.HOUR_RANGE
                && req.getMode() == LeaveRequest.Mode.HOUR_RANGE
                && other.getFromDate().equals(other.getToDate()) && req.getFromDate().equals(req.getToDate())
                && other.getFromTime() != null && other.getToTime() != null
                && req.getFromTime() != null && req.getToTime() != null;
            if (bothHourSameDay && (!other.getFromTime().isBefore(req.getToTime())
                    || !req.getFromTime().isBefore(other.getToTime()))) {
                continue; // khung giờ không giao nhau
            }
            throw new ResponseStatusException(HttpStatus.CONFLICT, "error.leave.overlap");
        }
    }
}
