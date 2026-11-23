package com.bosskin.service.voucher;

import com.bosskin.entity.voucher.DocType;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Đánh số phiếu theo công ty × loại × năm (PN-2026-0001, PX-…, PC-…, TK-…) bằng bảng wh_doc_counters, an toàn khi nhiều người lập cùng lúc. */
@Service
@RequiredArgsConstructor
public class VoucherNumbering {

    private final JdbcTemplate jdbc;

    public static String prefix(DocType type) {
        return switch (type) {
            case RECEIPT -> "PN";
            case ISSUE -> "PX";
            case TRANSFER -> "PC";
            case COUNT -> "TK";
        };
    }

    /** Số kế tiếp; gọi trong cùng giao dịch với việc ghi phiếu (cùng kết nối nên LAST_INSERT_ID đúng). */
    @Transactional(propagation = Propagation.MANDATORY)
    public String next(Long companyId, DocType type, int year) {
        jdbc.update("INSERT INTO wh_doc_counters (company_id, doc_type, `year`, last_no) VALUES (?, ?, ?, LAST_INSERT_ID(1)) "
            + "ON DUPLICATE KEY UPDATE last_no = LAST_INSERT_ID(last_no + 1)", companyId, type.name(), year);
        Long n = jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        return String.format("%s-%d-%04d", prefix(type), year, n == null ? 1 : n);
    }
}
