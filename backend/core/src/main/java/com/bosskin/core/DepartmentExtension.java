package com.bosskin.core;

import com.bosskin.dto.DepartmentDTO;
import com.bosskin.util.ExcelColumn;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Điểm mở rộng "thuộc tính riêng của module trên phòng ban": lõi quản lý cây phòng ban (tên, mã, cha, quản lý) nhưng không biết
 * module khác muốn gắn thêm gì (nhân sự: vị trí chấm công, dung sai, làm tròn…). Module cài đặt bean này; các trường bổ sung đi
 * cùng JSON / Excel của phòng ban dưới dạng phẳng nên giao diện không đổi.
 */
public interface DepartmentExtension {

    /** Trường bổ sung của từng phòng ban trong công ty (khoá = id phòng ban) để đưa vào JSON phản hồi / danh sách phẳng. */
    Map<Long, Map<String, Object>> extrasOfCompany(Long companyId);

    /** Kiểm hợp lệ phần bổ sung của yêu cầu TRƯỚC khi lõi ghi phòng ban mới (ném {@code ResponseStatusException} nếu sai). */
    void validateRequest(Map<String, Object> request, boolean create);

    /** Áp phần bổ sung của yêu cầu tạo / sửa (phần thân yêu cầu lõi không nhận biết) lên phòng ban đã có id. Ném {@code ResponseStatusException} nếu không hợp lệ. */
    void applyRequest(Long departmentId, Map<String, Object> request, boolean create);

    /** Cột Excel nhập bổ sung (chèn sau cột mô tả); ô lưu ở {@link DepartmentDTO.ImportRow#getExtras()}. */
    List<ExcelColumn<DepartmentDTO.ImportRow>> importColumns();

    /** Cột Excel xuất bổ sung (cùng vị trí, cùng thứ tự với {@link #importColumns()}). */
    List<ExcelColumn<DepartmentDTO.FlatItem>> exportColumns();

    /**
     * Xem trước một dòng nhập.
     *
     * @param departmentId phòng ban đã có (null = dòng tạo mới)
     * @param delete       dòng đánh dấu xoá
     * @return {@code display}: giá trị hiện ở dòng xem trước (khoá phẳng); {@code changes}: thay đổi của phần bổ sung (khi cập nhật)
     */
    ImportPreview previewImport(Long departmentId, Map<String, String> row, boolean delete);

    record ImportPreview(Map<String, String> display, List<DepartmentDTO.FieldChange> changes) {}

    /** Áp phần bổ sung của dòng nhập lên phòng ban đã được lưu (đã có id). */
    void applyImport(Long departmentId, Map<String, String> row);
}
