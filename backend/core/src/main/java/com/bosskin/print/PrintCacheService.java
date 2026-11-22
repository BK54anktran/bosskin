package com.bosskin.print;

import com.bosskin.dto.storage.StorageLinkDTO;
import com.bosskin.service.storage.DocumentStorageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.regex.Pattern;

/**
 * Bộ nhớ đệm PDF trên kho tệp riêng ({@link DocumentStorageService}: S3 hoặc thư mục local): dựng PDF MỘT lần cho mỗi nội dung rồi cho tải
 * thẳng từ link ký tạm của kho, máy chủ không phải dựng lại / không phải chuyển tiếp tệp.
 *
 * <p>Khoá = {@code documents/<công ty>/print/<loại>/<mã băm nội dung>.pdf} ({@link PrintPage#fingerprint()}), nên sửa dữ liệu là ra khoá mới —
 * không cần xoá đệm thủ công, không bao giờ trả nhầm bản cũ; tệp cũ được {@link PrintCacheCleanup} dọn. Công ty bị xoá dữ liệu thì tệp đi theo
 * ({@code deleteCompanyFiles} xoá cả {@code documents/<công ty>/}). Giấy của chính BossKin (không thuộc công ty nào, vd. đề nghị thanh toán) dùng
 * công ty số 0: không bị dọn theo công ty.
 *
 * <p>Quyền KHÔNG nằm ở đây: người gọi phải kiểm quyền và phạm vi dữ liệu trước khi xin link; link chỉ sống vài phút và không ghi gì ra nhật ký.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PrintCacheService {

    private static final Pattern TYPE = Pattern.compile("[a-z][a-z0-9-]{0,30}");

    private final DocumentStorageService storage;

    /** Link tải PDF của một phiếu. {@code docType} = loại phiếu (billing, báo cáo… — mỗi module tự đặt), chữ thường / số / gạch ngang. */
    public StorageLinkDTO pdfLink(long companyId, String docType, PrintPage page, String filename) {
        return pdfLink(companyId, docType, List.of(page), page.fingerprint(), filename);
    }

    /** Nhiều phiếu trong MỘT tệp PDF (mỗi phiếu một trang): mã băm tính trên toàn bộ các phiếu theo thứ tự. */
    public StorageLinkDTO pdfLink(long companyId, String docType, List<PrintPage> pages, String filename) {
        StringBuilder sb = new StringBuilder();
        for (PrintPage p : pages) sb.append(p.fingerprint()).append('\n');
        return pdfLink(companyId, docType, pages, sha(sb.toString()), filename);
    }

    private StorageLinkDTO pdfLink(long companyId, String docType, List<PrintPage> pages, String hash, String filename) {
        if (companyId < 0 || !TYPE.matcher(docType).matches()) throw new IllegalArgumentException("invalid cache scope");
        String key = "documents/" + companyId + "/print/" + docType + "/" + hash + ".pdf";
        if (!storage.exists(key)) {
            storage.storeAt(key, PrintPdf.renderAll(pages), "application/pdf");
            log.debug("Đệm PDF mới: {}", key);
        }
        return storage.link(key, PrintResponse.pdfFilename(filename), "application/pdf");
    }

    private static String sha(String s) {
        try {
            return java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(s.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
