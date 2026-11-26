// ignore: unused_import
import 'package:intl/intl.dart' as intl;
import 'warehouse_localizations.dart';

// ignore_for_file: type=lint

/// The translations for English (`en`).
class WarehouseLocalizationsEn extends WarehouseLocalizations {
  WarehouseLocalizationsEn([String locale = 'en']) : super(locale);

  @override
  String get whNavRoles => 'Roles & permissions';

  @override
  String get whNavUsers => 'Accounts';

  @override
  String get whNavGroupSystem => 'Settings & system';

  @override
  String get whRoleAdd => 'Add role';

  @override
  String get whRoleEditTitle => 'Edit role';

  @override
  String get whRoleNewTitle => 'Add role';

  @override
  String get whRolesEmpty => 'No roles yet';

  @override
  String get whRoleName => 'Role name';

  @override
  String get whRoleDesc => 'Description';

  @override
  String get whRolePermCount => 'Permissions';

  @override
  String get whRoleDefault => 'Default';

  @override
  String get whRoleSystem => 'System';

  @override
  String get whRoleDeleteConfirm =>
      'Delete this role? Accounts using it lose its permissions.';

  @override
  String get whPermGroupWarehouse => 'Warehouse';

  @override
  String get whPermGroupSystem => 'System';

  @override
  String get whPerm_WAREHOUSE_VIEW =>
      'View items, warehouses, vouchers, stock and stock cards';

  @override
  String get whPerm_WAREHOUSE_EDIT => 'Create, edit and delete draft vouchers';

  @override
  String get whPerm_WAREHOUSE_POST => 'Post and cancel vouchers';

  @override
  String get whPerm_WAREHOUSE_MANAGE =>
      'Manage items, bills of materials, warehouses, voucher templates and warehouse members';

  @override
  String get whPerm_WAREHOUSE_COST_VIEW => 'View cost and value';

  @override
  String get whPerm_WAREHOUSE_ALL_WAREHOUSES =>
      'See and operate every warehouse (no assignment needed)';

  @override
  String get whPerm_ROLE_VIEW => 'View roles';

  @override
  String get whPerm_ROLE_MANAGE => 'Create, edit and delete roles';

  @override
  String get whPerm_USER_MANAGE => 'Manage user accounts';

  @override
  String get whUserAdd => 'Add account';

  @override
  String get whUserEditTitle => 'Edit account';

  @override
  String get whUserNewTitle => 'Add account';

  @override
  String get whUsersEmpty => 'No accounts yet';

  @override
  String get whUserEmail => 'Email';

  @override
  String get whUserName => 'Full name';

  @override
  String get whUserRoles => 'Roles';

  @override
  String get whUserStatus => 'Status';

  @override
  String get whUserEnabled => 'Active';

  @override
  String get whUserDisabled => 'Locked';

  @override
  String get whUserDisabledToggle => 'Lock account';

  @override
  String get whUserInitialPassword => 'Initial password';

  @override
  String get whUserMustChange =>
      'The user must change the password at first sign-in.';

  @override
  String get whUserResetPassword => 'Reset password';

  @override
  String get whUserResetConfirm =>
      'Reset this account\'s password? All signed-in sessions are revoked.';

  @override
  String get whUserTempPassword => 'Temporary password (shown once):';

  @override
  String get whUserRemove2fa => 'Remove two-factor authentication';

  @override
  String get whUserRemove2faConfirm =>
      'Remove two-factor authentication for this account?';

  @override
  String get whUser2fa => '2FA';

  @override
  String get whCopy => 'Copy';

  @override
  String get whClose => 'Close';

  @override
  String get whRoleNameRequired => 'Enter a role name';

  @override
  String get whUserFieldsRequired => 'Enter an email and an initial password';

  @override
  String get whScopeTooltip => 'Filter by warehouse';

  @override
  String get whPickWarehouse => 'Pick a warehouse in the top bar to view this';

  @override
  String get whColStockInWarehouse => 'Stock';

  @override
  String get whNavExcel => 'Excel export / import';

  @override
  String get whExcelExportTitle => 'Export data';

  @override
  String get whExcelExportButton => 'Export Excel';

  @override
  String get whExcelImportTitle => 'Import data';

  @override
  String get whExcelTemplate => 'Download template';

  @override
  String get whExcelPick => 'Choose file';

  @override
  String get whExcelNoFile => 'No file chosen';

  @override
  String get whExcelPreviewButton => 'Preview';

  @override
  String get whExcelPreviewTitle => 'Preview before import';

  @override
  String get whExcelImportButton => 'Import';

  @override
  String get whExcelHistory => 'History';

  @override
  String get whExcelHistoryEmpty => 'No exports or imports yet';

