// ignore: unused_import
import 'package:intl/intl.dart' as intl;
import 'warehouse_localizations.dart';

// ignore_for_file: type=lint

/// The translations for Vietnamese (`vi`).
class WarehouseLocalizationsVi extends WarehouseLocalizations {
  WarehouseLocalizationsVi([String locale = 'vi']) : super(locale);

  @override
  String get whNavRoles => 'Phân quyền';

  @override
  String get whNavUsers => 'Tài khoản';

  @override
  String get whNavGroupSystem => 'Cài đặt & hệ thống';

  @override
  String get whRoleAdd => 'Thêm vai trò';

  @override
  String get whRoleEditTitle => 'Sửa vai trò';

  @override
  String get whRoleNewTitle => 'Thêm vai trò';

  @override
  String get whRolesEmpty => 'Chưa có vai trò nào';

  @override
  String get whRoleName => 'Tên vai trò';

  @override
  String get whRoleDesc => 'Mô tả';

  @override
  String get whRolePermCount => 'Số quyền';

  @override
  String get whRoleDefault => 'Mặc định';

  @override
  String get whRoleSystem => 'Hệ thống';

  @override
  String get whRoleDeleteConfirm =>
      'Xoá vai trò này? Tài khoản đang dùng vai trò sẽ mất các quyền của nó.';

  @override
  String get whPermGroupWarehouse => 'Kho';

  @override
  String get whPermGroupSystem => 'Hệ thống';

  @override
  String get whPerm_WAREHOUSE_VIEW =>
      'Xem hàng, kho, phiếu, tồn kho và thẻ kho';

  @override
  String get whPerm_WAREHOUSE_EDIT => 'Lập, sửa, xoá phiếu nháp';

  @override
  String get whPerm_WAREHOUSE_POST => 'Ghi sổ và huỷ phiếu';

  @override
  String get whPerm_WAREHOUSE_MANAGE =>
      'Quản lý danh mục hàng, định mức, kho, mẫu phiếu và gán người vào kho';

  @override
  String get whPerm_WAREHOUSE_COST_VIEW => 'Xem giá vốn và trị giá';

  @override
  String get whPerm_WAREHOUSE_ALL_WAREHOUSES =>
      'Thấy và thao tác mọi kho (không cần được gán)';

  @override
  String get whPerm_ROLE_VIEW => 'Xem danh sách vai trò';

  @override
  String get whPerm_ROLE_MANAGE => 'Tạo, sửa, xoá vai trò';

  @override
  String get whPerm_USER_MANAGE => 'Quản lý tài khoản người dùng';

  @override
  String get whUserAdd => 'Thêm tài khoản';

  @override
  String get whUserEditTitle => 'Sửa tài khoản';

  @override
  String get whUserNewTitle => 'Thêm tài khoản';

  @override
  String get whUsersEmpty => 'Chưa có tài khoản nào';

  @override
  String get whUserEmail => 'Email';

  @override
  String get whUserName => 'Họ tên';

  @override
  String get whUserRoles => 'Vai trò';

  @override
  String get whUserStatus => 'Trạng thái';

  @override
  String get whUserEnabled => 'Đang hoạt động';

  @override
  String get whUserDisabled => 'Đã khoá';

  @override
  String get whUserDisabledToggle => 'Khoá tài khoản';

  @override
  String get whUserInitialPassword => 'Mật khẩu ban đầu';

  @override
  String get whUserMustChange =>
      'Người dùng phải đổi mật khẩu ở lần đăng nhập đầu.';

  @override
  String get whUserResetPassword => 'Đặt lại mật khẩu';

  @override
  String get whUserResetConfirm =>
      'Đặt lại mật khẩu của tài khoản này? Mọi phiên đang đăng nhập bị thu hồi.';

  @override
  String get whUserTempPassword => 'Mật khẩu tạm (chỉ hiện một lần):';

  @override
  String get whUserRemove2fa => 'Gỡ xác thực 2 lớp';

  @override
  String get whUserRemove2faConfirm => 'Gỡ xác thực 2 lớp của tài khoản này?';

  @override
  String get whUser2fa => '2 lớp';

  @override
  String get whCopy => 'Chép';

  @override
  String get whClose => 'Đóng';

