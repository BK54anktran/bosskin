package com.bosskin.billing;

import com.bosskin.print.PrintFile;
import com.bosskin.print.VnMoneyWords;
import com.bosskin.audit.AuditService;
import com.bosskin.dto.UpdateCompanyRequest;
import com.bosskin.entity.Company;
import com.bosskin.repository.CompanyRepository;
import com.bosskin.service.CompanyService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Quản lý đề nghị thanh toán + gói của công ty (system admin, V78). Đây là sổ nội bộ của BossKin, không phải hoá đơn GTGT.
 * <ul>
 *   <li>Phiếu: DRAFT (sửa / xoá được, chưa có số) → SENT (cấp số DN-năm-nnnn) → PAID | CANCELLED. Phiếu đã gửi chỉ sửa được ghi chú + số hoá đơn điện tử.</li>
 *   <li>Ghi nhận thu đủ tiền của phiếu gắn công ty đang dùng thử → công ty chuyển sang "đang sử dụng" qua {@link CompanyService#update} (có nhật ký), kỳ của gói được kéo dài.</li>
 *   <li>Gói chỉ để theo dõi: hết kỳ KHÔNG tự khoá công ty (khoá vẫn do system admin quyết).</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BillingService {

    static final Pattern CODE = Pattern.compile("^[A-Z][A-Z0-9_]{1,29}$");
    static final int DEFAULT_TAX_PERCENT = 10;
    static final int DEFAULT_DUE_DAYS = 7;

    private final BillingItemRepository items;
    private final BillingSubscriptionRepository subscriptions;
    private final PaymentRequestRepository requests;
    private final CompanyRepository companies;
    private final CompanyService companyService;
    private final JdbcTemplate jdbc;
    private final AuditService audit;
    private final ObjectMapper json;
    private final Clock clock;
    private final PaymentRequestPrinter printer;
    private final com.bosskin.print.PrintCacheService printCache;

    private LocalDate today() { return LocalDate.now(clock); }

    // ══ Bảng giá ═══════════════════════════════════════════════════════
    public List<BillingDTO.ItemResponse> listItems() {
        return items.findAllByOrderBySortOrderAscIdAsc().stream().map(BillingService::toItem).toList();
    }

    @Transactional
    public BillingDTO.ItemResponse createItem(BillingDTO.ItemUpsert req) {
        String code = req.getCode() == null ? "" : req.getCode().trim().toUpperCase(Locale.ROOT);
        if (!CODE.matcher(code).matches()) throw bad("error.billing.item_code_invalid");
        if (items.existsByCode(code)) throw new ResponseStatusException(HttpStatus.CONFLICT, "error.billing.item_code_duplicate|" + code);
        BillingItem it = BillingItem.builder().code(code).build();
        applyItem(it, req);
        try {
            it = items.saveAndFlush(it);
        } catch (org.springframework.dao.DataIntegrityViolationException e) {      // hai yêu cầu cùng mã cùng lúc lọt qua existsByCode
            throw new ResponseStatusException(HttpStatus.CONFLICT, "error.billing.item_code_duplicate|" + code);
        }
        audit.log("BILLING_ITEM_CREATE").entity("BILLING_ITEM", it.getId()).summary(code + " · " + it.getUnitPrice()).save();
        return toItem(it);
    }

    @Transactional
    public BillingDTO.ItemResponse updateItem(Long id, BillingDTO.ItemUpsert req) {
        BillingItem it = items.findById(id).orElseThrow(() -> notFound("error.billing.item_not_found"));
        long before = it.getUnitPrice();
        applyItem(it, req);
        it = items.save(it);
        audit.log("BILLING_ITEM_UPDATE").entity("BILLING_ITEM", id).summary(it.getCode() + " · " + before + " → " + it.getUnitPrice())
            .detail(AuditService.map("before", before, "after", it.getUnitPrice())).save();
        return toItem(it);
    }

    private void applyItem(BillingItem it, BillingDTO.ItemUpsert req) {
        if (req.getName() != null) {
            String n = req.getName().trim();
            if (n.isEmpty() || n.length() > 150) throw bad("error.billing.item_invalid");
            it.setName(n);
        } else if (it.getName() == null) throw bad("error.billing.item_invalid");
        if (req.getUnitPrice() != null) {
            if (req.getUnitPrice() < 0 || req.getUnitPrice() > BillingMath.MAX_UNIT_PRICE) throw bad("error.billing.item_invalid");
            it.setUnitPrice(req.getUnitPrice());
        }
        if (req.getActive() != null) it.setActive(req.getActive());
        if (req.getSortOrder() != null) it.setSortOrder(req.getSortOrder());
    }

    private static BillingDTO.ItemResponse toItem(BillingItem i) {
        return BillingDTO.ItemResponse.builder().id(i.getId()).code(i.getCode()).name(i.getName()).unitPrice(i.getUnitPrice())
            .active(i.isActive()).sortOrder(i.getSortOrder()).build();
    }

    // ══ Gói của công ty ════════════════════════════════════════════════
    /** Mọi công ty còn dữ liệu (kể cả chưa khai gói), gói sắp hết kỳ / quá kỳ lên đầu. */
    public List<BillingDTO.SubscriptionResponse> listSubscriptions() {
        Map<Long, BillingSubscription> byCompany = subscriptions.findAll().stream()
            .collect(Collectors.toMap(BillingSubscription::getCompanyId, s -> s));
        List<BillingDTO.SubscriptionResponse> out = new ArrayList<>();
        for (Company c : companies.findAll()) {
            if (c.getPurgedAt() != null) continue;
            out.add(toSubscription(c, byCompany.get(c.getId())));
        }
        out.sort(Comparator.comparing((BillingDTO.SubscriptionResponse r) -> r.getDaysLeft() == null ? Integer.MAX_VALUE : r.getDaysLeft())
            .thenComparing(BillingDTO.SubscriptionResponse::getCompanyName, String.CASE_INSENSITIVE_ORDER));
        return out;
    }

    public BillingDTO.SubscriptionResponse getSubscription(Long companyId) {
        Company c = company(companyId);
        return toSubscription(c, subscriptions.findByCompanyId(companyId).orElse(null));
    }

    @Transactional
    public BillingDTO.SubscriptionResponse putSubscription(Long companyId, BillingDTO.SubscriptionUpsert req) {
        Company c = company(companyId);
        int seats = req.getSeats() == null ? 0 : req.getSeats();
        if (seats < 1 || seats > BillingMath.MAX_SEATS) throw bad("error.billing.subscription_invalid");
        if (req.getPeriodFrom() != null && req.getPeriodTo() != null && req.getPeriodTo().isBefore(req.getPeriodFrom())) {
            throw bad("error.billing.period_invalid");
        }
        if (req.getItemCodes() == null || req.getItemCodes().isEmpty()) throw bad("error.billing.plan_items_required");
        List<BillingDTO.PlanItem> plan = new ArrayList<>();
        for (String raw : new LinkedHashSet<>(req.getItemCodes())) {
            String code = raw == null ? "" : raw.trim().toUpperCase(Locale.ROOT);
            BillingItem it = items.findByCode(code).filter(BillingItem::isActive)
                .orElseThrow(() -> bad("error.billing.plan_item_unknown|" + code));
            plan.add(BillingDTO.PlanItem.builder().code(it.getCode()).name(it.getName()).unitPrice(it.getUnitPrice()).build());
        }
        BillingSubscription s = subscriptions.findByCompanyId(companyId)
            .orElseGet(() -> BillingSubscription.builder().companyId(companyId).build());
        s.setSeats(seats);
        s.setPeriodFrom(req.getPeriodFrom());
        s.setPeriodTo(req.getPeriodTo());
        s.setItemsJson(writeItems(plan));
        s.setNote(cut(req.getNote(), 500));
        try {
            s = subscriptions.saveAndFlush(s);
        } catch (org.springframework.dao.DataIntegrityViolationException e) {      // hai lần khai gói đầu tiên cùng lúc
            throw conflict("error.billing.subscription_invalid");
        }
        audit.log("BILLING_SUBSCRIPTION_SET").entity("COMPANY", companyId)
            .summary(c.getCode() + " · " + seats + " · " + req.getPeriodFrom() + " → " + req.getPeriodTo()).save();
        return toSubscription(c, s);
    }

    private BillingDTO.SubscriptionResponse toSubscription(Company c, BillingSubscription s) {
        List<BillingDTO.PlanItem> plan = s == null ? List.of() : readItems(s.getItemsJson());
        long perSeat = plan.stream().mapToLong(BillingDTO.PlanItem::getUnitPrice).sum();
        int seats = s == null ? 0 : s.getSeats();
        Integer daysLeft = s == null || s.getPeriodTo() == null ? null : (int) ChronoUnit.DAYS.between(today(), s.getPeriodTo());
        return BillingDTO.SubscriptionResponse.builder().companyId(c.getId()).companyCode(c.getCode()).companyName(c.getName())
            .companyPlan(String.valueOf(c.getPlan())).trialExpiresAt(c.getTrialExpiresAt()).configured(s != null)
            .seats(seats).periodFrom(s == null ? null : s.getPeriodFrom()).periodTo(s == null ? null : s.getPeriodTo())
            .daysLeft(daysLeft).items(plan).monthlyAmount(perSeat * seats).note(s == null ? null : s.getNote()).build();
    }

    // ══ Phiếu ══════════════════════════════════════════════════════════
    /** Cột cho phép sắp xếp danh sách phiếu (khoá gửi lên → thuộc tính thực thể). Khoá lạ bị bỏ qua, về thứ tự mặc định (mới nhất trước). */
    private static final Map<String, String> SORTABLE = Map.of(
        "number", "number", "customer", "customerName", "period", "periodFrom", "due", "dueDate", "status", "status", "total", "total");

    public Page<BillingDTO.RequestResponse> search(PaymentRequest.Status status, Long companyId, String q, LocalDate from, LocalDate to,
                                                   int page, int size, String sort, String dir) {
        String like = q == null || q.isBlank() ? null : "%" + q.trim().toLowerCase(Locale.ROOT) + "%";
        String column = sort == null ? null : SORTABLE.get(sort);
        Sort order = column == null
            ? Sort.by(Sort.Direction.DESC, "id")
            : Sort.by("asc".equalsIgnoreCase(dir) ? Sort.Direction.ASC : Sort.Direction.DESC, column).and(Sort.by(Sort.Direction.DESC, "id"));
        Page<PaymentRequest> p = requests.search(status, companyId, from, to, like,
            PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 100), order));
        Map<Long, String> names = companyNames(p.getContent());
        return p.map(r -> toResponse(r, names));
    }

    public Page<BillingDTO.RequestResponse> search(PaymentRequest.Status status, Long companyId, String q, LocalDate from, LocalDate to,
                                                   int page, int size) {
        return search(status, companyId, q, from, to, page, size, null, "desc");
    }

    public BillingDTO.RequestResponse get(Long id) {
        PaymentRequest r = requests.findByIdAndDeletedFalse(id).orElseThrow(() -> notFound("error.billing.request_not_found"));
        return toResponse(r, companyNames(List.of(r)));
    }

    /** Trang in HTML của phiếu — dựng trong giao dịch chỉ-đọc (không phụ thuộc open-in-view khi duyệt các dòng). */
    public String printHtml(Long id) {
        PaymentRequest r = requests.findByIdAndDeletedFalse(id).orElseThrow(() -> notFound("error.billing.request_not_found"));
        return printer.render(r);
    }

    /** Tệp PDF tải về của phiếu: tên tệp = số phiếu (nháp chưa có số thì "de-nghi-thanh-toan-nhap"). */
    /** Link tải PDF phiếu từ kho tệp (đệm theo nội dung; phiếu của BossKin không thuộc công ty nào nên dùng công ty số 0). */
    public com.bosskin.dto.StorageLinkDTO printPdfLink(Long id) {
        PaymentRequest r = requests.findByIdAndDeletedFalse(id).orElseThrow(() -> notFound("error.billing.request_not_found"));
        return printCache.pdfLink(0L, "billing", printer.page(r), r.getNumber() != null ? r.getNumber() : "de-nghi-thanh-toan-nhap");
    }

    public PrintFile printPdf(Long id) {
        PaymentRequest r = requests.findByIdAndDeletedFalse(id).orElseThrow(() -> notFound("error.billing.request_not_found"));
        return new PrintFile(printer.renderPdf(r), r.getNumber() != null ? r.getNumber() : "de-nghi-thanh-toan-nhap");
    }

    public BillingDTO.Summary summary() {
        long dc = 0, sc = 0, pc = 0, cc = 0, outstanding = 0, paidTotal = 0;
        for (Object[] row : requests.summarize()) {
            PaymentRequest.Status st = (PaymentRequest.Status) row[0];
            long n = ((Number) row[1]).longValue(), sum = ((Number) row[2]).longValue();
            switch (st) {
                case DRAFT -> dc = n;
                case SENT -> { sc = n; outstanding = sum; }
                case PAID -> { pc = n; paidTotal = sum; }
                case CANCELLED -> cc = n;
            }
        }
        long oc = 0, ot = 0;
        for (PaymentRequest r : requests.findDueUntil(PaymentRequest.Status.SENT, today().minusDays(1))) { oc++; ot += r.getTotal(); }
        return BillingDTO.Summary.builder().draftCount(dc).sentCount(sc).paidCount(pc).cancelledCount(cc).outstandingTotal(outstanding)
            .overdueCount(oc).overdueTotal(ot).paidTotal(paidTotal).build();
    }

    @Transactional
    public BillingDTO.RequestResponse create(Long adminId, BillingDTO.RequestUpsert req) {
        PaymentRequest r = PaymentRequest.builder().createdBy(adminId).issueDate(today()).build();
        applyUpsert(r, req);
        r = requests.save(r);
        audit.log("PAYMENT_REQUEST_CREATE").entity("PAYMENT_REQUEST", r.getId()).summary("DRAFT · " + r.getTotal()).save();
        return toResponse(r, companyNames(List.of(r)));
    }

    /** Lập phiếu nháp từ gói đã khai: mỗi mục của gói một dòng (số người × giá × số tháng). */
    @Transactional
    public BillingDTO.RequestResponse createFromSubscription(Long adminId, Long companyId, BillingDTO.FromSubscription req) {
        Company c = company(companyId);
        BillingSubscription s = subscriptions.findByCompanyId(companyId).orElseThrow(() -> notFound("error.billing.subscription_not_found"));
        int months = req.getMonths() == null ? 1 : req.getMonths();
        if (months < 1 || months > BillingMath.MAX_MONTHS) throw bad("error.billing.line_invalid");
        LocalDate from = req.getPeriodFrom() != null ? req.getPeriodFrom() : s.getPeriodTo() != null ? s.getPeriodTo() : today();
        LocalDate issue = req.getIssueDate() != null ? req.getIssueDate() : today();
        BillingDTO.RequestUpsert up = new BillingDTO.RequestUpsert();
        up.setCompanyRefId(companyId);
        up.setCustomerName(c.getName());
        up.setCustomerAddress(c.getAddress());
        up.setIssueDate(issue);
        up.setDueDate(req.getDueDate() != null ? req.getDueDate() : issue.plusDays(DEFAULT_DUE_DAYS));
        up.setPeriodFrom(from);
        up.setPeriodTo(from.plusMonths(months));
        up.setTaxPercent(req.getTaxPercent() == null ? DEFAULT_TAX_PERCENT : req.getTaxPercent());
        up.setNote(req.getNote());
        List<BillingDTO.LineInput> lines = new ArrayList<>();
        for (BillingDTO.PlanItem it : readItems(s.getItemsJson())) {
            BillingDTO.LineInput l = new BillingDTO.LineInput();
            l.setItemCode(it.getCode());
            l.setName(it.getName());
            l.setSeats(s.getSeats());
            l.setUnitPrice(it.getUnitPrice());
            l.setMonths(months);
            lines.add(l);
        }
        up.setLines(lines);
        return create(adminId, up);
    }

    @Transactional
    public BillingDTO.RequestResponse update(Long id, BillingDTO.RequestUpsert req) {
        PaymentRequest r = requests.lockById(id).orElseThrow(() -> notFound("error.billing.request_not_found"));
        if (!r.isEditable()) throw conflict("error.billing.request_not_editable");
        applyUpsert(r, req);
        r = requests.save(r);
        audit.log("PAYMENT_REQUEST_UPDATE").entity("PAYMENT_REQUEST", id).summary("DRAFT · " + r.getTotal()).save();
        return toResponse(r, companyNames(List.of(r)));
    }

    @Transactional
    public void delete(Long id) {
        PaymentRequest r = requests.lockById(id).orElseThrow(() -> notFound("error.billing.request_not_found"));
        if (!r.isEditable()) throw conflict("error.billing.request_not_editable");
        r.setDeleted(true);
        requests.save(r);
        audit.log("PAYMENT_REQUEST_DELETE").entity("PAYMENT_REQUEST", id).summary("DRAFT").save();
    }

    /** DRAFT → SENT: cấp số phiếu (liên tục, không lỗ hổng do xoá nháp). */
    @Transactional
    public BillingDTO.RequestResponse send(Long id) {
        PaymentRequest r = requests.lockById(id).orElseThrow(() -> notFound("error.billing.request_not_found"));
        if (r.getStatus() != PaymentRequest.Status.DRAFT) throw conflict("error.billing.request_not_editable");
        if (r.getLines().isEmpty() || r.getTotal() <= 0) throw bad("error.billing.request_empty");
        r.setNumber(nextNumber(today().getYear()));
        r.setStatus(PaymentRequest.Status.SENT);
        r.setSentAt(LocalDateTime.now(clock));
        r = requests.save(r);
        audit.log("PAYMENT_REQUEST_SEND").entity("PAYMENT_REQUEST", id).summary(r.getNumber() + " · " + r.getTotal()).save();
        return toResponse(r, companyNames(List.of(r)));
    }

    /** SENT → PAID (thu đủ một lần). Phiếu gắn công ty đang dùng thử → công ty chuyển sang đang sử dụng; kỳ của gói được kéo dài. */
    @Transactional
    public BillingDTO.RequestResponse pay(Long id, BillingDTO.PayRequest req) {
        PaymentRequest r = requests.lockById(id).orElseThrow(() -> notFound("error.billing.request_not_found"));
        if (r.getStatus() == PaymentRequest.Status.PAID || r.getStatus() == PaymentRequest.Status.CANCELLED) throw conflict("error.billing.request_already_final");
        if (r.getStatus() != PaymentRequest.Status.SENT) throw conflict("error.billing.request_not_sent");
        LocalDate paidAt = req.getPaidAt() != null ? req.getPaidAt() : today();
        if (paidAt.isAfter(today()) || paidAt.isBefore(r.getIssueDate())) throw bad("error.billing.paid_date_invalid");
        long amount = req.getPaidAmount() != null ? req.getPaidAmount() : r.getTotal();
        if (amount != r.getTotal()) throw conflict("error.billing.paid_amount_mismatch");
        r.setStatus(PaymentRequest.Status.PAID);
        r.setPaidAt(paidAt);
        r.setPaidAmount(amount);
        r.setPaymentMethod(cut(req.getPaymentMethod(), 30));
        r.setPaymentNote(cut(req.getPaymentNote(), 300));
        r = requests.save(r);
        audit.log("PAYMENT_REQUEST_PAY").entity("PAYMENT_REQUEST", id).summary(r.getNumber() + " · " + amount + " · " + paidAt).save();
        applyPaymentToCompany(r);
        return toResponse(r, companyNames(List.of(r)));
    }

    @Transactional
    public BillingDTO.RequestResponse cancel(Long id, String reason) {
        PaymentRequest r = requests.lockById(id).orElseThrow(() -> notFound("error.billing.request_not_found"));
        if (r.getStatus() == PaymentRequest.Status.PAID || r.getStatus() == PaymentRequest.Status.CANCELLED) throw conflict("error.billing.request_already_final");
        r.setStatus(PaymentRequest.Status.CANCELLED);
        String why = cut(reason, 200);
        if (why != null) r.setNote(cut(r.getNote() == null || r.getNote().isBlank() ? why : r.getNote() + " | " + why, 500));
        r = requests.save(r);
        audit.log("PAYMENT_REQUEST_CANCEL").entity("PAYMENT_REQUEST", id).summary(String.valueOf(r.getNumber())).save();
        return toResponse(r, companyNames(List.of(r)));
    }

    /** Ghi chú + số hoá đơn điện tử sửa được ở mọi trạng thái (không đổi tiền / khách). */
    @Transactional
    public BillingDTO.RequestResponse patchNote(Long id, BillingDTO.NotePatch req) {
        PaymentRequest r = requests.lockById(id).orElseThrow(() -> notFound("error.billing.request_not_found"));
        if (req.getNote() != null) r.setNote(cut(req.getNote(), 500));
        if (req.getEinvoiceNo() != null) r.setEinvoiceNo(cut(req.getEinvoiceNo(), 40));
        r = requests.save(r);
        audit.log("PAYMENT_REQUEST_NOTE").entity("PAYMENT_REQUEST", id).summary(String.valueOf(r.getNumber())).save();
        return toResponse(r, companyNames(List.of(r)));
    }

    // ── nội bộ ───────────────────────────────────────────────────────
    private void applyPaymentToCompany(PaymentRequest r) {
        if (r.getCompanyRefId() == null) return;
        Company c = companies.findById(r.getCompanyRefId()).orElse(null);
        if (c == null || c.getPurgedAt() != null) return;
        java.time.LocalDate until = c.getActiveUntil();
        boolean extend = r.getPeriodTo() != null && (c.getPlan() == Company.Plan.TRIAL || until == null || r.getPeriodTo().isAfter(until));
        if (c.getPlan() == Company.Plan.TRIAL || extend) {
            UpdateCompanyRequest up = new UpdateCompanyRequest();
            up.setPlan(Company.Plan.ACTIVE);
            if (r.getPeriodTo() != null) {                 // ngày sử dụng đến = hết kỳ của phiếu (không lùi ngày đã có)
                boolean keep = c.getPlan() == Company.Plan.ACTIVE && until != null && !r.getPeriodTo().isAfter(until);
                up.setActiveUntilSet(true);
                up.setActiveUntil(keep ? until : r.getPeriodTo());
            }
            companyService.update(c.getId(), up);        // ghi nhật ký COMPANY_PLAN như khi đổi tay
        }
        subscriptions.findByCompanyId(c.getId()).ifPresent(s -> {
            if (r.getPeriodTo() != null && (s.getPeriodTo() == null || r.getPeriodTo().isAfter(s.getPeriodTo()))) {
                if (s.getPeriodFrom() == null) s.setPeriodFrom(r.getPeriodFrom());
                s.setPeriodTo(r.getPeriodTo());
                subscriptions.save(s);
            }
        });
    }

    /** Cấp số kế tiếp trong năm bằng MỘT câu lệnh nguyên tử (khoá dòng bộ đếm tới khi giao dịch kết thúc). */
    String nextNumber(int year) {
        jdbc.update("INSERT INTO payment_request_counters (year, last_seq) VALUES (?, LAST_INSERT_ID(1)) "
            + "ON DUPLICATE KEY UPDATE last_seq = LAST_INSERT_ID(last_seq + 1)", year);
        Long seq = jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        return String.format("DN-%d-%04d", year, seq);
    }

    private void applyUpsert(PaymentRequest r, BillingDTO.RequestUpsert req) {
        Company linked = null;
        if (req.getCompanyRefId() != null) linked = company(req.getCompanyRefId());
        String name = req.getCustomerName() == null ? "" : req.getCustomerName().trim();
        if (name.isEmpty() && linked != null) name = linked.getName();
        if (name.isEmpty() || name.length() > 200) throw bad("error.billing.request_invalid");
        int tax = req.getTaxPercent() == null ? DEFAULT_TAX_PERCENT : req.getTaxPercent();
        if (!BillingMath.TAX_PERCENTS.contains(tax)) throw bad("error.billing.tax_invalid");
        if (req.getPeriodFrom() != null && req.getPeriodTo() != null && req.getPeriodTo().isBefore(req.getPeriodFrom())) {
            throw bad("error.billing.period_invalid");
        }
        LocalDate issue = req.getIssueDate() != null ? req.getIssueDate() : today();
        if (req.getDueDate() != null && req.getDueDate().isBefore(issue)) throw bad("error.billing.period_invalid");
        List<BillingDTO.LineInput> in = req.getLines() == null ? List.of() : req.getLines();
        if (in.size() > BillingMath.MAX_LINES) throw bad("error.billing.line_invalid");

        List<PaymentRequestLine> lines = new ArrayList<>();
        List<Long> amounts = new ArrayList<>();
        int no = 0;
        for (BillingDTO.LineInput l : in) {
            String lineName = l.getName() == null ? "" : l.getName().trim();
            if (lineName.isEmpty() || lineName.length() > 150) throw bad("error.billing.line_invalid");
            int seats = l.getSeats() == null ? 0 : l.getSeats(), months = l.getMonths() == null ? 0 : l.getMonths();
            long price = l.getUnitPrice() == null ? -1 : l.getUnitPrice();
            long amount = BillingMath.lineAmount(seats, price, months);
            amounts.add(amount);
            lines.add(PaymentRequestLine.builder().request(r).lineNo(++no).itemCode(cut(l.getItemCode(), 30)).name(lineName)
                .seats(seats).unitPrice(price).months(months).amount(amount).build());
        }
        BillingMath.Totals t;
        try {
            t = BillingMath.totals(amounts, tax);
        } catch (ArithmeticException e) {
            throw bad("error.billing.line_invalid");
        }
        r.setCompanyRefId(linked == null ? null : linked.getId());
        r.setCustomerName(name);
        r.setCustomerTaxCode(cut(req.getCustomerTaxCode(), 30));
        r.setCustomerAddress(cut(req.getCustomerAddress(), 300));
        r.setIssueDate(issue);
        r.setDueDate(req.getDueDate());
        r.setPeriodFrom(req.getPeriodFrom());
        r.setPeriodTo(req.getPeriodTo());
        r.setTaxPercent(tax);
        r.setSubtotal(t.subtotal());
        r.setTaxAmount(t.tax());
        r.setTotal(t.total());
        r.setNote(cut(req.getNote(), 500));
        r.getLines().clear();
        r.getLines().addAll(lines);
    }

    private Company company(Long id) {
        Company c = companies.findById(id).orElseThrow(() -> notFound("error.billing.company_not_found"));
        if (c.getPurgedAt() != null) throw notFound("error.billing.company_not_found");
        return c;
    }

    private Map<Long, String> companyNames(List<PaymentRequest> rows) {
        Set<Long> ids = rows.stream().map(PaymentRequest::getCompanyRefId).filter(Objects::nonNull).collect(Collectors.toSet());
        if (ids.isEmpty()) return Map.of();
        Map<Long, String> m = new HashMap<>();
        for (Company c : companies.findAllById(ids)) if (c.getPurgedAt() == null) m.put(c.getId(), c.getName());
        return m;
    }

    BillingDTO.RequestResponse toResponse(PaymentRequest r, Map<Long, String> names) {
        LocalDate today = today();
        boolean open = r.getStatus() == PaymentRequest.Status.SENT && r.getDueDate() != null;
        Integer daysToDue = open ? (int) ChronoUnit.DAYS.between(today, r.getDueDate()) : null;
        List<BillingDTO.LineResponse> lines = r.getLines().stream().map(l -> BillingDTO.LineResponse.builder().id(l.getId())
            .lineNo(l.getLineNo()).itemCode(l.getItemCode()).name(l.getName()).seats(l.getSeats()).unitPrice(l.getUnitPrice())
            .months(l.getMonths()).amount(l.getAmount()).build()).toList();
        return BillingDTO.RequestResponse.builder().id(r.getId()).number(r.getNumber()).companyRefId(r.getCompanyRefId())
            .companyName(r.getCompanyRefId() == null ? null : names.get(r.getCompanyRefId()))
            .customerName(r.getCustomerName()).customerTaxCode(r.getCustomerTaxCode()).customerAddress(r.getCustomerAddress())
            .issueDate(r.getIssueDate()).dueDate(r.getDueDate()).periodFrom(r.getPeriodFrom()).periodTo(r.getPeriodTo())
            .subtotal(r.getSubtotal()).taxPercent(r.getTaxPercent()).taxAmount(r.getTaxAmount()).total(r.getTotal())
            .totalInWords(VnMoneyWords.of(r.getTotal())).status(r.getStatus().name())
            .overdue(daysToDue != null && daysToDue < 0).daysToDue(daysToDue).sentAt(r.getSentAt()).paidAt(r.getPaidAt())
            .paidAmount(r.getPaidAmount()).paymentMethod(r.getPaymentMethod()).paymentNote(r.getPaymentNote())
            .einvoiceNo(r.getEinvoiceNo()).note(r.getNote()).createdAt(r.getCreatedAt()).lines(lines).build();
    }

    private String writeItems(List<BillingDTO.PlanItem> plan) {
        try {
            return json.writeValueAsString(plan);
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    private List<BillingDTO.PlanItem> readItems(String raw) {
        try {
            return raw == null || raw.isBlank() ? List.of() : json.readValue(raw, new TypeReference<List<BillingDTO.PlanItem>>() {});
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            return List.of();
        }
    }

    private static String cut(String s, int max) {
        if (s == null) return null;
        String t = s.trim();
        if (t.isEmpty()) return null;
        return t.length() <= max ? t : t.substring(0, max);
    }

    private static ResponseStatusException bad(String key) { return new ResponseStatusException(HttpStatus.BAD_REQUEST, key); }
    private static ResponseStatusException notFound(String key) { return new ResponseStatusException(HttpStatus.NOT_FOUND, key); }
    private static ResponseStatusException conflict(String key) { return new ResponseStatusException(HttpStatus.CONFLICT, key); }
}
