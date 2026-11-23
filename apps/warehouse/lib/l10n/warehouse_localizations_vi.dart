// ignore: unused_import
import 'package:intl/intl.dart' as intl;
import 'warehouse_localizations.dart';

// ignore_for_file: type=lint

/// The translations for Vietnamese (`vi`).
class WarehouseLocalizationsVi extends WarehouseLocalizations {
  WarehouseLocalizationsVi([String locale = 'vi']) : super(locale);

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
}