  @override
  String get whRoleNameRequired => 'Cần nhập tên vai trò';

  @override
  String get whUserFieldsRequired => 'Cần nhập email và mật khẩu ban đầu';

  @override
  String get whScopeTooltip => 'Lọc theo kho';

  @override
  String get whPickWarehouse => 'Chọn một kho ở thanh trên để xem';

  @override
  String get whColStockInWarehouse => 'Tồn';

  @override
  String get whNavExcel => 'Xuất / Nhập Excel';

  @override
  String get whExcelExportTitle => 'Xuất dữ liệu';

  @override
  String get whExcelExportButton => 'Xuất Excel';

  @override
  String get whExcelImportTitle => 'Nhập dữ liệu';

  @override
  String get whExcelTemplate => 'Tải file mẫu';

  @override
  String get whExcelPick => 'Chọn file';

  @override
  String get whExcelNoFile => 'Chưa chọn file';

  @override
  String get whExcelPreviewButton => 'Xem trước';

  @override
  String get whExcelPreviewTitle => 'Xem trước khi nhập';

  @override
  String get whExcelImportButton => 'Nhập';

  @override
  String get whExcelHistory => 'Lịch sử';

  @override
  String get whExcelHistoryEmpty => 'Chưa có lần xuất / nhập nào';

  @override
  String get whExcelExported => 'Đã xuất';

  @override
  String get whExcelDownloadResult => 'Tải file kết quả';

  @override
  String get whExcelDownload => 'Tải lại';

  @override
  String get whExcelNoTypes =>
      'Tài khoản này chưa có quyền xuất / nhập dữ liệu Kho';

  @override
  String get whExcelActionCreate => 'Thêm mới';

  @override
  String get whExcelActionUpdate => 'Cập nhật';

  @override
  String get whExcelActionNoChange => 'Không đổi';

  @override
  String get whExcelActionWarn => 'Cảnh báo';

  @override
  String get whExcelActionError => 'Lỗi';

  @override
  String get whExcelRow => 'Dòng';

  @override
  String get whExcelKindExport => 'Xuất';

  @override
  String get whExcelKindImport => 'Nhập';

  @override
  String get whExcelType_wh_item => 'Hàng hoá';

  @override
  String get whExcelType_wh_warehouse => 'Kho';

  @override
  String get whExcelType_wh_template_item => 'Hàng trong mẫu phiếu';

  @override
  String get whExcelType_wh_voucher_line => 'Dòng phiếu';

  @override
  String get whPerm_EXCEL_EXPORT => 'Xuất dữ liệu ra Excel';

  @override
  String get whPerm_EXCEL_IMPORT => 'Nhập dữ liệu từ Excel';

  @override
  String whExcelResult(int ok, int error, int skip) {
    return 'Thành công $ok · Lỗi $error · Bỏ qua $skip';
  }

  @override
  String get whExcelActionMerge => 'Thêm / cập nhật';

  @override
  String get whExcelActionDelete => 'Xoá';

  @override
  String get whExcelActionReplace => 'Thay thế';

  @override
  String get whExcelNoChanges =>
      'Không có thay đổi nào so với dữ liệu hiện tại';

  @override
  String get whExcelType_wh_bom => 'Định mức';

  @override
  String get whExcelType_wh_item_code => 'Mã phụ (nhà cung cấp, mã vạch)';

  @override
  String get whExcelType_wh_template => 'Mẫu phiếu';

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
  String get whItemBom => 'Định mức vật tư (cho 1 thành phẩm)';

  @override
  String get whBomAdd => 'Thêm vật tư vào định mức';

  @override
  String get whItemHasBom => 'Có định mức';

  @override
  String get whItemNoBom => 'Không định mức';

  @override
  String get whItemOwnStock => 'Có tồn riêng';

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
  String get whAppTitle => 'Warehouse';

  @override
  String get whProfileCompany => 'Công ty';

  @override
  String get whPasswordChanged => 'Đã đổi mật khẩu';

  @override
  String get whTwoFactorOn => 'Đang bật';

  @override
  String get whTwoFactorOff => 'Chưa bật';

  @override
  String get whTwoFactorDisable => 'Tắt xác thực 2 lớp';

  @override
  String get whAppearanceTitle => 'Giao diện';

