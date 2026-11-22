package com.bosskin.service.shift;
import com.bosskin.entity.User;
import com.bosskin.entity.employee.Employee;
import com.bosskin.entity.shift.ShiftRegistration;
import com.bosskin.entity.shift.ShiftRegistrationRound;
import com.bosskin.entity.shift.WorkShift;
import com.bosskin.repository.shift.ShiftRegistrationRepository;
import com.bosskin.repository.shift.ShiftRegistrationRoundRepository;


import com.bosskin.audit.AuditService;
import com.bosskin.dto.shift.ShiftDTO;
import com.bosskin.dto.shift.ShiftRegistrationDTO;
import com.bosskin.entity.*;
import com.bosskin.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

import static com.bosskin.service.shift.ShiftRegistrationService.*;

/** Nhân viên tự xem và đăng ký lịch làm việc theo đợt. */
@Service
@RequiredArgsConstructor
public class ShiftRegistrationSelfService {

    private final ShiftRegistrationRoundRepository roundRepo;
    private final ShiftRegistrationRepository regRepo;
    private final AuditService audit;
    private final ShiftRegistrationService registration;

    /** Đợt đang mở của tôi + đợt đã đóng chưa qua quá 7 ngày. */
    @Transactional(readOnly = true)
    public List<ShiftRegistrationDTO.RoundResponse> myRounds(User user) {
        Long companyId = registration.requireEnabled(user);
        Employee me = registration.requireEmployee(user);
        LocalDate cutoff = registration.today().minusDays(7);
        ShiftRegistrationService.Context ctx = registration.newContext(companyId);
        return roundRepo.findByCompanyIdOrderByFromDateDescIdDesc(companyId).stream()
            .filter(r -> r.getStatus() != ShiftRegistrationRound.Status.DRAFT)
            .filter(r -> r.getStatus() == ShiftRegistrationRound.Status.OPEN || !r.getToDate().isBefore(cutoff))
            .filter(r -> registration.eligible(r, me))
            .map(r -> registration.toRoundResponse(r, ctx, 0))
            .toList();
    }

    @Transactional(readOnly = true)
    public ShiftRegistrationDTO.SelfRoundResponse myRound(User user, Long roundId) {
        Long companyId = registration.requireEnabled(user);
        Employee me = registration.requireEmployee(user);
        ShiftRegistrationRound r = roundRepo.findByIdAndCompanyId(roundId, companyId)
            .filter(x -> x.getStatus() != ShiftRegistrationRound.Status.DRAFT)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.shift_registration.not_found"));
        if (!registration.eligible(r, me) && regRepo.findByRoundIdAndEmployeeIdOrderByWorkDateAscStartTimeAsc(r.getId(), me.getId()).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.shift_registration.not_in_scope");
        }
        return registration.selfResponse(r, me, registration.newContext(companyId));
    }

    /**
     * Ghi cả lịch của tôi trong đợt: thay mọi đăng ký chưa duyệt; ngày đã có khung được duyệt giữ nguyên (khung gửi
     * cho ngày đó bị bỏ qua).
     */
    @Transactional
    public ShiftRegistrationDTO.SelfRoundResponse saveMine(User user, Long roundId, ShiftRegistrationDTO.SelfSaveRequest req) {
        Long companyId = registration.requireEnabled(user);
        Employee me = registration.requireEmployee(user);
        ShiftRegistrationRound r = roundRepo.findByIdAndCompanyId(roundId, companyId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.shift_registration.not_found"));
        if (r.getStatus() != ShiftRegistrationRound.Status.OPEN) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "error.shift_registration.not_open");
        }
        if (!registration.eligible(r, me)) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.shift_registration.not_in_scope");

        ShiftRegistrationService.Context ctx = registration.newContext(companyId);
        List<ShiftRegistration> existing = regRepo.findByRoundIdAndEmployeeIdOrderByWorkDateAscStartTimeAsc(r.getId(), me.getId());
        Set<LocalDate> lockedDays = existing.stream()
            .filter(x -> x.getStatus() == ShiftRegistration.Status.APPROVED)
            .map(ShiftRegistration::getWorkDate).collect(Collectors.toSet());
        LocalDate today = registration.today();

        // Kiểm tra + dựng các khung mới, nhóm theo ngày.
        Map<LocalDate, List<ShiftRegistration>> byDay = new TreeMap<>();
        for (ShiftRegistrationDTO.SlotInput in : req.getSlots()) {
            LocalDate d = in.getWorkDate();
            if (lockedDays.contains(d)) continue;
            if (d.isBefore(r.getFromDate()) || d.isAfter(r.getToDate())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.shift_registration.outside_round|" + d.format(DMY));
            }
            if (d.isBefore(today)) {
                // Ngày đã qua: giữ nguyên đăng ký cũ, không cho thêm mới.
                boolean same = existing.stream().anyMatch(x -> x.getWorkDate().equals(d) && sameSlot(x, in));
                if (same) continue;
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.shift_registration.past_date|" + d.format(DMY));
            }
            byDay.computeIfAbsent(d, k -> new ArrayList<>()).add(buildSlot(r, me, in, ctx));
        }
        for (Map.Entry<LocalDate, List<ShiftRegistration>> e : byDay.entrySet()) validateDay(e.getKey(), e.getValue());

