package com.bosskin.service.warehouse;

import com.bosskin.audit.AuditService;
import com.bosskin.dto.WhPage;
import com.bosskin.dto.warehouse.WarehouseDTO;
import com.bosskin.entity.account.User;
import com.bosskin.entity.warehouse.UserWarehouse;
import com.bosskin.entity.warehouse.Warehouse;
import com.bosskin.entity.warehouse.WarehouseType;
import com.bosskin.repository.warehouse.UserWarehouseRepository;
import com.bosskin.repository.warehouse.WarehouseQuery;
import com.bosskin.repository.warehouse.WarehouseRepository;
import com.bosskin.repository.warehouse.WarehouseTypeRepository;
import com.bosskin.service.item.ItemRules;
import com.bosskin.warehouse.WarehouseFeatureModule;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Kho: danh sách theo phạm vi (người có WAREHOUSE_MANAGE thấy mọi kho để cấu hình), tạo / sửa / ngừng dùng, xoá khi chưa phát sinh, gán người vào kho.
 * Mã kho không đổi sau khi tạo, duy nhất theo công ty.
 */
@Service
@RequiredArgsConstructor
public class WarehouseService {

    private static final int MAX_PAGE = 200;

    private final WarehouseRepository warehouses;
    private final WarehouseTypeRepository types;
    private final UserWarehouseRepository userWarehouses;
    private final WarehouseQuery query;
    private final WhAccess access;
    private final AuditService audit;

