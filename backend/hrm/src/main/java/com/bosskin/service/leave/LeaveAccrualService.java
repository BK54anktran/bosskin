package com.bosskin.service.leave;
import com.bosskin.entity.company.Company;
import com.bosskin.entity.company.Department;
import com.bosskin.entity.account.User;
import com.bosskin.entity.employee.Employee;
import com.bosskin.entity.leave.LeaveAccrualRule;
import com.bosskin.entity.leave.LeaveGrant;
import com.bosskin.repository.company.CompanyRepository;
import com.bosskin.repository.company.DepartmentRepository;
import com.bosskin.repository.employee.EmployeeRepository;
import com.bosskin.repository.leave.LeaveAccrualRuleRepository;
import com.bosskin.repository.leave.LeaveGrantRepository;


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

/** Quy tắc cộng phép định kỳ, cài đặt phép và chạy cộng phép. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class LeaveAccrualService {

    private final LeaveGrantRepository leaveGrantRepository;
    private final LeaveAccrualRuleRepository leaveAccrualRuleRepository;
    private final EmployeeRepository employeeRepository;
    private final DepartmentRepository departmentRepository;
    private final CompanyRepository companyRepository;
    private final LeaveBalanceService balance;

    public List<LeaveDTO.LeaveAccrualRuleResponse> getAccrualRules(Long companyId) {
        return leaveAccrualRuleRepository.findByCompanyIdAndDeletedFalseOrderByCreatedAtDesc(companyId)
            .stream().map(this::toRuleResponse).toList();
    }

    public LeaveDTO.LeaveSettingResponse getSetting(Long companyId) {
        Company c = companyRepository.findById(companyId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.company.not_found"));
        return LeaveDTO.LeaveSettingResponse.builder()
            .leaveHoursPerDay(com.bosskin.core.HrmCompany.of(c).getLeaveHoursPerDay())
            .build();
    }

    @Transactional
    public LeaveDTO.LeaveSettingResponse updateSetting(Long companyId, LeaveDTO.LeaveSettingUpsert req) {
        Company c = companyRepository.findById(companyId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.company.not_found"));
        if (req.getLeaveHoursPerDay() == null || req.getLeaveHoursPerDay().compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.company.hours_per_day_invalid");
        }
        com.bosskin.core.HrmCompany.update(c, s -> s.setLeaveHoursPerDay(req.getLeaveHoursPerDay().setScale(2, RoundingMode.HALF_UP)));
        companyRepository.save(c);
        return LeaveDTO.LeaveSettingResponse.builder()
            .leaveHoursPerDay(com.bosskin.core.HrmCompany.of(c).getLeaveHoursPerDay())
            .build();
    }

    @Transactional
    public LeaveDTO.LeaveAccrualRuleResponse createAccrualRule(Long companyId, LeaveDTO.LeaveAccrualRuleUpsert req) {
        Department department = null;
        if (req.getDepartmentId() != null) {
            department = departmentRepository.findByIdAndCompanyId(req.getDepartmentId(), companyId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.department.not_found"));
        }
        validateRule(req);
        LeaveAccrualRule rule = LeaveAccrualRule.builder()
            .company(companyRef(companyId))
            .department(department)
            .name(req.getName().trim())
            .grantDays(req.getGrantDays())
            .grantHours(req.getGrantHours())
            .frequency(req.getFrequency())
            .dayOfMonth(req.getDayOfMonth())
            .monthOfYear(req.getMonthOfYear())
            .minTenureYears(req.getMinTenureYears() == null ? 0 : req.getMinTenureYears())
            .validFrom(req.getValidFrom())
            .validTo(req.getValidTo())
            .expireAfterDays(req.getExpireAfterDays())
            .active(Boolean.TRUE.equals(req.getActive()))
            .build();
        return toRuleResponse(leaveAccrualRuleRepository.save(rule));
    }

    @Transactional
    public LeaveDTO.LeaveAccrualRuleResponse updateAccrualRule(Long companyId, Long id, LeaveDTO.LeaveAccrualRuleUpsert req) {
        LeaveAccrualRule rule = leaveAccrualRuleRepository.findByIdAndCompanyIdAndDeletedFalse(id, companyId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.leave_rule.not_found"));
        Department department = null;
        if (req.getDepartmentId() != null) {
            department = departmentRepository.findByIdAndCompanyId(req.getDepartmentId(), companyId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.department.not_found"));
        }
        validateRule(req);
        rule.setDepartment(department);
        rule.setName(req.getName().trim());
        rule.setGrantDays(req.getGrantDays());
        rule.setGrantHours(req.getGrantHours());
        rule.setFrequency(req.getFrequency());
        rule.setDayOfMonth(req.getDayOfMonth());
        rule.setMonthOfYear(req.getMonthOfYear());
        rule.setMinTenureYears(req.getMinTenureYears() == null ? 0 : req.getMinTenureYears());
        rule.setValidFrom(req.getValidFrom());
        rule.setValidTo(req.getValidTo());
        rule.setExpireAfterDays(req.getExpireAfterDays());
        rule.setActive(Boolean.TRUE.equals(req.getActive()));
        return toRuleResponse(leaveAccrualRuleRepository.save(rule));
    }

    @Transactional
    public void deleteAccrualRule(Long companyId, Long id) {
        LeaveAccrualRule rule = leaveAccrualRuleRepository.findByIdAndCompanyIdAndDeletedFalse(id, companyId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.leave_rule.not_found"));
        rule.setDeleted(true);
        rule.setActive(false);
        leaveAccrualRuleRepository.save(rule);
    }

    @Transactional
    public Map<String, Integer> runAccrual(User user, LocalDate runDate) {
        requirePermission(user, "LEAVE_ACCRUAL_MANAGE");
        return runAccrualForCompany(user.getCompanyId(), runDate != null ? runDate : com.bosskin.core.CompanyZone.today());
    }

    /**
     * Cộng phép tự động theo quy tắc cho một công ty vào một ngày (L10).
     * Chạy lại cùng ngày không cộng trùng (kiểm grant đã có trong kỳ).
     * Dùng chung cho nút "Chạy" thủ công và job chạy hằng ngày (LeaveAccrualScheduler).
     */
    @Transactional
    public Map<String, Integer> runAccrualForCompany(Long companyId, LocalDate date) {
        // Khoá dòng công ty ngay đầu giao dịch: nhiều bản API (hoặc job + nút "Chạy") cùng chạy thì nối tiếp nhau,
        // bản sau đọc lại các quỹ đã cộng (đọc sau khoá nên thấy dữ liệu đã commit) và bỏ qua → không cộng đôi.
        companyRepository.lockById(companyId);
        Company company = companyRepository.findById(companyId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.company.not_found"));
        BigDecimal hoursPerDay = com.bosskin.core.HrmCompany.of(company).getLeaveHoursPerDay() != null && com.bosskin.core.HrmCompany.of(company).getLeaveHoursPerDay().compareTo(BigDecimal.ZERO) > 0
            ? com.bosskin.core.HrmCompany.of(company).getLeaveHoursPerDay() : BigDecimal.valueOf(8);
        List<LeaveAccrualRule> rules = leaveAccrualRuleRepository.findByCompanyIdAndDeletedFalseOrderByCreatedAtDesc(companyId)
            .stream().filter(LeaveAccrualRule::isActive).toList();
        List<Employee> employees = employeeRepository.findByCompanyId(companyId);
        int created = 0;

        for (LeaveAccrualRule rule : rules) {
            boolean ruleMatches = switch (rule.getFrequency()) {
                case MONTHLY -> matchesDayOfMonth(rule.getDayOfMonth(), date);
                case YEARLY -> rule.getMonthOfYear() != null
                    && rule.getMonthOfYear().equals(date.getMonthValue())
                    && matchesDayOfMonth(rule.getDayOfMonth(), date);
            };
            if (!ruleMatches) continue;

            for (Employee e : employees) {
                if (rule.getDepartment() != null &&
                    (e.getDepartment() == null || !rule.getDepartment().getId().equals(e.getDepartment().getId()))) {
                    continue;
                }
                // Chỉ nhân viên đang làm, đã vào làm trước ngày cộng
                if (e.getJoinDate() == null || e.getJoinDate().isAfter(date)) continue;
                if (e.getStatus() != null && e.getStatus() != Employee.Status.ACTIVE) continue;
                // Thâm niên tính đủ năm theo ngày vào làm (trước đây lấy hiệu số năm dương lịch)
                int tenureYears = java.time.Period.between(e.getJoinDate(), date).getYears();
                if (tenureYears < (rule.getMinTenureYears() == null ? 0 : rule.getMinTenureYears())) continue;

                // Skip nếu đã cộng trong kỳ này
                boolean alreadyGranted = leaveGrantRepository.existsAccrualGrantForPeriod(
                    rule.getId(), e.getId(),
                    rule.getFrequency().name(),
                    date.getYear(), date.getMonthValue()
                );
                if (alreadyGranted) continue;

                LocalDate validFrom = rule.getValidFrom();
                LocalDate validTo = rule.getValidTo();
                if (rule.getExpireAfterDays() != null) {
                    validFrom = date;
                    validTo = date.plusDays(rule.getExpireAfterDays());
                }
                LeaveGrant grant = LeaveGrant.builder()
                    .company(company)
                    .employee(e)
                    .source(LeaveGrant.Source.AUTO)
                    .grantDays(rule.getGrantDays())
                    .grantHours(rule.getGrantHours())
                    .grantedAt(date)
                    .validFrom(validFrom)
                    .validTo(validTo)
                    .accrualRule(rule)
                    .note("Auto accrual")
                    .build();
                balance.normalizeGrantAmount(grant, hoursPerDay);
                leaveGrantRepository.save(grant);
                created++;
            }
        }
        return Map.of("created", created);
    }

    /** Ngày cộng 29–31 ở tháng ngắn hơn thì cộng vào ngày cuối tháng. */
    private static boolean matchesDayOfMonth(Integer dayOfMonth, LocalDate date) {
        if (dayOfMonth == null) return false;
        int effective = Math.min(dayOfMonth, date.lengthOfMonth());
        return effective == date.getDayOfMonth();
    }

    private void validateRule(LeaveDTO.LeaveAccrualRuleUpsert req) {
        if (req.getFrequency() == LeaveAccrualRule.Frequency.MONTHLY) {
            if (req.getDayOfMonth() == null || req.getDayOfMonth() < 1 || req.getDayOfMonth() > 31) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.leave_rule.day_of_month_invalid");
            }
        }
        if (req.getFrequency() == LeaveAccrualRule.Frequency.YEARLY) {
            if (req.getDayOfMonth() == null || req.getDayOfMonth() < 1 || req.getDayOfMonth() > 31
                || req.getMonthOfYear() == null || req.getMonthOfYear() < 1 || req.getMonthOfYear() > 12) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.leave_rule.month_invalid");
            }
        }
        if (req.getValidFrom() != null && req.getValidTo() != null && req.getValidTo().isBefore(req.getValidFrom())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.leave.validity_invalid");
        }
    }

    private LeaveDTO.LeaveAccrualRuleResponse toRuleResponse(LeaveAccrualRule rule) {
        return LeaveDTO.LeaveAccrualRuleResponse.builder()
            .id(rule.getId())
            .name(rule.getName())
            .departmentId(rule.getDepartment() != null ? rule.getDepartment().getId() : null)
            .departmentName(rule.getDepartment() != null ? rule.getDepartment().getName() : null)
            .grantDays(rule.getGrantDays())
            .grantHours(rule.getGrantHours())
            .frequency(rule.getFrequency())
            .dayOfMonth(rule.getDayOfMonth())
            .monthOfYear(rule.getMonthOfYear())
            .minTenureYears(rule.getMinTenureYears())
            .validFrom(rule.getValidFrom())
            .validTo(rule.getValidTo())
            .expireAfterDays(rule.getExpireAfterDays())
            .active(rule.isActive())
            .build();
    }

    private void requirePermission(User user, String perm) {
        if (user == null || !user.hasPermission(perm)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        }
    }

    private Company companyRef(Long id) {
        Company c = new Company();
        c.setId(id);
        return c;
    }
}
