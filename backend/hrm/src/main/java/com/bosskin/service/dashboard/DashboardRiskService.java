package com.bosskin.service.dashboard;

import com.bosskin.dto.dashboard.DashboardDTO;
import com.bosskin.entity.attendance.Attendance;
import com.bosskin.entity.attendance.AttendanceRequest;
import com.bosskin.entity.company.Company;
import com.bosskin.entity.employee.Employee;
import com.bosskin.entity.contract.LaborContract;
import com.bosskin.entity.payroll.SalaryGrade;
import com.bosskin.entity.payroll.Payroll;
import com.bosskin.entity.account.User;
import java.time.LocalTime;
import com.bosskin.repository.attendance.AttendanceRepository;
import com.bosskin.repository.attendance.AttendanceRequestRepository;
import com.bosskin.repository.company.CompanyRepository;
import com.bosskin.repository.employee.EmployeeRepository;
import com.bosskin.repository.contract.LaborContractRepository;
import com.bosskin.repository.leave.LeaveRequestRepository;
import com.bosskin.repository.payroll.PayrollRepository;
import com.bosskin.repository.shift.ShiftAssignmentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Comparator;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.data.domain.PageRequest;
import com.bosskin.service.contract.ContractService;
import com.bosskin.service.document.DocumentService;

/** Cảnh báo rủi ro nhân sự: hợp đồng, tài liệu, người phụ thuộc… */
@Service
@RequiredArgsConstructor
public class DashboardRiskService {

    private final EmployeeRepository employeeRepository;
    private final LaborContractRepository laborContractRepository;
    private final AttendanceRepository attendanceRepository;
    private final ContractService contractService;
    private final DocumentService documentService;

