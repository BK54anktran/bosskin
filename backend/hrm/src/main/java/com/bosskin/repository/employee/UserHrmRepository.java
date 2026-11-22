package com.bosskin.repository.employee;

import com.bosskin.entity.account.User;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

import java.util.List;

/** Truy vấn tài khoản theo cài đặt thông báo chấm công / ca (khái niệm nhân sự) — tách khỏi UserRepository của lõi. */
public interface UserHrmRepository extends Repository<User, Long> {

    /** Tài khoản bật nhắc ca và có ít nhất một thiết bị nhận thông báo. */
    @Query("SELECT u FROM User u WHERE EXISTS (SELECT 1 FROM HrmUserPrefs p WHERE p.id = u.id AND p.shiftReminderMinutes IS NOT NULL) AND EXISTS (SELECT 1 FROM FcmToken t WHERE t.userId = u.id)")
    List<User> findAllWithDeviceAndShiftReminder();

    /** Tài khoản bật nhắc check-in / check-out và có ít nhất một thiết bị nhận thông báo. */
    @Query("SELECT u FROM User u WHERE EXISTS (SELECT 1 FROM HrmUserPrefs p WHERE p.id = u.id AND p.checkInOutNotifMinutes IS NOT NULL) AND EXISTS (SELECT 1 FROM FcmToken t WHERE t.userId = u.id)")
    List<User> findAllWithDeviceAndCheckInOutNotif();

    /** Quản lý (tài khoản gắn nhân viên, còn hoạt động) đã bật báo nhân viên vắng (V41) hoặc quên check-out (V42). */
    @Query("SELECT u FROM User u JOIN FETCH u.company WHERE EXISTS (SELECT 1 FROM HrmUserPrefs p WHERE p.id = u.id AND (p.notifAbsentAlert = true OR p.notifMissedCheckoutAlert = true)) AND u.enabled = true AND u.employeeId IS NOT NULL")
    List<User> findAlertManagers();
}
