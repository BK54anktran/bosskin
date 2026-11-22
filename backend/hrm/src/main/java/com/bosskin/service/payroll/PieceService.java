package com.bosskin.service.payroll;
import com.bosskin.entity.User;
import com.bosskin.entity.employee.Employee;
import com.bosskin.entity.payroll.Payroll;
import com.bosskin.entity.payroll.PieceEntry;
import com.bosskin.entity.payroll.PiecePrice;
import com.bosskin.entity.payroll.PieceProduct;
import com.bosskin.entity.payroll.SalaryGrade;
import com.bosskin.repository.CompanyRepository;
import com.bosskin.repository.employee.EmployeeRepository;
import com.bosskin.repository.payroll.FormulaVariableRepository;
import com.bosskin.repository.payroll.PayrollRepository;
import com.bosskin.repository.payroll.PieceEntryRepository;
import com.bosskin.repository.payroll.PiecePriceRepository;
import com.bosskin.repository.payroll.PieceProductRepository;


import com.bosskin.audit.AuditService;
import com.bosskin.core.CompanyZone;
import com.bosskin.core.PieceCalc;
import com.bosskin.dto.payroll.PieceDTO;
import com.bosskin.entity.*;
import com.bosskin.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import jakarta.persistence.EntityManager;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;
import com.bosskin.service.DeptScopeService;
import com.bosskin.service.employee.EmployeeNotifier;
import com.bosskin.service.kpi.KpiService;
import com.bosskin.service.attendance.PeriodLockService;
import com.bosskin.service.shift.WorkShiftService;

/**
 * Lương theo sản phẩm (V68, docs/thiet-ke/luong-san-pham.md): danh mục sản phẩm + đơn giá theo ngày hiệu lực, ghi và duyệt sản lượng.
 * Quyền: PIECE_SELF (của mình), PIECE_VIEW (xem, phạm vi phòng ban), PIECE_EDIT (ghi hộ / sửa / duyệt), PIECE_MANAGE (danh mục, bật / tắt).
 * Mọi thao tác ghi đều qua khoá kỳ ({@link PeriodLockService}) và phiếu lương đã duyệt.
 */
@Service
@RequiredArgsConstructor
public class PieceService {

    static final int MAX_BULK_DAYS = 62;
    private static final int BULK_CHUNK = 50;

    private final PieceProductRepository products;
    private final PiecePriceRepository prices;
    private final PieceEntryRepository entries;
    private final EmployeeRepository employees;
    private final CompanyRepository companies;
    private final FormulaVariableRepository formulaVariables;
    private final PayrollRepository payrolls;
    private final DeptScopeService deptScopeService;
    private final PeriodLockService periodLock;
    private final KpiService kpiService;
    private final SalaryGradeBandService gradeBandService;
    private final EmployeeNotifier notifier;
    private final AuditService audit;
    private final TransactionTemplate tx;
    private final EntityManager entityManager;

    // ── Quyền ───────────────────────────────────────────────────────────────

