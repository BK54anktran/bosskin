package com.bosskin.service.contract;

import com.bosskin.dto.storage.StorageLinkDTO;
import com.bosskin.print.PrintCacheService;
import com.bosskin.print.PrintFile;
import com.bosskin.print.PrintPage;
import com.bosskin.print.PrintPdf;
import com.bosskin.repository.company.CompanyRepository;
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
    private final PrintCacheService cache;

    @Transactional(readOnly = true)
    public PrintFile forUser(Long companyId, Long userId, Long contractId) {
        var c = contractService.get(companyId, userId, contractId);
        return new PrintFile(PrintPdf.render(page(companyId, c)), name(c));
    }

    @Transactional(readOnly = true)
    public StorageLinkDTO linkForUser(Long companyId, Long userId, Long contractId) {
        var c = contractService.get(companyId, userId, contractId);
        return cache.pdfLink(companyId, "contract", page(companyId, c), name(c));
    }

    private PrintPage page(Long companyId, com.bosskin.dto.contract.ContractDTO.Response c) {
        var company = companyRepository.findById(companyId).orElse(null);
        return printer.page(c, LocaleContextHolder.getLocale(), company == null ? null : company.getName(),
            company == null ? null : company.getCurrencyCode());
    }

    private static String name(com.bosskin.dto.contract.ContractDTO.Response c) { return "hop-dong-" + c.getContractNo(); }
}
