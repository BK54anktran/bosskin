package com.bosskin.service.excel;
import com.bosskin.service.company.DeptScopeService;


import com.bosskin.entity.excel.ExcelHistory;
import com.bosskin.entity.account.User;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * MỘT quy tắc ai được xem / tải lại tệp lịch sử Excel — dùng chung cho màn Xuất / Nhập Excel và màn Quản lý file.
 * Người tạo luôn được. Người khác cùng công ty được tải tệp XUẤT khi có đủ quyền: quyền xuất của MỌI loại dữ liệu trong tệp,
 * được xem cả công ty (không bị giới hạn phòng ban) ở từng loại, và với loại dữ liệu cá nhân phải có quyền xem dữ liệu nhạy cảm
 * (tệp có thể do người xem được CCCD / tài khoản ngân hàng xuất). Nhập / báo cáo: chỉ người tạo.
 */
@Component
@RequiredArgsConstructor
public class ExcelHistoryAccess {

    private final DeptScopeService deptScopeService;

    public boolean canDownload(User user, ExcelHistory entry) {
        if (!user.getCompanyId().equals(entry.getCompanyId())) return false;
        if (user.getId() != null && user.getId().equals(entry.getUserId())) return true;
        if (entry.getType() != ExcelHistory.HistoryType.EXPORT || entry.getModule() == null || !user.can("excel.export")) return false;
        for (String type : entry.getModule().split(",")) {
            type = type.trim();
            String perm = ExcelModulePermissions.exportPermission(type);
            if (perm == null || !ExcelModulePermissions.canExport(user, type)) return false;
            if (user.getId() != null && !deptScopeService.resolvedScopes(user.getId(), perm).isEmpty()) return false;
            if ("employee".equals(type) && !user.hasPermission(com.bosskin.core.SensitiveData.PERMISSION)) return false;
        }
        return true;
    }
}