    @Transactional(readOnly = true)
    public DashboardDTO.RiskResponse getRisks(User user, Long departmentId, LocalDate date) {
        Long companyId = user.getCompanyId();
        LocalDate today = date != null ? date : com.bosskin.core.CompanyZone.today();
        LocalDate monthStart = today.withDayOfMonth(1);

        // 1. Repeated late this month (>= 3 occurrences)
        List<DashboardDTO.RepeatedLateRisk> repeatedLate = new ArrayList<>();
        for (Object[] row : attendanceRepository.findTopLateEmployees(
                companyId, monthStart, today, departmentId, PageRequest.of(0, 100))) {
            int late = ((Number) row[4]).intValue();
            if (late >= 3) {
                repeatedLate.add(DashboardDTO.RepeatedLateRisk.builder()
                    .employeeId(((Number) row[0]).longValue())
                    .employeeCode((String) row[1])
                    .employeeName((String) row[2])
                    .departmentName((String) row[3])
                    .lateDaysThisMonth(late)
                    .build());
            }
        }

        // 2. Checked in today but no checkout yet
        List<DashboardDTO.MissingCheckoutRisk> missingCheckout = new ArrayList<>();
        for (Attendance a : attendanceRepository.findMissingCheckout(companyId, today, departmentId)) {
            Employee emp = a.getEmployee();
            LocalTime cin = a.getCheckIn() != null ? a.getCheckIn().toLocalTime() : null;
            missingCheckout.add(DashboardDTO.MissingCheckoutRisk.builder()
                .employeeId(emp.getId())
                .employeeCode(emp.getEmployeeCode())
                .employeeName(emp.getFullName())
                .departmentName(emp.getDepartment() != null ? emp.getDepartment().getName() : null)
                .checkInTime(cin)
                .build());
        }

        // 3. Thử việc sắp hết: hợp đồng loại PROBATION đang hiệu lực, ngày kết thúc trong 30 ngày tới
        List<DashboardDTO.ProbationEndingRisk> probationEnding = new ArrayList<>();
        for (LaborContract c : laborContractRepository.findActiveProbationEnding(
                companyId, today, today.plusDays(30), departmentId)) {
            Employee emp = c.getEmployee();
            probationEnding.add(DashboardDTO.ProbationEndingRisk.builder()
                .employeeId(emp.getId())
                .employeeCode(emp.getEmployeeCode())
                .employeeName(emp.getFullName())
                .departmentName(emp.getDepartment() != null ? emp.getDepartment().getName() : null)
                .joinDate(emp.getJoinDate())
                .probationEnd(c.getEndDate())
                .daysLeft((int) (c.getEndDate().toEpochDay() - today.toEpochDay()))
                .build());
        }

        // 4. Active employees without salary grade (payroll not configured)
        List<DashboardDTO.NoSalaryGradeRisk> noSalaryGrade = new ArrayList<>();
        for (Employee emp : user.isFeatureDisabled(com.bosskin.core.CompanyFeatures.PAY_BASIC)
                ? List.<Employee>of() : employeeRepository.findActiveMissingSalaryGrade(companyId, departmentId)) {
            noSalaryGrade.add(DashboardDTO.NoSalaryGradeRisk.builder()
                .employeeId(emp.getId())
                .employeeCode(emp.getEmployeeCode())
                .employeeName(emp.getFullName())
                .departmentName(emp.getDepartment() != null ? emp.getDepartment().getName() : null)
                .build());
        }

        // 5. Bước L: hợp đồng cần gia hạn (theo số ngày báo trước của công ty)
        List<DashboardDTO.ContractExpiringRisk> contractExpiring = new ArrayList<>();
        if (user.hasPermission("CONTRACT_VIEW") && !user.isFeatureDisabled(com.bosskin.core.CompanyFeatures.HR_CONTRACT_ALERT)) {
            for (var c : contractService.expiring(companyId, user.getId(), null)) {
                if (departmentId != null && !departmentId.equals(c.getDepartmentId())) continue;
                contractExpiring.add(DashboardDTO.ContractExpiringRisk.builder()
                    .contractId(c.getId()).employeeId(c.getEmployeeId()).employeeCode(c.getEmployeeCode())
                    .employeeName(c.getEmployeeName()).departmentName(c.getDepartmentName())
                    .contractNo(c.getContractNo()).endDate(c.getEndDate())
                    .daysLeft(c.getDaysToEnd() != null ? c.getDaysToEnd() : 0)
                    .build());
            }
        }

        // 6. Bước N: tài liệu nhân sự sắp / đã hết hạn
        List<DashboardDTO.DocumentExpiringRisk> documentExpiring = new ArrayList<>();
        if (user.hasPermission(DocumentService.VIEW) && !user.isFeatureDisabled(com.bosskin.core.CompanyFeatures.HR_DOCUMENT_ALERT)) {
            for (var d : documentService.expiring(companyId, user.getId(), null)) {
                if (departmentId != null && !departmentId.equals(d.getDepartmentId())) continue;
                documentExpiring.add(DashboardDTO.DocumentExpiringRisk.builder()
                    .documentId(d.getId()).employeeId(d.getEmployeeId()).employeeCode(d.getEmployeeCode())
                    .employeeName(d.getEmployeeName()).departmentName(d.getDepartmentName())
                    .typeName(d.getTypeName()).expiresOn(d.getExpiresOn())
                    .daysLeft(d.getDaysToExpiry() != null ? d.getDaysToExpiry() : 0)
                    .build());
            }
        }

        // 7. Nhân viên đang làm chưa có hợp đồng hiệu lực
        List<DashboardDTO.NoContractRisk> noContract = new ArrayList<>();
        if (user.hasPermission("CONTRACT_VIEW") && !user.isFeatureDisabled(com.bosskin.core.CompanyFeatures.HR_CONTRACT_ALERT)) {
            for (Employee emp : employeeRepository.findActiveWithoutActiveContract(companyId, departmentId)) {
                noContract.add(DashboardDTO.NoContractRisk.builder()
                    .employeeId(emp.getId())
                    .employeeCode(emp.getEmployeeCode())
                    .employeeName(emp.getFullName())
                    .departmentName(emp.getDepartment() != null ? emp.getDepartment().getName() : null)
                    .build());
            }
        }

        int total = repeatedLate.size() + missingCheckout.size() + probationEnding.size() + noSalaryGrade.size()
            + contractExpiring.size() + documentExpiring.size() + noContract.size();
        return DashboardDTO.RiskResponse.builder()
            .repeatedLate(repeatedLate)
            .missingCheckout(missingCheckout)
            .probationEnding(probationEnding)
            .noSalaryGrade(noSalaryGrade)
            .noContract(noContract)
            .contractExpiring(contractExpiring)
            .documentExpiring(documentExpiring)
            .totalWarnings(total)
            .build();
    }
}
