package com.bosskin.service.descriptor;

import com.bosskin.dto.company.DepartmentDTO;
import com.bosskin.repository.company.DepartmentRepository;
import com.bosskin.service.company.DepartmentService;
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
            // cột chấm công của phòng ban do HrmDepartmentExtension khai báo (cùng khoá cột, ô lưu ở ImportRow.extras)
            ExcelColumn.ofI18n("excel.col.department.latitude", r -> r.extra("checkInLatitude"), (r, v) -> r.putExtra("checkInLatitude", v)),
            ExcelColumn.ofI18n("excel.col.department.longitude", r -> r.extra("checkInLongitude"), (r, v) -> r.putExtra("checkInLongitude", v)),
            ExcelColumn.ofI18n("excel.col.department.radius", r -> r.extra("checkInRadiusMeters"), (r, v) -> r.putExtra("checkInRadiusMeters", v)),
            ExcelColumn.ofI18n("excel.col.department.checkInTolerance", r -> r.extra("checkInToleranceMinutes"), (r, v) -> r.putExtra("checkInToleranceMinutes", v)),
            ExcelColumn.ofI18n("excel.col.department.checkOutTolerance", r -> r.extra("checkOutToleranceMinutes"), (r, v) -> r.putExtra("checkOutToleranceMinutes", v)),
            ExcelColumn.ofI18n("excel.col.department.roundingCheckIn", r -> r.extra("roundingCheckInMinutes"), (r, v) -> r.putExtra("roundingCheckInMinutes", v)),
            ExcelColumn.ofI18n("excel.col.department.roundingCheckOut", r -> r.extra("roundingCheckOutMinutes"), (r, v) -> r.putExtra("roundingCheckOutMinutes", v)),
            ExcelColumn.ofI18n("excel.col.department.roundingWork", r -> r.extra("roundingWorkMinutes"), (r, v) -> r.putExtra("roundingWorkMinutes", v)),
            ExcelColumn.ofI18n("excel.col.department.allowedIps", r -> r.extra("allowedIps"), (r, v) -> r.putExtra("allowedIps", v)),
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
                r.putExtra("checkInLatitude", flat.getExtras() != null && flat.getExtras().get("checkInLatitude") != null ? String.valueOf(flat.getExtras().get("checkInLatitude")) : "");
                r.putExtra("checkInLongitude", flat.getExtras() != null && flat.getExtras().get("checkInLongitude") != null ? String.valueOf(flat.getExtras().get("checkInLongitude")) : "");
                r.putExtra("checkInRadiusMeters", flat.getExtras() != null && flat.getExtras().get("checkInRadiusMeters") != null ? String.valueOf(flat.getExtras().get("checkInRadiusMeters")) : "");
                r.putExtra("checkInToleranceMinutes", flat.getExtras() != null && flat.getExtras().get("checkInToleranceMinutes") != null ? String.valueOf(flat.getExtras().get("checkInToleranceMinutes")) : "");
                r.putExtra("checkOutToleranceMinutes", flat.getExtras() != null && flat.getExtras().get("checkOutToleranceMinutes") != null ? String.valueOf(flat.getExtras().get("checkOutToleranceMinutes")) : "");
                r.putExtra("roundingCheckInMinutes", flat.getExtras() != null && flat.getExtras().get("roundingCheckInMinutes") != null ? String.valueOf(flat.getExtras().get("roundingCheckInMinutes")) : "");
                r.putExtra("roundingCheckOutMinutes", flat.getExtras() != null && flat.getExtras().get("roundingCheckOutMinutes") != null ? String.valueOf(flat.getExtras().get("roundingCheckOutMinutes")) : "");
                r.putExtra("roundingWorkMinutes", flat.getExtras() != null && flat.getExtras().get("roundingWorkMinutes") != null ? String.valueOf(flat.getExtras().get("roundingWorkMinutes")) : "");
                r.putExtra("allowedIps", flat.getExtras() != null && flat.getExtras().get("allowedIps") != null ? String.valueOf(flat.getExtras().get("allowedIps")).replace("\n", ", ") : "");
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
