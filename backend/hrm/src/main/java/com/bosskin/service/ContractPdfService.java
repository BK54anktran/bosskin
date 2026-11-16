package com.bosskin.service;

import com.bosskin.core.CompanyZone;
import com.bosskin.print.PrintFile;
import com.bosskin.print.PrintPdf;
import com.bosskin.repository.CompanyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Tải bản tóm tắt hợp đồng PDF; kiểm phạm vi phòng ban nằm trong {@link ContractService#get} (cùng đường với xem chi tiết). */
@Service
@RequiredArgsConstructor
public class ContractPdfService {

    private final ContractService contractService;
    private final ContractPrinter printer;
    private final CompanyRepository companyRepository;

    @Transactional(readOnly = true)
    public PrintFile forUser(Long companyId, Long userId, Long contractId) {
        var c = contractService.get(companyId, userId, contractId);
        String currency = companyRepository.findById(companyId).map(co -> co.getCurrencyCode()).orElse(null);
        byte[] pdf = PrintPdf.render(printer.page(c, LocaleContextHolder.getLocale(), currency, CompanyZone.today()));
        return new PrintFile(pdf, "hop-dong-" + c.getContractNo());
    }
}