  @override
  String get whAppearanceSystem => 'Theo máy';

  @override
  String get whAppearanceLight => 'Sáng';

  @override
  String get whAppearanceDark => 'Tối';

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
  String get whNavProfile => 'Thông tin cá nhân';

  @override
  String get whMenu => 'Menu';

  @override
  String get whNavGroupCatalog => 'Danh mục';

  @override
  String get whNavGroupDocs => 'Nghiệp vụ';

  @override
  String get whNavGroupReports => 'Tồn kho & báo cáo';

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
  String get whKindProduct => 'Thành phẩm';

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
  String get whTemplateAdd => 'Thêm mẫu';

  @override
  String get whTemplateNewTitle => 'Thêm mẫu phiếu';

  @override
  String get whTemplatesEmpty => 'Chưa có mẫu phiếu';

  @override
  String get whTemplateName => 'Tên mẫu';

  @override
  String get whTemplateDescription => 'Mô tả';

  @override
  String get whTemplateDocType => 'Loại phiếu';

  @override
  String get whTemplateItems => 'Hàng';

  @override
  String get whTemplateFields => 'Trường';

  @override
  String get whTemplateInfo => 'Thông tin';

  @override
  String whTemplateItemCount(int n) {
    return '$n hàng';
  }

  @override
  String whTemplateFieldCount(int n) {
    return '$n trường';
  }

  @override
  String get whTemplateActive => 'Đang dùng';

  @override
  String get whTemplateClone => 'Nhân bản';

  @override
  String get whTemplateDelete => 'Xoá mẫu';

  @override
  String get whTemplateDeleteConfirm =>
      'Xoá mẫu phiếu này? Phiếu đã lập từ mẫu vẫn giữ nguyên.';

  @override
  String get whTemplateItemsEmpty => 'Mẫu chưa có hàng nào';

  @override
  String get whTemplateAddItems => 'Thêm hàng';

  @override
  String get whTemplateRemoveItems => 'Bỏ khỏi mẫu';

  @override
  String whTemplateItemsAdded(int n) {
    return 'Đã thêm $n hàng';
  }

  @override
  String get whFieldAdd => 'Thêm trường';

  @override
  String get whFieldEdit => 'Sửa trường';

  @override
  String get whFieldsEmpty => 'Chưa có trường tuỳ chọn';

  @override
  String get whFieldScope => 'Vị trí';

  @override
  String get whFieldScopeHeader => 'Đầu phiếu';

  @override
  String get whFieldScopeLine => 'Dòng hàng';

  @override
  String get whFieldKey => 'Mã trường';

  @override
  String get whFieldLabel => 'Nhãn (tiếng Việt)';

  @override
  String get whFieldLabelEn => 'Nhãn (tiếng Anh)';

  @override
  String get whFieldType => 'Kiểu dữ liệu';

  @override
  String get whFieldTypeText => 'Văn bản';

  @override
  String get whFieldTypeNumber => 'Số';

  @override
  String get whFieldTypeDate => 'Ngày';

  @override
  String get whFieldTypeSelect => 'Lựa chọn';

  @override
  String get whFieldTypeBoolean => 'Có / không';

  @override
  String get whFieldRequired => 'Bắt buộc';

  @override
  String get whFieldShowInPrint => 'In ra phiếu';

  @override
  String get whFieldFilter => 'Cho lọc';

  @override
  String get whFieldOptions => 'Các lựa chọn (mỗi dòng: giá trị|nhãn)';

  @override
  String get whFieldMoveUp => 'Lên';

  @override
  String get whFieldMoveDown => 'Xuống';

  @override
  String get whTemplateSaved => 'Đã lưu mẫu';

  @override
  String get whTemplateUnsaved => 'Có thay đổi chưa lưu';

  @override
  String get whTemplateCodeNameRequired => 'Cần nhập mã và tên mẫu';

  @override
  String get whVouchersEmpty => 'Chưa có phiếu';

  @override
  String get whVoucherNew => 'Lập phiếu';

  @override
  String get whVoucherNewTitle => 'Lập phiếu mới';

  @override
  String get whVoucherType => 'Loại phiếu';

  @override
  String get whVoucherWarehouse => 'Kho';

