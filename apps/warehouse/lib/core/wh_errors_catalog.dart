// Bản dịch mã lỗi backend của nhóm "catalog" (module Kho). Đăng ký ở main.dart bằng registerErrorMessages.
// Quy tắc: khoá `error.warehouse.<lý do>`, tham số {0}, {1} theo thứ tự sau dấu "|" của mã lỗi. Mỗi mã có đủ vi + en.

const whCatalogErrorsVi = <String, String>{
  'error.warehouse.item_not_found': 'Không tìm thấy hàng',
  'error.warehouse.item_code_exists': 'Mã hàng {0} đã tồn tại',
  'error.warehouse.item_in_use': 'Hàng đã có phát sinh, chỉ có thể ngừng dùng',
  'error.warehouse.item_kind_locked': 'Không đổi được loại hàng vì đã có phát sinh hoặc định mức',
  'error.warehouse.code_alias_exists': 'Mã {0} đã gắn với hàng khác',
  'error.warehouse.supplier_required': 'Mã nhà cung cấp {0} cần ghi tên nhà cung cấp',
  'error.warehouse.bom_not_product': 'Chỉ sản phẩm mới có định mức vật tư',
  'error.warehouse.bom_component_not_item': 'Thành phần của định mức chỉ có thể là vật tư',
  'error.warehouse.bom_duplicate': 'Vật tư {0} xuất hiện hai lần trong định mức',
  'error.warehouse.bom_has_stock': 'Sản phẩm {0} đang có tồn kho nên chưa thêm định mức được',
  'error.warehouse.warehouse_not_found': 'Không tìm thấy kho',
  'error.warehouse.warehouse_code_exists': 'Mã kho {0} đã tồn tại',
  'error.warehouse.warehouse_in_use': 'Kho đã có phát sinh, chỉ có thể ngừng dùng',
  'error.warehouse.warehouse_type_code_exists': 'Mã loại kho {0} đã tồn tại',
  'error.warehouse.warehouse_type_in_use': 'Loại kho đang được dùng, chỉ có thể ngừng dùng',
  'error.warehouse.warehouse_forbidden': 'Bạn chưa được gán vào kho {0}',
};

const whCatalogErrorsEn = <String, String>{
  'error.warehouse.item_not_found': 'Item not found',
  'error.warehouse.item_code_exists': 'Item code {0} already exists',
  'error.warehouse.item_in_use': 'The item has movements; it can only be deactivated',
  'error.warehouse.item_kind_locked': 'The item type cannot change because it has movements or a bill of materials',
  'error.warehouse.code_alias_exists': 'Code {0} is already used by another item',
  'error.warehouse.supplier_required': 'Supplier code {0} needs a supplier name',
  'error.warehouse.bom_not_product': 'Only products have a bill of materials',
  'error.warehouse.bom_component_not_item': 'Components of a bill of materials must be materials',
  'error.warehouse.bom_duplicate': 'Material {0} appears twice in the bill of materials',
  'error.warehouse.bom_has_stock': 'Product {0} has stock, so a bill of materials cannot be added yet',
  'error.warehouse.warehouse_not_found': 'Warehouse not found',
  'error.warehouse.warehouse_code_exists': 'Warehouse code {0} already exists',
  'error.warehouse.warehouse_in_use': 'The warehouse has movements; it can only be deactivated',
  'error.warehouse.warehouse_type_code_exists': 'Warehouse type code {0} already exists',
  'error.warehouse.warehouse_type_in_use': 'The warehouse type is in use; it can only be deactivated',
  'error.warehouse.warehouse_forbidden': 'You are not assigned to warehouse {0}',
};
