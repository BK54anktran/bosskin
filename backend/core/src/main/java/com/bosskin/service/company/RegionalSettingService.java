package com.bosskin.service.company;

import com.bosskin.core.CompanyCurrency;
import com.bosskin.core.CompanyZone;
import com.bosskin.dto.company.RegionalDTO;
import com.bosskin.entity.company.Company;
import com.bosskin.repository.company.CompanyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Khu vực & tiền tệ của công ty (V32) — thuộc lõi vì mọi module (nhân sự, kho, bán hàng…) dùng chung, không gắn với cài đặt riêng của nhân sự.
 * Chỉ đổi cách hiển thị tiền / giờ, không quy đổi số liệu.
 */
@Service
@RequiredArgsConstructor
public class RegionalSettingService {

    private final CompanyRepository companyRepository;

    @Transactional(readOnly = true)
    public RegionalDTO get(Long companyId) {
        return of(load(companyId));
    }

    @Transactional
    public RegionalDTO update(Long companyId, RegionalDTO req) {
        Company c = load(companyId);
        apply(c, req);
        companyRepository.save(c);
        return of(c);
    }

    /** Ghi lên công ty đang nạp (người gọi tự lưu): trường null giữ nguyên; mã lạ → 400 (CompanyCurrency / CompanyZone.normalize). */
    public void apply(Company c, RegionalDTO req) {
        if (req == null) return;
        if (req.getCurrencyCode() != null) c.setCurrencyCode(CompanyCurrency.normalize(req.getCurrencyCode()));
        if (req.getTimezone() != null) c.setTimezone(CompanyZone.normalize(req.getTimezone()));
    }

    public static RegionalDTO of(Company c) {
        return RegionalDTO.builder().currencyCode(c.getCurrencyCode()).timezone(c.getTimezone()).build();
    }

    private Company load(Long companyId) {
        return companyRepository.findById(companyId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.company.not_found"));
    }
}
