package com.bosskin.service.attendance;

import com.bosskin.entity.attendance.Attendance;
import com.bosskin.entity.leave.LeaveRequest;
import com.bosskin.entity.shift.ShiftAssignment;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Service;
import lombok.RequiredArgsConstructor;

/** Tiện ích về ca / ô ca trong ngày (giờ bắt đầu - kết thúc, thứ tự, đơn nghỉ khớp ô) dùng chung cho dựng bảng công và duyệt công. */
@Service
@RequiredArgsConstructor
public class AttendanceSlots {

    public LocalTime assignmentEndTime(ShiftAssignment assignment) {
        if (assignment == null) return null;
        if (assignment.isCustom()) return assignment.getCustomEndTime();
        if (assignment.getShift() != null) return assignment.effectiveEndTime();
        return null;
    }

    public LocalTime assignmentStartTime(ShiftAssignment assignment) {
        if (assignment == null) {
            return null;
        }
        if (assignment.isCustom()) {
            return assignment.getCustomStartTime();
        }
        if (assignment.getShift() != null) return assignment.effectiveStartTime();
        return null;
    }

    public int compareAssignments(ShiftAssignment a, ShiftAssignment b) {
        LocalTime startA = assignmentStartTime(a);
        LocalTime startB = assignmentStartTime(b);
        int cmp = compareNullable(startA, startB);
        if (cmp != 0) {
            return cmp;
        }
        Long idA = a != null ? a.getId() : null;
        Long idB = b != null ? b.getId() : null;
        return compareNullable(idA, idB);
    }

    private <T extends Comparable<T>> int compareNullable(T a, T b) {
        if (a == null && b == null) return 0;
        if (a == null) return 1;
        if (b == null) return -1;
        return a.compareTo(b);
    }

    /** For hour-range leave with multiple shifts, attach leave only to the slot whose time overlaps the leave window.
     *  For day-range leave (or single slot), always attach. */
    public LeaveRequest resolveLeaveForSlotFromList(List<LeaveRequest> leaves, ShiftAssignment sa, int totalSlots, int slotIndex) {
        if (leaves == null || leaves.isEmpty()) return null;
        // DAY_RANGE ưu tiên, gắn vào slot 0
        for (LeaveRequest lr : leaves) {
            if (lr.getMode() == LeaveRequest.Mode.DAY_RANGE) {
                return slotIndex == 0 ? lr : null;
            }
        }
        // Tất cả HOUR_RANGE: match theo shift overlap
        for (LeaveRequest lr : leaves) {
            LeaveRequest resolved = resolveLeaveForSlot(lr, sa, totalSlots, slotIndex);
            if (resolved != null) return resolved;
        }
        return null;
    }

    public LeaveRequest resolveLeaveForSlot(LeaveRequest leave, ShiftAssignment sa, int totalSlots, int slotIndex) {
        if (leave == null) return null;
        if (leave.getMode() == LeaveRequest.Mode.DAY_RANGE || totalSlots <= 1) {
            return slotIndex == 0 ? leave : null;
        }
        // HOUR_RANGE: match to the shift that overlaps with [fromTime, toTime]
        if (leave.getFromTime() == null || leave.getToTime() == null) {
            return slotIndex == 0 ? leave : null;
        }
        LocalTime shiftStart = assignmentStartTime(sa);
        LocalTime shiftEnd   = assignmentEndTime(sa);
        if (shiftStart == null || shiftEnd == null) return null;
        // Check overlap
        int lf = leave.getFromTime().toSecondOfDay() / 60;
        int lt = leave.getToTime().toSecondOfDay() / 60;
        if (lt <= lf) lt += 1440;
        int ss = shiftStart.toSecondOfDay() / 60;
        int se = shiftEnd.toSecondOfDay() / 60;
        if (se <= ss) se += 1440;
        boolean overlaps = lf < se && lt > ss;
        return overlaps ? leave : null;
    }

    public static List<Attendance> noShiftPunches(List<Attendance> atts) {
        return atts.stream().filter(a -> a.getShiftAssignment() == null)
            .sorted(Comparator.comparingInt(Attendance::getPunchNo).thenComparing(Attendance::getId)).toList();
    }

}
