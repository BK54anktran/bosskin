package com.bosskin.core;

import com.bosskin.entity.company.Company;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.Locale;

/** Quy tắc mã nhân viên theo mã công ty (tách từ CompanyIdentity của lõi — mã NV là khái niệm nhân sự). */
public final class EmployeeCodes {
    private EmployeeCodes() {}

    /** Mã NV phải bắt đầu bằng mã công ty và có thêm ít nhất 1 ký tự. */
    public static boolean codeMatches(String companyCode, String employeeCode) {
        if (employeeCode == null) return false;
        String c = employeeCode.trim().toUpperCase(Locale.ROOT);
        return c.length() > companyCode.length() && c.startsWith(companyCode.toUpperCase(Locale.ROOT));
    }

    /** Mã NV nhập tay (Excel) sai tiền tố → 400 error.employee.code_prefix|MÃ CTY|mã NV. */
    public static void requireEmployeeCode(Company company, String employeeCode) {
        if (!codeMatches(company.getCode(), employeeCode)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "error.employee.code_prefix|" + company.getCode() + "|" + employeeCode);
        }
    }
}
