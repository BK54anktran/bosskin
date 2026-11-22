package com.bosskin.repository.setting;

import com.bosskin.entity.setting.HrmDepartmentSettings;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface HrmDepartmentSettingsRepository extends JpaRepository<HrmDepartmentSettings, Long> {

    /** Thuộc tính của mọi phòng ban (chưa xoá mềm) trong công ty — một truy vấn. */
    @Query("SELECT s FROM HrmDepartmentSettings s WHERE s.id IN (SELECT d.id FROM Department d WHERE d.company.id = :companyId)")
    List<HrmDepartmentSettings> findByCompanyId(@Param("companyId") Long companyId);

    /** Id các phòng ban của công ty đang gán lịch làm việc {@code calendarId}. */
    @Query("SELECT s.id FROM HrmDepartmentSettings s WHERE s.workCalendarId = :calendarId AND s.id IN (SELECT d.id FROM Department d WHERE d.company.id = :companyId) ORDER BY s.id")
    List<Long> findDepartmentIdsByCalendar(@Param("companyId") Long companyId, @Param("calendarId") Long calendarId);
}
