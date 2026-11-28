package com.bosskin.service;
import com.bosskin.service.company.RegionalSettingService;


import com.bosskin.dto.setting.CompanySettingDTO;
import com.bosskin.entity.company.Company;
import com.bosskin.repository.company.CompanyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import com.bosskin.service.attendance.FaceService;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CompanySettingService {

    private final CompanyRepository companyRepository;
    private final RegionalSettingService regionalSettingService;
    private final FaceService faceService;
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

        com.bosskin.core.HrmCompany.update(c, s -> s.setAttendanceDayNightMode(Boolean.TRUE.equals(req.getAttendance().getDayNightMode())));
        com.bosskin.core.HrmCompany.update(c, s -> s.setAttendanceOtEnabled(Boolean.TRUE.equals(req.getAttendance().getOtEnabled())));
        if (req.getAttendance().getDayStartTime() != null) {
            com.bosskin.core.HrmCompany.update(c, s -> s.setDayStartTime(req.getAttendance().getDayStartTime()));
        }
        if (req.getAttendance().getDayEndTime() != null) {
            com.bosskin.core.HrmCompany.update(c, s -> s.setDayEndTime(req.getAttendance().getDayEndTime()));
        }
        com.bosskin.core.HrmCompany.update(c, s -> s.setLeaveHoursPerDay(req.getLeaves().getHoursPerDay().setScale(2, RoundingMode.HALF_UP)));
        if (req.getRegional() != null) {
            // Khu vực & tiền tệ thuộc lõi (RegionalSettingService) — một nơi chuẩn hoá cho mọi module
            regionalSettingService.apply(c, new com.bosskin.dto.company.RegionalDTO(
                req.getRegional().getCurrencyCode(), req.getRegional().getTimezone()));
        }
        if (req.getPayroll() != null) {
            if (req.getPayroll().getStandardWorkDays() != null && req.getPayroll().getStandardWorkDays() > 0) {
                com.bosskin.core.HrmCompany.update(c, s -> s.setStandardWorkDays(req.getPayroll().getStandardWorkDays()));
            }
            if (req.getPayroll().getPayrollCutoffDay() != null) {
                int cutoff = req.getPayroll().getPayrollCutoffDay();
                if (cutoff < 1 || cutoff > 28) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.company.cutoff_day_invalid");
                }
                com.bosskin.core.HrmCompany.update(c, s -> s.setPayrollCutoffDay(cutoff));
            }
            if (req.getPayroll().getMinWageRegion() != null) {
                int region = req.getPayroll().getMinWageRegion();
                if (region < 1 || region > 4) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.company.min_wage_region_invalid");
                }
                com.bosskin.core.HrmCompany.update(c, s -> s.setMinWageRegion(region));
            }
            if (req.getPayroll().getStandardDaysFromCalendar() != null) {
                com.bosskin.core.HrmCompany.update(c, s -> s.setStandardDaysFromCalendar(req.getPayroll().getStandardDaysFromCalendar()));
            }
            if (req.getPayroll().getEmployerSocialPercent() != null)
                com.bosskin.core.HrmCompany.update(c, s -> s.setEmployerSocialRate(employerRate(req.getPayroll().getEmployerSocialPercent())));
            if (req.getPayroll().getEmployerHealthPercent() != null)
                com.bosskin.core.HrmCompany.update(c, s -> s.setEmployerHealthRate(employerRate(req.getPayroll().getEmployerHealthPercent())));
            if (req.getPayroll().getEmployerUnemploymentPercent() != null)
                com.bosskin.core.HrmCompany.update(c, s -> s.setEmployerUnemploymentRate(employerRate(req.getPayroll().getEmployerUnemploymentPercent())));
        }
        if (req.getAttendance().getDeviceBindingEnabled() != null) {
            com.bosskin.core.HrmCompany.update(c, s -> s.setDeviceBindingEnabled(req.getAttendance().getDeviceBindingEnabled()));
        }
        if (req.getAttendance().getLocationCheckEnabled() != null) {
            com.bosskin.core.HrmCompany.update(c, s -> s.setLocationCheckEnabled(req.getAttendance().getLocationCheckEnabled()));
        }
        if (req.getAttendance().getShowPunchLocation() != null) {
            com.bosskin.core.HrmCompany.update(c, s -> s.setShowPunchLocation(req.getAttendance().getShowPunchLocation()));
        }
        if (req.getAttendance().getPunchNoteEnabled() != null) {
            com.bosskin.core.HrmCompany.update(c, s -> s.setPunchNoteEnabled(req.getAttendance().getPunchNoteEnabled()));
        }
        if (req.getAttendance().getManualPresentEnabled() != null) {
            com.bosskin.core.HrmCompany.update(c, s -> s.setManualPresentEnabled(req.getAttendance().getManualPresentEnabled()));
        }
        if (req.getAttendance().getGpsMaxAccuracyMeters() != null) {
            int m = req.getAttendance().getGpsMaxAccuracyMeters();
            if (m < 50 || m > 1000)
                throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST, "error.attendance.gps_accuracy_invalid");
            com.bosskin.core.HrmCompany.update(c, s -> s.setGpsMaxAccuracyMeters(m));
        }
        {
            var at = req.getAttendance();
            if (at.getPunchPhotoEnabled() != null || at.getPunchPhotoDays() != null) {
                if (at.getPunchPhotoDays() != null && (at.getPunchPhotoDays() < 7 || at.getPunchPhotoDays() > 365))
                    throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST, "error.punch_photo.days_invalid");
                com.bosskin.core.HrmCompany.update(c, s -> {
                    if (at.getPunchPhotoEnabled() != null) s.setPunchPhotoEnabled(at.getPunchPhotoEnabled());
                    if (at.getPunchPhotoDays() != null) s.setPunchPhotoDays(at.getPunchPhotoDays());
                });
            }
            if (at.getFacePunchEnabled() != null || at.getFaceRequired() != null || at.getFaceMatchThreshold() != null || at.getFaceOnMismatch() != null) {
                faceService.validateSettings(at.getFacePunchEnabled(), at.getFaceMatchThreshold(), at.getFaceOnMismatch());
                com.bosskin.core.HrmCompany.update(c, s -> {
                    if (at.getFacePunchEnabled() != null) s.setFacePunchEnabled(at.getFacePunchEnabled());
                    if (at.getFaceRequired() != null) s.setFaceRequired(at.getFaceRequired());
                    if (at.getFaceMatchThreshold() != null) s.setFaceMatchThreshold(java.math.BigDecimal.valueOf(at.getFaceMatchThreshold()));
                    if (at.getFaceOnMismatch() != null) s.setFaceOnMismatch(at.getFaceOnMismatch());
                });
            }
        }
        var ipReq = req.getAttendance();
        if (ipReq.getIpCheckEnabled() != null || ipReq.getIpCheckEnforced() != null || ipReq.getAllowedIps() != null) {
            final String ips;
            try { ips = ipReq.getAllowedIps() == null ? null : com.bosskin.core.IpRules.normalize(ipReq.getAllowedIps()); }
            catch (IllegalArgumentException e) { throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST, e.getMessage()); }
            com.bosskin.core.HrmCompany.update(c, s -> {
                if (ipReq.getIpCheckEnabled() != null) s.setIpCheckEnabled(ipReq.getIpCheckEnabled());
                if (ipReq.getIpCheckEnforced() != null) s.setIpCheckEnforced(ipReq.getIpCheckEnforced());
                if (ipReq.getAllowedIps() != null) s.setAllowedIps(ips);
            });
        }
        if (req.getAttendance().getCheckInWithoutShift() != null) {
            com.bosskin.core.HrmCompany.update(c, s -> s.setCheckInWithoutShift(req.getAttendance().getCheckInWithoutShift()));
        }
        if (Boolean.TRUE.equals(req.getAttendance().getNoShiftLimitsSet())) {
            com.bosskin.core.HrmCompany.update(c, s -> s.setNoShiftMaxSessionMinutes(hoursToMinutes(req.getAttendance().getNoShiftMaxSessionHours(), 1, 48)));
            com.bosskin.core.HrmCompany.update(c, s -> s.setNoShiftMaxCountedMinutes(hoursToMinutes(req.getAttendance().getNoShiftMaxCountedHours(), 1, 24)));
        }
        com.bosskin.core.HrmCompany.update(c, s -> s.setCheckInLatitude(req.getAttendance().getCheckInLatitude()));
        com.bosskin.core.HrmCompany.update(c, s -> s.setCheckInLongitude(req.getAttendance().getCheckInLongitude()));
        if (req.getAttendance().getCheckInRadiusMeters() != null) {
            com.bosskin.core.HrmCompany.update(c, s -> s.setCheckInRadiusMeters(req.getAttendance().getCheckInRadiusMeters()));
        }
        if (req.getAttendance().getCheckInBeforeMinutes() != null && req.getAttendance().getCheckInBeforeMinutes() >= 0) {
            com.bosskin.core.HrmCompany.update(c, s -> s.setCheckInBeforeMinutes(req.getAttendance().getCheckInBeforeMinutes()));
        }
        if (req.getAttendance().getCheckInAfterMinutes() != null && req.getAttendance().getCheckInAfterMinutes() >= 0) {
            com.bosskin.core.HrmCompany.update(c, s -> s.setCheckInAfterMinutes(req.getAttendance().getCheckInAfterMinutes()));
        }
        if (req.getAttendance().getCheckOutBeforeMinutes() != null && req.getAttendance().getCheckOutBeforeMinutes() >= 0) {
            com.bosskin.core.HrmCompany.update(c, s -> s.setCheckOutBeforeMinutes(req.getAttendance().getCheckOutBeforeMinutes()));
        }
        if (req.getAttendance().getCheckOutAfterMinutes() != null && req.getAttendance().getCheckOutAfterMinutes() >= 0) {
            com.bosskin.core.HrmCompany.update(c, s -> s.setCheckOutAfterMinutes(req.getAttendance().getCheckOutAfterMinutes()));
        }
        if (req.getAttendance().getCheckInToleranceMinutes() != null) {
            validateTolerance(req.getAttendance().getCheckInToleranceMinutes(), "checkIn");
            com.bosskin.core.HrmCompany.update(c, s -> s.setCheckInToleranceMinutes(req.getAttendance().getCheckInToleranceMinutes()));
        }
        if (req.getAttendance().getCheckOutToleranceMinutes() != null) {
            validateTolerance(req.getAttendance().getCheckOutToleranceMinutes(), "checkOut");
            com.bosskin.core.HrmCompany.update(c, s -> s.setCheckOutToleranceMinutes(req.getAttendance().getCheckOutToleranceMinutes()));
        }
        boolean roundingSet = Boolean.TRUE.equals(req.getAttendance().getRoundingSet());
        if (roundingSet || req.getAttendance().getRoundingCheckInMinutes() != null) {
            validateRounding(req.getAttendance().getRoundingCheckInMinutes(), "checkIn");
            com.bosskin.core.HrmCompany.update(c, s -> s.setRoundingCheckInMinutes(req.getAttendance().getRoundingCheckInMinutes()));
        }
        if (roundingSet || req.getAttendance().getRoundingCheckOutMinutes() != null) {
            validateRounding(req.getAttendance().getRoundingCheckOutMinutes(), "checkOut");
            com.bosskin.core.HrmCompany.update(c, s -> s.setRoundingCheckOutMinutes(req.getAttendance().getRoundingCheckOutMinutes()));
        }
        if (roundingSet || req.getAttendance().getRoundingWorkMinutes() != null) {
            validateRounding(req.getAttendance().getRoundingWorkMinutes(), "work");
            com.bosskin.core.HrmCompany.update(c, s -> s.setRoundingWorkMinutes(req.getAttendance().getRoundingWorkMinutes()));
        }

        if (req.getApproval() != null) {
            try {
                com.bosskin.core.HrmCompany.update(c, s -> s.setApprovalMode(com.bosskin.entity.setting.HrmCompanySettings.ApprovalMode.valueOf(req.getApproval().getMode())));
            } catch (IllegalArgumentException | NullPointerException ex) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.company.approval_mode_invalid");
            }
        }

        if (req.getContract() != null) {
            int days = req.getContract().getExpiryWarningDays();
            if (days < 1 || days > 180) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.company.contract_warning_days_invalid");
            }
            com.bosskin.core.HrmCompany.update(c, s -> s.setContractExpiryWarningDays(days));
        }

        if (req.getWorkflow() != null) {
            com.bosskin.core.HrmCompany.update(c, s -> s.setWorkflowEnabled(req.getWorkflow().isEnabled()));
        }
        if (req.getKpi() != null) {
            com.bosskin.core.HrmCompany.update(c, s -> s.setKpiEnabled(req.getKpi().isEnabled()));
        }
        if (req.getPiece() != null) {
            com.bosskin.core.HrmCompany.update(c, s -> s.setPieceEnabled(req.getPiece().isEnabled()));
        }
        if (req.getShiftRegistration() != null) {
            com.bosskin.core.HrmCompany.update(c, s -> s.setShiftRegistrationEnabled(req.getShiftRegistration().isEnabled()));
        }
        if (req.getShiftLocation() != null) {
            com.bosskin.core.HrmCompany.update(c, s -> s.setShiftLocationEnabled(req.getShiftLocation().isEnabled()));
        }
        if (req.getWorkLocations() != null) {
            com.bosskin.core.HrmCompany.update(c, s -> s.setWorkLocationsEnabled(req.getWorkLocations().isEnabled()));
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
                .dayNightMode(com.bosskin.core.HrmCompany.of(c).isAttendanceDayNightMode())
                .otEnabled(com.bosskin.core.HrmCompany.of(c).isAttendanceOtEnabled())
                .dayStartTime(com.bosskin.core.HrmCompany.of(c).getDayStartTime())
                .dayEndTime(com.bosskin.core.HrmCompany.of(c).getDayEndTime())
                .locationCheckEnabled(com.bosskin.core.HrmCompany.of(c).isLocationCheckEnabled())
                .deviceBindingEnabled(com.bosskin.core.HrmCompany.of(c).isDeviceBindingEnabled())
                .checkInWithoutShift(com.bosskin.core.HrmCompany.of(c).isCheckInWithoutShift())
                .showPunchLocation(com.bosskin.core.HrmCompany.of(c).isShowPunchLocation())
                .punchNoteEnabled(com.bosskin.core.HrmCompany.of(c).isPunchNoteEnabled())
                .manualPresentEnabled(com.bosskin.core.HrmCompany.of(c).isManualPresentEnabled())
                .gpsMaxAccuracyMeters(com.bosskin.core.HrmCompany.of(c).getGpsMaxAccuracyMeters())
                .facePunchEnabled(com.bosskin.core.HrmCompany.of(c).isFacePunchEnabled())
                .faceRequired(com.bosskin.core.HrmCompany.of(c).isFaceRequired())
                .punchPhotoEnabled(com.bosskin.core.HrmCompany.of(c).isPunchPhotoEnabled())
                .punchPhotoDays(com.bosskin.core.HrmCompany.of(c).getPunchPhotoDays())
                .faceMatchThreshold(com.bosskin.core.HrmCompany.of(c).getFaceMatchThreshold().doubleValue())
                .faceOnMismatch(com.bosskin.core.HrmCompany.of(c).getFaceOnMismatch())
                .ipCheckEnabled(com.bosskin.core.HrmCompany.of(c).isIpCheckEnabled())
                .ipCheckEnforced(com.bosskin.core.HrmCompany.of(c).isIpCheckEnforced())
                .allowedIps(com.bosskin.core.HrmCompany.of(c).getAllowedIps())
                .noShiftMaxSessionHours(com.bosskin.core.HrmCompany.of(c).getNoShiftMaxSessionMinutes() == null ? null : com.bosskin.core.HrmCompany.of(c).getNoShiftMaxSessionMinutes() / 60.0)
                .noShiftMaxCountedHours(com.bosskin.core.HrmCompany.of(c).getNoShiftMaxCountedMinutes() == null ? null : com.bosskin.core.HrmCompany.of(c).getNoShiftMaxCountedMinutes() / 60.0)
                .checkInLatitude(com.bosskin.core.HrmCompany.of(c).getCheckInLatitude())
                .checkInLongitude(com.bosskin.core.HrmCompany.of(c).getCheckInLongitude())
                .checkInRadiusMeters(com.bosskin.core.HrmCompany.of(c).getCheckInRadiusMeters())
                .checkInBeforeMinutes(com.bosskin.core.HrmCompany.of(c).getCheckInBeforeMinutes())
                .checkInAfterMinutes(com.bosskin.core.HrmCompany.of(c).getCheckInAfterMinutes())
                .checkOutBeforeMinutes(com.bosskin.core.HrmCompany.of(c).getCheckOutBeforeMinutes())
                .checkOutAfterMinutes(com.bosskin.core.HrmCompany.of(c).getCheckOutAfterMinutes())
                .checkInToleranceMinutes(com.bosskin.core.HrmCompany.of(c).getCheckInToleranceMinutes())
                .checkOutToleranceMinutes(com.bosskin.core.HrmCompany.of(c).getCheckOutToleranceMinutes())
                .roundingCheckInMinutes(com.bosskin.core.HrmCompany.of(c).getRoundingCheckInMinutes())
                .roundingCheckOutMinutes(com.bosskin.core.HrmCompany.of(c).getRoundingCheckOutMinutes())
                .roundingWorkMinutes(com.bosskin.core.HrmCompany.of(c).getRoundingWorkMinutes())
                .build())
            .leaves(CompanySettingDTO.LeaveSetting.builder()
                .hoursPerDay(com.bosskin.core.HrmCompany.of(c).getLeaveHoursPerDay())
                .build())
            .regional(CompanySettingDTO.RegionalSetting.builder()
                .currencyCode(RegionalSettingService.of(c).getCurrencyCode())
                .timezone(RegionalSettingService.of(c).getTimezone())
                .build())
            .payroll(CompanySettingDTO.PayrollSetting.builder()
                .standardWorkDays(com.bosskin.core.HrmCompany.of(c).getStandardWorkDays())
                .payrollCutoffDay(com.bosskin.core.HrmCompany.of(c).getPayrollCutoffDay())
                .minWageRegion(com.bosskin.core.HrmCompany.of(c).getMinWageRegion())
                .standardDaysFromCalendar(com.bosskin.core.HrmCompany.of(c).isStandardDaysFromCalendar())
                .employerSocialPercent(percent(com.bosskin.core.HrmCompany.of(c).getEmployerSocialRate()))
                .employerHealthPercent(percent(com.bosskin.core.HrmCompany.of(c).getEmployerHealthRate()))
                .employerUnemploymentPercent(percent(com.bosskin.core.HrmCompany.of(c).getEmployerUnemploymentRate()))
                .build())
            .approval(CompanySettingDTO.ApprovalSetting.builder()
                .mode((com.bosskin.core.HrmCompany.of(c).getApprovalMode() != null ? com.bosskin.core.HrmCompany.of(c).getApprovalMode() : com.bosskin.entity.setting.HrmCompanySettings.ApprovalMode.PERMISSION).name())
                .build())
            .contract(CompanySettingDTO.ContractSetting.builder()
                .expiryWarningDays(com.bosskin.core.HrmCompany.of(c).getContractExpiryWarningDays())
                .build())
            .shiftRegistration(CompanySettingDTO.ShiftRegistrationSetting.builder()
                .enabled(com.bosskin.core.HrmCompany.of(c).isShiftRegistrationEnabled())
                .build())
            .shiftLocation(CompanySettingDTO.ShiftLocationSetting.builder()
                .enabled(com.bosskin.core.HrmCompany.of(c).isShiftLocationEnabled())
                .build())
            .workLocations(CompanySettingDTO.WorkLocationsSetting.builder()
                .enabled(com.bosskin.core.HrmCompany.of(c).isWorkLocationsEnabled())
                .build())
            .workflow(CompanySettingDTO.WorkflowSetting.builder()
                .enabled(com.bosskin.core.HrmCompany.of(c).isWorkflowEnabled())
                .build())
            .kpi(CompanySettingDTO.KpiSetting.builder()
                .enabled(com.bosskin.core.HrmCompany.of(c).isKpiEnabled())
                .build())
            .piece(CompanySettingDTO.PieceSetting.builder()
                .enabled(com.bosskin.core.HrmCompany.of(c).isPieceEnabled())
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
