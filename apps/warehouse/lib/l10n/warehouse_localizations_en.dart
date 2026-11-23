// ignore: unused_import
import 'package:intl/intl.dart' as intl;
import 'warehouse_localizations.dart';

// ignore_for_file: type=lint

/// The translations for English (`en`).
class WarehouseLocalizationsEn extends WarehouseLocalizations {
  WarehouseLocalizationsEn([String locale = 'en']) : super(locale);

  @override
  String get whAppTitle => 'Warehouse';

  @override
  String get whNavDashboard => 'Overview';

  @override
  String get whNavItems => 'Items';

  @override
  String get whNavWarehouses => 'Warehouses';

  @override
  String get whNavVouchers => 'Vouchers';

  @override
  String get whNavStock => 'Stock';

  @override
  String get whNavUsage => 'Actual usage';

  @override
  String get whNavTemplates => 'Voucher templates';

  @override
  String get whNavProfile => 'Profile';

  @override
  String get whMenuSection => 'WAREHOUSE';

  @override
  String get whComingSoon => 'Under construction';

  @override
  String get whNoPermission => 'You don\'t have permission to view this screen';

  @override
  String get whLanguage => 'Language';

  @override
  String get whLoadError => 'Could not load data';

  @override
  String get whRetry => 'Retry';

  @override
  String whRowsOf(int count) {
    return '$count rows';
  }

  @override
  String get whSearchItemHint => 'Search items by code or name…';

  @override
  String get whScanBarcode => 'Scan barcode';

  @override
  String get whNoResults => 'No results';

  @override
  String get whPickerTitle => 'Pick items';

  @override
  String get whPickerGroupAll => 'All groups';

  @override
  String get whKindAll => 'All types';

  @override
  String get whKindProduct => 'Products';

  @override
  String get whKindItem => 'Materials';

  @override
  String whPickerSelected(int count) {
    return '$count selected';
  }

  @override
  String whPickerAdd(int count) {
    return 'Add $count items';
  }

  @override
  String whPageOf(int page, int pages) {
    return 'Page $page / $pages';
  }

  @override
  String get whColCode => 'Code';

  @override
  String get whColName => 'Name';

  @override
  String get whColUnit => 'Unit';

  @override
  String get whColStock => 'Stock';

  @override
  String get whColGroup => 'Group';

  @override
  String get whCancel => 'Cancel';

  @override
  String whTotalItems(int count) {
    return '$count items';
  }
}
