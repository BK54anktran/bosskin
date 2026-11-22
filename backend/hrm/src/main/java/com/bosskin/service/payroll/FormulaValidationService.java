package com.bosskin.service.payroll;

import com.bosskin.entity.payroll.FormulaVariable;
import com.bosskin.entity.payroll.SalaryFormula;
import com.bosskin.repository.payroll.FormulaVariableRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import com.bosskin.service.kpi.KpiService;

/**
 * Kiểm tra công thức / biến Global ở MỘT chỗ (trước đây copy ở {@code SalaryFormulaController} × 2 và {@code FormulaVariableController} × 2).
 * Tên được phép dùng = biến hệ thống ({@link FormulaEngine#ALLOWED_VARIABLES}) + biến theo khung giờ công + biến Global + biến riêng của công thức.
 */
@Service
@RequiredArgsConstructor
public class FormulaValidationService {

    private final FormulaEngine formulaEngine;
    private final SalaryGradeBandService gradeBandService;
    private final KpiService kpiService;
    private final PieceVariableService pieceVariableService;
    private final FormulaVariableRepository variableRepo;

    /** Kết quả kiểm tra một công thức lương, chia theo nhóm để màn soạn công thức chỉ ra đúng chỗ. */
    public record Result(List<String> privateVars, List<String> deductionVars, List<String> gross, List<String> net) {
        public boolean valid() {
            return privateVars.isEmpty() && deductionVars.isEmpty() && gross.isEmpty() && net.isEmpty();
        }

        public List<String> all() {
            List<String> all = new ArrayList<>(privateVars);
            all.addAll(deductionVars);
            all.addAll(gross);
            all.addAll(net);
            return all;
        }
    }

    /** Kiểm tra công thức GROSS / NET cùng biến riêng và các nhóm biến (khấu trừ, thu nhập, phụ cấp, hiển thị). */
    @Transactional(readOnly = true)
    public Result validateFormula(Long companyId, String gross, String net, Map<String, String> privateVars,
                                  Map<String, SalaryFormula.DeductionVar> deductionVars,
                                  Map<String, SalaryFormula.DeductionVar> incomeVars,
                                  Map<String, SalaryFormula.DeductionVar> allowanceVars,
                                  Map<String, SalaryFormula.DeductionVar> displayVars) {
        return validateFormula(companyId, gross, net, privateVars, deductionVars, incomeVars, allowanceVars, displayVars, Set.of());
    }

    /** Như trên, cho phép thêm các tên biến sẽ được tạo cùng lượt (xem trước nhập Excel). */
    @Transactional(readOnly = true)
    public Result validateFormula(Long companyId, String gross, String net, Map<String, String> privateVars,
                                  Map<String, SalaryFormula.DeductionVar> deductionVars,
                                  Map<String, SalaryFormula.DeductionVar> incomeVars,
                                  Map<String, SalaryFormula.DeductionVar> allowanceVars,
                                  Map<String, SalaryFormula.DeductionVar> displayVars,
                                  Set<String> extraNames) {
        Set<String> baseForPrivate = new HashSet<>(FormulaEngine.ALLOWED_VARIABLES);
        baseForPrivate.addAll(extraNames);
        baseForPrivate.addAll(globalVars(companyId).keySet());
        baseForPrivate.addAll(gradeBandService.variableNames(companyId));
        baseForPrivate.addAll(kpiService.variableNames(companyId));
        baseForPrivate.addAll(pieceVariableService.names(companyId));

        Set<String> allowed = new HashSet<>(baseForPrivate);
        allowed.addAll(privateVars.keySet());
        allowed.addAll(deductionVars.keySet());
        allowed.addAll(incomeVars.keySet());
        allowed.addAll(allowanceVars.keySet());

        List<String> errPrivate = formulaEngine.validateCustomVars(privateVars, baseForPrivate);
        List<String> errGroups = new ArrayList<>();
        for (Map<String, SalaryFormula.DeductionVar> group : List.of(deductionVars, incomeVars, allowanceVars, displayVars)) {
            for (Map.Entry<String, SalaryFormula.DeductionVar> e : group.entrySet()) {
                if (e.getValue() == null || e.getValue().getExpression() == null) continue;
                for (String err : formulaEngine.validate(e.getValue().getExpression(), allowed)) {
                    errGroups.add("[" + e.getKey() + "] " + err);
                }
            }
        }
        return new Result(errPrivate, errGroups, formulaEngine.validate(gross, allowed), formulaEngine.validate(net, allowed));
    }

    /** Kiểm tra bộ biến Global (tên → biểu thức): có thể tham chiếu lẫn nhau, không vòng, không dùng tên lạ. */
    @Transactional(readOnly = true)
    public List<String> validateGlobalVariables(Long companyId, Map<String, String> allVars) {
        Set<String> allowed = new HashSet<>(FormulaEngine.ALLOWED_VARIABLES);
        allowed.addAll(gradeBandService.variableNames(companyId));
        allowed.addAll(kpiService.variableNames(companyId));
        allowed.addAll(pieceVariableService.names(companyId));
        allowed.addAll(allVars.keySet());
        return formulaEngine.validateCustomVars(allVars, allowed);
    }

    /** Biến Global đang lưu của công ty (tên → biểu thức). */
    @Transactional(readOnly = true)
    public Map<String, String> globalVars(Long companyId) {
        return variableRepo.findByCompanyIdOrderByName(companyId).stream()
            .collect(Collectors.toMap(FormulaVariable::getName, FormulaVariable::getExpression, (a, b) -> a));
    }
}
