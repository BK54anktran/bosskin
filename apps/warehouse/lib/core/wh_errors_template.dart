// Bản dịch mã lỗi backend của nhóm "template" (module Kho). Đăng ký ở main.dart bằng registerErrorMessages.
// Quy tắc: khoá `error.warehouse.<lý do>`, tham số {0}, {1} theo thứ tự sau dấu "|" của mã lỗi. Mỗi mã có đủ vi + en.

const whTemplateErrorsVi = <String, String>{
  'error.warehouse.template_not_found': 'Không tìm thấy mẫu phiếu',
  'error.warehouse.template_doc_type_mismatch': 'Mẫu phiếu không cùng loại với phiếu',
  'error.warehouse.template_doc_type_locked': 'Mẫu đã có phiếu dùng nên không đổi loại phiếu được',
  'error.warehouse.template_field_code_exists': 'Mã trường {0} bị trùng trong mẫu',
  'error.warehouse.template_too_many_fields': 'Mẫu có quá nhiều trường (tối đa 20 ở đầu phiếu và 6 trên dòng)',
  'error.warehouse.template_item_limit': 'Mẫu tối đa 5.000 hàng',
  'error.warehouse.template_field_invalid': 'Trường {0} của mẫu không hợp lệ',
  'error.warehouse.template_ambiguous': 'Có nhiều mẫu tên "{0}", cần ghi thêm loại phiếu',
  'error.warehouse.template_description_too_long': 'Mô tả mẫu quá dài',
  'error.warehouse.template_doc_type_invalid': 'Loại phiếu không hợp lệ (RECEIPT, ISSUE, TRANSFER, COUNT)',
  'error.warehouse.template_doc_type_required': 'Cần chọn loại phiếu',
  'error.warehouse.template_item_code_required': 'Cần nhập mã hàng',
  'error.warehouse.template_item_exists': 'Hàng {0} đã có trong mẫu',
  'error.warehouse.template_item_invalid': 'Mã hàng {0} không có hoặc không dùng được cho mẫu này',
  'error.warehouse.template_item_missing': 'Hàng {0} chưa có trong mẫu',
  'error.warehouse.template_name_invalid': 'Tên mẫu không hợp lệ',
  'error.warehouse.template_sort_order_invalid': 'Thứ tự phải là số',
};

const whTemplateErrorsEn = <String, String>{
  'error.warehouse.template_not_found': 'Voucher template not found',
  'error.warehouse.template_doc_type_mismatch': 'The template is not of the same type as the voucher',
  'error.warehouse.template_doc_type_locked': 'The template is used by vouchers so its type cannot change',
  'error.warehouse.template_field_code_exists': 'Field code {0} is duplicated in the template',
  'error.warehouse.template_too_many_fields': 'Too many fields in the template (max 20 in the header and 6 on lines)',
  'error.warehouse.template_item_limit': 'A template has at most 5,000 items',
  'error.warehouse.template_field_invalid': 'Template field {0} is invalid',
  'error.warehouse.template_ambiguous': 'Several templates are named "{0}"; add the voucher type',
  'error.warehouse.template_description_too_long': 'Template description too long',
  'error.warehouse.template_doc_type_invalid': 'Invalid voucher type (RECEIPT, ISSUE, TRANSFER, COUNT)',
  'error.warehouse.template_doc_type_required': 'Voucher type is required',
  'error.warehouse.template_item_code_required': 'Item code is required',
  'error.warehouse.template_item_exists': 'Item {0} is already in the template',
  'error.warehouse.template_item_invalid': 'Item {0} does not exist or cannot be used in this template',
  'error.warehouse.template_item_missing': 'Item {0} is not in the template',
  'error.warehouse.template_name_invalid': 'Invalid template name',
  'error.warehouse.template_sort_order_invalid': 'Sort order must be a number',
};
