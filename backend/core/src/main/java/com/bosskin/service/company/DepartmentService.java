package com.bosskin.service.company;

import com.bosskin.dto.company.DepartmentDTO;
import com.bosskin.entity.company.Company;
import com.bosskin.entity.company.Department;
import com.bosskin.repository.company.CompanyRepository;
import com.bosskin.repository.company.DepartmentRepository;
import com.bosskin.repository.company.PositionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class DepartmentService {

    private final DepartmentRepository departmentRepo;
    private final CompanyRepository    companyRepo;
    private final com.bosskin.core.DepartmentMembers members;
    private final com.bosskin.core.DepartmentExtension extension;
    private final PositionRepository   positionRepo;
    private final List<com.bosskin.core.DepartmentUsage> departmentUsages;
    private final DeptScopeService     deptScopeService;

    @Transactional(readOnly = true)
    public List<DepartmentDTO.Response> getTree(Long companyId, Long userId) {
        Set<Long> scopeIds = deptScopeService.resolvedScopes(userId, "DEPARTMENT_VIEW");

        if (scopeIds.isEmpty()) {
            List<Department> roots = departmentRepo.findByCompanyIdAndParentIsNullOrderByName(companyId);
            Ctx counts = employeeCounts(companyId);
            return roots.stream().map(d -> toResponse(d, counts)).toList();
        }

        List<Department> scoped = departmentRepo.findByCompanyIdOrderByLevelAscNameAsc(companyId)
            .stream().filter(d -> scopeIds.contains(d.getId())).collect(Collectors.toList());

        Map<Long, List<Department>> byParent = new HashMap<>();
        for (Department d : scoped) {
            Long parentId = (d.getParent() == null || !scopeIds.contains(d.getParent().getId()))
                ? null : d.getParent().getId();
            byParent.computeIfAbsent(parentId, k -> new ArrayList<>()).add(d);
        }
        byParent.values().forEach(list -> list.sort(Comparator.comparing(Department::getName)));

        Ctx counts = employeeCounts(companyId);
        return byParent.getOrDefault(null, List.of()).stream()
            .map(d -> toResponseScoped(d, byParent, counts))
            .toList();
    }

    /** Số liệu dùng chung cho một lượt dựng phản hồi: số thành viên theo phòng + trường bổ sung của module. */
    private record Ctx(Map<Long, Long> counts, Map<Long, Map<String, Object>> extras) {}

    /** D10: đếm thành viên theo phòng bằng một câu GROUP BY (module cung cấp số liệu) + trường bổ sung một lượt cho cả công ty. */
    private Ctx employeeCounts(Long companyId) {
        return new Ctx(members.countByDepartment(companyId), extension.extrasOfCompany(companyId));
    }

    private int countOf(Department d, Ctx ctx) {
        if (ctx.counts() != null) return ctx.counts().getOrDefault(d.getId(), 0L).intValue();
        return (int) members.countIn(d.getId());
    }

    private DepartmentDTO.Response toResponseScoped(Department d, Map<Long, List<Department>> byParent, Ctx counts) {
        List<DepartmentDTO.Response> children = byParent.getOrDefault(d.getId(), List.of()).stream()
            .map(child -> toResponseScoped(child, byParent, counts))
            .toList();
        return DepartmentDTO.Response.builder()
            .id(d.getId()).name(d.getName()).code(d.getCode()).description(d.getDescription())
            .parentId(d.getParent() == null ? null : d.getParent().getId())
            .parentName(d.getParent() == null ? null : d.getParent().getName())
            .level(d.getLevel())
            .managerId(d.getManagerId())
            .managerName(d.getManagerId() == null ? null : members.nameOf(d.getManagerId()))
            .employeeCount(countOf(d, counts))
            .children(children)
                .extras(counts.extras().get(d.getId()))
            .build();
    }

    @Transactional(readOnly = true)
    public List<DepartmentDTO.FlatItem> getFlat(Long companyId, Long userId, String permissionCode) {
        Set<Long> scopeIds = deptScopeService.resolvedScopes(userId, permissionCode);

        List<Department> all = departmentRepo.findByCompanyIdOrderByLevelAscNameAsc(companyId);

        // If scoped, keep only depts in scope; treat parents not in scope as virtual roots
        List<Department> source = scopeIds.isEmpty() ? all
            : all.stream().filter(d -> scopeIds.contains(d.getId())).collect(Collectors.toList());

        Map<Long, List<Department>> byParent = new HashMap<>();
        for (Department d : source) {
            Long parentId = d.getParent() == null ? null : d.getParent().getId();
            // If scoped and parent not in scope, treat as root
            if (!scopeIds.isEmpty() && parentId != null && !scopeIds.contains(parentId)) {
                parentId = null;
            }
            byParent.computeIfAbsent(parentId, k -> new ArrayList<>()).add(d);
        }
        byParent.values().forEach(list -> list.sort(Comparator.comparing(Department::getName)));

        List<DepartmentDTO.FlatItem> result = new ArrayList<>();
        walkFlat(byParent, null, null, null, result, employeeCounts(companyId));
        return result;
    }

    private void walkFlat(Map<Long, List<Department>> byParent, Long parentId,
                          String parentName, String parentCode, List<DepartmentDTO.FlatItem> result,
                          Ctx counts) {
        for (Department d : byParent.getOrDefault(parentId, List.of())) {
            result.add(DepartmentDTO.FlatItem.builder()
                .id(d.getId())
                .name(d.getName())
                .code(d.getCode())
                .description(d.getDescription())
                .parentId(parentId)
                .parentName(parentName)
                .parentCode(parentCode)
                .level(d.getLevel())
                .employeeCount(countOf(d, counts))
                .extras(counts.extras().get(d.getId()))
                .build());
            walkFlat(byParent, d.getId(), d.getName(), d.getCode(), result, counts);
        }
    }

    @Transactional(readOnly = true)
    public List<DepartmentDTO.ImportDiff> previewImport(Long companyId, Long userId, List<DepartmentDTO.ImportRow> rows) {
        Set<Long> scopeIds = deptScopeService.resolvedScopes(userId, "DEPARTMENT_VIEW");
        Map<String, Department> existing = departmentRepo.findByCompanyIdOrderByLevelAscNameAsc(companyId)
            .stream().collect(Collectors.toMap(Department::getCode, d -> d));

        List<DepartmentDTO.ImportDiff> result = new ArrayList<>();

        for (DepartmentDTO.ImportRow row : rows) {
            // Scope check: bỏ qua dept ngoài phạm vi
            if (!scopeIds.isEmpty() && row.getCode() != null) {
                Department dept = existing.get(row.getCode().trim().toUpperCase());
                if (dept != null && !scopeIds.contains(dept.getId())) continue;
            }
            if (row.getCode() == null || row.getCode().isBlank()) continue;

            String code       = row.getCode().trim().toUpperCase();
            String parentCode = row.getParentCode() == null ? null : row.getParentCode().trim().toUpperCase();
            String name       = row.getName() == null ? "" : row.getName().trim();
            Department dept   = existing.get(code);

            // ── DELETE ──────────────────────────────────────────────────────
            if (row.isMarkedDelete()) {
                if (dept == null) continue;
                List<String> warnings = buildDeleteWarnings(dept);
                result.add(DepartmentDTO.ImportDiff.builder()
                    .action("DELETE").code(code).name(dept.getName())
                    .description(dept.getDescription())
                    .extras(extension.previewImport(dept.getId(), row.getExtras(), true).display())
                    .changes(List.of()).warnings(warnings).build());
                continue;
            }

            if (name.isBlank()) continue;

            // ── CREATE ──────────────────────────────────────────────────────
            if (dept == null) {
                result.add(DepartmentDTO.ImportDiff.builder()
                    .action("CREATE").code(code).name(name).parentCode(parentCode)
                    .description(row.getDescription() == null ? null : row.getDescription().trim())
                    .extras(extension.previewImport(null, row.getExtras(), false).display())
                    .changes(List.of()).warnings(List.of()).build());
            } else {
                // ── UPDATE / NO_CHANGE ───────────────────────────────────────
                List<DepartmentDTO.FieldChange> changes = new ArrayList<>();
                addChange(changes, com.bosskin.i18n.AppText.msg("import.field.name"),         dept.getName(),        name);
                addChange(changes, com.bosskin.i18n.AppText.msg("import.field.parentDept"),      dept.getParent() == null ? null : dept.getParent().getCode(), parentCode);
                addChange(changes, com.bosskin.i18n.AppText.msg("import.field.description"),       dept.getDescription(), row.getDescription() == null ? null : row.getDescription().trim());
                var extraPreview = extension.previewImport(dept.getId(), row.getExtras(), false);
                changes.addAll(extraPreview.changes());

                result.add(DepartmentDTO.ImportDiff.builder()
                    .action(changes.isEmpty() ? "NO_CHANGE" : "UPDATE")
                    .code(code).name(name).parentCode(parentCode)
                    .extras(extraPreview.display())
                    .changes(changes).warnings(List.of()).build());
            }
        }
        return result;
    }

    private List<String> buildDeleteWarnings(Department dept) {
        List<String> warnings = new ArrayList<>();
        long childCount = departmentRepo.countByParentIdAndCompanyId(dept.getId(), dept.getCompany().getId());
        if (childCount > 0)
            warnings.add("Có " + childCount + " phòng ban con sẽ mất phòng ban cha");
        long posCount = positionRepo.countByDepartmentIdAndDepartmentCompanyId(dept.getId(), dept.getCompany().getId());
        if (posCount > 0)
            warnings.add("Có " + posCount + " chức vụ thuộc phòng ban này sẽ bị xóa");
        int empCount = (int) members.countIn(dept.getId());
        if (empCount > 0)
            warnings.add("Có " + empCount + " nhân viên đang thuộc phòng ban này");
        return warnings;
    }

    private void addChange(List<DepartmentDTO.FieldChange> list, String field, String oldVal, String newVal) {
        String o = oldVal == null ? "" : oldVal.trim();
        String n = newVal == null ? "" : newVal.trim();
        if (!o.equals(n)) {
            list.add(DepartmentDTO.FieldChange.builder().field(field).oldValue(o).newValue(n).build());
        }
    }

    private String str(Object val) {
        return val == null ? "" : val.toString();
    }

    @Transactional
    public void importFromExcel(Long companyId, Long userId, List<DepartmentDTO.ImportRow> rows) {
        Set<Long> scopeIds = deptScopeService.resolvedScopes(userId, "DEPARTMENT_VIEW");
        Company company = companyRepo.findById(companyId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.company.not_found"));

        // Build lookup map code → existing dept
        Map<String, Department> existing = departmentRepo.findByCompanyIdOrderByLevelAscNameAsc(companyId)
            .stream().collect(Collectors.toMap(Department::getCode, d -> d));

        // Lọc rows theo scope nếu user không xem toàn công ty
        if (!scopeIds.isEmpty()) {
            rows = rows.stream().filter(row -> {
                if (row.getCode() == null) return false;
                Department dept = existing.get(row.getCode().trim().toUpperCase());
                return dept == null || scopeIds.contains(dept.getId());
            }).collect(Collectors.toList());
        }

        // Collect all codes từ file để resolve parent sau
        Map<String, Department> saved = new java.util.LinkedHashMap<>(existing);

        // ── Bước 1: xử lý tất cả DELETE bằng bulk SQL ──────────────────────
        Set<String> deletedCodes = new java.util.HashSet<>();
        List<Long> deleteIds = new ArrayList<>();

        for (DepartmentDTO.ImportRow row : rows) {
            if (row.getCode() == null || row.getCode().isBlank()) continue;
            if (!row.isMarkedDelete()) continue;
            String code = row.getCode().trim().toUpperCase();
            Department dept = existing.get(code);
            if (dept == null) continue;
            // D8: không xoá qua import phòng ban còn nhân viên (giống nút xoá trên màn hình)
            long inDept = members.countIn(dept.getId());
            if (inDept > 0)
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "error.import.department_has_employees|" + code + "|" + inDept);
            if (departmentUsages.stream().anyMatch(u -> u.inUse(dept.getId())))
                throw new ResponseStatusException(HttpStatus.CONFLICT, "error.import.department_in_use|" + code);
            deletedCodes.add(code);
            deleteIds.add(dept.getId());
            saved.remove(code);
        }

        if (!deleteIds.isEmpty()) {
            // 1a. Tách phòng con khỏi parent bằng 1 câu UPDATE duy nhất
            departmentRepo.detachChildrenOfParents(deleteIds);
            // 1b. Soft-delete tất cả cùng lúc bằng 1 câu UPDATE duy nhất
            departmentRepo.softDeleteByIds(deleteIds);
            departmentRepo.flush();
        }

        // ── Bước 2: upsert thông tin từng phòng (chưa gắn cha) ─────────────
        // D8: gắn cha ở bước 3 sau khi mọi phòng trong file đã có, nên thứ tự dòng không quan trọng
        Map<String, String> parentOf = new java.util.LinkedHashMap<>();
        for (DepartmentDTO.ImportRow row : rows) {
            if (row.getCode() == null || row.getCode().isBlank()) continue;

            String code = row.getCode().trim().toUpperCase();

            if (row.isMarkedDelete() || deletedCodes.contains(code)) continue;

            if (row.getName() == null || row.getName().isBlank()) continue;

            String parentCode = row.getParentCode() == null ? null : row.getParentCode().trim().toUpperCase();
            parentOf.put(code, parentCode == null || parentCode.isBlank() ? null : parentCode);

            Department dept = saved.containsKey(code) ? saved.get(code) : new Department();
            dept.setCompany(company);
            dept.setCode(code);
            dept.setName(row.getName().trim());
            dept.setDescription(row.getDescription() == null ? null : row.getDescription().trim());
            if (dept.getId() == null) dept.setLevel(0);
            Department persisted = departmentRepo.save(dept);
            extension.applyImport(persisted.getId(), row.getExtras());
            saved.put(code, persisted);
        }

        // ── Bước 3: gắn phòng cha, chặn vòng lặp, tính lại cấp ─────────────
        for (var entry : parentOf.entrySet()) {
            String code = entry.getKey();
            String parentCode = entry.getValue();
            Department dept = saved.get(code);
            Department parent = null;
            if (parentCode != null) {
                parent = saved.get(parentCode);
                if (parent == null)
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "error.import.parent_department_missing|" + parentCode + "|" + code);
                if (parent.getId().equals(dept.getId()))
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.import.department_cycle|" + code);
            }
            dept.setParent(parent);
        }
        for (var entry : parentOf.entrySet()) {
            Department dept = saved.get(entry.getKey());
            if (dept.getParent() != null && isSelfOrDescendant(dept.getId(), dept.getParent()))
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.import.department_cycle|" + entry.getKey());
        }
        departmentRepo.flush();
        recomputeLevels(companyId);
    }

    /** D8: candidate là chính phòng deptId hoặc nằm dưới nó (đi ngược lên theo cha). */
    private static boolean isSelfOrDescendant(Long deptId, Department candidate) {
        Set<Long> seen = new HashSet<>();
        for (Department d = candidate; d != null; d = d.getParent()) {
            if (d.getId() != null && d.getId().equals(deptId)) return true;
            if (d.getId() != null && !seen.add(d.getId())) return true; // đã có vòng sẵn
        }
        return false;
    }

    /** D8: cấp (level) = độ sâu trong cây; tính lại cho cả công ty sau khi đổi cha. */
    private void recomputeLevels(Long companyId) {
        List<Department> all = departmentRepo.findByCompanyIdOrderByLevelAscNameAsc(companyId);
        Map<Long, List<Department>> byParent = new HashMap<>();
        Set<Long> ids = all.stream().map(Department::getId).collect(Collectors.toSet());
        Deque<Department> queue = new ArrayDeque<>();
        for (Department d : all) {
            Long pid = d.getParent() == null ? null : d.getParent().getId();
            if (pid == null || !ids.contains(pid)) {
                d.setLevel(0);
                queue.add(d);
            } else {
                byParent.computeIfAbsent(pid, k -> new ArrayList<>()).add(d);
            }
        }
        while (!queue.isEmpty()) {
            Department d = queue.poll();
            for (Department c : byParent.getOrDefault(d.getId(), List.of())) {
                c.setLevel(d.getLevel() + 1);
                queue.add(c);
            }
        }
    }

    /**
     * Phòng ban mặc định "Chưa phân phòng ban" của công ty (tạo ở lần cần đầu tiên). Dùng khi tạo nhân viên không chọn phòng ban
     * (form, Excel) — cột phòng ban của nhân viên vẫn bắt buộc ở CSDL nên không để trống.
     */
    @Transactional
    public Department getOrCreateUnassigned(Long companyId) {
        var existing = departmentRepo.findFirstByCompanyIdAndUnassignedTrue(companyId);
        if (existing.isPresent()) return existing.get();
        Company company = companyRepo.findById(companyId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.company.not_found"));
        String code = "UNASSIGNED";
        for (int i = 2; departmentRepo.existsByCodeAndCompanyId(code, companyId); i++) code = "UNASSIGNED" + i;
        return departmentRepo.save(Department.builder()
            .company(company)
            .name(com.bosskin.i18n.AppText.msg("default.department.unassigned"))
            .code(code)
            .level(0)
            .unassigned(true)
            .build());
    }

    @Transactional
    public DepartmentDTO.Response create(Long companyId, DepartmentDTO.CreateRequest req) {
        if (departmentRepo.existsByCodeAndCompanyId(req.getCode(), companyId))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "error.department.code_duplicate");

        Company company = companyRepo.findById(companyId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.company.not_found"));

        Department parent = null;
        int level = 0;
        if (req.getParentId() != null) {
            parent = departmentRepo.findByIdAndCompanyId(req.getParentId(), companyId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.department.parent_not_found"));
            level = parent.getLevel() + 1;
        }

        Long manager = null;
        if (req.getManagerId() != null) {
            if (!members.existsPerson(req.getManagerId(), companyId))
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "error.employee.not_found");
            manager = req.getManagerId();
        }

        extension.validateRequest(req.getExtras(), true); // kiểm trước khi ghi để yêu cầu sai không tiêu mất số thứ tự id
        Department dept = Department.builder()
            .company(company)
            .name(req.getName())
            .code(req.getCode().toUpperCase())
            .description(req.getDescription())
            .parent(parent)
            .managerId(manager)
            .level(level)
            .build();

        Department created = departmentRepo.save(dept);
        extension.applyRequest(created.getId(), req.getExtras(), true);
        return toResponse(created);
    }

    @Transactional
    public DepartmentDTO.Response update(Long companyId, Long id, DepartmentDTO.CreateRequest req) {
        Department dept = departmentRepo.findByIdAndCompanyId(id, companyId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.department.not_found"));

        if (departmentRepo.existsByCodeAndCompanyIdAndIdNot(req.getCode(), companyId, id))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "error.department.code_duplicate");

        Department parent = null;
        int level = 0;
        if (req.getParentId() != null) {
            if (req.getParentId().equals(id))
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.department.self_parent");
            parent = departmentRepo.findByIdAndCompanyId(req.getParentId(), companyId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.department.parent_not_found"));
            // D8: không chọn phòng con / cháu của chính nó làm phòng cha
            if (isSelfOrDescendant(id, parent))
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.department.parent_cycle");
            level = parent.getLevel() + 1;
        }

        Long manager = null;
        if (req.getManagerId() != null) {
            if (!members.existsPerson(req.getManagerId(), companyId))
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "error.employee.not_found");
            manager = req.getManagerId();
        }

        dept.setName(req.getName());
        dept.setCode(req.getCode().toUpperCase());
        dept.setDescription(req.getDescription());
        dept.setParent(parent);
        dept.setManagerId(manager);
        dept.setLevel(level);

        Department savedDept = departmentRepo.save(dept);
        extension.applyRequest(savedDept.getId(), req.getExtras(), false);
        recomputeLevels(companyId); // D8: phòng con / cháu đổi cấp theo
        return toResponse(savedDept);
    }

    @Transactional
    public void delete(Long companyId, Long id) {
        Department dept = departmentRepo.findByIdAndCompanyId(id, companyId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.department.not_found"));

        if (departmentRepo.countByParentIdAndCompanyId(id, companyId) > 0)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "error.department.has_children");

        if (positionRepo.countByDepartmentIdAndDepartmentCompanyId(id, companyId) > 0)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "error.department.has_positions");

        if (members.countIn(id) > 0)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "error.department.has_employees");

        if (departmentUsages.stream().anyMatch(u -> u.inUse(id)))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "error.department.in_use");

        departmentRepo.delete(dept);
    }

    private DepartmentDTO.Response toResponse(Department d) {
        return toResponse(d, new Ctx(null, extension.extrasOfCompany(d.getCompany().getId())));
    }

    private DepartmentDTO.Response toResponse(Department d, Ctx counts) {
        return DepartmentDTO.Response.builder()
            .id(d.getId())
            .name(d.getName())
            .code(d.getCode())
            .description(d.getDescription())
            .parentId(d.getParent() == null ? null : d.getParent().getId())
            .parentName(d.getParent() == null ? null : d.getParent().getName())
            .level(d.getLevel())
            .managerId(d.getManagerId())
            .managerName(d.getManagerId() == null ? null : members.nameOf(d.getManagerId()))
            .employeeCount(countOf(d, counts))
            .children(d.getChildren() == null ? List.of() :
                d.getChildren().stream()
                    .sorted((a, b) -> a.getName().compareTo(b.getName()))
                    .map(c -> toResponse(c, counts)).toList())
                .extras(counts.extras().get(d.getId()))
            .build();
    }
}
