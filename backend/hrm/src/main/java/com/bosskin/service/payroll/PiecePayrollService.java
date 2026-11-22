package com.bosskin.service.payroll;
import com.bosskin.entity.employee.Employee;
import com.bosskin.entity.payroll.PieceEntry;
import com.bosskin.entity.payroll.PiecePrice;
import com.bosskin.entity.payroll.PieceProduct;
import com.bosskin.entity.payroll.SalaryGrade;


import com.bosskin.core.PayrollPeriod;
import com.bosskin.core.PieceCalc;
import com.bosskin.entity.*;
import com.bosskin.repository.payroll.PieceEntryRepository;
import com.bosskin.repository.payroll.PiecePriceRepository;
import com.bosskin.repository.payroll.PieceProductRepository;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;
import com.bosskin.service.calendar.WorkCalendarService;

/**
 * Nối lương theo sản phẩm vào công thức lương (V68): mỗi lần tính phiếu sinh biến {@code PIECE_*} từ sản lượng ĐÃ DUYỆT của nhân viên
 * trong kỳ, đơn giá theo ngày làm, nhân hệ số của bậc lương hiệu lực ở cuối kỳ. Mọi biến luôn có mặt (= 0 khi không có sản lượng)
 * để công thức đã lưu không lỗi. Hệ thống không tự cộng tiền vào lương — công ty tự đặt trong công thức.
 */
@Service
@RequiredArgsConstructor
public class PiecePayrollService {

    public record Result(Map<String, BigDecimal> vars, String snapshot) {}

    private final PieceProductRepository products;
    private final PiecePriceRepository prices;
    private final PieceEntryRepository entries;
    private final ObjectMapper mapper;

    @Transactional(readOnly = true)
    public Result variables(Employee employee, SalaryGrade grade, PayrollPeriod period,
                            WorkCalendarService.CalendarView calendar, Long departmentId) {
        Long companyId = employee.getCompany().getId();
        List<PieceProduct> all = products.findByCompanyIdOrderByNameAsc(companyId);
        List<String> codes = all.stream().map(PieceProduct::getCode).toList();
        BigDecimal coef = grade != null && grade.getPayType() == SalaryGrade.PayType.PIECE ? grade.getPieceCoefficient() : BigDecimal.ONE;
        List<PieceEntry> rows = com.bosskin.core.HrmCompany.pieceActive(employee.getCompany())
            ? entries.findByEmployeeIdAndStatusAndWorkDateBetweenOrderByWorkDateAsc(employee.getId(), PieceEntry.Status.APPROVED, period.from(), period.to())
            : List.of();
        if (rows.isEmpty()) {
            return new Result(PieceCalc.compute(List.of(), Map.of(), codes, coef, null).vars(), null);
        }
        Map<Long, PieceProduct> byId = all.stream().collect(Collectors.toMap(PieceProduct::getId, p -> p));
        Map<String, List<PieceCalc.PricePoint>> pts = new HashMap<>();
        for (PiecePrice p : prices.findByProductIdInOrderByEffectiveFromAsc(byId.keySet())) {
            PieceProduct pr = byId.get(p.getProductId());
            if (pr != null) pts.computeIfAbsent(pr.getCode(), k -> new ArrayList<>()).add(new PieceCalc.PricePoint(p.getEffectiveFrom(), p.getPrice()));
        }
        List<PieceCalc.Line> lines = rows.stream().filter(r -> byId.containsKey(r.getProductId()))
            .map(r -> new PieceCalc.Line(r.getWorkDate(), byId.get(r.getProductId()).getCode(), r.getQuantity())).toList();
        PieceCalc.Result r = PieceCalc.compute(lines, pts, codes, coef, d ->
            calendar.isHolidayOff(d) ? PieceCalc.DayKind.HOLIDAY
                : calendar.isOff(departmentId, d) ? PieceCalc.DayKind.OFFDAY : PieceCalc.DayKind.NORMAL);
        if (!r.missingPrices().isEmpty()) {
            String[] first = r.missingPrices().get(0).split("@");
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "error.piece.price_missing|" + employee.getEmployeeCode() + "|" + first[0] + "|" + first[1]);
        }
        Map<String, Object> snap = new LinkedHashMap<>();
        snap.put("from", period.from().toString());
        snap.put("to", period.to().toString());
        snap.put("coef", r.vars().get(PieceCalc.COEF));
        snap.put("entries", lines.size());
        snap.put("total", r.vars().get(PieceCalc.PAY));
        snap.put("offday", r.vars().get(PieceCalc.PAY_OFFDAY));
        snap.put("holiday", r.vars().get(PieceCalc.PAY_HOLIDAY));
        snap.put("products", r.products().stream().map(p -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("code", p.code());
            m.put("quantity", p.quantity());
            m.put("amount", p.amount());
            return m;
        }).toList());
        try {
            return new Result(r.vars(), mapper.writeValueAsString(snap));
        } catch (JacksonException e) {
            throw new IllegalStateException(e);
        }
    }
}
