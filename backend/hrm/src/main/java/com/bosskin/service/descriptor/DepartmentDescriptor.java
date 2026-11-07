package com.bosskin.service.descriptor;

import com.bosskin.dto.DepartmentDTO;
import com.bosskin.repository.DepartmentRepository;
import com.bosskin.service.DepartmentService;
import com.bosskin.util.ExcelColumn;
import com.bosskin.util.ExcelEntityDescriptor;
import com.bosskin.util.FilterDefinition;
import com.bosskin.util.ImportCommand;
import com.bosskin.util.SheetImportResult;
import lombok.RequiredArgsConstructor;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Component
@Order(10) // bước E: thứ tự nhập theo phụ thuộc (phòng ban → … → nhân viên → số dư phép / phân ca)
@RequiredArgsConstructor
public class DepartmentDescriptor implements ExcelEntityDescriptor<DepartmentDTO.ImportRow> {

    private final DepartmentService    departmentService;
    private final DepartmentRepository deptRepo;

    @Override public String sheetKey() { return "excel.sheet.department.list"; }
    @Override public String type()     { return "department"; }

    @Override
    public List<ExcelColumn<DepartmentDTO.ImportRow>> columns() {
        return List.of(
            ExcelColumn.ofI18n("excel.col.department.code",        r -> r.getCode(),                (r, v) -> r.setCode(v)),
            ExcelColumn.ofI18n("excel.col.department.name",        r -> r.getName(),                (r, v) -> r.setName(v)),
            ExcelColumn.ofI18n("excel.col.department.parentCode",  r -> r.getParentCode(),          (r, v) -> r.setParentCode(v)),
            ExcelColumn.ofI18n("excel.col.department.description", r -> r.getDescription(),         (r, v) -> r.setDescription(v)),
            ExcelColumn.ofI18n("excel.col.department.latitude",    r -> r.getCheckInLatitude(),     (r, v) -> r.setCheckInLatitude(v)),
            ExcelColumn.ofI18n("excel.col.department.longitude",   r -> r.getCheckInLongitude(),    (r, v) -> r.setCheckInLongitude(v)),
            ExcelColumn.ofI18n("excel.col.department.radius",      r -> r.getCheckInRadiusMeters(), (r, v) -> r.setCheckInRadiusMeters(v)),
            ExcelColumn.ofI18n("excel.col.department.checkInTolerance",  r -> r.getCheckInToleranceMinutes(),  (r, v) -> r.setCheckInToleranceMinutes(v)),
            ExcelColumn.ofI18n("excel.col.department.checkOutTolerance", r -> r.getCheckOutToleranceMinutes(), (r, v) -> r.setCheckOutToleranceMinutes(v)),
            ExcelColumn.ofI18n("excel.col.department.roundingCheckIn",   r -> r.getRoundingCheckInMinutes(),   (r, v) -> r.setRoundingCheckInMinutes(v)),
            ExcelColumn.ofI18n("excel.col.department.roundingCheckOut",  r -> r.getRoundingCheckOutMinutes(),  (r, v) -> r.setRoundingCheckOutMinutes(v)),
            ExcelColumn.ofI18n("excel.col.department.roundingWork",      r -> r.getRoundingWorkMinutes(),      (r, v) -> r.setRoundingWorkMinutes(v)),
            ExcelColumn.readOnlyI18n("excel.col.department.employeeCount", r -> null)
        );
    }

    @Override
    public DepartmentDTO.ImportRow newRow() { return new DepartmentDTO.ImportRow(); }

    @Override
    public List<PickItem> searchForPick(Long companyId, Long userId, String q) {
        String lq = q == null ? "" : q.trim().toLowerCase();
        return deptRepo.findByCompanyIdOrderByLevelAscNameAsc(companyId).stream()
            .filter(d -> d.getCode() != null && !d.getCode().isBlank())
            .filter(d -> lq.isEmpty()
                || d.getName().toLowerCase().contains(lq)
                || d.getCode().toLowerCase().contains(lq))
            .limit(20)
            .map(d -> new PickItem(d.getCode(), d.getName() + " (" + d.getCode() + ")"))
            .collect(Collectors.toList());
    }

    @Override
    public List<FilterDefinition> filterDefinitions(Long companyId) {
        // Chỉ lấy phòng ban cấp gốc (level 0) làm option lọc cha
        List<FilterDefinition.Option> parentOptions = deptRepo
            .findByCompanyIdOrderByLevelAscNameAsc(companyId).stream()
            .filter(d -> d.getParent() == null && d.getCode() != null && !d.getCode().isBlank())
            .map(d -> FilterDefinition.opt(d.getCode(), d.getName() + " (" + d.getCode() + ")"))
            .collect(Collectors.toList());

        return List.of(
            FilterDefinition.text("search", "filter.search"),
            FilterDefinition.select("parentCode", "filter.department.parent", parentOptions)
        );
    }