    // ── Đọc ──────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public WhPage<WarehouseDTO.Response> list(User user, Long typeId, String keyword, Boolean active, int page, int size) {
        access.requireView(user);
        Set<Long> visible = user.can(WarehouseFeatureModule.PERM_MANAGE) ? null : access.visibleWarehouseIds(user);
        int s = Math.max(1, Math.min(size <= 0 ? 50 : size, MAX_PAGE));
        return WhPage.of(query.list(user.getCompanyId(), visible, typeId, keyword, active, PageRequest.of(Math.max(page, 0), s)));
    }

    @Transactional(readOnly = true)
    public WarehouseDTO.Response get(User user, Long id) {
        access.requireView(user);
        Warehouse w = find(user, id);
        if (!user.can(WarehouseFeatureModule.PERM_MANAGE)) access.requireWarehouse(user, w.getId(), w.getCode());
        return toResponse(w);
    }

    @Transactional(readOnly = true)
    public List<WarehouseDTO.Member> members(User user, Long id) {
        access.require(user, WarehouseFeatureModule.PERM_MANAGE);
        Warehouse w = find(user, id);
        return query.members(user.getCompanyId(), w.getId());
    }

    @Transactional(readOnly = true)
    public List<WarehouseDTO.UserOption> userOptions(User user, String keyword) {
        access.require(user, WarehouseFeatureModule.PERM_MANAGE);
        return query.userOptions(user.getCompanyId(), keyword);
    }

    // ── Ghi ──────────────────────────────────────────────────────────────

    @Transactional
    public WarehouseDTO.Response create(User user, WarehouseDTO.Upsert req) {
        access.require(user, WarehouseFeatureModule.PERM_MANAGE);
        Long cid = user.getCompanyId();
        String code = ItemRules.normalizeCode(req.getCode(), "error.warehouse.warehouse_code_invalid");
        if (warehouses.existsByCompanyIdAndCode(cid, code)) throw WhAccess.bad("error.warehouse.warehouse_code_exists|" + code);
        Warehouse w = Warehouse.builder().companyId(cid).code(code).build();
        apply(user, w, req);
        w = warehouses.save(w);
        audit.log("WH_WAREHOUSE_CREATE").entity("WH_WAREHOUSE", w.getId()).summary(w.getCode() + " — " + w.getName()).save();
        return toResponse(w);
    }

    @Transactional
    public WarehouseDTO.Response update(User user, Long id, WarehouseDTO.Upsert req) {
        access.require(user, WarehouseFeatureModule.PERM_MANAGE);
        Warehouse w = find(user, id);
        if (req.getCode() != null && !req.getCode().isBlank() && !w.getCode().equalsIgnoreCase(req.getCode().trim())) {
            throw WhAccess.bad("error.warehouse.warehouse_code_immutable");
        }
        apply(user, w, req);
        w = warehouses.save(w);
        audit.log("WH_WAREHOUSE_UPDATE").entity("WH_WAREHOUSE", w.getId()).summary(w.getCode() + " — " + w.getName()).save();
        return toResponse(w);
    }

    @Transactional
    public WarehouseDTO.Response setActive(User user, Long id, boolean active) {
        access.require(user, WarehouseFeatureModule.PERM_MANAGE);
        Warehouse w = find(user, id);
        w.setActive(active);
        warehouses.save(w);
        audit.log("WH_WAREHOUSE_ACTIVE").entity("WH_WAREHOUSE", w.getId()).summary(w.getCode() + (active ? " bật dùng" : " ngừng dùng")).save();
        return toResponse(w);
    }

    /** Xoá (mềm) kho chưa có phát sinh; đã phát sinh thì 400 error.warehouse.warehouse_in_use|mã (chỉ ngừng dùng được). */
    @Transactional
    public void delete(User user, Long id) {
        access.require(user, WarehouseFeatureModule.PERM_MANAGE);
        Warehouse w = find(user, id);
        if (query.warehouseInUse(w.getId())) throw WhAccess.bad("error.warehouse.warehouse_in_use|" + w.getCode());
        userWarehouses.deleteByWarehouseId(w.getId());
        warehouses.delete(w);
        audit.log("WH_WAREHOUSE_DELETE").entity("WH_WAREHOUSE", w.getId()).summary(w.getCode() + " — " + w.getName()).save();
    }

    /** Thay cả danh sách người được gán kho; chỉ nhận tài khoản đang dùng của công ty. */
    @Transactional
    public List<WarehouseDTO.Member> replaceMembers(User user, Long id, WarehouseDTO.MembersRequest req) {
        access.require(user, WarehouseFeatureModule.PERM_MANAGE);
        Warehouse w = find(user, id);
        Set<Long> ids = new LinkedHashSet<>(req == null || req.getUserIds() == null ? List.of() : req.getUserIds());
        ids.remove(null);
        Set<Long> valid = query.validUserIds(user.getCompanyId(), ids);
        for (Long uid : ids) if (!valid.contains(uid)) throw WhAccess.bad("error.warehouse.member_invalid|" + uid);
        userWarehouses.deleteByWarehouseId(w.getId());
        List<UserWarehouse> rows = new ArrayList<>();
        for (Long uid : ids) rows.add(UserWarehouse.builder().companyId(user.getCompanyId()).userId(uid).warehouseId(w.getId()).build());
        userWarehouses.saveAll(rows);
        audit.log("WH_MEMBER_UPDATE").entity("WH_WAREHOUSE", w.getId()).summary(w.getCode() + ": " + rows.size() + " người").save();
        return query.members(user.getCompanyId(), w.getId());
    }

    // ── Dùng chung trong module ──────────────────────────────────────────

    Warehouse find(User user, Long id) {
        return warehouses.findByIdAndCompanyId(id, user.getCompanyId()).orElseThrow(() -> WhAccess.notFound("error.warehouse.warehouse_not_found"));
    }

    private void apply(User user, Warehouse w, WarehouseDTO.Upsert req) {
        w.setName(ItemRules.requireText(req.getName(), 120, "error.warehouse.warehouse_name_required"));
        w.setAddress(ItemRules.optionalText(req.getAddress(), 255, "error.warehouse.warehouse_address_invalid"));
        w.setNote(ItemRules.optionalText(req.getNote(), 255, "error.warehouse.note_invalid"));
        if (req.getTypeId() == null) {
            w.setTypeId(null);
        } else {
            WarehouseType t = types.findByIdAndCompanyId(req.getTypeId(), user.getCompanyId())
                .orElseThrow(() -> WhAccess.bad("error.warehouse.warehouse_type_not_found"));
            w.setTypeId(t.getId());
        }
        if (req.getActive() != null) w.setActive(req.getActive());
    }

    private WarehouseDTO.Response toResponse(Warehouse w) {
        WarehouseDTO.Response r = new WarehouseDTO.Response();
        r.setId(w.getId());
        r.setCode(w.getCode());
        r.setName(w.getName());
        r.setAddress(w.getAddress());
        r.setTypeId(w.getTypeId());
        if (w.getTypeId() != null) types.findById(w.getTypeId()).ifPresent(t -> r.setTypeName(t.getName()));
        r.setNote(w.getNote());
        r.setActive(w.isActive());
        r.setMemberCount(query.memberCount(w.getId()));
        return r;
    }
}