    public Long requireEnabled(User user) {
        if (user == null || user.getCompany() == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        Long companyId = user.getCompany().getId();
        if (!companies.findById(companyId).map(com.bosskin.core.HrmCompany::pieceActive).orElse(false)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.piece.disabled");
        }
        return companyId;
    }

    static boolean canManage(User user) { return user.hasPermission("PIECE_MANAGE"); }

    static boolean canEdit(User user) { return user.hasPermission("PIECE_EDIT"); }

    private static boolean isSelf(User user, Employee e) {
        return user.getEmployeeId() != null && user.getEmployeeId().equals(e.getId());
    }

    private boolean inScope(User user, Employee e) {
        Set<Long> scope = deptScopeService.resolvedScopes(user.getId(), "PIECE_VIEW");
        return WorkShiftService.inShiftScope(e, scope, user.getEmployeeId());
    }

    /** Xem được sản lượng của nhân viên này: chính mình (PIECE_SELF) hoặc PIECE_VIEW trong phạm vi phòng ban. */
    boolean canView(User user, Employee e) {
        if (isSelf(user, e) && (user.hasPermission("PIECE_SELF") || user.hasPermission("PIECE_VIEW"))) return true;
        return user.hasPermission("PIECE_VIEW") && inScope(user, e);
    }

    /** Ghi / sửa được bản ghi của nhân viên này: chính mình (PIECE_SELF hoặc PIECE_EDIT) hoặc PIECE_EDIT trong phạm vi. */
    boolean canWrite(User user, Employee e) {
        if (isSelf(user, e) && (user.hasPermission("PIECE_SELF") || canEdit(user))) return true;
        return canEdit(user) && inScope(user, e);
    }

    /** Duyệt / từ chối: PIECE_EDIT trong phạm vi, không phải chính mình. */
    boolean canReview(User user, Employee e) {
        return canEdit(user) && !isSelf(user, e) && inScope(user, e);
    }

    private static ResponseStatusException bad(String key) { return new ResponseStatusException(HttpStatus.BAD_REQUEST, key); }

    private static ResponseStatusException forbidden() { return new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied"); }

    // ── Sản phẩm + đơn giá ─────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public List<PieceDTO.ProductResponse> listProducts(User user) {
        Long companyId = requireEnabled(user);
        if (!(user.hasPermission("PIECE_SELF") || user.hasPermission("PIECE_VIEW") || canManage(user))) throw forbidden();
        List<PieceProduct> all = products.findByCompanyIdOrderByNameAsc(companyId);
        Map<Long, List<PiecePrice>> byProduct = prices.findByProductIdInOrderByEffectiveFromAsc(
            all.stream().map(PieceProduct::getId).toList()).stream().collect(Collectors.groupingBy(PiecePrice::getProductId));
        LocalDate today = CompanyZone.today();
        return all.stream().map(p -> toProduct(p, byProduct.getOrDefault(p.getId(), List.of()), today)).toList();
    }

    @Transactional
    public PieceDTO.ProductResponse createProduct(User user, PieceDTO.ProductUpsert req) {
        Long companyId = requireEnabled(user);
        if (!canManage(user)) throw forbidden();
        String code = req.getCode() == null ? "" : req.getCode().trim().toUpperCase(Locale.ROOT);
        if (!PieceCalc.CODE.matcher(code).matches()) throw bad("error.piece.code_invalid");
        if (products.existsByCompanyIdAndCodeIgnoreCase(companyId, code)) throw bad("error.piece.code_duplicate|" + code);
        checkVariableNames(companyId, code);
        PieceProduct p = PieceProduct.builder().companyId(companyId).code(code).name(requireName(req.getName()))
            .unit(requireUnit(req.getUnit())).active(req.getActive() == null || req.getActive()).build();
        products.save(p);
        audit.log("PIECE_PRODUCT_CREATE").entity("PIECE_PRODUCT", p.getId()).summary(p.getCode() + " — " + p.getName()).save();
        return toProduct(p, List.of(), CompanyZone.today());
    }

    @Transactional
    public PieceDTO.ProductResponse updateProduct(User user, Long id, PieceDTO.ProductUpsert req) {
        Long companyId = requireEnabled(user);
        if (!canManage(user)) throw forbidden();
        PieceProduct p = products.findByIdAndCompanyId(id, companyId).orElseThrow(() -> notFound());
        if (req.getName() != null) p.setName(requireName(req.getName()));
        if (req.getUnit() != null) p.setUnit(requireUnit(req.getUnit()));
        if (req.getActive() != null) p.setActive(req.getActive());
        products.save(p);
        audit.log("PIECE_PRODUCT_UPDATE").entity("PIECE_PRODUCT", p.getId()).summary(p.getCode() + " — " + p.getName()).save();
        return toProduct(p, prices.findByProductIdOrderByEffectiveFromDesc(p.getId()), CompanyZone.today());
    }

    /** Sản phẩm đã có bản ghi sản lượng thì không xoá (ngừng dùng thay vì xoá). */
    @Transactional
    public void deleteProduct(User user, Long id) {
        Long companyId = requireEnabled(user);
        if (!canManage(user)) throw forbidden();
        PieceProduct p = products.findByIdAndCompanyId(id, companyId).orElseThrow(() -> notFound());
        if (entries.existsByProductId(id)) throw new ResponseStatusException(HttpStatus.CONFLICT, "error.piece.product_in_use");
        products.delete(p);
        audit.log("PIECE_PRODUCT_DELETE").entity("PIECE_PRODUCT", p.getId()).summary(p.getCode()).save();
    }

    @Transactional
    public PieceDTO.ProductResponse addPrice(User user, Long productId, PieceDTO.PriceUpsert req) {
        Long companyId = requireEnabled(user);
        if (!canManage(user)) throw forbidden();
        PieceProduct p = products.findByIdAndCompanyId(productId, companyId).orElseThrow(() -> notFound());
        if (req.getPrice() == null || req.getPrice().signum() < 0 || req.getPrice().compareTo(new BigDecimal("999999999999")) > 0) {
            throw bad("error.piece.price_invalid");
        }
        if (prices.existsByProductIdAndEffectiveFrom(productId, req.getEffectiveFrom())) throw bad("error.piece.price_duplicate");
        PiecePrice pr = prices.save(PiecePrice.builder().productId(productId).effectiveFrom(req.getEffectiveFrom())
            .price(req.getPrice().setScale(2, RoundingMode.HALF_UP)).createdBy(user.getId()).build());
        audit.log("PIECE_PRICE_CREATE").entity("PIECE_PRODUCT", productId)
            .summary(p.getCode() + " " + pr.getPrice().toPlainString() + " từ " + pr.getEffectiveFrom()).save();
        return toProduct(p, prices.findByProductIdOrderByEffectiveFromDesc(productId), CompanyZone.today());
    }

    @Transactional
    public PieceDTO.ProductResponse deletePrice(User user, Long productId, Long priceId) {
        Long companyId = requireEnabled(user);
        if (!canManage(user)) throw forbidden();
        PieceProduct p = products.findByIdAndCompanyId(productId, companyId).orElseThrow(() -> notFound());
        PiecePrice pr = prices.findByIdAndProductId(priceId, productId).orElseThrow(() -> notFound());
        prices.delete(pr);
        audit.log("PIECE_PRICE_DELETE").entity("PIECE_PRODUCT", productId)
            .summary(p.getCode() + " " + pr.getPrice().toPlainString() + " từ " + pr.getEffectiveFrom()).save();
        return toProduct(p, prices.findByProductIdOrderByEffectiveFromDesc(productId), CompanyZone.today());
    }

    // Các hàm kiểm trước cho Excel chung. Không @Transactional: ném lỗi qua ranh giới giao dịch tham gia sẽ đánh dấu cả lượt nhập là chỉ-rollback.

    /** Kiểm mã sản phẩm MỚI như lúc tạo (định dạng, trùng, trùng tên biến). */
    public void validateNewProduct(Long companyId, String rawCode) {
        String code = rawCode == null ? "" : rawCode.trim().toUpperCase(Locale.ROOT);
        if (!PieceCalc.CODE.matcher(code).matches()) throw bad("error.piece.code_invalid");
        if (products.existsByCompanyIdAndCodeIgnoreCase(companyId, code)) throw bad("error.piece.code_duplicate|" + code);
        checkVariableNames(companyId, code);
    }

    public void validateProductFields(String name, String unit) {
        requireName(name);
        requireUnit(unit);
    }

    public void validatePrice(BigDecimal price) {
        if (price == null || price.signum() < 0 || price.compareTo(new BigDecimal("999999999999")) > 0) throw bad("error.piece.price_invalid");
    }

    /** Sản phẩm đã có bản ghi sản lượng thì không xoá. */
    public void checkProductDeletable(Long productId) {
        if (entries.existsByProductId(productId)) throw new ResponseStatusException(HttpStatus.CONFLICT, "error.piece.product_in_use");
    }

    private static ResponseStatusException notFound() { return new ResponseStatusException(HttpStatus.NOT_FOUND, "error.piece.not_found"); }

    private static String requireName(String name) {
        String n = name == null ? "" : name.trim();
        if (n.isEmpty() || n.length() > 120) throw bad("error.piece.name_invalid");
        return n;
    }

    private static String requireUnit(String unit) {
        String u = unit == null ? "" : unit.trim();
        if (u.isEmpty() || u.length() > 20) throw bad("error.piece.unit_invalid");
        return u;
    }

    /** Hai tên biến của sản phẩm mới không được trùng biến hệ thống, biến Global, biến KPI, khung giờ, hay biến của sản phẩm khác. */
    private void checkVariableNames(Long companyId, String code) {
        Set<String> taken = new HashSet<>(FormulaEngine.RESERVED_KEYWORDS);
        taken.addAll(FormulaEngine.ALLOWED_VARIABLES);
        taken.addAll(FormulaEngine.SYSTEM_VAR_DESCRIPTIONS.keySet());
        formulaVariables.findByCompanyIdOrderByName(companyId).forEach(v -> taken.add(v.getName()));
        taken.addAll(kpiService.variableNames(companyId));
        taken.addAll(gradeBandService.variableNames(companyId));
        for (String n : PieceCalc.variableNames(List.of(code))) {
            if (PieceCalc.FIXED_VARIABLES.contains(n)) continue;
            if (taken.contains(n)) throw bad("error.piece.variable_conflict|" + n);
        }
    }

    private PieceDTO.ProductResponse toProduct(PieceProduct p, List<PiecePrice> pr, LocalDate today) {
        List<PiecePrice> desc = pr.stream().sorted(Comparator.comparing(PiecePrice::getEffectiveFrom).reversed()).toList();
        BigDecimal current = PieceCalc.priceOn(desc.stream().map(x -> new PieceCalc.PricePoint(x.getEffectiveFrom(), x.getPrice())).toList(), today).orElse(null);
        return PieceDTO.ProductResponse.builder().id(p.getId()).code(p.getCode()).name(p.getName()).unit(p.getUnit()).active(p.isActive())
            .currentPrice(current)
            .prices(desc.stream().map(x -> PieceDTO.PriceRow.builder().id(x.getId()).effectiveFrom(x.getEffectiveFrom()).price(x.getPrice()).build()).toList())
            .build();
    }

    // ── Sản lượng ───────────────────────────────────────────────────────────

    /** Nhân viên đang làm, ở bậc theo sản phẩm, mà người gọi ghi được sản lượng (hộp chọn ở hộp "Ghi sản lượng"). */
    @Transactional(readOnly = true)
    public List<PieceDTO.EmployeeOption> employeeOptions(User user) {
        Long companyId = requireEnabled(user);
        return employees.findByCompanyId(companyId).stream()
            .filter(e -> e.getStatus() != Employee.Status.INACTIVE)
            .filter(e -> e.getSalaryGrade() != null && e.getSalaryGrade().getPayType() == SalaryGrade.PayType.PIECE)
            .filter(e -> canWrite(user, e))
            .sorted(Comparator.comparing(e -> fold(e.getFullName())))
            .map(e -> PieceDTO.EmployeeOption.builder().id(e.getId()).code(e.getEmployeeCode()).name(e.getFullName())
                .departmentName(e.getDepartment() == null ? null : e.getDepartment().getName()).build())
            .toList();
    }

    @Transactional(readOnly = true)
    public PieceDTO.EntryPage listEntries(User user, LocalDate from, LocalDate to, Long employeeId, Long departmentId,
                                          Long productId, String status, String keyword, int page, int size) {
        Long companyId = requireEnabled(user);
        if (!(user.hasPermission("PIECE_SELF") || user.hasPermission("PIECE_VIEW"))) throw forbidden();
        PieceEntry.Status st = parseStatus(status);
        Map<Long, Employee> emps = employees.findByCompanyId(companyId).stream().collect(Collectors.toMap(Employee::getId, e -> e));
        Set<Long> deptIds = departmentId == null ? null : deptScopeService.expandDepartmentsWithDescendants(Set.of(departmentId));
        String kw = keyword == null ? "" : fold(keyword.trim());
        List<Long> visible = emps.values().stream().filter(e -> canView(user, e))
            .filter(e -> deptIds == null || (e.getDepartment() != null && deptIds.contains(e.getDepartment().getId())))
            .filter(e -> kw.isEmpty() || fold(e.getFullName() + " " + e.getEmployeeCode()).contains(kw))
            .map(Employee::getId).toList();
        if (visible.isEmpty()) return PieceDTO.EntryPage.builder().content(List.of()).total(0).build();
        var p = entries.search(companyId, from == null ? LocalDate.of(2000, 1, 1) : from, to == null ? LocalDate.of(2100, 1, 1) : to,
            employeeId, productId, st, false, visible, PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 200)));
        return toPage(user, p.getContent(), p.getTotalElements(), emps, companyId);
    }

    private PieceDTO.EntryPage toPage(User user, List<PieceEntry> rows, long total, Map<Long, Employee> emps, Long companyId) {
        Map<Long, PieceProduct> prod = products.findByCompanyIdOrderByNameAsc(companyId).stream().collect(Collectors.toMap(PieceProduct::getId, x -> x));
        Map<Long, List<PieceCalc.PricePoint>> pts = prices.findByProductIdInOrderByEffectiveFromAsc(prod.keySet()).stream()
            .collect(Collectors.groupingBy(PiecePrice::getProductId, Collectors.mapping(x -> new PieceCalc.PricePoint(x.getEffectiveFrom(), x.getPrice()), Collectors.toList())));
        BigDecimal sum = BigDecimal.ZERO;
        List<PieceDTO.EntryResponse> out = new ArrayList<>();
        for (PieceEntry en : rows) {
            PieceDTO.EntryResponse r = toEntry(user, en, emps.get(en.getEmployeeId()), prod.get(en.getProductId()), pts.getOrDefault(en.getProductId(), List.of()));
            if (r.getAmount() != null) sum = sum.add(r.getAmount());
            out.add(r);
        }
        return PieceDTO.EntryPage.builder().content(out).total(total).pageAmount(sum).build();
    }

    private PieceDTO.EntryResponse toEntry(User user, PieceEntry en, Employee e, PieceProduct pr, List<PieceCalc.PricePoint> pts) {
        BigDecimal coef = e != null && e.getSalaryGrade() != null && e.getSalaryGrade().getPayType() == SalaryGrade.PayType.PIECE
            ? e.getSalaryGrade().getPieceCoefficient() : BigDecimal.ONE;
        BigDecimal amount = PieceCalc.priceOn(pts, en.getWorkDate())
            .map(pz -> pz.multiply(BigDecimal.valueOf(en.getQuantity())).multiply(coef == null ? BigDecimal.ONE : coef).setScale(2, RoundingMode.HALF_UP)).orElse(null);
        return PieceDTO.EntryResponse.builder().id(en.getId()).employeeId(en.getEmployeeId())
            .employeeCode(e == null ? null : e.getEmployeeCode()).employeeName(e == null ? null : e.getFullName())
            .departmentName(e == null || e.getDepartment() == null ? null : e.getDepartment().getName())
            .workDate(en.getWorkDate()).productId(en.getProductId()).productCode(pr == null ? null : pr.getCode())
            .productName(pr == null ? null : pr.getName()).unit(pr == null ? null : pr.getUnit()).quantity(en.getQuantity())
            .note(en.getNote()).status(en.getStatus().name()).amount(amount).rejectReason(en.getRejectReason())
            .createdBy(en.getCreatedBy()).createdAt(en.getCreatedAt()).approvedAt(en.getApprovedAt())
            .canEdit(e != null && canModify(user, en, e))
            .canReview(e != null && canReview(user, e)).build();
    }

    @Transactional
    public PieceDTO.EntryResponse createEntry(User user, PieceDTO.EntryUpsert req) {
        Long companyId = requireEnabled(user);
        Employee e = resolveTarget(user, companyId, req.getEmployeeId());
        PieceProduct pr = productFor(companyId, req.getProductId(), true);
        checkEntry(companyId, e, req.getWorkDate(), req.getQuantity());
        PieceEntry en = entries.save(PieceEntry.builder().companyId(companyId).employeeId(e.getId()).workDate(req.getWorkDate())
            .productId(pr.getId()).quantity(req.getQuantity()).note(trimNote(req.getNote())).status(PieceEntry.Status.PENDING)
            .createdBy(user.getId()).build());
        audit.log("PIECE_ENTRY_CREATE").entity("PIECE_ENTRY", en.getId())
            .summary(e.getEmployeeCode() + " " + pr.getCode() + " × " + en.getQuantity() + " (" + en.getWorkDate() + ")").save();
        return single(user, en, e, companyId);
    }

    @Transactional
    public PieceDTO.EntryResponse updateEntry(User user, Long id, PieceDTO.EntryUpsert req) {
        Long companyId = requireEnabled(user);
        PieceEntry en = entries.findByIdAndCompanyIdForUpdate(id, companyId).orElseThrow(() -> notFound());
        Employee e = employees.findByIdAndCompanyId(en.getEmployeeId(), companyId).orElseThrow(() -> notFound());
        requireModifiable(user, en, e);
        PieceProduct pr = productFor(companyId, req.getProductId() == null ? en.getProductId() : req.getProductId(), req.getProductId() != null && !req.getProductId().equals(en.getProductId()));
        LocalDate date = req.getWorkDate() == null ? en.getWorkDate() : req.getWorkDate();
        requireWritable(companyId, e.getId(), en.getWorkDate());
        checkEntry(companyId, e, date, req.getQuantity());
        boolean changed = en.getQuantity() != req.getQuantity() || !date.equals(en.getWorkDate()) || !pr.getId().equals(en.getProductId());
        String before = en.getQuantity() + " " + en.getProductId() + " " + en.getWorkDate();
        en.setQuantity(req.getQuantity());
        en.setWorkDate(date);
        en.setProductId(pr.getId());
        en.setNote(trimNote(req.getNote()));
        // sửa số liệu của bản ghi đã duyệt / từ chối → duyệt lại
        if (changed && en.getStatus() != PieceEntry.Status.PENDING) {
            en.setStatus(PieceEntry.Status.PENDING);
            en.setApprovedBy(null);
            en.setApprovedAt(null);
            en.setRejectReason(null);
        }
        entries.save(en);
        audit.log("PIECE_ENTRY_UPDATE").entity("PIECE_ENTRY", en.getId())
            .summary(e.getEmployeeCode() + " " + pr.getCode() + " × " + en.getQuantity() + " (" + en.getWorkDate() + ")")
            .detail(Map.of("before", before)).save();
        return single(user, en, e, companyId);
    }

    @Transactional
    public void deleteEntry(User user, Long id) {
        Long companyId = requireEnabled(user);
        PieceEntry en = entries.findByIdAndCompanyIdForUpdate(id, companyId).orElseThrow(() -> notFound());
        Employee e = employees.findByIdAndCompanyId(en.getEmployeeId(), companyId).orElseThrow(() -> notFound());
        requireModifiable(user, en, e);
        requireWritable(companyId, e.getId(), en.getWorkDate());
        entries.delete(en);
        audit.log("PIECE_ENTRY_DELETE").entity("PIECE_ENTRY", en.getId())
            .summary(e.getEmployeeCode() + " × " + en.getQuantity() + " (" + en.getWorkDate() + ")").save();
    }

    @Transactional
    public PieceDTO.EntryResponse approve(User user, Long id) {
        Long companyId = requireEnabled(user);
        PieceEntry en = entries.findByIdAndCompanyIdForUpdate(id, companyId).orElseThrow(() -> notFound());
        Employee e = employees.findByIdAndCompanyId(en.getEmployeeId(), companyId).orElseThrow(() -> notFound());
        requireReviewer(user, e);
        requireWritable(companyId, e.getId(), en.getWorkDate());
        if (en.getStatus() == PieceEntry.Status.APPROVED) throw new ResponseStatusException(HttpStatus.CONFLICT, "error.piece.already_approved");
        markApproved(en, user);
        entries.save(en);
        audit.log("PIECE_ENTRY_APPROVE").entity("PIECE_ENTRY", en.getId())
            .summary(e.getEmployeeCode() + " × " + en.getQuantity() + " (" + en.getWorkDate() + ")").save();
        notifier.notify(e, "PIECE", "pieceApproved", Map.of("type", "PIECE", "entryId", String.valueOf(en.getId())), en.getWorkDate().toString(), en.getQuantity());
        return single(user, en, e, companyId);
    }

    @Transactional
    public PieceDTO.EntryResponse reject(User user, Long id, String reason) {
        Long companyId = requireEnabled(user);
        PieceEntry en = entries.findByIdAndCompanyIdForUpdate(id, companyId).orElseThrow(() -> notFound());
        Employee e = employees.findByIdAndCompanyId(en.getEmployeeId(), companyId).orElseThrow(() -> notFound());
        requireReviewer(user, e);
        requireWritable(companyId, e.getId(), en.getWorkDate());
        if (en.getStatus() == PieceEntry.Status.REJECTED) throw new ResponseStatusException(HttpStatus.CONFLICT, "error.piece.already_rejected");
        en.setStatus(PieceEntry.Status.REJECTED);
        en.setApprovedBy(user.getId());
        en.setApprovedAt(LocalDateTime.now());
        String r = reason == null ? null : reason.trim();
        en.setRejectReason(r == null || r.isEmpty() ? null : r.substring(0, Math.min(r.length(), 255)));
        entries.save(en);
        audit.log("PIECE_ENTRY_REJECT").entity("PIECE_ENTRY", en.getId())
            .summary(e.getEmployeeCode() + " × " + en.getQuantity() + " (" + en.getWorkDate() + ")").save();
        notifier.notify(e, "PIECE", "pieceRejected", Map.of("type", "PIECE", "entryId", String.valueOf(en.getId())), en.getWorkDate().toString(), en.getQuantity());
        return single(user, en, e, companyId);
    }

    /** Duyệt hàng loạt các bản ghi chờ duyệt trong khoảng ngày (≤ 62 ngày); bỏ qua bản ghi của chính mình, ngoài phạm vi hoặc kỳ đã khoá. */
    public PieceDTO.BulkApproveResult approveBulk(User user, PieceDTO.BulkApproveRequest req) {
        Long companyId = requireEnabled(user);
        if (!canEdit(user)) throw forbidden();
        if (req.getTo().isBefore(req.getFrom()) || req.getFrom().plusDays(MAX_BULK_DAYS).isBefore(req.getTo())) throw bad("error.piece.range_invalid");
        Map<Long, Employee> emps = employees.findByCompanyId(companyId).stream().collect(Collectors.toMap(Employee::getId, e -> e));
        Set<Long> only = req.getEmployeeIds() == null || req.getEmployeeIds().isEmpty() ? null : new HashSet<>(req.getEmployeeIds());
        List<Long> ids = entries.findByCompanyIdAndWorkDateBetween(companyId, req.getFrom(), req.getTo()).stream()
            .filter(x -> x.getStatus() == PieceEntry.Status.PENDING)
            .filter(x -> only == null || only.contains(x.getEmployeeId()))
            .map(PieceEntry::getId).toList();
        int[] count = {0, 0};
        for (int i = 0; i < ids.size(); i += BULK_CHUNK) {
            List<Long> chunk = ids.subList(i, Math.min(i + BULK_CHUNK, ids.size()));
            tx.executeWithoutResult(status -> {
                for (Long id : chunk) {
                    try {
                        approveOne(user, companyId, id, emps);
                        count[0]++;
                    } catch (ResponseStatusException ex) {
                        count[1]++;
                    }
                }
            });
            entityManager.clear();   // phiên JPA open-in-view phình làm chậm dần (như duyệt công hàng loạt)
        }
        int approved = count[0], skipped = count[1];
        audit.log("PIECE_ENTRY_APPROVE").summary(req.getFrom() + " → " + req.getTo() + ": " + approved + "/" + ids.size()).save();
        return PieceDTO.BulkApproveResult.builder().approved(approved).skipped(skipped).build();
    }

    private void approveOne(User user, Long companyId, Long id, Map<Long, Employee> emps) {
        PieceEntry en = entries.findByIdAndCompanyIdForUpdate(id, companyId).orElseThrow(() -> notFound());
        Employee e = emps.get(en.getEmployeeId());
        if (e == null || en.getStatus() != PieceEntry.Status.PENDING) throw new ResponseStatusException(HttpStatus.CONFLICT, "error.piece.already_approved");
        requireReviewer(user, e);
        requireWritable(companyId, e.getId(), en.getWorkDate());
        markApproved(en, user);
        entries.save(en);
    }

    private static void markApproved(PieceEntry en, User user) {
        en.setStatus(PieceEntry.Status.APPROVED);
        en.setApprovedBy(user.getId());
        en.setApprovedAt(LocalDateTime.now());
        en.setRejectReason(null);
    }

    // ── Kiểm tra dùng chung ────────────────────────────────────────────────

    /** Kết quả một dòng sản lượng nhập qua Excel chung: {@code error} (mã lỗi) hoặc {@code diff} (null = tạo mới, "" = không đổi, còn lại = mô tả); skipped = không có gì để xoá. */
    public record EntryOutcome(String error, String diff, boolean skipped) {
        static EntryOutcome error(String e) { return new EntryOutcome(e, null, false); }
    }

    /**
     * Một dòng sản lượng cho Excel chung. Chỉ tạo / sửa số lượng + ghi chú / xoá (bản ghi mới luôn CHỜ DUYỆT — duyệt vẫn làm ở màn hình,
     * không duyệt qua file). Dùng đúng các kiểm tra của thao tác tay (quyền ghi hộ + phạm vi, bậc PIECE, kỳ khoá, ngày tương lai).
     * Lỗi được bắt TRONG lớp này (gọi hàm cùng lớp) nên không làm lượt nhập rollback-only.
     */
    public EntryOutcome importEntry(User user, String employeeCode, LocalDate date, String productCode, int quantity, String note,
                                    boolean delete, boolean forceCreate, boolean dryRun) {
        try {
            Long companyId = requireEnabled(user);
            Employee e = employees.findByCompanyId(companyId).stream()
                .filter(x -> x.getEmployeeCode() != null && x.getEmployeeCode().equalsIgnoreCase(employeeCode.trim())).findFirst()
                .orElseThrow(() -> bad("error.employee.not_found|" + employeeCode.trim()));
            resolveTarget(user, companyId, e.getId());
            PieceProduct pr = products.findByCompanyIdOrderByNameAsc(companyId).stream()
                .filter(x -> x.getCode().equalsIgnoreCase(productCode.trim())).findFirst()
                .orElseThrow(() -> bad("error.piece.product_missing|" + productCode.trim()));
            List<PieceEntry> matches = entries.findByCompanyIdAndWorkDateBetween(companyId, date, date).stream()
                .filter(x -> x.getEmployeeId().equals(e.getId()) && x.getProductId().equals(pr.getId())).toList();
            // Một người có thể có nhiều bản ghi cùng ngày cùng sản phẩm (nhiều lô): khớp không duy nhất thì không đoán — sửa / xoá ở màn hình,
            // còn lệnh CREATE luôn thêm một bản ghi mới.
            if (matches.size() > 1 && !forceCreate) throw bad("error.piece.import_ambiguous|" + e.getEmployeeCode() + "|" + date + "|" + pr.getCode());
            PieceEntry cur = forceCreate || matches.isEmpty() ? null : matches.get(0);
            if (delete) {
                if (cur == null) return new EntryOutcome(null, null, true);
                requireModifiable(user, cur, e);
                requireWritable(companyId, e.getId(), cur.getWorkDate());
                if (!dryRun) deleteEntry(user, cur.getId());
                return new EntryOutcome(null, null, false);
            }
            checkEntry(companyId, e, date, quantity);
            String n = trimNote(note);
            if (cur == null) {
                if (!pr.isActive()) throw bad("error.piece.product_inactive");
                if (!dryRun) {
                    PieceDTO.EntryUpsert u = new PieceDTO.EntryUpsert();
                    u.setEmployeeId(e.getId()); u.setWorkDate(date); u.setProductId(pr.getId()); u.setQuantity(quantity); u.setNote(n);
                    createEntry(user, u);
                }
                return new EntryOutcome(null, null, false);
            }
            boolean same = cur.getQuantity() == quantity && java.util.Objects.equals(cur.getNote() == null ? "" : cur.getNote(), n == null ? "" : n);
            if (same) return new EntryOutcome(null, "", false);
            requireModifiable(user, cur, e);
            String diff = (cur.getQuantity() != quantity ? "excel.col.pieceEntry.quantity:" + cur.getQuantity() + "→" + quantity : "excel.col.pieceEntry.note");
            if (!dryRun) {
                PieceDTO.EntryUpsert u = new PieceDTO.EntryUpsert();
                u.setWorkDate(date); u.setProductId(pr.getId()); u.setQuantity(quantity); u.setNote(n);
                updateEntry(user, cur.getId(), u);
            }
            return new EntryOutcome(null, diff, false);
        } catch (ResponseStatusException ex) {
            return EntryOutcome.error(ex.getReason());
        }
    }

    private Employee resolveTarget(User user, Long companyId, Long employeeId) {
        Long id = employeeId != null ? employeeId : user.getEmployeeId();
        if (id == null) throw bad("error.piece.employee_required");
        Employee e = employees.findByIdAndCompanyId(id, companyId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.employee.not_found"));
        if (!canWrite(user, e)) throw forbidden();
        return e;
    }

    private PieceProduct productFor(Long companyId, Long productId, boolean mustBeActive) {
        PieceProduct p = productId == null ? null : products.findByIdAndCompanyId(productId, companyId).orElse(null);
        if (p == null) throw bad("error.piece.product_required");
        if (mustBeActive && !p.isActive()) throw bad("error.piece.product_inactive");
        return p;
    }

    private void checkEntry(Long companyId, Employee e, LocalDate date, int quantity) {
        if (date == null || quantity <= 0 || quantity > 1_000_000) throw bad("error.piece.quantity_invalid");
        if (date.isAfter(CompanyZone.today())) throw bad("error.piece.future_date");
        if (e.getStatus() == Employee.Status.INACTIVE && (e.getLeaveDate() == null || date.isAfter(e.getLeaveDate()))) throw bad("error.piece.employee_inactive");
        if (e.getLeaveDate() != null && date.isAfter(e.getLeaveDate())) throw bad("error.piece.employee_inactive");
        if (e.getSalaryGrade() == null || e.getSalaryGrade().getPayType() != SalaryGrade.PayType.PIECE) throw bad("error.piece.employee_not_piece");
        requireWritable(companyId, e.getId(), date);
    }

    /** Kỳ công đã khoá hoặc đã có phiếu lương không còn nháp chứa ngày này → từ chối ({@code error.period.locked}). */
    private void requireWritable(Long companyId, Long employeeId, LocalDate date) {
        periodLock.requireOpen(companyId, date);
        boolean paid = payrolls.findOverlapping(employeeId, date, date, null).stream().anyMatch(p -> p.getStatus() != Payroll.Status.DRAFT);
        if (paid) throw new ResponseStatusException(HttpStatus.CONFLICT, "error.period.locked");
    }

    /** Sửa / xoá: chủ bản ghi (PIECE_SELF) khi còn chờ duyệt, hoặc PIECE_EDIT trong phạm vi. */
    private boolean canModify(User user, PieceEntry en, Employee e) {
        if (canEdit(user) && (isSelf(user, e) || inScope(user, e))) return true;
        return isSelf(user, e) && user.hasPermission("PIECE_SELF") && en.getStatus() == PieceEntry.Status.PENDING;
    }

    private void requireModifiable(User user, PieceEntry en, Employee e) {
        if (!canModify(user, en, e)) throw forbidden();
    }

    private void requireReviewer(User user, Employee e) {
        if (!canEdit(user) || !inScope(user, e) && !isSelf(user, e)) throw forbidden();
        if (isSelf(user, e)) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.piece.cannot_review_own");
    }

    private PieceDTO.EntryResponse single(User user, PieceEntry en, Employee e, Long companyId) {
        PieceProduct pr = products.findByIdAndCompanyId(en.getProductId(), companyId).orElse(null);
        List<PieceCalc.PricePoint> pts = prices.findByProductIdOrderByEffectiveFromDesc(en.getProductId()).stream()
            .map(x -> new PieceCalc.PricePoint(x.getEffectiveFrom(), x.getPrice())).toList();
        return toEntry(user, en, e, pr, pts);
    }

    private static String trimNote(String note) {
        if (note == null) return null;
        String n = note.trim();
        return n.isEmpty() ? null : n.substring(0, Math.min(n.length(), 255));
    }

    private static PieceEntry.Status parseStatus(String s) {
        if (s == null || s.isBlank()) return null;
        try {
            return PieceEntry.Status.valueOf(s.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw bad("error.piece.status_invalid");
        }
    }

    private static String fold(String s) {
        return java.text.Normalizer.normalize(s == null ? "" : s, java.text.Normalizer.Form.NFD)
            .replaceAll("\\p{M}", "").replace('đ', 'd').replace('Đ', 'D').toLowerCase(Locale.ROOT);
    }
}
