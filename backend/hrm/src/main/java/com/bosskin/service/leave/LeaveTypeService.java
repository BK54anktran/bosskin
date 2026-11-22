package com.bosskin.service.leave;
import com.bosskin.entity.Company;
import com.bosskin.entity.leave.LeaveType;
import com.bosskin.repository.leave.LeaveTypeRepository;


import com.bosskin.dto.leave.LeaveDTO;
import com.bosskin.entity.*;
import com.bosskin.repository.*;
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

/** Danh mục loại phép (tạo, sửa, xoá). */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class LeaveTypeService {

    private final LeaveTypeRepository leaveTypeRepository;

    public List<LeaveDTO.LeaveTypeResponse> getTypes(Long companyId) {
        return leaveTypeRepository.findByCompanyIdAndDeletedFalseOrderByNameAsc(companyId).stream()
            .map(this::toLeaveTypeResponse)
            .toList();
    }

    @Transactional
    public LeaveDTO.LeaveTypeResponse createType(Long companyId, LeaveDTO.LeaveTypeUpsert req) {
        if (leaveTypeRepository.existsByCompanyIdAndCodeIgnoreCaseAndDeletedFalse(companyId, req.getCode())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "error.leave_type.code_duplicate");
        }
        LeaveType type = LeaveType.builder()
            .company(companyRef(companyId))
            .code(req.getCode().trim().toUpperCase())
            .name(req.getName().trim())
            .unit(req.getUnit())
            .deductPerDay(normalizeDeductPerDay(req.getUnit(), req.getDeductPerDay()))
            .paid(Boolean.TRUE.equals(req.getPaid()))
            .requiresBalance(req.getRequiresBalance() != null ? req.getRequiresBalance() : Boolean.TRUE.equals(req.getPaid()))
            .active(Boolean.TRUE.equals(req.getActive()))
            .description(req.getDescription())
            .build();
        return toLeaveTypeResponse(leaveTypeRepository.save(type));
    }

    @Transactional
    public LeaveDTO.LeaveTypeResponse updateType(Long companyId, Long id, LeaveDTO.LeaveTypeUpsert req) {
        LeaveType type = leaveTypeRepository.findByIdAndCompanyIdAndDeletedFalse(id, companyId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.leave_type.not_found"));
        if (leaveTypeRepository.existsByCompanyIdAndCodeIgnoreCaseAndIdNotAndDeletedFalse(companyId, req.getCode(), id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "error.leave_type.code_duplicate");
        }
        type.setCode(req.getCode().trim().toUpperCase());
        type.setName(req.getName().trim());
        type.setUnit(req.getUnit());
        type.setDeductPerDay(normalizeDeductPerDay(req.getUnit(), req.getDeductPerDay()));
        type.setPaid(Boolean.TRUE.equals(req.getPaid()));
        type.setRequiresBalance(req.getRequiresBalance() != null ? req.getRequiresBalance() : Boolean.TRUE.equals(req.getPaid()));
        type.setActive(Boolean.TRUE.equals(req.getActive()));
        type.setDescription(req.getDescription());
        return toLeaveTypeResponse(leaveTypeRepository.save(type));
    }

    @Transactional
    public void deleteType(Long companyId, Long id) {
        LeaveType type = leaveTypeRepository.findByIdAndCompanyIdAndDeletedFalse(id, companyId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.leave_type.not_found"));
        type.setDeleted(true);
        type.setActive(false);
        leaveTypeRepository.save(type);
    }

    private LeaveDTO.LeaveTypeResponse toLeaveTypeResponse(LeaveType t) {
        return LeaveDTO.LeaveTypeResponse.builder()
            .id(t.getId()).code(t.getCode()).name(t.getName())
            .unit(t.getUnit()).deductPerDay(t.getDeductPerDay()).paid(t.isPaid()).requiresBalance(t.isRequiresBalance()).active(t.isActive())
            .description(t.getDescription())
            .build();
    }

    private BigDecimal normalizeDeductPerDay(LeaveType.Unit unit, BigDecimal value) {
        if (unit == LeaveType.Unit.HOUR) {
            return BigDecimal.ONE.setScale(2, RoundingMode.HALF_UP);
        }
        if (value == null || value.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.leave_type.deduct_per_day_invalid");
        }
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    private Company companyRef(Long id) {
        Company c = new Company();
        c.setId(id);
        return c;
    }
}
