/// Đường dẫn trong app Kho.
class WhRoutes {
  static const dashboard = '/';
  static const items = '/items';
  static const warehouses = '/warehouses';
  static const vouchers = '/vouchers';
  /// Màn lập / xem một phiếu: `/vouchers/:id`.
  static String voucher(int id) => '/vouchers/$id';
  static const voucherPattern = '/vouchers/:id';
  static const stock = '/stock';
  /// Thẻ kho của một hàng: `/stock/ledger?itemId=…&warehouseId=…`.
  static const ledger = '/stock/ledger';
  static const report = '/report';
  static const costAdjustments = '/cost-adjustments';
  static const usage = '/usage';
  static const templates = '/templates';
  static String template(int id) => '/templates/$id';
  static const templatePattern = '/templates/:id';
}
