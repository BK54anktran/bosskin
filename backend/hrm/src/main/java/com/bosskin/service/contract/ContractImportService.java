package com.bosskin.service.contract;

import static com.bosskin.service.contract.ContractService.*;

import com.bosskin.audit.AuditService;
import com.bosskin.core.PayrollPeriod;
import com.bosskin.dto.ContractDTO;
import com.bosskin.dto.DepartmentDTO;
import com.bosskin.entity.*;
import com.bosskin.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** Nhập hợp đồng / phụ cấp hợp đồng từ Excel (xem trước + nhập thật). */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ContractImportService {

    private final LaborContractRepository repository;
    private final EmployeeRepository employeeRepository;
    private final AuditService audit;
    private final ContractService contracts;

    @Transactional(readOnly = true)
    public List<ContractDTO.AllowanceExportRow> allowanceRows(List<ContractDTO.Response> contracts) {
        List<ContractDTO.AllowanceExportRow> out = new ArrayList<>();
        for (ContractDTO.Response c : contracts) {
            for (ContractDTO.Allowance a : c.getAllowances()) out.add(new ContractDTO.AllowanceExportRow(c.getContractNo(), a));
        }
        return out;
    }

    /** {@code allowanceRows} null = file không có sheet phụ cấp → giữ nguyên phụ cấp. */
    @Transactional(readOnly = true)
    public List<ContractDTO.ImportDiff> previewImport(Long companyId, Long userId, List<ContractDTO.ImportRow> rows,
                                                      List<ContractDTO.AllowanceImportRow> allowanceRows) {
        Parsed parsed = parse(companyId, userId, rows, allowanceRows);
        List<ContractDTO.ImportDiff> out = new ArrayList<>();
        for (ParsedRow p : parsed.rows()) {
            Optional<LaborContract> existing = repository.findByCompanyIdAndContractNoAndDeletedFalse(companyId, p.contractNo());
            validateParsed(p, existing.orElse(null));
            List<ContractDTO.Allowance> newAllowances = parsed.allowances().get(p.contractNo());
            String name = p.employee().getEmployeeCode() + " — " + p.employee().getFullName();
            if (existing.isEmpty()) {
                List<DepartmentDTO.FieldChange> changes = new ArrayList<>();
                addChange(changes, "contractType", "", p.type().name());
                addChange(changes, "status", "", p.status().name());
                addChange(changes, "startDate", "", str(p.startDate()));
                addChange(changes, "endDate", "", str(p.endDate()));
                addChange(changes, "baseSalary", "", money(p.baseSalary()));
                if (newAllowances != null) addChange(changes, "allowances", "", allowanceText(newAllowances));
                out.add(ContractDTO.ImportDiff.builder().action("CREATE").code(p.contractNo()).name(name)
                    .changes(changes).warnings(List.of()).build());
                continue;
            }
            LaborContract c = existing.get();
            List<DepartmentDTO.FieldChange> changes = new ArrayList<>();
            addChange(changes, "employeeCode", c.getEmployee().getEmployeeCode(), p.employee().getEmployeeCode());
            addChange(changes, "contractType", c.getContractType().name(), p.type().name());
            addChange(changes, "status", c.getStatus().name(), p.status().name());
            addChange(changes, "signDate", str(c.getSignDate()), str(p.signDate()));
            addChange(changes, "startDate", str(c.getStartDate()), str(p.startDate()));
            addChange(changes, "endDate", str(c.getEndDate()), str(p.endDate()));
            addChange(changes, "baseSalary", money(c.getBaseSalary()), money(p.baseSalary()));
            addChange(changes, "insuranceSalary", money(c.getInsuranceSalary()), money(p.insuranceSalary()));
            addChange(changes, "positionTitle", nz(c.getPositionTitle()), nz(p.positionTitle()));
            addChange(changes, "note", nz(c.getNote()), nz(p.note()));
            if (newAllowances != null) {
                addChange(changes, "allowances", allowanceText(contracts.toAllowanceDtos(contracts.contractLevel(c.getId()))), allowanceText(newAllowances));
            }
            out.add(ContractDTO.ImportDiff.builder().action(changes.isEmpty() ? "NO_CHANGE" : "UPDATE")
                .code(p.contractNo()).name(name).changes(changes).warnings(List.of()).build());
        }
        return out;
    }

    @Transactional
    public Map<String, Integer> importFromExcel(Long companyId, User user, List<ContractDTO.ImportRow> rows,
                                               List<ContractDTO.AllowanceImportRow> allowanceRows) {
        Parsed parsed = parse(companyId, user.getId(), rows, allowanceRows);
        int created = 0, updated = 0;
        for (ParsedRow p : parsed.rows()) {
            Optional<LaborContract> existing = repository.findByCompanyIdAndContractNoAndDeletedFalse(companyId, p.contractNo());
            validateParsed(p, existing.orElse(null));
            List<ContractDTO.Allowance> newAllowances = parsed.allowances().get(p.contractNo());
            LaborContract c;
            boolean changed;
            if (existing.isEmpty()) {
                c = LaborContract.builder().companyId(companyId).employee(p.employee()).createdBy(user.getId())
                    .contractNo(p.contractNo()).status(p.status()).build();
                changed = true;
            } else {
                c = existing.get();
                changed = !c.getEmployee().getId().equals(p.employee().getId()) || c.getStatus() != p.status()
                    || c.getContractType() != p.type() || !Objects.equals(c.getSignDate(), p.signDate())
                    || !c.getStartDate().equals(p.startDate()) || !Objects.equals(c.getEndDate(), p.endDate())
                    || !sameMoney(c.getBaseSalary(), p.baseSalary()) || !sameMoney(c.getInsuranceSalary(), p.insuranceSalary())
                    || !nz(c.getPositionTitle()).equals(nz(p.positionTitle())) || !nz(c.getNote()).equals(nz(p.note()));
                c.setEmployee(p.employee());
                c.setStatus(p.status());
            }
            c.setContractType(p.type());
            c.setSignDate(p.signDate());
            c.setStartDate(p.startDate());
            c.setEndDate(p.endDate());
            c.setBaseSalary(p.baseSalary());
            c.setInsuranceSalary(p.insuranceSalary());
            c.setPositionTitle(p.positionTitle());
            c.setNote(p.note());
            try {
                contracts.validate(c);
            } catch (ResponseStatusException ex) {
                throw new ResponseStatusException(ex.getStatusCode(), "error.contract.import_row|" + p.contractNo() + "|" + ex.getReason());
            }
            c = repository.saveAndFlush(c);
            if (newAllowances != null) {
                String before = allowanceText(contracts.toAllowanceDtos(contracts.contractLevel(c.getId())));
                if (!before.equals(allowanceText(newAllowances))) {
                    contracts.replaceContractAllowances(c, newAllowances);
                    changed = true;
                }
            }
            if (existing.isEmpty()) created++; else if (changed) updated++;
            contracts.syncEmployeeSalary(c.getEmployee());
        }
        Map<String, Integer> result = Map.of("created", created, "updated", updated);
        audit.log("CONTRACT_IMPORT").entity("CONTRACT", null).summary("+" + created + " ~" + updated).detail(result).save();
        return result;
    }

    /** Kết quả một dòng nhập qua Excel chung: {@code error} (mã lỗi) hoặc {@code diff} (null = tạo mới, "" = không đổi, còn lại = mô tả thay đổi). */
    public record RowOutcome(String error, String diff) {
        public static RowOutcome error(String e) { return new RowOutcome(e, null); }
        public static RowOutcome ok(String diff) { return new RowOutcome(null, diff); }
    }

    /**
     * Xử lý MỘT dòng hợp đồng cho Excel chung, báo lỗi theo dòng. Gọi các hàm cùng lớp (không qua proxy) nên lỗi được bắt ở đây
     * không đánh dấu giao dịch của lượt nhập là rollback-only. {@code dryRun} chỉ kiểm tra + tính khác biệt.
     */
    public RowOutcome processRow(Long companyId, User user, ContractDTO.ImportRow row, boolean dryRun) {
        try {
            List<ContractDTO.ImportDiff> diffs = previewImport(companyId, user.getId(), List.of(row), null);
            if (diffs.isEmpty()) return RowOutcome.error("error.contract.import_employee_required|");
            ContractDTO.ImportDiff d = diffs.get(0);
            if (!dryRun && !"NO_CHANGE".equals(d.getAction())) importFromExcel(companyId, user, List.of(row), null);
            if ("CREATE".equals(d.getAction())) return RowOutcome.ok(null);
            if ("NO_CHANGE".equals(d.getAction())) return RowOutcome.ok("");
            return RowOutcome.ok(d.getChanges().stream().map(c -> "excel.col.contract." + changeKey(c.getField()) + ":" + nz(c.getOldValue()) + "→" + nz(c.getNewValue()))
                .collect(java.util.stream.Collectors.joining(",")));
        } catch (ResponseStatusException e) {
            return RowOutcome.error(e.getReason());
        }
    }

    private static String changeKey(String field) {
        return switch (field) {
            case "contractType" -> "type";
            case "allowances" -> "no";
            default -> field;
        };
    }

    /**
     * Phụ cấp gốc của một hợp đồng cho Excel chung, theo kiểu GỘP: mỗi dòng thêm / sửa đúng phụ cấp có mã đó (ô trống = giữ giá trị cũ của phụ cấp đó),
     * {@code removes} bỏ các mã đó; phụ cấp không nhắc tới giữ nguyên. Nhập lại nguyên file xuất vẫn "không đổi". Mô tả khác biệt kèm số tiền cũ → mới.
     */
    public RowOutcome processAllowances(Long companyId, User user, String contractNo, List<ContractDTO.AllowanceImportRow> upserts,
                                        java.util.Set<String> removes, boolean dryRun) {
        try {
            LaborContract c = repository.findByCompanyIdAndContractNoAndDeletedFalse(companyId, contractNo)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.contract.import_allowance_unknown|" + contractNo));
            contracts.requireScope(user.getId(), c.getEmployee());
            List<ContractDTO.Allowance> currentList = contracts.toAllowanceDtos(contracts.contractLevel(c.getId()));
            Map<String, ContractDTO.Allowance> merged = new LinkedHashMap<>();
            for (ContractDTO.Allowance a : currentList) merged.put(a.getCode().toUpperCase(Locale.ROOT), a);
            for (ContractDTO.AllowanceImportRow r : upserts) {
                String code = nz(r.getCode()).trim().toUpperCase(Locale.ROOT);
                ContractDTO.Allowance old = merged.get(code);
                BigDecimal amount = parseMoney(r.getAmount(), contractNo);
                if (amount == null && old == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.contract.import_money|" + contractNo + "|");
                merged.put(code, ContractDTO.Allowance.builder().code(code)
                    .name(trimToNull(r.getName()) != null ? r.getName().trim() : old != null ? old.getName() : "")
                    .amount(amount != null ? amount : old.getAmount())
                    .insurable(trimToNull(r.getInsurable()) != null ? parseBool(r.getInsurable(), false) : old != null && old.isInsurable())
                    .taxable(trimToNull(r.getTaxable()) != null ? parseBool(r.getTaxable(), true) : old == null || old.isTaxable()).build());
            }
            for (String code : removes) merged.remove(code.toUpperCase(Locale.ROOT));
            List<ContractDTO.Allowance> result = new ArrayList<>(merged.values());
            contracts.validateAllowances(result);
            String before = allowanceText(currentList);
            String after = allowanceText(result);
            if (before.equals(after)) return RowOutcome.ok("");
            if (!dryRun) {
                contracts.replaceContractAllowances(c, result);
                contracts.syncEmployeeSalary(c.getEmployee());
                audit.log("CONTRACT_ALLOWANCE_IMPORT").entity("CONTRACT", c.getId()).summary(contractNo)
                    .detail(AuditService.map("before", before, "after", after)).save();
            }
            return RowOutcome.ok("excel.col.allowance.amount");
        } catch (ResponseStatusException e) {
            return RowOutcome.error(e.getReason());
        }
    }

    /** Kiểm hợp đồng sắp nhập TRƯỚC khi gán lên entity đang được quản lý (nếu không, lỗi chồng ngày / thời hạn vẫn bị flush xuống DB khi dòng báo lỗi nhưng lượt nhập vẫn commit). */
    private void validateParsed(ParsedRow p, LaborContract existing) {
        LaborContract probe = LaborContract.builder().id(existing == null ? null : existing.getId()).employee(p.employee())
            .contractType(p.type()).status(p.status()).signDate(p.signDate()).startDate(p.startDate()).endDate(p.endDate())
            .baseSalary(p.baseSalary()).insuranceSalary(p.insuranceSalary())
            .terminationDate(existing == null ? null : existing.getTerminationDate()).build();
        try {
            contracts.validate(probe);
        } catch (ResponseStatusException ex) {
            throw new ResponseStatusException(ex.getStatusCode(), "error.contract.import_row|" + p.contractNo() + "|" + ex.getReason());
        }
    }

    private record ParsedRow(String contractNo, Employee employee, LaborContract.Type type, LaborContract.Status status,
                             LocalDate signDate, LocalDate startDate, LocalDate endDate, BigDecimal baseSalary,
                             BigDecimal insuranceSalary, String positionTitle, String note) {}

    private static final List<DateTimeFormatter> DATE_FORMATS = List.of(
        DateTimeFormatter.ISO_LOCAL_DATE, DateTimeFormatter.ofPattern("d/M/yyyy"), DateTimeFormatter.ofPattern("d-M-yyyy"));

    private record Parsed(List<ParsedRow> rows, Map<String, List<ContractDTO.Allowance>> allowances) {}

    private Parsed parse(Long companyId, Long userId, List<ContractDTO.ImportRow> rows,
                         List<ContractDTO.AllowanceImportRow> allowanceRows) {
        List<ParsedRow> out = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        Map<String, Employee> employees = new HashMap<>();
        for (ContractDTO.ImportRow r : rows) {
            String no = trimToNull(r.getContractNo());
            if (no == null) continue;
            if (!seen.add(no)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.contract.import_duplicate|" + no);
            String code = trimToNull(r.getEmployeeCode());
            if (code == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.contract.import_employee_required|" + no);
            Employee e = employees.computeIfAbsent(code, k -> employeeRepository.findByEmployeeCodeAndCompanyId(k, companyId)
                .filter(x -> !x.isDeleted())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.contract.import_employee_not_found|" + k)));
            contracts.requireScope(userId, e);
            LaborContract.Type type = parseType(r.getContractType(), no);
            LaborContract.Status status = parseStatus(r.getStatus(), LaborContract.Status.DRAFT);
            Optional<LaborContract> existing = repository.findByCompanyIdAndContractNoAndDeletedFalse(companyId, no);
            LaborContract.Status from = existing.map(LaborContract::getStatus).orElse(null);
            boolean statusOk = from == null ? status != LaborContract.Status.TERMINATED
                : status == from || (from == LaborContract.Status.DRAFT && status == LaborContract.Status.ACTIVE);
            if (!statusOk) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.contract.import_status|" + no);
            if (existing.isPresent() && from != LaborContract.Status.DRAFT
                    && !existing.get().getEmployee().getId().equals(e.getId())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.contract.import_row|" + no + "|error.contract.employee_locked");
            }
            LocalDate start = parseDate(r.getStartDate(), no);
            if (start == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.contract.import_start_required|" + no);
            BigDecimal base = parseMoney(r.getBaseSalary(), no);
            if (base == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.contract.import_salary_required|" + no);
            out.add(new ParsedRow(no, e, type, status, parseDate(r.getSignDate(), no), start, parseDate(r.getEndDate(), no),
                base, parseMoney(r.getInsuranceSalary(), no), trimToNull(r.getPositionTitle()), trimToNull(r.getNote())));
        }
        Map<String, List<ContractDTO.Allowance>> allowances = new LinkedHashMap<>();
        if (allowanceRows != null) {
            for (ParsedRow p : out) allowances.put(p.contractNo(), new ArrayList<>());
            for (ContractDTO.AllowanceImportRow r : allowanceRows) {
                String no = trimToNull(r.getContractNo());
                if (no == null) continue;
                if (!allowances.containsKey(no)) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.contract.import_allowance_unknown|" + no);
                }
                BigDecimal amount = parseMoney(r.getAmount(), no);
                allowances.get(no).add(ContractDTO.Allowance.builder()
                    .code(nz(r.getCode()).trim().toUpperCase(Locale.ROOT)).name(nz(r.getName()).trim())
                    .amount(amount != null ? amount : BigDecimal.ZERO)
                    .insurable(parseBool(r.getInsurable(), false)).taxable(parseBool(r.getTaxable(), true)).build());
            }
            allowances.forEach((no, list) -> {
                try {
                    contracts.validateAllowances(list);
                } catch (ResponseStatusException ex) {
                    throw new ResponseStatusException(ex.getStatusCode(), "error.contract.import_row|" + no + "|" + ex.getReason());
                }
            });
        }
        return new Parsed(out, allowances);
    }

    private static LocalDate parseDate(String raw, String contractNo) {
        String v = trimToNull(raw);
        if (v == null) return null;
        if (v.matches("\\d{5}(\\.0+)?")) return LocalDate.of(1899, 12, 30).plusDays(Long.parseLong(v.replaceAll("\\..*", "")));
        for (DateTimeFormatter f : DATE_FORMATS) {
            try { return LocalDate.parse(v, f); } catch (DateTimeParseException ignored) { }
        }
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.contract.import_date|" + contractNo + "|" + v);
    }

    private static BigDecimal parseMoney(String raw, String contractNo) {
        String v = trimToNull(raw);
        if (v == null) return null;
        try {
            return new BigDecimal(v);
        } catch (NumberFormatException ex) {
            String digits = v.replaceAll("[^0-9]", "");
            if (digits.isEmpty()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.contract.import_money|" + contractNo + "|" + v);
            }
            return new BigDecimal(digits);
        }
    }

    private static boolean parseBool(String raw, boolean fallback) {
        String v = trimToNull(raw);
        if (v == null) return fallback;
        v = v.toLowerCase(Locale.ROOT);
        return v.equals("1") || v.equals("x") || v.equals("true") || v.equals("yes") || v.equals("có") || v.equals("co");
    }

    private static boolean sameMoney(BigDecimal a, BigDecimal b) {
        return a == null ? b == null : b != null && a.compareTo(b) == 0;
    }

    private static String money(BigDecimal v) {
        return v == null ? "" : v.stripTrailingZeros().toPlainString();
    }

    private static String str(LocalDate d) {
        return d == null ? "" : d.toString();
    }

    private static String allowanceText(List<ContractDTO.Allowance> list) {
        return list.stream()
            .map(a -> a.getCode().trim().toUpperCase(Locale.ROOT) + "=" + money(a.getAmount())
                + (a.isInsurable() ? " +INS" : "") + (a.isTaxable() ? "" : " -TAX"))
            .sorted().collect(Collectors.joining("; "));
    }

    private static void addChange(List<DepartmentDTO.FieldChange> list, String field, String oldV, String newV) {
        if (Objects.equals(oldV, newV)) return;
        list.add(DepartmentDTO.FieldChange.builder().field(field).oldValue(oldV).newValue(newV).build());
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }
}
