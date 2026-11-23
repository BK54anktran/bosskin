// ignore: unused_import
import 'package:intl/intl.dart' as intl;
import 'warehouse_localizations.dart';

// ignore_for_file: type=lint

/// The translations for English (`en`).
class WarehouseLocalizationsEn extends WarehouseLocalizations {
  WarehouseLocalizationsEn([String locale = 'en']) : super(locale);

  @override
  String get whItemsEmpty => 'No items yet';

  @override
  String get whItemAdd => 'Add item';

  @override
  String get whItemEditTitle => 'Edit item';

  @override
  String get whItemNewTitle => 'New item';

  @override
  String get whFieldCode => 'Internal code';

  @override
  String get whFieldName => 'Name';

  @override
  String get whFieldUnit => 'Unit';

  @override
  String get whFieldGroup => 'Group';

  @override
  String get whFieldKind => 'Type';

  @override
  String get whFieldMinStock => 'Minimum stock';

  @override
  String get whFieldPurchasePrice => 'Default purchase price';

  @override
  String get whFieldDescription => 'Short description';

  @override
  String get whFieldNote => 'Note';

  @override
  String get whFieldQuantity => 'Quantity';

  @override
  String get whItemOtherCodes => 'Other codes';

  @override
  String get whCodeAdd => 'Add code';

  @override
  String get whCodeSupplier => 'Supplier code';

  @override
  String get whCodeBarcode => 'Barcode';

  @override
  String get whFieldSupplierName => 'Supplier';

  @override
  String get whItemBom => 'Bill of materials (per 1 product)';

  @override
  String get whBomAdd => 'Add material to the bill';

  @override
  String get whItemHasBom => 'Has BOM';

  @override
  String get whItemNoBom => 'No BOM';

  @override
  String get whShowInactive => 'Show inactive items';

  @override
  String get whInactiveLabel => 'Inactive';

  @override
  String get whActivate => 'Reactivate';

  @override
  String get whDeactivate => 'Deactivate';

  @override
  String get whSaved => 'Saved';

  @override
  String get whRequiredFields => 'Code, name and unit are required';

  @override
  String get whColMinStock => 'Min. stock';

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

  @override
  String get whDocReceipt => 'Receipt';

  @override
  String get whDocIssue => 'Issue';

  @override
  String get whDocTransfer => 'Transfer';

  @override
  String get whDocCount => 'Stock count';

  @override
  String get whDocShortReceipt => 'Receipt';

  @override
  String get whDocShortIssue => 'Issue';

  @override
  String get whDocShortTransfer => 'Transfer';

  @override
  String get whDocShortCount => 'Count';

  @override
  String get whStatusDraft => 'Draft';

  @override
  String get whStatusPosted => 'Posted';

  @override
  String get whStatusCancelled => 'Cancelled';

  @override
  String get whAllWarehouses => 'All warehouses';

  @override
  String get whFrom => 'From';

  @override
  String get whTo => 'To';

  @override
  String get whColDate => 'Date';

  @override
  String get whColDocNo => 'Voucher no.';

  @override
  String get whColStatus => 'Status';

  @override
  String get whStockEmpty => 'No stock yet';

  @override
  String get whGroupByItem => 'Group by item';

  @override
  String get whColumns => 'Columns';

  @override
  String get whColAvgCost => 'Avg. cost';

  @override
  String get whColValue => 'Value';

  @override
  String get whColQuantity => 'Quantity';

  @override
  String get whColWarehouse => 'Warehouse';

  @override
  String get whColKind => 'Item type';

  @override
  String get whColMinStatus => 'Minimum';

  @override
  String get whStatusOk => 'OK';

  @override
  String get whStatusBelowMin => 'Below minimum';

  @override
  String get whStatusNegative => 'Negative';

  @override
  String get whFilterAll => 'All';

  @override
  String get whFilterBelowMin => 'Below minimum';

  @override
  String get whFilterNegative => 'Negative';

  @override
  String get whOpenLedger => 'View stock card';

  @override
  String get whLedgerTitle => 'Stock card';

  @override
  String get whLedgerOpening => 'Opening balance';

  @override
  String get whLedgerClosing => 'Closing balance';

  @override
  String get whColDescription => 'Description';

  @override
  String get whColIn => 'In';

  @override
  String get whColOut => 'Out';

  @override
  String get whColBalance => 'Balance';

  @override
  String get whColUnitPrice => 'Unit price';

  @override
  String get whColPostedBy => 'Posted by';

  @override
  String whForProduct(String product) {
    return 'issued for $product';
  }

  @override
  String get whPickItemFirst => 'Pick an item to see its stock card';

  @override
  String get whUsageTitle => 'Actual usage';

  @override
  String get whGroupDay => 'Day';

  @override
  String get whGroupWeek => 'Week';

  @override
  String get whGroupMonth => 'Month';

  @override
  String get whGroupQuarter => 'Quarter';

  @override
  String get whGroupYear => 'Year';

  @override
  String get whGroupBy => 'Group by';

  @override
  String get whColCountOpening => 'Opening count';

  @override
  String get whColReceived => 'Received';

  @override
  String get whColCountClosing => 'Closing count';

  @override
  String get whColActualUsage => 'Actual usage';

  @override
  String get whColRecorded => 'Recorded';

  @override
  String get whColUnrecorded => 'Unrecorded';

  @override
  String get whColWarning => 'Warning';

  @override
  String get whWarnNegative => 'Stock rose with no receipt';

  @override
  String get whWarnUnrecorded => 'High unrecorded use';

  @override
  String get whWarnNoCount => 'Not enough counts';

  @override
  String get whOnlyWarnings => 'Warnings only';

  @override
  String get whUsageEmpty => 'No counts in this period';

  @override
  String get whDashItems => 'Items';

  @override
  String get whDashWarehouses => 'Warehouses';

  @override
  String get whDashDrafts => 'Draft vouchers';

  @override
  String get whDashBelowMin => 'Below minimum';

  @override
  String get whDashNegative => 'Negative stock';

  @override
  String get whDashNothing => 'None';

  @override
  String get whWarehousesEmpty => 'No warehouses yet';

  @override
  String get whWarehouseAdd => 'Add warehouse';

  @override
  String get whWarehouseNewTitle => 'New warehouse';

  @override
  String get whWarehouseEditTitle => 'Edit warehouse';

  @override
  String get whFieldAddress => 'Address';

  @override
  String get whFieldWarehouseType => 'Warehouse type';

  @override
  String get whNoType => 'No type';

  @override
  String get whAllTypes => 'All types';

  @override
  String get whTypesManage => 'Warehouse types';

  @override
  String get whTypeAdd => 'Add type';

  @override
  String get whTypeCode => 'Type code';

  @override
  String get whTypeName => 'Type name';

  @override
  String get whMembers => 'Assigned users';

  @override
  String get whMembersTitle => 'Users assigned to this warehouse';

  @override
  String whMemberCount(int count) {
    return '$count users';
  }

  @override
  String get whColAddress => 'Address';

  @override
  String get whColType => 'Type';

  @override
  String get whClose => 'Close';

  @override
  String get whUserSearch => 'Search accounts';
}
