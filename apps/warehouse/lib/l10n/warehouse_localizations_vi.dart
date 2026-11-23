// ignore: unused_import
import 'package:intl/intl.dart' as intl;
import 'warehouse_localizations.dart';

// ignore_for_file: type=lint

/// The translations for Vietnamese (`vi`).
class WarehouseLocalizationsVi extends WarehouseLocalizations {
  WarehouseLocalizationsVi([String locale = 'vi']) : super(locale);

  @override
  String get whItemsEmpty => 'Chưa có hàng hoá';

  @override
  String get whItemAdd => 'Thêm hàng';

  @override
  String get whItemEditTitle => 'Sửa hàng';

  @override
  String get whItemNewTitle => 'Thêm hàng';

  @override
  String get whFieldCode => 'Mã nội bộ';

  @override
  String get whFieldName => 'Tên';

  @override
  String get whFieldUnit => 'Đơn vị';

  @override
  String get whFieldGroup => 'Nhóm hàng';

  @override
  String get whFieldKind => 'Loại';

  @override
  String get whFieldMinStock => 'Mức tồn tối thiểu';

  @override
  String get whFieldPurchasePrice => 'Giá nhập mặc định';

  @override
  String get whFieldDescription => 'Mô tả ngắn';

  @override
  String get whFieldNote => 'Ghi chú';

  @override
  String get whFieldQuantity => 'Số lượng';

  @override
  String get whItemOtherCodes => 'Mã khác';

  @override
  String get whCodeAdd => 'Thêm mã';

  @override
  String get whCodeSupplier => 'Mã nhà cung cấp';

  @override
  String get whCodeBarcode => 'Mã vạch';

  @override
  String get whFieldSupplierName => 'Nhà cung cấp';

  @override
  String get whItemBom => 'Định mức vật tư (cho 1 sản phẩm)';

  @override
  String get whBomAdd => 'Thêm vật tư vào định mức';

  @override
  String get whItemHasBom => 'Có định mức';

  @override
  String get whItemNoBom => 'Không định mức';

  @override
  String get whShowInactive => 'Hiện cả hàng ngừng dùng';

  @override
  String get whInactiveLabel => 'Ngừng dùng';

  @override
  String get whActivate => 'Dùng lại';

  @override
  String get whDeactivate => 'Ngừng dùng';

  @override
  String get whSaved => 'Đã lưu';

  @override
  String get whRequiredFields => 'Cần nhập mã, tên và đơn vị';

  @override
  String get whColMinStock => 'Tồn tối thiểu';

  @override
  String get whAppTitle => 'Kho';

  @override
  String get whNavDashboard => 'Tổng quan';

  @override
  String get whNavItems => 'Hàng hoá';

  @override
  String get whNavWarehouses => 'Kho';

  @override
  String get whNavVouchers => 'Phiếu';

  @override
  String get whNavStock => 'Tồn kho';

  @override
  String get whNavUsage => 'Mức dùng thực tế';

  @override
  String get whNavTemplates => 'Mẫu phiếu';

  @override
  String get whNavProfile => 'Cá nhân';

  @override
  String get whMenuSection => 'KHO';

  @override
  String get whComingSoon => 'Đang xây dựng';

  @override
  String get whNoPermission => 'Bạn không có quyền xem màn hình này';

  @override
  String get whLanguage => 'Ngôn ngữ';

  @override
  String get whLoadError => 'Không tải được dữ liệu';

  @override
  String get whRetry => 'Thử lại';

  @override
  String whRowsOf(int count) {
    return '$count dòng';
  }

  @override
  String get whSearchItemHint => 'Tìm hàng theo mã hoặc tên…';

  @override
  String get whScanBarcode => 'Quét mã vạch';

  @override
  String get whNoResults => 'Không có kết quả';

  @override
  String get whPickerTitle => 'Chọn hàng';

  @override
  String get whPickerGroupAll => 'Tất cả nhóm';

  @override
  String get whKindAll => 'Tất cả loại';

  @override
  String get whKindProduct => 'Sản phẩm';

  @override
  String get whKindItem => 'Vật tư';

  @override
  String whPickerSelected(int count) {
    return 'Đã chọn $count hàng';
  }

  @override
  String whPickerAdd(int count) {
    return 'Thêm $count hàng';
  }

  @override
  String whPageOf(int page, int pages) {
    return 'Trang $page / $pages';
  }

  @override
  String get whColCode => 'Mã';

  @override
  String get whColName => 'Tên';

  @override
  String get whColUnit => 'Đơn vị';

  @override
  String get whColStock => 'Tồn kho';

  @override
  String get whColGroup => 'Nhóm';

  @override
  String get whCancel => 'Huỷ';

  @override
  String whTotalItems(int count) {
    return '$count hàng';
  }

  @override
  String get whDocReceipt => 'Phiếu nhập';

  @override
  String get whDocIssue => 'Phiếu xuất';

  @override
  String get whDocTransfer => 'Phiếu chuyển kho';

  @override
  String get whDocCount => 'Phiếu tồn';

  @override
  String get whDocShortReceipt => 'Nhập';

  @override
  String get whDocShortIssue => 'Xuất';

  @override
  String get whDocShortTransfer => 'Chuyển';

