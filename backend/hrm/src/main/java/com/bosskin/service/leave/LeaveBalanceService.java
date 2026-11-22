package com.bosskin.service.leave;
import com.bosskin.entity.employee.Employee;
import com.bosskin.entity.leave.LeaveGrant;
import com.bosskin.entity.leave.LeaveLedgerEntry;
import com.bosskin.entity.leave.LeaveRequest;
import com.bosskin.entity.leave.LeaveType;
import com.bosskin.repository.CompanyRepository;
import com.bosskin.repository.leave.LeaveGrantRepository;
import com.bosskin.repository.leave.LeaveLedgerEntryRepository;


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

/** Số dư phép: trừ / hoàn quỹ, sổ cái, quy đổi ngày – giờ. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class LeaveBalanceService {

    private final LeaveGrantRepository leaveGrantRepository;
    private final LeaveLedgerEntryRepository ledgerRepository;
    private final CompanyRepository companyRepository;

    /**
     * L13 — trừ phép trên các quỹ dùng được của loại phép và ghi sổ từng quỹ đã đổi.
     * {@code source} là đơn gốc (đơn lẻ hoặc đơn cha của nhóm).
     */
    public void deductWithLedger(LeaveRequest source, Employee emp, boolean isHourType,
                                  BigDecimal amount, BigDecimal hpd) {
        List<LeaveGrant> usable = leaveGrantRepository.findUsableGrantsForType(
            emp.getId(), source.getLeaveType().getId(), source.getFromDate());
        BigDecimal remaining = amount;
        List<LeaveLedgerEntry> entries = new ArrayList<>();
        for (LeaveGrant g : usable) {
            if (remaining.compareTo(BigDecimal.ZERO) <= 0) break;
            BigDecimal d0 = g.getUsedDays(), h0 = g.getUsedHours();
            remaining = isHourType ? deductHours(g, remaining, hpd) : deductDays(g, remaining, hpd);
            BigDecimal dd = g.getUsedDays().subtract(d0), dh = g.getUsedHours().subtract(h0);
            if (dd.signum() != 0 || dh.signum() != 0) {
                entries.add(LeaveLedgerEntry.builder()
                    .companyId(emp.getCompany().getId()).employeeId(emp.getId())
                    .grant(g).request(source).kind(LeaveLedgerEntry.Kind.DEDUCT)
                    .days(dd).hours(dh).build());
            }
        }
        leaveGrantRepository.saveAll(usable);
        ledgerRepository.saveAll(entries);
    }

    /**
     * L13 — hoàn phép theo sổ: đảo ngược đúng các quỹ mà đơn gốc đã trừ (quỹ trừ sau hoàn trước).
     * Trả false nếu đơn không có dòng sổ (đơn tạo trước V8) để dùng cách hoàn cũ.
     */
    private boolean refundFromLedger(LeaveRequest request, BigDecimal amount, boolean isHour, BigDecimal hpd) {
        LeaveRequest source = request.getParent() != null ? request.getParent() : request;
        List<LeaveLedgerEntry> entries = ledgerRepository.findByRequestIdFetchGrant(source.getId());
        if (entries.isEmpty()) return false;

        // Phần còn trừ (chưa hoàn) trên từng quỹ, giữ thứ tự quỹ được trừ
        Map<Long, BigDecimal[]> net = new LinkedHashMap<>();
        Map<Long, LeaveGrant> grants = new HashMap<>();
        for (LeaveLedgerEntry e : entries) {
            BigDecimal[] n = net.computeIfAbsent(e.getGrant().getId(), k -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});
            int sign = e.getKind() == LeaveLedgerEntry.Kind.DEDUCT ? 1 : -1;
            n[0] = n[0].add(e.getDays().multiply(BigDecimal.valueOf(sign)));
            n[1] = n[1].add(e.getHours().multiply(BigDecimal.valueOf(sign)));
            grants.put(e.getGrant().getId(), e.getGrant());
        }
        List<Long> order = new ArrayList<>(net.keySet());
        Collections.reverse(order);

        BigDecimal remainingH = isHour ? amount : amount.multiply(hpd);
        List<LeaveLedgerEntry> refunds = new ArrayList<>();
        for (Long gid : order) {
            if (remainingH.signum() <= 0) break;
            BigDecimal[] n = net.get(gid);
            BigDecimal netH = n[0].multiply(hpd).add(n[1]);
            if (netH.signum() <= 0) continue;
            LeaveGrant g = grants.get(gid);
            BigDecimal rd, rh;
            if (remainingH.compareTo(netH) >= 0) {
                rd = n[0]; rh = n[1];
                remainingH = remainingH.subtract(netH);
            } else {
                BigDecimal f = remainingH.divide(netH, 8, RoundingMode.HALF_UP);
                rd = n[0].multiply(f).setScale(4, RoundingMode.HALF_UP);
                rh = n[1].multiply(f).setScale(4, RoundingMode.HALF_UP);
                remainingH = BigDecimal.ZERO;
            }
            BigDecimal d0 = g.getUsedDays(), h0 = g.getUsedHours();
            applyRefund(g, rd, rh, hpd);
            refunds.add(LeaveLedgerEntry.builder()
                .companyId(source.getCompany().getId()).employeeId(source.getEmployee().getId())
                .grant(g).request(source).kind(LeaveLedgerEntry.Kind.REFUND)
                .days(d0.subtract(g.getUsedDays())).hours(h0.subtract(g.getUsedHours())).build());
        }
        leaveGrantRepository.saveAll(grants.values());
        ledgerRepository.saveAll(refunds);
        return true;
    }

    /** Trừ lại usedDays/usedHours; ngày lẻ chuyển sang giờ theo quy ước của deductHours. */
    private static void applyRefund(LeaveGrant g, BigDecimal days, BigDecimal hours, BigDecimal hpd) {
        BigDecimal d = g.getUsedDays().subtract(days);
        BigDecimal h = g.getUsedHours().subtract(hours);
        BigDecimal frac = d.subtract(d.setScale(0, RoundingMode.FLOOR));
        boolean wasWhole = g.getUsedDays().stripTrailingZeros().scale() <= 0;
        if (h.signum() < 0 || (wasWhole && frac.signum() != 0)) {
            BigDecimal total = d.multiply(hpd).add(h).max(BigDecimal.ZERO);
            d = total.divideToIntegralValue(hpd);
            h = total.subtract(d.multiply(hpd));
        }
        g.setUsedDays(d.max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP));
        g.setUsedHours(h.max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP));
    }

    /** Loại phép trừ quỹ khi công ty còn tính năng Quỹ phép (LEAVE_BALANCE); tắt tính năng thì mọi loại coi như không trừ quỹ. */
    public boolean usesBalance(LeaveType type, Employee emp) {
        return type.isRequiresBalance() && (emp.getCompany() == null || emp.getCompany().hasFeature(com.bosskin.core.CompanyFeatures.LEAVE_BALANCE));
    }

    /** Hoàn lại phép khi request bị hủy/từ chối. */
    public void refundBalance(LeaveRequest request, BigDecimal hpd) {
        if (request.getLeaveType() != null && !request.getLeaveType().isRequiresBalance()) return; // L8
        boolean isHour = request.getLeaveType() != null
            && request.getLeaveType().getUnit() == LeaveType.Unit.HOUR;
        BigDecimal amount = request.getRequestedAmount();
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) return;
        if (refundFromLedger(request, amount, isHour, hpd)) return;
        // Đơn cũ chưa có sổ: nếu công ty đã tắt Quỹ phép thì đơn đó không bị trừ (hoặc không còn quản lý quỹ) → không hoàn
        if (request.getLeaveType() != null && request.getEmployee() != null && !usesBalance(request.getLeaveType(), request.getEmployee())) return;

        // Lấy các grant đã trừ (ngược chiều deduct: DESC)
        List<LeaveGrant> grants = leaveGrantRepository.findUsableGrantsForRefund(
            request.getEmployee().getId(), request.getFromDate());

        BigDecimal remaining = amount;
        for (LeaveGrant g : grants) {
            if (remaining.compareTo(BigDecimal.ZERO) <= 0) break;
            if (isHour) {
                // Hoàn giờ lẻ trước (usedHours)
                BigDecimal refundH = g.getUsedHours().min(remaining);
                g.setUsedHours(g.getUsedHours().subtract(refundH));
                remaining = remaining.subtract(refundH);
                // Còn thiếu → hoàn ngày nguyên (usedDays)
                if (remaining.compareTo(BigDecimal.ZERO) > 0) {
                    BigDecimal wholeDays = remaining.divideToIntegralValue(hpd).min(g.getUsedDays());
                    if (wholeDays.compareTo(BigDecimal.ZERO) > 0) {
                        g.setUsedDays(g.getUsedDays().subtract(wholeDays));
                        remaining = remaining.subtract(wholeDays.multiply(hpd));
                    }
                    // Giờ lẻ còn lại sau khi hoàn ngày
                    if (remaining.compareTo(BigDecimal.ZERO) > 0 && g.getUsedDays().compareTo(BigDecimal.ZERO) > 0) {
                        g.setUsedDays(g.getUsedDays().subtract(BigDecimal.ONE));
                        BigDecimal unusedInDay = hpd.subtract(remaining);
                        g.setUsedHours(g.getUsedHours().add(unusedInDay).max(BigDecimal.ZERO));
                        remaining = BigDecimal.ZERO;
                    }
                }
            } else {
                BigDecimal refund = g.getUsedDays().min(remaining);
                g.setUsedDays(g.getUsedDays().subtract(refund));
                remaining = remaining.subtract(refund);
                // Nếu còn thiếu → hoàn từ usedHours đã mượn
                if (remaining.compareTo(BigDecimal.ZERO) > 0) {
                    BigDecimal hourRefund = g.getUsedHours().min(remaining.multiply(hpd));
                    g.setUsedHours(g.getUsedHours().subtract(hourRefund));
                    remaining = remaining.subtract(hourRefund.divide(hpd, 4, java.math.RoundingMode.HALF_UP));
                }
            }
        }
        leaveGrantRepository.saveAll(grants);
    }

    /** Tổng giờ còn lại của grant (bao gồm quy đổi từ ngày). */
    public BigDecimal availableHours(LeaveGrant g, BigDecimal hpd) {
        BigDecimal hours = g.getGrantHours() != null
            ? g.getGrantHours().subtract(g.getUsedHours()) : BigDecimal.ZERO;
        BigDecimal days = g.getGrantDays() != null
            ? g.getGrantDays().subtract(g.getUsedDays()) : BigDecimal.ZERO;
        return hours.add(days.multiply(hpd)).max(BigDecimal.ZERO);
    }

    /** Tổng ngày còn lại của grant (bao gồm quy đổi từ giờ). */
    public BigDecimal availableDays(LeaveGrant g, BigDecimal hpd) {
        BigDecimal days = g.getGrantDays() != null
            ? g.getGrantDays().subtract(g.getUsedDays()) : BigDecimal.ZERO;
        BigDecimal hours = g.getGrantHours() != null
            ? g.getGrantHours().subtract(g.getUsedHours()) : BigDecimal.ZERO;
        return days.add(hours.divide(hpd, 4, java.math.RoundingMode.HALF_UP)).max(BigDecimal.ZERO);
    }

    /**
     * Trừ giờ từ grant.
     * Quy ước: usedDays = số ngày nguyên đã dùng hết, usedHours = giờ lẻ chưa đủ 1 ngày.
     * Ví dụ: 42h / 8hpd = usedDays=5, usedHours=2.
     * Trả về số giờ còn thiếu sau khi trừ (0 = đủ).
     */
    private BigDecimal deductHours(LeaveGrant g, BigDecimal needed, BigDecimal hpd) {
        BigDecimal grantH = g.getGrantHours() != null ? g.getGrantHours() : BigDecimal.ZERO;
        BigDecimal grantD = g.getGrantDays() != null ? g.getGrantDays() : BigDecimal.ZERO;

        // Tổng giờ đã dùng = usedDays*hpd + usedHours
        BigDecimal totalUsed = g.getUsedDays().multiply(hpd).add(g.getUsedHours());
        // Tổng giờ grant
        BigDecimal totalGrant = grantD.multiply(hpd).add(grantH);
        BigDecimal totalAvail = totalGrant.subtract(totalUsed).max(BigDecimal.ZERO);

        BigDecimal consume = needed.min(totalAvail);
        if (consume.compareTo(BigDecimal.ZERO) <= 0) return needed;

        BigDecimal newTotalUsed = totalUsed.add(consume);
        g.setUsedDays(newTotalUsed.divideToIntegralValue(hpd));
        g.setUsedHours(newTotalUsed.remainder(hpd));

        return needed.subtract(consume);
    }

    /**
     * Trừ ngày từ grant. Khi hết ngày, quy đổi giờ → ngày nếu còn giờ.
     * Trả về số ngày còn thiếu sau khi trừ (0 = đủ).
     */
    private BigDecimal deductDays(LeaveGrant g, BigDecimal needed, BigDecimal hpd) {
        BigDecimal availD = g.getGrantDays() != null
            ? g.getGrantDays().subtract(g.getUsedDays()) : BigDecimal.ZERO;
        if (availD.compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal consume = availD.min(needed);
            g.setUsedDays(g.getUsedDays().add(consume));
            needed = needed.subtract(consume);
        }
        // Hết ngày → mượn từ giờ (không mutate grantDays)
        while (needed.compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal availH = g.getGrantHours() != null
                ? g.getGrantHours().subtract(g.getUsedHours()) : BigDecimal.ZERO;
            if (availH.compareTo(hpd) < 0) break;
            // L14: mượn giờ chỉ tăng usedHours (trước đây cộng cả usedDays → trừ 2 lần)
            g.setUsedHours(g.getUsedHours().add(hpd));
            BigDecimal consume = BigDecimal.ONE.min(needed);
            needed = needed.subtract(consume);
        }
        return needed;
    }

    public BigDecimal loadHoursPerDay(Long companyId) {
        return companyRepository.findById(companyId)
            .map(co -> com.bosskin.core.HrmCompany.of(co).getLeaveHoursPerDay())
            .filter(h -> h != null && h.compareTo(BigDecimal.ZERO) > 0)
            .orElse(BigDecimal.valueOf(8));
    }

    private BigDecimal computeRemainingDays(LeaveGrant g) {
        if (g.getGrantDays() == null) return null;
        // usedHours > 0 nghĩa là ngày đó chưa dùng hết → còn lại = grantDays - usedDays - 1 ngày dở
        BigDecimal rem = g.getGrantDays().subtract(g.getUsedDays());
        if (g.getUsedHours().compareTo(BigDecimal.ZERO) > 0) {
            rem = rem.subtract(BigDecimal.ONE);
        }
        return rem;
    }

    private BigDecimal computeRemainingHours(LeaveGrant g) {
        BigDecimal hpd = loadHoursPerDay(g.getCompany().getId());
        BigDecimal grantH = g.getGrantHours() != null ? g.getGrantHours() : BigDecimal.ZERO;
        if (g.getGrantDays() == null && grantH.compareTo(BigDecimal.ZERO) == 0) return null;

        // Tổng giờ còn lại = totalGrant - totalUsed, lấy phần lẻ < hpd
        BigDecimal grantD = g.getGrantDays() != null ? g.getGrantDays() : BigDecimal.ZERO;
        BigDecimal totalGrant = grantD.multiply(hpd).add(grantH);
        BigDecimal totalUsed = g.getUsedDays().multiply(hpd).add(g.getUsedHours());
        BigDecimal totalRem = totalGrant.subtract(totalUsed).max(BigDecimal.ZERO);
        BigDecimal remH = totalRem.remainder(hpd);
        return remH.compareTo(BigDecimal.ZERO) == 0 ? null : remH;
    }

    /** Quy đổi phần giờ >= hoursPerDay thành ngày, cộng thẳng vào grantDays. */
    public void normalizeGrantAmount(LeaveGrant grant, BigDecimal hpd) {
        if (hpd == null || hpd.compareTo(BigDecimal.ZERO) <= 0) return;
        BigDecimal hours = grant.getGrantHours();
        if (hours == null || hours.compareTo(hpd) < 0) return;
        BigDecimal extraDays = hours.divideToIntegralValue(hpd);
        BigDecimal remainHours = hours.remainder(hpd);
        grant.setGrantDays((grant.getGrantDays() != null ? grant.getGrantDays() : BigDecimal.ZERO)
            .add(extraDays).setScale(2, RoundingMode.HALF_UP));
        grant.setGrantHours(remainHours.setScale(2, RoundingMode.HALF_UP));
    }

    public LeaveDTO.LeaveGrantResponse toLeaveGrantResponse(LeaveGrant g) {
        Employee e = g.getEmployee();
        LeaveType t = g.getLeaveType();
        return LeaveDTO.LeaveGrantResponse.builder()
            .id(g.getId())
            .employeeId(e.getId())
            .employeeCode(e.getEmployeeCode())
            .employeeName(e.getFullName())
            .departmentId(e.getDepartment() != null ? e.getDepartment().getId() : null)
            .departmentName(e.getDepartment() != null ? e.getDepartment().getName() : null)
            .leaveTypeId(t != null ? t.getId() : null)
            .leaveTypeName(t != null ? t.getName() : null)
            .leaveUnit(t != null ? t.getUnit() : null)
            .source(g.getSource())
            .grantDays(g.getGrantDays())
            .grantHours(g.getGrantHours())
            .usedDays(g.getUsedDays())
            .usedHours(g.getUsedHours())
            .remainingDays(computeRemainingDays(g))
            .remainingHours(computeRemainingHours(g))
            .grantedAt(g.getGrantedAt())
            .validFrom(g.getValidFrom())
            .validTo(g.getValidTo())
            .note(g.getNote())
            .build();
    }
}
