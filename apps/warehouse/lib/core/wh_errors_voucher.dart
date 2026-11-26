// Bản dịch mã lỗi backend của nhóm "voucher" (module Kho). Đăng ký ở main.dart bằng registerErrorMessages.
// Quy tắc: khoá `error.warehouse.<lý do>`, tham số {0}, {1} theo thứ tự sau dấu "|" của mã lỗi. Mỗi mã có đủ vi + en.

const whVoucherErrorsVi = <String, String>{
  'error.warehouse.doc_not_found': 'Không tìm thấy phiếu',
  'error.warehouse.doc_not_draft': 'Phiếu đã ghi sổ hoặc đã huỷ, không sửa được',
  'error.warehouse.doc_not_posted': 'Chỉ phiếu đã ghi sổ mới thực hiện được thao tác này',
  'error.warehouse.doc_empty': 'Phiếu chưa có dòng hàng nào',
  'error.warehouse.doc_date_future': 'Ngày phiếu không được ở tương lai',
  'error.warehouse.doc_too_many_lines': 'Phiếu tối đa {0} dòng, hãy tách thành nhiều phiếu',
  'error.warehouse.same_warehouse': 'Kho đi và kho đến phải khác nhau',
  'error.warehouse.cost_required': 'Hàng {0} cần nhập đơn giá',
  'error.warehouse.count_exists': 'Kho này đã có phiếu tồn ngày {0}, huỷ phiếu cũ trước khi đếm lại',
  'error.warehouse.bom_product_no_stock': 'Thành phẩm {0} có định mức nhưng chưa bật "Có tồn riêng": không nhập, chuyển hoặc đếm được',
  'error.warehouse.bom_own_stock_off': 'Thành phẩm {0} đã tắt "Có tồn riêng": bật lại trước khi huỷ phiếu này',
  'error.warehouse.field_required': 'Chưa nhập trường bắt buộc: {0}',
  'error.warehouse.field_invalid': 'Giá trị trường {0} không hợp lệ',
  'error.warehouse.doc_reversal_locked': 'Phiếu đảo (huỷ) không sửa hay huỷ lại được',
  'error.warehouse.note_invalid': 'Ghi chú quá dài (tối đa 255 ký tự)',
};

const whVoucherErrorsEn = <String, String>{
  'error.warehouse.doc_not_found': 'Voucher not found',
  'error.warehouse.doc_not_draft': 'The voucher is posted or cancelled and cannot be edited',
  'error.warehouse.doc_not_posted': 'Only posted vouchers allow this action',
  'error.warehouse.doc_empty': 'The voucher has no lines',
  'error.warehouse.doc_date_future': 'The voucher date cannot be in the future',
  'error.warehouse.doc_too_many_lines': 'A voucher has at most {0} lines; split it into several vouchers',
  'error.warehouse.same_warehouse': 'Source and destination warehouses must differ',
  'error.warehouse.cost_required': 'Item {0} needs a unit price',
  'error.warehouse.count_exists': 'This warehouse already has a stock count dated {0}; cancel it before counting again',
  'error.warehouse.bom_product_no_stock': 'Product {0} has a bill of materials but "Has own stock" is off: it cannot be received, transferred or counted',
  'error.warehouse.bom_own_stock_off': 'Product {0} has "Has own stock" turned off: turn it back on before cancelling this voucher',
  'error.warehouse.field_required': 'Required field missing: {0}',
  'error.warehouse.field_invalid': 'Invalid value for field {0}',
  'error.warehouse.doc_reversal_locked': 'A reversal voucher cannot be edited or cancelled again',
  'error.warehouse.note_invalid': 'Note too long (max 255 characters)',
};