  @override
  String get whDocShortCount => 'Tồn';

  @override
  String get whStatusDraft => 'Nháp';

  @override
  String get whStatusPosted => 'Đã ghi sổ';

  @override
  String get whStatusCancelled => 'Đã huỷ';

  @override
  String get whAllWarehouses => 'Tất cả kho';

  @override
  String get whFrom => 'Từ ngày';

  @override
  String get whTo => 'Đến ngày';

  @override
  String get whColDate => 'Ngày';

  @override
  String get whColDocNo => 'Số phiếu';

  @override
  String get whColStatus => 'Tình trạng';

  @override
  String get whStockEmpty => 'Chưa có tồn kho';

  @override
  String get whGroupByItem => 'Gộp theo hàng';

  @override
  String get whColumns => 'Cột';

  @override
  String get whColAvgCost => 'Giá vốn';

  @override
  String get whColValue => 'Trị giá';

  @override
  String get whColQuantity => 'Số lượng';

  @override
  String get whColWarehouse => 'Kho';

  @override
  String get whColKind => 'Loại hàng';

  @override
  String get whColMinStatus => 'Mức tối thiểu';

  @override
  String get whStatusOk => 'Bình thường';

  @override
  String get whStatusBelowMin => 'Dưới mức';

  @override
  String get whStatusNegative => 'Đang âm';

  @override
  String get whFilterAll => 'Tất cả';

  @override
  String get whFilterBelowMin => 'Dưới mức tối thiểu';

  @override
  String get whFilterNegative => 'Đang âm';

  @override
  String get whOpenLedger => 'Xem thẻ kho';

  @override
  String get whLedgerTitle => 'Thẻ kho';

  @override
  String get whLedgerOpening => 'Tồn đầu kỳ';

  @override
  String get whLedgerClosing => 'Tồn cuối kỳ';

  @override
  String get whColDescription => 'Diễn giải';

  @override
  String get whColIn => 'Nhập';

  @override
  String get whColOut => 'Xuất';

  @override
  String get whColBalance => 'Tồn sau';

  @override
  String get whColUnitPrice => 'Đơn giá';

  @override
  String get whColPostedBy => 'Người ghi sổ';

  @override
  String whForProduct(String product) {
    return 'xuất cho $product';
  }

  @override
  String get whPickItemFirst => 'Chọn một hàng để xem thẻ kho';

  @override
  String get whUsageTitle => 'Mức dùng thực tế';

  @override
  String get whGroupDay => 'Ngày';

  @override
  String get whGroupWeek => 'Tuần';

  @override
  String get whGroupMonth => 'Tháng';

  @override
  String get whGroupQuarter => 'Quý';

  @override
  String get whGroupYear => 'Năm';

  @override
  String get whGroupBy => 'Nhóm theo';

  @override
  String get whColCountOpening => 'Đếm đầu kỳ';

  @override
  String get whColReceived => 'Nhập thêm';

  @override
  String get whColCountClosing => 'Đếm cuối kỳ';

  @override
  String get whColActualUsage => 'Dùng thực tế';

  @override
  String get whColRecorded => 'Đã ghi nhận';

  @override
  String get whColUnrecorded => 'Chưa ghi nhận';

  @override
  String get whColWarning => 'Cảnh báo';

  @override
  String get whWarnNegative => 'Tồn tăng, không có phiếu nhập';

  @override
  String get whWarnUnrecorded => 'Chưa ghi nhận lớn';

  @override
  String get whWarnNoCount => 'Chưa đủ số đếm';

  @override
  String get whOnlyWarnings => 'Chỉ cảnh báo';

  @override
  String get whUsageEmpty => 'Chưa có số đếm trong kỳ';

  @override
  String get whDashItems => 'Mặt hàng';

  @override
  String get whDashWarehouses => 'Kho';

  @override
  String get whDashDrafts => 'Phiếu nháp chờ ghi sổ';

  @override
  String get whDashBelowMin => 'Dưới mức tối thiểu';

  @override
  String get whDashNegative => 'Đang âm';

  @override
  String get whDashNothing => 'Không có';

  @override
  String get whWarehousesEmpty => 'Chưa có kho';

  @override
  String get whWarehouseAdd => 'Thêm kho';

  @override
  String get whWarehouseNewTitle => 'Thêm kho';

  @override
  String get whWarehouseEditTitle => 'Sửa kho';

  @override
  String get whFieldAddress => 'Địa chỉ';

  @override
  String get whFieldWarehouseType => 'Loại kho';

  @override
  String get whNoType => 'Không phân loại';

  @override
  String get whAllTypes => 'Mọi loại kho';

  @override
  String get whTypesManage => 'Loại kho';

  @override
  String get whTypeAdd => 'Thêm loại kho';

  @override
  String get whTypeCode => 'Mã loại';

  @override
  String get whTypeName => 'Tên loại';

  @override
  String get whMembers => 'Người được gán';

  @override
  String get whMembersTitle => 'Người được gán vào kho';

  @override
  String whMemberCount(int count) {
    return '$count người';
  }

  @override
  String get whColAddress => 'Địa chỉ';

  @override
  String get whColType => 'Loại kho';

  @override
  String get whClose => 'Đóng';

  @override
  String get whUserSearch => 'Tìm tài khoản';
}
