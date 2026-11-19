package com.bosskin.service;

import com.bosskin.core.HrmCompany;
import com.bosskin.core.IpRules;
import com.bosskin.entity.Company;
import com.bosskin.entity.Department;
import com.bosskin.entity.Employee;
import com.bosskin.repository.HrmDepartmentSettingsRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * Kiểm tra IP mạng khi tự chấm công (V92) — CHỈ GẮN CỜ, không bao giờ chặn chấm công. Danh sách IP được phép lấy theo thứ tự giống kiểm tra vị trí:
 * phòng ban của nhân viên → lên phòng cha (phòng đầu tiên có khai báo) → công ty. Không có danh sách nào → không áp dụng (kết quả null).
 */
@Service
@RequiredArgsConstructor
public class IpCheckService {

    public static final String MATCH = "MATCH", MISMATCH = "MISMATCH";

    private final HrmDepartmentSettingsRepository deptSettings;

    /** IP của lượt chấm + kết quả (null = chưa có danh sách để so). */
    public record Outcome(String ip, String result) {}

    /** Null khi công ty không bật kiểm tra IP hoặc không đọc được IP máy gọi. */
    public Outcome check(Employee employee, String clientIp) {
        Company company = employee.getCompany();
        if (!HrmCompany.ipCheckActive(company) || !IpRules.isAddress(clientIp)) return null;
        String list = allowedList(employee);
        if (list == null) return new Outcome(clientIp.trim(), null);
        return new Outcome(clientIp.trim(), IpRules.matches(clientIp, list) ? MATCH : MISMATCH);
    }

    /** Danh sách áp cho nhân viên: riêng của nhân viên → phòng ban (lên phòng cha) rồi công ty; null nếu không nơi nào khai báo. */
    String allowedList(Employee employee) {
        if (employee.getAllowedIps() != null && !employee.getAllowedIps().isBlank()) return employee.getAllowedIps();
        Department dept = employee.getDepartment();
        while (dept != null) {
            var st = deptSettings.findById(dept.getId()).orElse(null);
            if (st != null && st.getAllowedIps() != null && !st.getAllowedIps().isBlank()) return st.getAllowedIps();
            dept = dept.getParent();
        }
        String c = HrmCompany.of(employee.getCompany()).getAllowedIps();
        return c == null || c.isBlank() ? null : c;
    }
}