  @override
  String get whVoucherFromWarehouse => 'Kho đi';

  @override
  String get whVoucherToWarehouse => 'Kho nhận';

  @override
  String get whVoucherDate => 'Ngày phiếu';

  @override
  String get whVoucherCounterparty => 'Đối tác / người nhận';

  @override
  String get whVoucherReason => 'Lý do';

  @override
  String get whVoucherTemplate => 'Mẫu phiếu';

  @override
  String get whNoTemplate => 'Không dùng mẫu';

  @override
  String get whVoucherCreate => 'Tạo phiếu';

  @override
  String get whAllTypesFilter => 'Mọi loại phiếu';

  @override
  String get whAllStatuses => 'Mọi trạng thái';

  @override
  String get whColLines => 'Số dòng';

  @override
  String get whColCounterparty => 'Đối tác / lý do';

  @override
  String get whPost => 'Ghi sổ';

  @override
  String get whCancelVoucher => 'Huỷ phiếu';

  @override
  String get whDeleteVoucher => 'Xoá nháp';

  @override
  String get whPrint => 'In phiếu';

  @override
  String get whConfirmPost =>
      'Ghi sổ phiếu này? Sau khi ghi sổ không sửa được.';

  @override
  String get whConfirmCancel =>
      'Huỷ phiếu này? Hệ thống tạo phiếu đảo để trả lại tồn.';

  @override
  String get whConfirmDelete => 'Xoá phiếu nháp này?';

  @override
  String get whPostedOk => 'Đã ghi sổ';

  @override
  String get whCancelledOk => 'Đã huỷ phiếu';

  @override
  String whSummaryLines(int count) {
    return '$count dòng';
  }

  @override
  String whSummaryTotal(String total) {
    return 'Tổng số lượng $total';
  }

  @override
  String whSummaryNegative(int count) {
    return '$count hàng sẽ âm tồn';
  }

  @override
  String whSummaryUncounted(int count) {
    return '$count chưa nhập';
  }

  @override
  String get whOnlyUncounted => 'Chỉ chưa nhập';

  @override
  String get whPickFromList => 'Chọn từ danh sách';

  @override
  String get whPasteExcel => 'Dán / Nhập từ Excel';

  @override
  String get whPasteTitle => 'Dán dòng hàng';

  @override
  String get whPasteHint =>
      'Mỗi dòng: mã hàng, số lượng, đơn giá (nếu là phiếu nhập), cách nhau bằng Tab hoặc dấu phẩy';

  @override
  String get whPastePreview => 'Xem trước';

  @override
  String whPasteApply(int count) {
    return 'Thêm $count dòng';
  }

  @override
  String whPasteOk(int count) {
    return '$count hợp lệ';
  }

  @override
  String whPasteNotFound(int count) {
    return '$count không thấy mã';
  }

  @override
  String whPasteAmbiguous(int count) {
    return '$count trùng nghĩa';
  }

  @override
  String get whPasteStatusOk => 'Khớp';

  @override
  String get whPasteStatusNotFound => 'Không thấy mã';

  @override
  String get whPasteStatusAmbiguous => 'Chọn một';

  @override
  String get whPasteStatusInvalid => 'Không hợp lệ';

  @override
  String get whColNote => 'Ghi chú';

  @override
  String get whColBookQty => 'Tồn sổ sách';

  @override
  String get whColCountedQty => 'Số đếm';

  @override
  String whVoucherReversalOf(String id) {
    return 'Phiếu đảo của #$id';
  }

  @override
  String get whHeaderFields => 'Thông tin thêm';

  @override
  String whLinesAdded(String added, String merged) {
    return 'Đã thêm $added, cộng dồn $merged';
  }

  @override
  String whVoucherFromTemplate(String name) {
    return 'Từ mẫu: $name';
  }

  @override
  String get whWillBeNegative => 'Sẽ âm tồn';

  @override
  String get whAddLineHint => 'Gõ mã hoặc tên rồi chọn, hoặc quét mã vạch';

  @override
  String get whLineDeleteTitle => 'Xoá dòng';

  @override
  String get whBackToList => 'Danh sách phiếu';

  @override
  String get whPrintFailed => 'Chưa in được phiếu';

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
  String get whUserSearch => 'Tìm tài khoản';
}