        Set<LocalDate> dayset = new HashSet<>(byDay.keySet());
        dayset.addAll(lockedDays);
        existing.stream()
            .filter(x -> x.getWorkDate().isBefore(today) && x.getStatus() != ShiftRegistration.Status.REJECTED)
            .forEach(x -> dayset.add(x.getWorkDate()));
        int days = dayset.size();
        if (r.getMinDays() != null && days > 0 && days < r.getMinDays()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.shift_registration.min_days|" + r.getMinDays());
        }

        // Thay: xoá mềm đăng ký chưa duyệt của ngày chưa qua, thêm khung mới.
        for (ShiftRegistration x : existing) {
            if (x.getStatus() == ShiftRegistration.Status.APPROVED || x.getWorkDate().isBefore(today)) continue;
            x.setDeleted(true);
            regRepo.save(x);
        }
        byDay.values().forEach(regRepo::saveAll);
        regRepo.flush();
        audit.log("SHIFT_REG_SUBMIT").entity("SHIFT_REG_ROUND", r.getId())
            .summary(me.getEmployeeCode() + " " + me.getFullName() + " — " + r.getName())
            .detail(AuditService.map("days", byDay.size()))
            .save();
        return registration.selfResponse(r, me, ctx);
    }

    private ShiftRegistration buildSlot(ShiftRegistrationRound r, Employee me, ShiftRegistrationDTO.SlotInput in, ShiftRegistrationService.Context ctx) {
        ShiftRegistration.Kind kind;
        try {
            kind = ShiftRegistration.Kind.valueOf(in.getKind());
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.shift_registration.invalid_time");
        }
        ShiftRegistration s = ShiftRegistration.builder()
            .roundId(r.getId()).employee(me).workDate(in.getWorkDate()).kind(kind)
            .note(in.getNote() != null && !in.getNote().isBlank() ? in.getNote().trim() : null)
            .build();
        switch (kind) {
            case ANY -> { /* rảnh cả ngày: không có giờ */ }
            case SHIFT -> {
                WorkShift ws = ctx.shift(in.getShiftId());
                if (ws == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.shift.not_found");
                s.setShiftId(ws.getId());
                s.setStartTime(ws.getStartTime());
                s.setEndTime(ws.getEndTime());
            }
            case CUSTOM -> {
                if (in.getStartTime() == null || in.getEndTime() == null || in.getStartTime().equals(in.getEndTime())) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.shift_registration.invalid_time");
                }
                s.setStartTime(in.getStartTime().withSecond(0).withNano(0));
                s.setEndTime(in.getEndTime().withSecond(0).withNano(0));
                checkLimits(r, s.getStartTime(), s.getEndTime());
            }
        }
        return s;
    }

    /** Giới hạn của đợt áp cho giờ tuỳ chỉnh (ca có sẵn do công ty đặt nên không chặn). */
    static void checkLimits(ShiftRegistrationRound r, LocalTime start, LocalTime end) {
        boolean overnight = end.isBefore(start);
        if (!overnight && r.getEarliestTime() != null && r.getLatestTime() != null
            && (start.isBefore(r.getEarliestTime()) || end.isAfter(r.getLatestTime()))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.shift_registration.outside_window|"
                + r.getEarliestTime().format(HM) + "|" + r.getLatestTime().format(HM));
        }
        if (overnight && r.getEarliestTime() != null && r.getLatestTime() != null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.shift_registration.outside_window|"
                + r.getEarliestTime().format(HM) + "|" + r.getLatestTime().format(HM));
        }
        BigDecimal hours = BigDecimal.valueOf(minutes(start, end)).divide(BigDecimal.valueOf(60), 2, java.math.RoundingMode.HALF_UP);
        if (r.getMinHours() != null && hours.compareTo(r.getMinHours()) < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.shift_registration.too_short|" + plain(r.getMinHours()));
        }
        if (r.getMaxHours() != null && hours.compareTo(r.getMaxHours()) > 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.shift_registration.too_long|" + plain(r.getMaxHours()));
        }
    }

    /** ≤ 2 khung / ngày, "rảnh cả ngày" đứng một mình, các khung không chồng giờ. */
    static void validateDay(LocalDate d, List<ShiftRegistration> slots) {
        String day = d.format(DMY);
        if (slots.size() > MAX_SLOTS_PER_DAY) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.shift_registration.too_many_slots|" + day);
        }
        if (slots.size() > 1 && slots.stream().anyMatch(s -> s.getKind() == ShiftRegistration.Kind.ANY)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.shift_registration.any_alone|" + day);
        }
        for (int i = 0; i < slots.size(); i++) {
            for (int j = i + 1; j < slots.size(); j++) {
                ShiftRegistration a = slots.get(i), b = slots.get(j);
                if (overlaps(a.getStartTime(), a.getEndTime(), b.getStartTime(), b.getEndTime())) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.shift_registration.overlap_slot|" + day);
                }
            }
        }
    }
}
