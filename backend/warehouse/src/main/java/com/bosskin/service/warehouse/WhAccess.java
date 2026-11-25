package com.bosskin.service.warehouse;

import com.bosskin.entity.account.User;
import com.bosskin.entity.warehouse.UserWarehouse;
import com.bosskin.repository.warehouse.UserWarehouseRepository;
import com.bosskin.warehouse.WarehouseFeatureModule;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Kiểm quyền chức năng và phạm vi kho cho mọi API của Kho. Phạm vi theo kho (thiết kế mục 3): người dùng chỉ thấy / thao tác kho được gán trong
 * wh_user_warehouses, trừ khi có WAREHOUSE_ALL_WAREHOUSES; chưa được gán kho nào = không thấy kho nào (mặc định từ chối).
 */
@Service
@RequiredArgsConstructor
public class WhAccess {

    private final UserWarehouseRepository userWarehouses;

    public static Long companyId(User user) { return user.getCompanyId(); }

    /** Có quyền {@code perm} và đã có VIEW (VIEW là tiền đề của mọi quyền khác); không thì 403 error.permission.denied. */
    public void require(User user, String perm) {
        if (!user.can(WarehouseFeatureModule.PERM_VIEW) || !user.can(perm)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        }
    }

    public void requireView(User user) { require(user, WarehouseFeatureModule.PERM_VIEW); }

    public boolean canSeeCost(User user) { return user.can(WarehouseFeatureModule.PERM_COST_VIEW) && user.can(WarehouseFeatureModule.PERM_VIEW); }

    public boolean allWarehouses(User user) { return user.can(WarehouseFeatureModule.PERM_ALL_WAREHOUSES); }

    /** Id kho người dùng được thấy; null = mọi kho của công ty (có WAREHOUSE_ALL_WAREHOUSES). Rỗng = không thấy kho nào. */
    public Set<Long> visibleWarehouseIds(User user) {
        if (allWarehouses(user)) return null;
        List<UserWarehouse> rows = userWarehouses.findByUserId(user.getId());
        Set<Long> ids = new HashSet<>();
        for (UserWarehouse r : rows) ids.add(r.getWarehouseId());
        return ids;
    }

    /** 403 error.warehouse.warehouse_forbidden|mã nếu người dùng không được thao tác kho này. */
    public void requireWarehouse(User user, Long warehouseId, String warehouseCode) {
        Set<Long> ids = visibleWarehouseIds(user);
        if (ids != null && !ids.contains(warehouseId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.warehouse.warehouse_forbidden|" + (warehouseCode == null ? warehouseId : warehouseCode));
        }
    }

    /**
     * Thêm điều kiện phạm vi kho vào {@code w}: kho được chọn (nếu có) phải nằm trong phạm vi, không thì chỉ lấy kho trong phạm vi.
     * @return false nếu người dùng không thấy kho nào (kết quả rỗng)
     */
    public boolean scope(User user, Long warehouseId, String col, StringBuilder w, MapSqlParameterSource p) {
        Set<Long> vis = visibleWarehouseIds(user);
        if (warehouseId != null) {
            if (vis != null && !vis.contains(warehouseId)) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.warehouse.warehouse_forbidden|" + warehouseId);
            w.append(" AND ").append(col).append(" = :scopeWh");
            p.addValue("scopeWh", warehouseId);
            return true;
        }
        if (vis == null) return true;
        if (vis.isEmpty()) return false;
        w.append(" AND ").append(col).append(" IN (:scopeVis)");
        p.addValue("scopeVis", vis);
        return true;
    }

    public static ResponseStatusException bad(String key) { return new ResponseStatusException(HttpStatus.BAD_REQUEST, key); }

    public static ResponseStatusException notFound(String key) { return new ResponseStatusException(HttpStatus.NOT_FOUND, key); }
}