  @override
  String get whExcelExported => 'Exported';

  @override
  String get whExcelDownloadResult => 'Download result file';

  @override
  String get whExcelDownload => 'Download again';

  @override
  String get whExcelNoTypes =>
      'This account cannot export or import Warehouse data';

  @override
  String get whExcelActionCreate => 'New';

  @override
  String get whExcelActionUpdate => 'Update';

  @override
  String get whExcelActionNoChange => 'No change';

  @override
  String get whExcelActionWarn => 'Warning';

  @override
  String get whExcelActionError => 'Error';

  @override
  String get whExcelRow => 'Row';

  @override
  String get whExcelKindExport => 'Export';

  @override
  String get whExcelKindImport => 'Import';

  @override
  String get whExcelType_wh_item => 'Items';

  @override
  String get whExcelType_wh_warehouse => 'Warehouses';

  @override
  String get whExcelType_wh_template_item => 'Voucher template items';

  @override
  String get whExcelType_wh_voucher_line => 'Voucher lines';

  @override
  String get whPerm_EXCEL_EXPORT => 'Export data to Excel';

  @override
  String get whPerm_EXCEL_IMPORT => 'Import data from Excel';

  @override
  String whExcelResult(int ok, int error, int skip) {
    return 'Succeeded $ok · Errors $error · Skipped $skip';
  }

  @override
  String get whExcelActionMerge => 'Add / update';

  @override
  String get whExcelActionDelete => 'Delete';

  @override
  String get whExcelActionReplace => 'Replace';

  @override
  String get whExcelNoChanges => 'No changes compared with the current data';

  @override
  String get whExcelType_wh_bom => 'Bill of materials';

  @override
  String get whExcelType_wh_item_code => 'Alt codes (supplier, barcode)';

  @override
  String get whExcelType_wh_template => 'Voucher templates';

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
  String get whItemOwnStock => 'Has own stock';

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
  String get whProfileCompany => 'Company';

  @override
  String get whPasswordChanged => 'Password changed';

  @override
  String get whTwoFactorOn => 'On';

  @override
  String get whTwoFactorOff => 'Off';

  @override
  String get whTwoFactorDisable => 'Turn off two-factor authentication';

  @override
  String get whAppearanceTitle => 'Appearance';

  @override
  String get whAppearanceSystem => 'System';

  @override
  String get whAppearanceLight => 'Light';

  @override
  String get whAppearanceDark => 'Dark';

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
  String get whMenu => 'Menu';

  @override
  String get whNavGroupCatalog => 'Catalog';

  @override
  String get whNavGroupDocs => 'Operations';

  @override
  String get whNavGroupReports => 'Stock & reports';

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
  String get whKindProduct => 'Finished products';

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
  String get whTemplateAdd => 'Add template';

  @override
  String get whTemplateNewTitle => 'New voucher template';

  @override
  String get whTemplatesEmpty => 'No voucher templates yet';

  @override
  String get whTemplateName => 'Template name';

  @override
  String get whTemplateDescription => 'Description';

  @override
  String get whTemplateDocType => 'Voucher type';

  @override
  String get whTemplateItems => 'Items';

  @override
  String get whTemplateFields => 'Fields';

  @override
  String get whTemplateInfo => 'Info';

  @override
  String whTemplateItemCount(int n) {
    return '$n items';
  }

  @override
  String whTemplateFieldCount(int n) {
    return '$n fields';
  }

  @override
  String get whTemplateActive => 'Active';

  @override
  String get whTemplateClone => 'Clone';

  @override
  String get whTemplateDelete => 'Delete template';

  @override
  String get whTemplateDeleteConfirm =>
      'Delete this template? Vouchers created from it stay unchanged.';

  @override
  String get whTemplateItemsEmpty => 'No items in this template';

  @override
  String get whTemplateAddItems => 'Add items';

  @override
  String get whTemplateRemoveItems => 'Remove from template';

  @override
  String whTemplateItemsAdded(int n) {
    return 'Added $n items';
  }

  @override
  String get whFieldAdd => 'Add field';

  @override
  String get whFieldEdit => 'Edit field';

  @override
  String get whFieldsEmpty => 'No custom fields';

  @override
  String get whFieldScope => 'Placement';

  @override
  String get whFieldScopeHeader => 'Voucher header';

  @override
  String get whFieldScopeLine => 'Line';

  @override
  String get whFieldKey => 'Field code';

  @override
  String get whFieldLabel => 'Label (Vietnamese)';

  @override
  String get whFieldLabelEn => 'Label (English)';

  @override
  String get whFieldType => 'Data type';

  @override
  String get whFieldTypeText => 'Text';

  @override
  String get whFieldTypeNumber => 'Number';