    @Override
    public List<DepartmentDTO.ImportRow> loadForExport(Long companyId, Long userId,
                                                        Map<String, String> filters) {
        String parentCodeFilter = filters.getOrDefault("parentCode", "").trim().toUpperCase();
        String searchRaw = filters.getOrDefault("search", "").trim();
        Set<String> pickedCodes = searchRaw.isEmpty() ? Set.of()
            : Arrays.stream(searchRaw.split(","))
                .map(s -> s.trim().toUpperCase()).filter(s -> !s.isEmpty())
                .collect(Collectors.toSet());
        return departmentService.getFlat(companyId, userId, "DEPARTMENT_VIEW")
            .stream()
            .filter(flat -> {
                if (!pickedCodes.isEmpty()) {
                    String code = flat.getCode() != null ? flat.getCode().toUpperCase() : "";
                    return pickedCodes.contains(code);
                }
                if (parentCodeFilter.isEmpty()) return true;
                String pc = flat.getParentCode() != null ? flat.getParentCode().toUpperCase() : "";
                String code = flat.getCode() != null ? flat.getCode().toUpperCase() : "";
                return parentCodeFilter.equals(code) || parentCodeFilter.equals(pc);
            })
            .map(flat -> {
                DepartmentDTO.ImportRow r = new DepartmentDTO.ImportRow();
                r.setCode(flat.getCode());
                r.setName(flat.getName());
                r.setParentCode(flat.getParentCode() != null ? flat.getParentCode() : "");
                r.setDescription(flat.getDescription() != null ? flat.getDescription() : "");
                r.setCheckInLatitude(flat.getCheckInLatitude() != null ? String.valueOf(flat.getCheckInLatitude()) : "");
                r.setCheckInLongitude(flat.getCheckInLongitude() != null ? String.valueOf(flat.getCheckInLongitude()) : "");
                r.setCheckInRadiusMeters(flat.getCheckInRadiusMeters() != null ? String.valueOf(flat.getCheckInRadiusMeters()) : "");
                r.setCheckInToleranceMinutes(flat.getCheckInToleranceMinutes() != null ? String.valueOf(flat.getCheckInToleranceMinutes()) : "");
                r.setCheckOutToleranceMinutes(flat.getCheckOutToleranceMinutes() != null ? String.valueOf(flat.getCheckOutToleranceMinutes()) : "");
                r.setRoundingCheckInMinutes(flat.getRoundingCheckInMinutes() != null ? String.valueOf(flat.getRoundingCheckInMinutes()) : "");
                r.setRoundingCheckOutMinutes(flat.getRoundingCheckOutMinutes() != null ? String.valueOf(flat.getRoundingCheckOutMinutes()) : "");
                r.setRoundingWorkMinutes(flat.getRoundingWorkMinutes() != null ? String.valueOf(flat.getRoundingWorkMinutes()) : "");
                return r;
            }).collect(Collectors.toList());
    }

    @Override
    public String getIdentifier(DepartmentDTO.ImportRow row) {
        return row.getCode() != null ? row.getCode() : "";
    }

    @Override
    public List<SheetImportResult.RowResult> importRows(
            Long companyId, Long userId,
            List<RowWithCommand<DepartmentDTO.ImportRow>> rows,
            boolean dryRun) {

        List<SheetImportResult.RowResult> results = new ArrayList<>();
        List<DepartmentDTO.ImportRow> toImport = new ArrayList<>();
        Map<Integer, Integer> indexToRowNum = new java.util.LinkedHashMap<>();

        for (RowWithCommand<DepartmentDTO.ImportRow> rw : rows) {
            if (rw.command() == null) {
                results.add(SheetImportResult.RowResult.skip(rw.rowNum()));
                continue;
            }
            if (rw.command() == ImportCommand.DELETE) {
                rw.data().setDelete("x");
            }
            indexToRowNum.put(toImport.size(), rw.rowNum());
            toImport.add(rw.data());
        }

        if (toImport.isEmpty()) return results;

        if (dryRun) {
            List<DepartmentDTO.ImportDiff> diffs = departmentService.previewImport(companyId, userId, toImport);
            for (int i = 0; i < diffs.size(); i++) {
                DepartmentDTO.ImportDiff diff = diffs.get(i);
                int rowNum = indexToRowNum.getOrDefault(i, i + 2);
                if ("NO_CHANGE".equals(diff.getAction())) {
                    results.add(SheetImportResult.RowResult.skip(rowNum));
                } else {
                    results.add(SheetImportResult.RowResult.ok(rowNum));
                }
            }
        } else {
            try {
                departmentService.importFromExcel(companyId, userId, toImport);
                for (int i = 0; i < toImport.size(); i++) {
                    results.add(SheetImportResult.RowResult.ok(indexToRowNum.getOrDefault(i, i + 2)));
                }
            } catch (Exception e) {
                for (int i = 0; i < toImport.size(); i++) {
                    results.add(SheetImportResult.RowResult.error(
                        indexToRowNum.getOrDefault(i, i + 2), e.getMessage()));
                }
            }
        }

        return results;
    }
}
