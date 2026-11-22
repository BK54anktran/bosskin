package com.bosskin.billing;

import com.bosskin.entity.sysadmin.SystemAdmin;
import com.bosskin.print.PrintResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** Quản lý đề nghị thanh toán + gói + bảng giá (chỉ system admin; chuỗi bảo mật /admin/** đã chặn, {@code @PreAuthorize} nhắc lại). */
@RestController
@RequestMapping("/admin/billing")
@PreAuthorize("hasRole('SYSTEM_ADMIN')")
@RequiredArgsConstructor
public class AdminBillingController {

    private final BillingService service;

    // ── bảng giá ─────────────────────────────────────────────────────
    @GetMapping("/items")
    public List<BillingDTO.ItemResponse> items() { return service.listItems(); }

    @PostMapping("/items")
    public ResponseEntity<BillingDTO.ItemResponse> createItem(@RequestBody BillingDTO.ItemUpsert body) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.createItem(body));
    }

    @PutMapping("/items/{id}")
    public BillingDTO.ItemResponse updateItem(@PathVariable Long id, @RequestBody BillingDTO.ItemUpsert body) {
        return service.updateItem(id, body);
    }

    // ── gói của công ty ──────────────────────────────────────────────
    @GetMapping("/subscriptions")
    public List<BillingDTO.SubscriptionResponse> subscriptions() { return service.listSubscriptions(); }

    @GetMapping("/subscriptions/{companyId}")
    public BillingDTO.SubscriptionResponse subscription(@PathVariable Long companyId) { return service.getSubscription(companyId); }

    @PutMapping("/subscriptions/{companyId}")
    public BillingDTO.SubscriptionResponse putSubscription(@PathVariable Long companyId, @RequestBody BillingDTO.SubscriptionUpsert body) {
        return service.putSubscription(companyId, body);
    }

    // ── phiếu ────────────────────────────────────────────────────────
    @GetMapping("/summary")
    public BillingDTO.Summary summary() { return service.summary(); }

    @GetMapping("/requests")
    public Page<BillingDTO.RequestResponse> requests(
            @RequestParam(required = false) PaymentRequest.Status status,
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String sort,
            @RequestParam(defaultValue = "desc") String dir) {
        return service.search(status, companyId, q, from, to, page, size, sort, dir);
    }

    @GetMapping("/requests/{id}")
    public BillingDTO.RequestResponse request(@PathVariable Long id) { return service.get(id); }

    @PostMapping("/requests")
    public ResponseEntity<BillingDTO.RequestResponse> create(@AuthenticationPrincipal SystemAdmin me, @RequestBody BillingDTO.RequestUpsert body) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(me == null ? null : me.getId(), body));
    }

    @PostMapping("/requests/from-subscription/{companyId}")
    public ResponseEntity<BillingDTO.RequestResponse> fromSubscription(@AuthenticationPrincipal SystemAdmin me, @PathVariable Long companyId,
                                                                       @RequestBody(required = false) BillingDTO.FromSubscription body) {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(service.createFromSubscription(me == null ? null : me.getId(), companyId, body == null ? new BillingDTO.FromSubscription() : body));
    }

    @PutMapping("/requests/{id}")
    public BillingDTO.RequestResponse update(@PathVariable Long id, @RequestBody BillingDTO.RequestUpsert body) { return service.update(id, body); }

    @DeleteMapping("/requests/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/requests/{id}/send")
    public BillingDTO.RequestResponse send(@PathVariable Long id) { return service.send(id); }

    @PostMapping("/requests/{id}/pay")
    public BillingDTO.RequestResponse pay(@PathVariable Long id, @RequestBody(required = false) BillingDTO.PayRequest body) {
        return service.pay(id, body == null ? new BillingDTO.PayRequest() : body);
    }

    @PostMapping("/requests/{id}/cancel")
    public BillingDTO.RequestResponse cancel(@PathVariable Long id, @RequestBody(required = false) Map<String, String> body) {
        return service.cancel(id, body == null ? null : body.get("reason"));
    }

    @PatchMapping("/requests/{id}/note")
    public BillingDTO.RequestResponse note(@PathVariable Long id, @RequestBody BillingDTO.NotePatch body) { return service.patchNote(id, body); }

    /** Trang in (HTML). Web tải bằng Dio (có token) rồi mở bản blob để In / Lưu PDF; không cache. */
    @GetMapping("/requests/{id}/print")
    public ResponseEntity<byte[]> print(@PathVariable Long id) {
        return PrintResponse.html(service.printHtml(id));
    }

    /** Tệp PDF tải về luôn (không qua hộp thoại in): cùng nội dung với trang in, dựng ở máy chủ. */
    @GetMapping("/requests/{id}/pdf")
    public ResponseEntity<byte[]> pdf(@PathVariable Long id) {
        return PrintResponse.pdf(service.printPdf(id));
    }

    /** Link tải PDF từ kho tệp (đã đệm theo nội dung): trình duyệt tải thẳng, máy chủ không dựng lại PDF khi phiếu không đổi. */
    @GetMapping("/requests/{id}/pdf-link")
    public com.bosskin.dto.storage.StorageLinkDTO pdfLink(@PathVariable Long id) {
        return service.printPdfLink(id);
    }
}