  @override
  String get whFieldTypeDate => 'Date';

  @override
  String get whFieldTypeSelect => 'Choice';

  @override
  String get whFieldTypeBoolean => 'Yes / no';

  @override
  String get whFieldRequired => 'Required';

  @override
  String get whFieldShowInPrint => 'Print on voucher';

  @override
  String get whFieldFilter => 'Filterable';

  @override
  String get whFieldOptions => 'Options (one per line: value|label)';

  @override
  String get whFieldMoveUp => 'Up';

  @override
  String get whFieldMoveDown => 'Down';

  @override
  String get whTemplateSaved => 'Template saved';

  @override
  String get whTemplateUnsaved => 'Unsaved changes';

  @override
  String get whTemplateCodeNameRequired => 'Enter the template code and name';

  @override
  String get whVouchersEmpty => 'No vouchers yet';

  @override
  String get whVoucherNew => 'New voucher';

  @override
  String get whVoucherNewTitle => 'New voucher';

  @override
  String get whVoucherType => 'Voucher type';

  @override
  String get whVoucherWarehouse => 'Warehouse';

  @override
  String get whVoucherFromWarehouse => 'From warehouse';

  @override
  String get whVoucherToWarehouse => 'To warehouse';

  @override
  String get whVoucherDate => 'Voucher date';

  @override
  String get whVoucherCounterparty => 'Counterparty';

  @override
  String get whVoucherReason => 'Reason';

  @override
  String get whVoucherTemplate => 'Template';

  @override
  String get whNoTemplate => 'No template';

  @override
  String get whVoucherCreate => 'Create';

  @override
  String get whAllTypesFilter => 'All types';

  @override
  String get whAllStatuses => 'All statuses';

  @override
  String get whColLines => 'Lines';

  @override
  String get whColCounterparty => 'Counterparty / reason';

  @override
  String get whPost => 'Post';

  @override
  String get whCancelVoucher => 'Cancel voucher';

  @override
  String get whDeleteVoucher => 'Delete draft';

  @override
  String get whPrint => 'Print';

  @override
  String get whConfirmPost =>
      'Post this voucher? It cannot be edited afterwards.';

  @override
  String get whConfirmCancel =>
      'Cancel this voucher? A reversal voucher will restore the stock.';

  @override
  String get whConfirmDelete => 'Delete this draft?';

  @override
  String get whPostedOk => 'Posted';

  @override
  String get whCancelledOk => 'Voucher cancelled';

  @override
  String whSummaryLines(int count) {
    return '$count lines';
  }

  @override
  String whSummaryTotal(String total) {
    return 'Total quantity $total';
  }

  @override
  String whSummaryNegative(int count) {
    return '$count items will go negative';
  }

  @override
  String whSummaryUncounted(int count) {
    return '$count not entered';
  }

  @override
  String get whOnlyUncounted => 'Not entered only';

  @override
  String get whPickFromList => 'Pick from list';

  @override
  String get whPasteExcel => 'Paste / import from Excel';

  @override
  String get whPasteTitle => 'Paste lines';

  @override
  String get whPasteHint =>
      'One line per item: code, quantity, unit price (receipts), separated by Tab or comma';

  @override
  String get whPastePreview => 'Preview';

  @override
  String whPasteApply(int count) {
    return 'Add $count lines';
  }

  @override
  String whPasteOk(int count) {
    return '$count valid';
  }

  @override
  String whPasteNotFound(int count) {
    return '$count not found';
  }

  @override
  String whPasteAmbiguous(int count) {
    return '$count ambiguous';
  }

  @override
  String get whPasteStatusOk => 'Matched';

  @override
  String get whPasteStatusNotFound => 'Not found';

  @override
  String get whPasteStatusAmbiguous => 'Pick one';

  @override
  String get whPasteStatusInvalid => 'Invalid';

  @override
  String get whColNote => 'Note';

  @override
  String get whColBookQty => 'Book qty';

  @override
  String get whColCountedQty => 'Counted';

  @override
  String whVoucherReversalOf(String id) {
    return 'Reversal of #$id';
  }

  @override
  String get whHeaderFields => 'Additional info';

  @override
  String whLinesAdded(String added, String merged) {
    return 'Added $added, merged $merged';
  }

  @override
  String whVoucherFromTemplate(String name) {
    return 'From template: $name';
  }

  @override
  String get whWillBeNegative => 'Will go negative';

  @override
  String get whAddLineHint => 'Type a code or name and pick, or scan a barcode';

  @override
  String get whLineDeleteTitle => 'Remove line';

  @override
  String get whBackToList => 'Vouchers';

  @override
  String get whPrintFailed => 'Could not print';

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
  String get whUserSearch => 'Search accounts';
}
