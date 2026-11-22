package com.bosskin.repository.attendance;

import com.bosskin.entity.attendance.AttendanceNoteHandling;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface AttendanceNoteHandlingRepository extends JpaRepository<AttendanceNoteHandling, Long> {

    List<AttendanceNoteHandling> findByAttendanceIdIn(Collection<Long> attendanceIds);

    Optional<AttendanceNoteHandling> findByAttendanceIdAndKind(Long attendanceId, AttendanceNoteHandling.Kind kind);
}
