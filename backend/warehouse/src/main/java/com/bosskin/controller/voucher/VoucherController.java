package com.bosskin.controller.voucher;

import com.bosskin.dto.WhPage;
import com.bosskin.dto.voucher.VoucherDTO;
import com.bosskin.entity.account.User;
import com.bosskin.entity.voucher.DocStatus;
import com.bosskin.entity.voucher.DocType;
import com.bosskin.service.voucher.VoucherLineService;
import com.bosskin.service.voucher.VoucherPostingService;
import com.bosskin.service.voucher.VoucherService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;

/** API phiếu kho và dòng hàng của phiếu (tính năng WH_STOCK). Chỉ nhận request rồi gọi service: kiểm quyền và phạm vi kho nằm trong service. */
@RestController
@RequestMapping("/api/v1/warehouse/documents")
@RequiredArgsConstructor
public class VoucherController {

    private final VoucherService vouchers;
    private final VoucherLineService lines;
    private final VoucherPostingService posting;
    private final com.bosskin.service.voucher.VoucherPrintService printing;
    private final com.bosskin.service.voucher.CountAdjustmentService countAdjustments;

    @GetMapping
    public WhPage<VoucherDTO.Summary> list(@AuthenticationPrincipal User user,
                                           @RequestParam(required = false) DocType type,
                                           @RequestParam(required = false) DocStatus status,
                                           @RequestParam(required = false) Long warehouseId,
                                           @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                           @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                           @RequestParam(required = false) String keyword,
                                           @RequestParam(required = false) Long templateId,
                                           @RequestParam(required = false) String fieldCode,
                                           @RequestParam(required = false) String fieldValue,
                                           @RequestParam(required = false) BigDecimal fieldFrom,
                                           @RequestParam(required = false) BigDecimal fieldTo,
                                           @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fieldDateFrom,
                                           @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fieldDateTo,
                                           @RequestParam(defaultValue = "0") int page,
                                           @RequestParam(defaultValue = "50") int size) {
        return vouchers.list(user, type, status, warehouseId, from, to, keyword, templateId, fieldCode, fieldValue, fieldFrom, fieldTo, fieldDateFrom, fieldDateTo, page, size);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public VoucherDTO.Detail create(@AuthenticationPrincipal User user, @RequestBody VoucherDTO.Create req) { return vouchers.create(user, req); }

    @GetMapping("/{id}")
    public VoucherDTO.Detail get(@AuthenticationPrincipal User user, @PathVariable Long id) { return vouchers.get(user, id); }

    @PutMapping("/{id}")
    public VoucherDTO.Detail update(@AuthenticationPrincipal User user, @PathVariable Long id, @RequestBody VoucherDTO.UpdateHeader req) { return vouchers.update(user, id, req); }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal User user, @PathVariable Long id) { vouchers.delete(user, id); }

    @PutMapping("/{id}/fields")
    public VoucherDTO.Detail putFields(@AuthenticationPrincipal User user, @PathVariable Long id, @RequestBody VoucherDTO.HeaderValues req) { return vouchers.putHeaderValues(user, id, req); }

    @PostMapping("/{id}/post")
    public VoucherDTO.Detail post(@AuthenticationPrincipal User user, @PathVariable Long id) { return posting.post(user, id); }

    /** Link tải PDF phiếu từ kho tệp (đệm theo nội dung); quyền xem + phạm vi kho kiểm trong service. */
    @GetMapping("/{id}/pdf-link")
    public com.bosskin.dto.storage.StorageLinkDTO pdfLink(@AuthenticationPrincipal User user, @PathVariable Long id) { return printing.pdfLink(user, id); }

    /** Phiếu tồn đã ghi sổ: xem chênh lệch số đếm so với tồn sổ sách hiện tại. */
    @GetMapping("/{id}/adjust-preview")
    public com.bosskin.dto.voucher.CountAdjustDTO.Preview adjustPreview(@AuthenticationPrincipal User user, @PathVariable Long id) { return countAdjustments.preview(user, id); }

    /** Sinh phiếu nhập (thừa) / xuất (thiếu) NHÁP từ chênh lệch của phiếu tồn; ghi sổ hai phiếu đó là bước xác nhận. */
    @PostMapping("/{id}/adjust")
    public com.bosskin.dto.voucher.CountAdjustDTO.Result adjust(@AuthenticationPrincipal User user, @PathVariable Long id, @RequestBody(required = false) com.bosskin.dto.voucher.CountAdjustDTO.Request req) {
        return countAdjustments.create(user, id, req);
    }

    @PostMapping("/{id}/cancel")
    public VoucherDTO.CancelResult cancel(@AuthenticationPrincipal User user, @PathVariable Long id) { return posting.cancel(user, id); }

    // ── Dòng hàng ────────────────────────────────────────────────────────

    @GetMapping("/{id}/lines")
    public WhPage<VoucherDTO.Line> lines(@AuthenticationPrincipal User user, @PathVariable Long id, @RequestParam(required = false) String keyword,
                                         @RequestParam(defaultValue = "false") boolean uncounted, @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "50") int size) {
        return lines.list(user, id, keyword, uncounted, page, size);
    }

    @GetMapping("/{id}/lines/summary")
    public VoucherDTO.LineSummary linesSummary(@AuthenticationPrincipal User user, @PathVariable Long id) { return lines.summary(user, id); }

    @PostMapping("/{id}/lines")
    public VoucherDTO.LinesResult addLines(@AuthenticationPrincipal User user, @PathVariable Long id, @RequestBody VoucherDTO.AddLines req) { return lines.add(user, id, req); }

    @PatchMapping("/{id}/lines/{lineId}")
    public VoucherDTO.Line patchLine(@AuthenticationPrincipal User user, @PathVariable Long id, @PathVariable Long lineId, @RequestBody VoucherDTO.PatchLine req) {
        return lines.patch(user, id, lineId, req);
    }

    @DeleteMapping("/{id}/lines/{lineId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteLine(@AuthenticationPrincipal User user, @PathVariable Long id, @PathVariable Long lineId) { lines.delete(user, id, lineId); }

    @DeleteMapping("/{id}/lines")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteLines(@AuthenticationPrincipal User user, @PathVariable Long id, @RequestBody VoucherDTO.DeleteLines req) { lines.deleteMany(user, id, req); }

    @PostMapping("/{id}/lines/paste-preview")
    public VoucherDTO.PastePreview pastePreview(@AuthenticationPrincipal User user, @PathVariable Long id, @RequestBody VoucherDTO.PastePreviewRequest req) {
        return lines.pastePreview(user, id, req);
    }

    @PostMapping("/{id}/lines/paste-apply")
    public VoucherDTO.LinesResult pasteApply(@AuthenticationPrincipal User user, @PathVariable Long id, @RequestBody VoucherDTO.PasteApplyRequest req) {
        return lines.applyPaste(user, id, req);
    }
}
