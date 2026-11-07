package com.bosskin.service;

import com.bosskin.dto.CompanySettingDTO;
import com.bosskin.entity.Company;
import com.bosskin.repository.CompanyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CompanySettingService {

    private final CompanyRepository companyRepository;
    private final RegionalSettingService regionalSettingService;
    private static final java.util.Set<Integer> ALLOWED_ROUNDING = java.util.Set.of(1, 5, 15, 30, 60);

    public CompanySettingDTO.Response getByCompanyId(Long companyId) {
        Company c = companyRepository.findById(companyId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.company.not_found"));
        return toResponse(c);
    }

    @Transactional
    public CompanySettingDTO.Response update(Long companyId, CompanySettingDTO.Upsert req) {
        Company c = companyRepository.findById(companyId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.company.not_found"));

        if (req.getLeaves().getHoursPerDay() == null || req.getLeaves().getHoursPerDay().compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.company.hours_per_day_invalid");
        }

        c.setAttendanceDayNightMode(Boolean.TRUE.equals(req.getAttendance().getDayNightMode()));
        c.setAttendanceOtEnabled(Boolean.TRUE.equals(req.getAttendance().getOtEnabled()));
        if (req.getAttendance().getDayStartTime() != null) {
            c.setDayStartTime(req.getAttendance().getDayStartTime());
        }
        if (req.getAttendance().getDayEndTime() != null) {
            c.setDayEndTime(req.getAttendance().getDayEndTime());
        }
        c.setLeaveHoursPerDay(req.getLeaves().getHoursPerDay().setScale(2, RoundingMode.HALF_UP));
        if (req.getRegional() != null) {
            // Khu vực & tiền tệ thuộc lõi (RegionalSettingService) — một nơi chuẩn hoá cho mọi module
            regionalSettingService.apply(c, new com.bosskin.dto.RegionalDTO(
                req.getRegional().getCurrencyCode(), req.getRegional().getTimezone()));
        }
        if (req.getPayroll() != null) {
            if (req.getPayroll().getStandardWorkDays() != null && req.getPayroll().getStandardWorkDays() > 0) {
                c.setStandardWorkDays(req.getPayroll().getStandardWorkDays());
            }
            if (req.getPayroll().getPayrollCutoffDay() != null) {
                int cutoff = req.getPayroll().getPayrollCutoffDay();
                if (cutoff < 1 || cutoff > 28) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.company.cutoff_day_invalid");
                }
                c.setPayrollCutoffDay(cutoff);
            }
            if (req.getPayroll().getMinWageRegion() != null) {
                int region = req.getPayroll().getMinWageRegion();
                if (region < 1 || region > 4) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.company.min_wage_region_invalid");
                }
                c.setMinWageRegion(region);
            }
            if (req.getPayroll().getStandardDaysFromCalendar() != null) {
                c.setStandardDaysFromCalendar(req.getPayroll().getStandardDaysFromCalendar());
            }
            if (req.getPayroll().getEmployerSocialPercent() != null)
                c.setEmployerSocialRate(employerRate(req.getPayroll().getEmployerSocialPercent()));
            if (req.getPayroll().getEmployerHealthPercent() != null)
                c.setEmployerHealthRate(employerRate(req.getPayroll().getEmployerHealthPercent()));
            if (req.getPayroll().getEmployerUnemploymentPercent() != null)
                c.setEmployerUnemploymentRate(employerRate(req.getPayroll().getEmployerUnemploymentPercent()));
        }
        if (req.getAttendance().getDeviceBindingEnabled() != null) {
            c.setDeviceBindingEnabled(req.getAttendance().getDeviceBindingEnabled());
        }
        if (req.getAttendance().getLocationCheckEnabled() != null) {
            c.setLocationCheckEnabled(req.getAttendance().getLocationCheckEnabled());
        }
        if (req.getAttendance().getShowPunchLocation() != null) {
            c.setShowPunchLocation(req.getAttendance().getShowPunchLocation());
        }
        if (req.getAttendance().getPunchNoteEnabled() != null) {
            c.setPunchNoteEnabled(req.getAttendance().getPunchNoteEnabled());
        }
        if (req.getAttendance().getCheckInWithoutShift() != null) {
            c.setCheckInWithoutShift(req.getAttendance().getCheckInWithoutShift());
        }
        if (Boolean.TRUE.equals(req.getAttendance().getNoShiftLimitsSet())) {
            c.setNoShiftMaxSessionMinutes(hoursToMinutes(req.getAttendance().getNoShiftMaxSessionHours(), 1, 48));
            c.setNoShiftMaxCountedMinutes(hoursToMinutes(req.getAttendance().getNoShiftMaxCountedHours(), 1, 24));
        }
        c.setCheckInLatitude(req.getAttendance().getCheckInLatitude());
        c.setCheckInLongitude(req.getAttendance().getCheckInLongitude());
        if (req.getAttendance().getCheckInRadiusMeters() != null) {
            c.setCheckInRadiusMeters(req.getAttendance().getCheckInRadiusMeters());
        }
        if (req.getAttendance().getCheckInBeforeMinutes() != null && req.getAttendance().getCheckInBeforeMinutes() >= 0) {
            c.setCheckInBeforeMinutes(req.getAttendance().getCheckInBeforeMinutes());
        }
        if (req.getAttendance().getCheckInAfterMinutes() != null && req.getAttendance().getCheckInAfterMinutes() >= 0) {
            c.setCheckInAfterMinutes(req.getAttendance().getCheckInAfterMinutes());
        }
        if (req.getAttendance().getCheckOutBeforeMinutes() != null && req.getAttendance().getCheckOutBeforeMinutes() >= 0) {
            c.setCheckOutBeforeMinutes(req.getAttendance().getCheckOutBeforeMinutes());
        }
        if (req.getAttendance().getCheckOutAfterMinutes() != null && req.getAttendance().getCheckOutAfterMinutes() >= 0) {
            c.setCheckOutAfterMinutes(req.getAttendance().getCheckOutAfterMinutes());
        }
        if (req.getAttendance().getCheckInToleranceMinutes() != null) {
            validateTolerance(req.getAttendance().getCheckInToleranceMinutes(), "checkIn");
            c.setCheckInToleranceMinutes(req.getAttendance().getCheckInToleranceMinutes());
        }
        if (req.getAttendance().getCheckOutToleranceMinutes() != null) {
            validateTolerance(req.getAttendance().getCheckOutToleranceMinutes(), "checkOut");
            c.setCheckOutToleranceMinutes(req.getAttendance().getCheckOutToleranceMinutes());
        }
        boolean roundingSet = Boolean.TRUE.equals(req.getAttendance().getRoundingSet());
        if (roundingSet || req.getAttendance().getRoundingCheckInMinutes() != null) {
            validateRounding(req.getAttendance().getRoundingCheckInMinutes(), "checkIn");
            c.setRoundingCheckInMinutes(req.getAttendance().getRoundingCheckInMinutes());
        }
        if (roundingSet || req.getAttendance().getRoundingCheckOutMinutes() != null) {
            validateRounding(req.getAttendance().getRoundingCheckOutMinutes(), "checkOut");
            c.setRoundingCheckOutMinutes(req.getAttendance().getRoundingCheckOutMinutes());
        }
        if (roundingSet || req.getAttendance().getRoundingWorkMinutes() != null) {
            validateRounding(req.getAttendance().getRoundingWorkMinutes(), "work");
            c.setRoundingWorkMinutes(req.getAttendance().getRoundingWorkMinutes());
        }

        if (req.getApproval() != null) {
            try {
                c.setApprovalMode(com.bosskin.entity.Company.ApprovalMode.valueOf(req.getApproval().getMode()));
            } catch (IllegalArgumentException | NullPointerException ex) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.company.approval_mode_invalid");
            }
        }

        if (req.getContract() != null) {
            int days = req.getContract().getExpiryWarningDays();
            if (days < 1 || days > 180) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.company.contract_warning_days_invalid");
            }
            c.setContractExpiryWarningDays(days);
        }

        if (req.getWorkflow() != null) {
            c.setWorkflowEnabled(req.getWorkflow().isEnabled());
        }
        if (req.getKpi() != null) {
            c.setKpiEnabled(req.getKpi().isEnabled());
        }
        if (req.getPiece() != null) {
            c.setPieceEnabled(req.getPiece().isEnabled());
        }
        if (req.getShiftRegistration() != null) {
            c.setShiftRegistrationEnabled(req.getShiftRegistration().isEnabled());
        }
        if (req.getShiftLocation() != null) {
            c.setShiftLocationEnabled(req.getShiftLocation().isEnabled());
        }
        if (req.getTimeBand() != null) {
            c.setTimeBandEnabled(req.getTimeBand().isEnabled());
        }

        companyRepository.save(c);
        return toResponse(c);
    }

    /** Giờ → phút; null hoặc ≤ 0 = bỏ giới hạn, ngoài [min, max] giờ → 400. */
    private static Integer hoursToMinutes(Double hours, int minHours, int maxHours) {
        if (hours == null || hours <= 0) return null;
        if (hours < minHours || hours > maxHours) {
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.BAD_REQUEST, "error.company.no_shift_limit_invalid");
        }
        return (int) Math.round(hours * 60);
    }

    private void validateRounding(Integer value, String field) {
        if (value == null) return;
        if (!ALLOWED_ROUNDING.contains(value)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.company.rounding_invalid." + field);
        }
    }

    private void validateTolerance(Integer value, String field) {
        if (value == null) return;
        if (value < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.company.tolerance_invalid." + field);
        }
    }

    private CompanySettingDTO.Response toResponse(Company c) {
        return CompanySettingDTO.Response.builder()
            .attendance(CompanySettingDTO.AttendanceSetting.builder()
                .dayNightMode(c.isAttendanceDayNightMode())
                .otEnabled(c.isAttendanceOtEnabled())
                .dayStartTime(c.getDayStartTime())
                .dayEndTime(c.getDayEndTime())
                .locationCheckEnabled(c.isLocationCheckEnabled())
                .deviceBindingEnabled(c.isDeviceBindingEnabled())
                .checkInWithoutShift(c.isCheckInWithoutShift())
                .showPunchLocation(c.isShowPunchLocation())
                .punchNoteEnabled(c.isPunchNoteEnabled())
                .noShiftMaxSessionHours(c.getNoShiftMaxSessionMinutes() == null ? null : c.getNoShiftMaxSessionMinutes() / 60.0)
                .noShiftMaxCountedHours(c.getNoShiftMaxCountedMinutes() == null ? null : c.getNoShiftMaxCountedMinutes() / 60.0)
                .checkInLatitude(c.getCheckInLatitude())
                .checkInLongitude(c.getCheckInLongitude())
                .checkInRadiusMeters(c.getCheckInRadiusMeters())
                .checkInBeforeMinutes(c.getCheckInBeforeMinutes())
                .checkInAfterMinutes(c.getCheckInAfterMinutes())
                .checkOutBeforeMinutes(c.getCheckOutBeforeMinutes())
                .checkOutAfterMinutes(c.getCheckOutAfterMinutes())
                .checkInToleranceMinutes(c.getCheckInToleranceMinutes())
                .checkOutToleranceMinutes(c.getCheckOutToleranceMinutes())
                .roundingCheckInMinutes(c.getRoundingCheckInMinutes())
                .roundingCheckOutMinutes(c.getRoundingCheckOutMinutes())
                .roundingWorkMinutes(c.getRoundingWorkMinutes())
                .build())
            .leaves(CompanySettingDTO.LeaveSetting.builder()
                .hoursPerDay(c.getLeaveHoursPerDay())
                .build())
            .regional(CompanySettingDTO.RegionalSetting.builder()
                .currencyCode(RegionalSettingService.of(c).getCurrencyCode())
                .timezone(RegionalSettingService.of(c).getTimezone())
                .build())
            .payroll(CompanySettingDTO.PayrollSetting.builder()
                .standardWorkDays(c.getStandardWorkDays())
                .payrollCutoffDay(c.getPayrollCutoffDay())
                .minWageRegion(c.getMinWageRegion())
                .standardDaysFromCalendar(c.isStandardDaysFromCalendar())
                .employerSocialPercent(percent(c.getEmployerSocialRate()))
                .employerHealthPercent(percent(c.getEmployerHealthRate()))
                .employerUnemploymentPercent(percent(c.getEmployerUnemploymentRate()))
                .build())
            .approval(CompanySettingDTO.ApprovalSetting.builder()
                .mode((c.getApprovalMode() != null ? c.getApprovalMode() : com.bosskin.entity.Company.ApprovalMode.PERMISSION).name())
                .build())
            .contract(CompanySettingDTO.ContractSetting.builder()
                .expiryWarningDays(c.getContractExpiryWarningDays())
                .build())
            .shiftRegistration(CompanySettingDTO.ShiftRegistrationSetting.builder()
                .enabled(c.isShiftRegistrationEnabled())
                .build())
            .shiftLocation(CompanySettingDTO.ShiftLocationSetting.builder()
                .enabled(c.isShiftLocationEnabled())
                .build())
            .timeBand(CompanySettingDTO.TimeBandSetting.builder()
                .enabled(c.isTimeBandEnabled())
                .build())
            .workflow(CompanySettingDTO.WorkflowSetting.builder()
                .enabled(c.isWorkflowEnabled())
                .build())
            .kpi(CompanySettingDTO.KpiSetting.builder()
                .enabled(c.isKpiEnabled())
                .build())
            .piece(CompanySettingDTO.PieceSetting.builder()
                .enabled(c.isPieceEnabled())
                .build())
            .build();
    }

    /** Bước M: % (0–50) → tỷ lệ lưu DB. */
    private static java.math.BigDecimal employerRate(java.math.BigDecimal percent) {
        if (percent.signum() < 0 || percent.compareTo(java.math.BigDecimal.valueOf(50)) > 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.company.employer_rate_invalid");
        }
        return percent.divide(java.math.BigDecimal.valueOf(100), 4, RoundingMode.HALF_UP);
    }

    private static java.math.BigDecimal percent(java.math.BigDecimal rate) {
        return rate == null ? null : rate.multiply(java.math.BigDecimal.valueOf(100)).setScale(2, RoundingMode.HALF_UP);
    }
}
