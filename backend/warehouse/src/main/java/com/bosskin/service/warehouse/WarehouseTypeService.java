package com.bosskin.service.warehouse;

import com.bosskin.audit.AuditService;
import com.bosskin.dto.warehouse.WarehouseDTO;
import com.bosskin.entity.account.User;
import com.bosskin.entity.warehouse.WarehouseType;
import com.bosskin.repository.warehouse.WarehouseQuery;
import com.bosskin.repository.warehouse.WarehouseTypeRepository;
import com.bosskin.service.item.ItemRules;
import com.bosskin.warehouse.WarehouseFeatureModule;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Loại kho do công ty tự tạo (chỉ để phân nhóm hiển thị / lọc, không đổi nghiệp vụ). Mã duy nhất theo công ty, không đổi sau khi tạo; đang có kho dùng thì không xoá. */
@Service
@RequiredArgsConstructor
public class WarehouseTypeService {

    private final WarehouseTypeRepository types;
    private final WarehouseQuery query;
    private final WhAccess access;
    private final AuditService audit;

    @Transactional(readOnly = true)
    public List<WarehouseDTO.TypeResponse> list(User user, Boolean active) {
        access.requireView(user);
        List<WarehouseType> rows = active == null ? types.findByCompanyIdOrderByCodeAsc(user.getCompanyId())
            : types.findByCompanyIdAndActiveOrderByCodeAsc(user.getCompanyId(), active);
        return rows.stream().map(WarehouseTypeService::toResponse).toList();
    }

    @Transactional
    public WarehouseDTO.TypeResponse create(User user, WarehouseDTO.TypeUpsert req) {
        access.require(user, WarehouseFeatureModule.PERM_MANAGE);
        String code = ItemRules.normalizeCode(req.getCode(), "error.warehouse.warehouse_type_code_invalid");
        if (types.existsByCompanyIdAndCode(user.getCompanyId(), code)) throw WhAccess.bad("error.warehouse.warehouse_type_code_exists|" + code);
        WarehouseType t = WarehouseType.builder().companyId(user.getCompanyId()).code(code)
            .name(ItemRules.requireText(req.getName(), 100, "error.warehouse.warehouse_type_name_required"))
            .active(req.getActive() == null || req.getActive()).build();
        t = types.save(t);
        audit.log("WH_WAREHOUSE_TYPE_CREATE").entity("WH_WAREHOUSE_TYPE", t.getId()).summary(t.getCode() + " — " + t.getName()).save();
        return toResponse(t);
    }

    @Transactional
    public WarehouseDTO.TypeResponse update(User user, Long id, WarehouseDTO.TypeUpsert req) {
        access.require(user, WarehouseFeatureModule.PERM_MANAGE);
        WarehouseType t = find(user, id);
        if (req.getCode() != null && !req.getCode().isBlank() && !t.getCode().equalsIgnoreCase(req.getCode().trim())) {
            throw WhAccess.bad("error.warehouse.warehouse_type_code_immutable");
        }
        t.setName(ItemRules.requireText(req.getName(), 100, "error.warehouse.warehouse_type_name_required"));
        if (req.getActive() != null) t.setActive(req.getActive());
        t = types.save(t);
        audit.log("WH_WAREHOUSE_TYPE_UPDATE").entity("WH_WAREHOUSE_TYPE", t.getId()).summary(t.getCode() + " — " + t.getName()).save();
        return toResponse(t);
    }

    @Transactional
    public WarehouseDTO.TypeResponse setActive(User user, Long id, boolean active) {
        access.require(user, WarehouseFeatureModule.PERM_MANAGE);
        WarehouseType t = find(user, id);
        t.setActive(active);
        types.save(t);
        audit.log("WH_WAREHOUSE_TYPE_ACTIVE").entity("WH_WAREHOUSE_TYPE", t.getId()).summary(t.getCode() + (active ? " bật dùng" : " ngừng dùng")).save();
        return toResponse(t);
    }

    @Transactional
    public void delete(User user, Long id) {
        access.require(user, WarehouseFeatureModule.PERM_MANAGE);
        WarehouseType t = find(user, id);
        if (query.typeInUse(t.getId())) throw WhAccess.bad("error.warehouse.warehouse_type_in_use");
        types.delete(t);
        audit.log("WH_WAREHOUSE_TYPE_DELETE").entity("WH_WAREHOUSE_TYPE", t.getId()).summary(t.getCode() + " — " + t.getName()).save();
    }

    private WarehouseType find(User user, Long id) {
        return types.findByIdAndCompanyId(id, user.getCompanyId()).orElseThrow(() -> WhAccess.notFound("error.warehouse.warehouse_type_not_found"));
    }

    private static WarehouseDTO.TypeResponse toResponse(WarehouseType t) {
        WarehouseDTO.TypeResponse r = new WarehouseDTO.TypeResponse();
        r.setId(t.getId());
        r.setCode(t.getCode());
        r.setName(t.getName());
        r.setActive(t.isActive());
        return r;
    }
}
