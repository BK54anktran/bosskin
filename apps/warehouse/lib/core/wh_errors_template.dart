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
};

const whTemplateErrorsEn = <String, String>{
  'error.warehouse.template_not_found': 'Voucher template not found',
  'error.warehouse.template_doc_type_mismatch': 'The template is not of the same type as the voucher',
  'error.warehouse.template_doc_type_locked': 'The template is used by vouchers so its type cannot change',
  'error.warehouse.template_field_code_exists': 'Field code {0} is duplicated in the template',
  'error.warehouse.template_too_many_fields': 'Too many fields in the template (max 20 in the header and 6 on lines)',
  'error.warehouse.template_item_limit': 'A template has at most 5,000 items',
  'error.warehouse.template_field_invalid': 'Template field {0} is invalid',
};
