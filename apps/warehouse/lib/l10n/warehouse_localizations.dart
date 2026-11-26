import 'dart:async';

import 'package:flutter/foundation.dart';
import 'package:flutter/widgets.dart';
import 'package:flutter_localizations/flutter_localizations.dart';
import 'package:intl/intl.dart' as intl;

import 'warehouse_localizations_en.dart';
import 'warehouse_localizations_vi.dart';

// ignore_for_file: type=lint

/// Callers can lookup localized strings with an instance of WarehouseLocalizations
/// returned by `WarehouseLocalizations.of(context)`.
///
/// Applications need to include `WarehouseLocalizations.delegate()` in their app's
/// `localizationDelegates` list, and the locales they support in the app's
/// `supportedLocales` list. For example:
///
/// ```dart
/// import 'l10n/warehouse_localizations.dart';
///
/// return MaterialApp(
///   localizationsDelegates: WarehouseLocalizations.localizationsDelegates,
///   supportedLocales: WarehouseLocalizations.supportedLocales,
///   home: MyApplicationHome(),
/// );
/// ```
///
/// ## Update pubspec.yaml
///
/// Please make sure to update your pubspec.yaml to include the following
/// packages:
///
/// ```yaml
/// dependencies:
///   # Internationalization support.
///   flutter_localizations:
///     sdk: flutter
///   intl: any # Use the pinned version from flutter_localizations
///
///   # Rest of dependencies
/// ```
///
/// ## iOS Applications
///
/// iOS applications define key application metadata, including supported
/// locales, in an Info.plist file that is built into the application bundle.
/// To configure the locales supported by your app, you’ll need to edit this
/// file.
///
/// First, open your project’s ios/Runner.xcworkspace Xcode workspace file.
/// Then, in the Project Navigator, open the Info.plist file under the Runner
/// project’s Runner folder.
///
/// Next, select the Information Property List item, select Add Item from the
/// Editor menu, then select Localizations from the pop-up menu.
///
/// Select and expand the newly-created Localizations item then, for each
/// locale your application supports, add a new item and select the locale
/// you wish to add from the pop-up menu in the Value field. This list should
/// be consistent with the languages listed in the WarehouseLocalizations.supportedLocales
/// property.
abstract class WarehouseLocalizations {
  WarehouseLocalizations(String locale)
      : localeName = intl.Intl.canonicalizedLocale(locale.toString());

  final String localeName;

  static WarehouseLocalizations of(BuildContext context) {
    return Localizations.of<WarehouseLocalizations>(
        context, WarehouseLocalizations)!;
  }

  static const LocalizationsDelegate<WarehouseLocalizations> delegate =
      _WarehouseLocalizationsDelegate();

  /// A list of this localizations delegate along with the default localizations
  /// delegates.
  ///
  /// Returns a list of localizations delegates containing this delegate along with
  /// GlobalMaterialLocalizations.delegate, GlobalCupertinoLocalizations.delegate,
  /// and GlobalWidgetsLocalizations.delegate.
  ///
  /// Additional delegates can be added by appending to this list in
  /// MaterialApp. This list does not have to be used at all if a custom list
  /// of delegates is preferred or required.
  static const List<LocalizationsDelegate<dynamic>> localizationsDelegates =
      <LocalizationsDelegate<dynamic>>[
    delegate,
    GlobalMaterialLocalizations.delegate,
    GlobalCupertinoLocalizations.delegate,
    GlobalWidgetsLocalizations.delegate,
  ];

  /// A list of this localizations delegate's supported locales.
  static const List<Locale> supportedLocales = <Locale>[
    Locale('vi'),
    Locale('en')
  ];

  /// No description provided for @whNavRoles.
  ///
  /// In vi, this message translates to:
  /// **'Phân quyền'**
  String get whNavRoles;

  /// No description provided for @whNavUsers.
  ///
  /// In vi, this message translates to:
  /// **'Tài khoản'**
  String get whNavUsers;

  /// No description provided for @whNavGroupSystem.
  ///
  /// In vi, this message translates to:
  /// **'Cài đặt & hệ thống'**
  String get whNavGroupSystem;

  /// No description provided for @whRoleAdd.
  ///
  /// In vi, this message translates to:
  /// **'Thêm vai trò'**
  String get whRoleAdd;

  /// No description provided for @whRoleEditTitle.
  ///
  /// In vi, this message translates to:
  /// **'Sửa vai trò'**
  String get whRoleEditTitle;

  /// No description provided for @whRoleNewTitle.
  ///
  /// In vi, this message translates to:
  /// **'Thêm vai trò'**
  String get whRoleNewTitle;

  /// No description provided for @whRolesEmpty.
  ///
  /// In vi, this message translates to:
  /// **'Chưa có vai trò nào'**
  String get whRolesEmpty;

  /// No description provided for @whRoleName.
  ///
  /// In vi, this message translates to:
  /// **'Tên vai trò'**
  String get whRoleName;

  /// No description provided for @whRoleDesc.
  ///
  /// In vi, this message translates to:
  /// **'Mô tả'**
  String get whRoleDesc;

  /// No description provided for @whRolePermCount.
  ///
  /// In vi, this message translates to:
  /// **'Số quyền'**
  String get whRolePermCount;

  /// No description provided for @whRoleDefault.
  ///
  /// In vi, this message translates to:
  /// **'Mặc định'**
  String get whRoleDefault;

  /// No description provided for @whRoleSystem.
  ///
  /// In vi, this message translates to:
  /// **'Hệ thống'**
  String get whRoleSystem;

  /// No description provided for @whRoleDeleteConfirm.
  ///
  /// In vi, this message translates to:
  /// **'Xoá vai trò này? Tài khoản đang dùng vai trò sẽ mất các quyền của nó.'**
  String get whRoleDeleteConfirm;

  /// No description provided for @whPermGroupWarehouse.
  ///
  /// In vi, this message translates to:
  /// **'Kho'**
  String get whPermGroupWarehouse;

  /// No description provided for @whPermGroupSystem.
  ///
  /// In vi, this message translates to:
  /// **'Hệ thống'**
  String get whPermGroupSystem;

  /// No description provided for @whPerm_WAREHOUSE_VIEW.
  ///
  /// In vi, this message translates to:
  /// **'Xem hàng, kho, phiếu, tồn kho và thẻ kho'**
  String get whPerm_WAREHOUSE_VIEW;

  /// No description provided for @whPerm_WAREHOUSE_EDIT.
  ///
  /// In vi, this message translates to:
  /// **'Lập, sửa, xoá phiếu nháp'**
  String get whPerm_WAREHOUSE_EDIT;

  /// No description provided for @whPerm_WAREHOUSE_POST.
  ///
  /// In vi, this message translates to:
  /// **'Ghi sổ và huỷ phiếu'**
  String get whPerm_WAREHOUSE_POST;

  /// No description provided for @whPerm_WAREHOUSE_MANAGE.
  ///
  /// In vi, this message translates to:
  /// **'Quản lý danh mục hàng, định mức, kho, mẫu phiếu và gán người vào kho'**
  String get whPerm_WAREHOUSE_MANAGE;

  /// No description provided for @whPerm_WAREHOUSE_COST_VIEW.
  ///
  /// In vi, this message translates to:
  /// **'Xem giá vốn và trị giá'**
  String get whPerm_WAREHOUSE_COST_VIEW;

  /// No description provided for @whPerm_WAREHOUSE_ALL_WAREHOUSES.
  ///
  /// In vi, this message translates to:
  /// **'Thấy và thao tác mọi kho (không cần được gán)'**
  String get whPerm_WAREHOUSE_ALL_WAREHOUSES;

  /// No description provided for @whPerm_ROLE_VIEW.
  ///
  /// In vi, this message translates to:
  /// **'Xem danh sách vai trò'**
  String get whPerm_ROLE_VIEW;

  /// No description provided for @whPerm_ROLE_MANAGE.
  ///
  /// In vi, this message translates to:
  /// **'Tạo, sửa, xoá vai trò'**
  String get whPerm_ROLE_MANAGE;

  /// No description provided for @whPerm_USER_MANAGE.
  ///
  /// In vi, this message translates to:
  /// **'Quản lý tài khoản người dùng'**
  String get whPerm_USER_MANAGE;

  /// No description provided for @whUserAdd.
  ///
  /// In vi, this message translates to:
  /// **'Thêm tài khoản'**
  String get whUserAdd;

  /// No description provided for @whUserEditTitle.
  ///
  /// In vi, this message translates to:
  /// **'Sửa tài khoản'**
  String get whUserEditTitle;

  /// No description provided for @whUserNewTitle.
  ///
  /// In vi, this message translates to:
  /// **'Thêm tài khoản'**
  String get whUserNewTitle;

  /// No description provided for @whUsersEmpty.
  ///
  /// In vi, this message translates to:
  /// **'Chưa có tài khoản nào'**
  String get whUsersEmpty;

  /// No description provided for @whUserEmail.
  ///
  /// In vi, this message translates to:
  /// **'Email'**
  String get whUserEmail;

  /// No description provided for @whUserName.
  ///
  /// In vi, this message translates to:
  /// **'Họ tên'**
  String get whUserName;

  /// No description provided for @whUserRoles.
  ///
  /// In vi, this message translates to:
  /// **'Vai trò'**
  String get whUserRoles;

  /// No description provided for @whUserStatus.
  ///
  /// In vi, this message translates to:
  /// **'Trạng thái'**
  String get whUserStatus;

  /// No description provided for @whUserEnabled.
  ///
  /// In vi, this message translates to:
  /// **'Đang hoạt động'**
  String get whUserEnabled;

  /// No description provided for @whUserDisabled.
  ///
  /// In vi, this message translates to:
  /// **'Đã khoá'**
  String get whUserDisabled;

  /// No description provided for @whUserDisabledToggle.
  ///
  /// In vi, this message translates to:
  /// **'Khoá tài khoản'**
  String get whUserDisabledToggle;

  /// No description provided for @whUserInitialPassword.
  ///
  /// In vi, this message translates to:
  /// **'Mật khẩu ban đầu'**
  String get whUserInitialPassword;

  /// No description provided for @whUserMustChange.
  ///
  /// In vi, this message translates to:
  /// **'Người dùng phải đổi mật khẩu ở lần đăng nhập đầu.'**
  String get whUserMustChange;

  /// No description provided for @whUserResetPassword.
  ///
  /// In vi, this message translates to:
  /// **'Đặt lại mật khẩu'**
  String get whUserResetPassword;

  /// No description provided for @whUserResetConfirm.
  ///
  /// In vi, this message translates to:
  /// **'Đặt lại mật khẩu của tài khoản này? Mọi phiên đang đăng nhập bị thu hồi.'**
  String get whUserResetConfirm;

  /// No description provided for @whUserTempPassword.
  ///
  /// In vi, this message translates to:
  /// **'Mật khẩu tạm (chỉ hiện một lần):'**
  String get whUserTempPassword;

  /// No description provided for @whUserRemove2fa.
  ///
  /// In vi, this message translates to:
  /// **'Gỡ xác thực 2 lớp'**
  String get whUserRemove2fa;

  /// No description provided for @whUserRemove2faConfirm.
  ///
  /// In vi, this message translates to:
  /// **'Gỡ xác thực 2 lớp của tài khoản này?'**
  String get whUserRemove2faConfirm;

  /// No description provided for @whUser2fa.
  ///
  /// In vi, this message translates to:
  /// **'2 lớp'**
  String get whUser2fa;

  /// No description provided for @whCopy.
  ///
  /// In vi, this message translates to:
  /// **'Chép'**
  String get whCopy;

  /// No description provided for @whClose.
  ///
  /// In vi, this message translates to:
  /// **'Đóng'**
  String get whClose;

  /// No description provided for @whRoleNameRequired.
  ///
  /// In vi, this message translates to:
  /// **'Cần nhập tên vai trò'**
  String get whRoleNameRequired;

  /// No description provided for @whUserFieldsRequired.
  ///
  /// In vi, this message translates to:
  /// **'Cần nhập email và mật khẩu ban đầu'**
  String get whUserFieldsRequired;

  /// No description provided for @whScopeTooltip.
  ///
  /// In vi, this message translates to:
  /// **'Lọc theo kho'**
  String get whScopeTooltip;

  /// No description provided for @whPickWarehouse.
  ///
  /// In vi, this message translates to:
  /// **'Chọn một kho ở thanh trên để xem'**
  String get whPickWarehouse;

  /// No description provided for @whColStockInWarehouse.
  ///
  /// In vi, this message translates to:
  /// **'Tồn'**
  String get whColStockInWarehouse;

  /// No description provided for @whNavExcel.
  ///
  /// In vi, this message translates to:
  /// **'Xuất / Nhập Excel'**
  String get whNavExcel;

  /// No description provided for @whExcelExportTitle.
  ///
  /// In vi, this message translates to:
  /// **'Xuất dữ liệu'**
  String get whExcelExportTitle;

  /// No description provided for @whExcelExportButton.
  ///
  /// In vi, this message translates to:
  /// **'Xuất Excel'**
  String get whExcelExportButton;

  /// No description provided for @whExcelImportTitle.
  ///
  /// In vi, this message translates to:
  /// **'Nhập dữ liệu'**
  String get whExcelImportTitle;

  /// No description provided for @whExcelTemplate.
  ///
  /// In vi, this message translates to:
  /// **'Tải file mẫu'**
  String get whExcelTemplate;

  /// No description provided for @whExcelPick.
  ///
  /// In vi, this message translates to:
  /// **'Chọn file'**
  String get whExcelPick;

  /// No description provided for @whExcelNoFile.
  ///
  /// In vi, this message translates to:
  /// **'Chưa chọn file'**
  String get whExcelNoFile;

  /// No description provided for @whExcelPreviewButton.
  ///
  /// In vi, this message translates to:
  /// **'Xem trước'**
  String get whExcelPreviewButton;

  /// No description provided for @whExcelPreviewTitle.
  ///
  /// In vi, this message translates to:
  /// **'Xem trước khi nhập'**
  String get whExcelPreviewTitle;

  /// No description provided for @whExcelImportButton.
  ///
  /// In vi, this message translates to:
  /// **'Nhập'**
  String get whExcelImportButton;

  /// No description provided for @whExcelHistory.
  ///
  /// In vi, this message translates to:
  /// **'Lịch sử'**
  String get whExcelHistory;

  /// No description provided for @whExcelHistoryEmpty.
  ///
  /// In vi, this message translates to:
  /// **'Chưa có lần xuất / nhập nào'**
  String get whExcelHistoryEmpty;

  /// No description provided for @whExcelExported.
  ///
  /// In vi, this message translates to:
  /// **'Đã xuất'**
  String get whExcelExported;

  /// No description provided for @whExcelDownloadResult.
  ///
  /// In vi, this message translates to:
  /// **'Tải file kết quả'**
  String get whExcelDownloadResult;

  /// No description provided for @whExcelDownload.
  ///
  /// In vi, this message translates to:
  /// **'Tải lại'**
  String get whExcelDownload;

  /// No description provided for @whExcelNoTypes.
  ///
  /// In vi, this message translates to:
  /// **'Tài khoản này chưa có quyền xuất / nhập dữ liệu Kho'**
  String get whExcelNoTypes;

  /// No description provided for @whExcelActionCreate.
  ///
  /// In vi, this message translates to:
  /// **'Thêm mới'**
  String get whExcelActionCreate;

  /// No description provided for @whExcelActionUpdate.
  ///
  /// In vi, this message translates to:
  /// **'Cập nhật'**
  String get whExcelActionUpdate;

  /// No description provided for @whExcelActionNoChange.
  ///
  /// In vi, this message translates to:
  /// **'Không đổi'**
  String get whExcelActionNoChange;

  /// No description provided for @whExcelActionWarn.
  ///
  /// In vi, this message translates to:
  /// **'Cảnh báo'**
  String get whExcelActionWarn;

  /// No description provided for @whExcelActionError.
  ///
  /// In vi, this message translates to:
  /// **'Lỗi'**
  String get whExcelActionError;

  /// No description provided for @whExcelRow.
  ///
  /// In vi, this message translates to:
  /// **'Dòng'**
  String get whExcelRow;

  /// No description provided for @whExcelKindExport.
  ///
  /// In vi, this message translates to:
  /// **'Xuất'**
  String get whExcelKindExport;

  /// No description provided for @whExcelKindImport.
  ///
  /// In vi, this message translates to:
  /// **'Nhập'**
  String get whExcelKindImport;

  /// No description provided for @whExcelType_wh_item.
  ///
  /// In vi, this message translates to:
  /// **'Hàng hoá'**
  String get whExcelType_wh_item;

  /// No description provided for @whExcelType_wh_warehouse.
  ///
  /// In vi, this message translates to:
  /// **'Kho'**
  String get whExcelType_wh_warehouse;

  /// No description provided for @whExcelType_wh_template_item.
  ///
  /// In vi, this message translates to:
  /// **'Hàng trong mẫu phiếu'**
  String get whExcelType_wh_template_item;

  /// No description provided for @whExcelType_wh_voucher_line.
  ///
  /// In vi, this message translates to:
  /// **'Dòng phiếu'**
  String get whExcelType_wh_voucher_line;

  /// No description provided for @whPerm_EXCEL_EXPORT.
  ///
  /// In vi, this message translates to:
  /// **'Xuất dữ liệu ra Excel'**
  String get whPerm_EXCEL_EXPORT;

  /// No description provided for @whPerm_EXCEL_IMPORT.
  ///
  /// In vi, this message translates to:
  /// **'Nhập dữ liệu từ Excel'**
  String get whPerm_EXCEL_IMPORT;

  /// No description provided for @whExcelResult.
  ///
  /// In vi, this message translates to:
  /// **'Thành công {ok} · Lỗi {error} · Bỏ qua {skip}'**
  String whExcelResult(int ok, int error, int skip);

  /// No description provided for @whExcelActionMerge.
  ///
  /// In vi, this message translates to:
  /// **'Thêm / cập nhật'**
  String get whExcelActionMerge;

  /// No description provided for @whExcelActionDelete.
  ///
  /// In vi, this message translates to:
  /// **'Xoá'**
  String get whExcelActionDelete;

  /// No description provided for @whExcelActionReplace.
  ///
  /// In vi, this message translates to:
  /// **'Thay thế'**
  String get whExcelActionReplace;

  /// No description provided for @whExcelNoChanges.
  ///
  /// In vi, this message translates to:
  /// **'Không có thay đổi nào so với dữ liệu hiện tại'**
  String get whExcelNoChanges;

  /// No description provided for @whExcelType_wh_bom.
  ///
  /// In vi, this message translates to:
  /// **'Định mức'**
  String get whExcelType_wh_bom;

  /// No description provided for @whExcelType_wh_item_code.
  ///
  /// In vi, this message translates to:
  /// **'Mã phụ (nhà cung cấp, mã vạch)'**
  String get whExcelType_wh_item_code;

  /// No description provided for @whExcelType_wh_template.
  ///
  /// In vi, this message translates to:
  /// **'Mẫu phiếu'**
  String get whExcelType_wh_template;

  /// No description provided for @whItemsEmpty.
  ///
  /// In vi, this message translates to:
  /// **'Chưa có hàng hoá'**
  String get whItemsEmpty;

  /// No description provided for @whItemAdd.
  ///
  /// In vi, this message translates to:
  /// **'Thêm hàng'**
  String get whItemAdd;

  /// No description provided for @whItemEditTitle.
  ///
  /// In vi, this message translates to:
  /// **'Sửa hàng'**
  String get whItemEditTitle;

  /// No description provided for @whItemNewTitle.
  ///
  /// In vi, this message translates to:
  /// **'Thêm hàng'**
  String get whItemNewTitle;

  /// No description provided for @whFieldCode.
  ///
  /// In vi, this message translates to:
  /// **'Mã nội bộ'**
  String get whFieldCode;

  /// No description provided for @whFieldName.
  ///
  /// In vi, this message translates to:
  /// **'Tên'**
  String get whFieldName;

  /// No description provided for @whFieldUnit.
  ///
  /// In vi, this message translates to:
  /// **'Đơn vị'**
  String get whFieldUnit;

  /// No description provided for @whFieldGroup.
  ///
  /// In vi, this message translates to:
  /// **'Nhóm hàng'**
  String get whFieldGroup;

  /// No description provided for @whFieldKind.
  ///
  /// In vi, this message translates to:
  /// **'Loại'**
  String get whFieldKind;

  /// No description provided for @whFieldMinStock.
  ///
  /// In vi, this message translates to:
  /// **'Mức tồn tối thiểu'**
  String get whFieldMinStock;

  /// No description provided for @whFieldPurchasePrice.
  ///
  /// In vi, this message translates to:
  /// **'Giá nhập mặc định'**
  String get whFieldPurchasePrice;

  /// No description provided for @whFieldDescription.
  ///
  /// In vi, this message translates to:
  /// **'Mô tả ngắn'**
  String get whFieldDescription;

  /// No description provided for @whFieldNote.
  ///
  /// In vi, this message translates to:
  /// **'Ghi chú'**
  String get whFieldNote;

  /// No description provided for @whFieldQuantity.
  ///
  /// In vi, this message translates to:
  /// **'Số lượng'**
  String get whFieldQuantity;

  /// No description provided for @whItemOtherCodes.
  ///
  /// In vi, this message translates to:
  /// **'Mã khác'**
  String get whItemOtherCodes;

  /// No description provided for @whCodeAdd.
  ///
  /// In vi, this message translates to:
  /// **'Thêm mã'**
  String get whCodeAdd;

  /// No description provided for @whCodeSupplier.
  ///
  /// In vi, this message translates to:
  /// **'Mã nhà cung cấp'**
  String get whCodeSupplier;

  /// No description provided for @whCodeBarcode.
  ///
  /// In vi, this message translates to:
  /// **'Mã vạch'**
  String get whCodeBarcode;

  /// No description provided for @whFieldSupplierName.
  ///
  /// In vi, this message translates to:
  /// **'Nhà cung cấp'**
  String get whFieldSupplierName;

  /// No description provided for @whItemBom.
  ///
  /// In vi, this message translates to:
  /// **'Định mức vật tư (cho 1 thành phẩm)'**
  String get whItemBom;

  /// No description provided for @whBomAdd.
  ///
  /// In vi, this message translates to:
  /// **'Thêm vật tư vào định mức'**
  String get whBomAdd;

  /// No description provided for @whItemHasBom.
  ///
  /// In vi, this message translates to:
  /// **'Có định mức'**
  String get whItemHasBom;

  /// No description provided for @whItemNoBom.
  ///
  /// In vi, this message translates to:
  /// **'Không định mức'**
  String get whItemNoBom;

  /// No description provided for @whItemOwnStock.
  ///
  /// In vi, this message translates to:
  /// **'Có tồn riêng'**
  String get whItemOwnStock;

  /// No description provided for @whShowInactive.
  ///
  /// In vi, this message translates to:
  /// **'Hiện cả hàng ngừng dùng'**
  String get whShowInactive;

  /// No description provided for @whInactiveLabel.
  ///
  /// In vi, this message translates to:
  /// **'Ngừng dùng'**
  String get whInactiveLabel;

  /// No description provided for @whActivate.
  ///
  /// In vi, this message translates to:
  /// **'Dùng lại'**
  String get whActivate;

  /// No description provided for @whDeactivate.
  ///
  /// In vi, this message translates to:
  /// **'Ngừng dùng'**
  String get whDeactivate;

  /// No description provided for @whSaved.
  ///
  /// In vi, this message translates to:
  /// **'Đã lưu'**
  String get whSaved;

  /// No description provided for @whRequiredFields.
  ///
  /// In vi, this message translates to:
  /// **'Cần nhập mã, tên và đơn vị'**
  String get whRequiredFields;

  /// No description provided for @whColMinStock.
  ///
  /// In vi, this message translates to:
  /// **'Tồn tối thiểu'**
  String get whColMinStock;

  /// No description provided for @whAppTitle.
  ///
  /// In vi, this message translates to:
  /// **'Warehouse'**
  String get whAppTitle;

  /// No description provided for @whProfileCompany.
  ///
  /// In vi, this message translates to:
  /// **'Công ty'**
  String get whProfileCompany;

  /// No description provided for @whPasswordChanged.
  ///
  /// In vi, this message translates to:
  /// **'Đã đổi mật khẩu'**
  String get whPasswordChanged;

  /// No description provided for @whTwoFactorOn.
  ///
  /// In vi, this message translates to:
  /// **'Đang bật'**
  String get whTwoFactorOn;

  /// No description provided for @whTwoFactorOff.
  ///
  /// In vi, this message translates to:
  /// **'Chưa bật'**
  String get whTwoFactorOff;

  /// No description provided for @whTwoFactorDisable.
  ///
  /// In vi, this message translates to:
  /// **'Tắt xác thực 2 lớp'**
  String get whTwoFactorDisable;

  /// No description provided for @whAppearanceTitle.
  ///
  /// In vi, this message translates to:
  /// **'Giao diện'**
  String get whAppearanceTitle;

  /// No description provided for @whAppearanceSystem.
  ///
  /// In vi, this message translates to:
  /// **'Theo máy'**
  String get whAppearanceSystem;

  /// No description provided for @whAppearanceLight.
  ///
  /// In vi, this message translates to:
  /// **'Sáng'**
  String get whAppearanceLight;

  /// No description provided for @whAppearanceDark.
  ///
  /// In vi, this message translates to:
  /// **'Tối'**
  String get whAppearanceDark;

  /// No description provided for @whNavDashboard.
  ///
  /// In vi, this message translates to:
  /// **'Tổng quan'**
  String get whNavDashboard;

  /// No description provided for @whNavItems.
  ///
  /// In vi, this message translates to:
  /// **'Hàng hoá'**
  String get whNavItems;

  /// No description provided for @whNavWarehouses.
  ///
  /// In vi, this message translates to:
  /// **'Kho'**
  String get whNavWarehouses;

  /// No description provided for @whNavVouchers.
  ///
  /// In vi, this message translates to:
  /// **'Phiếu'**
  String get whNavVouchers;

  /// No description provided for @whNavStock.
  ///
  /// In vi, this message translates to:
  /// **'Tồn kho'**
  String get whNavStock;

  /// No description provided for @whNavUsage.
  ///
  /// In vi, this message translates to:
  /// **'Mức dùng thực tế'**
  String get whNavUsage;

  /// No description provided for @whNavTemplates.
  ///
  /// In vi, this message translates to:
  /// **'Mẫu phiếu'**
  String get whNavTemplates;

  /// No description provided for @whNavProfile.
  ///
  /// In vi, this message translates to:
  /// **'Thông tin cá nhân'**
  String get whNavProfile;

  /// No description provided for @whMenu.
  ///
  /// In vi, this message translates to:
  /// **'Menu'**
  String get whMenu;

  /// No description provided for @whNavGroupCatalog.
  ///
  /// In vi, this message translates to:
  /// **'Danh mục'**
  String get whNavGroupCatalog;

  /// No description provided for @whNavGroupDocs.
  ///
  /// In vi, this message translates to:
  /// **'Nghiệp vụ'**
  String get whNavGroupDocs;

  /// No description provided for @whNavGroupReports.
  ///
  /// In vi, this message translates to:
  /// **'Tồn kho & báo cáo'**
  String get whNavGroupReports;

  /// No description provided for @whComingSoon.
  ///
  /// In vi, this message translates to:
  /// **'Đang xây dựng'**
  String get whComingSoon;

  /// No description provided for @whNoPermission.
  ///
  /// In vi, this message translates to:
  /// **'Bạn không có quyền xem màn hình này'**
  String get whNoPermission;

  /// No description provided for @whLanguage.
  ///
  /// In vi, this message translates to:
  /// **'Ngôn ngữ'**
  String get whLanguage;

  /// No description provided for @whLoadError.
  ///
  /// In vi, this message translates to:
  /// **'Không tải được dữ liệu'**
  String get whLoadError;

  /// No description provided for @whRetry.
  ///
  /// In vi, this message translates to:
  /// **'Thử lại'**
  String get whRetry;

  /// No description provided for @whRowsOf.
  ///
  /// In vi, this message translates to:
  /// **'{count} dòng'**
  String whRowsOf(int count);

  /// No description provided for @whSearchItemHint.
  ///
  /// In vi, this message translates to:
  /// **'Tìm hàng theo mã hoặc tên…'**
  String get whSearchItemHint;

  /// No description provided for @whScanBarcode.
  ///
  /// In vi, this message translates to:
  /// **'Quét mã vạch'**
  String get whScanBarcode;

  /// No description provided for @whNoResults.
  ///
  /// In vi, this message translates to:
  /// **'Không có kết quả'**
  String get whNoResults;

  /// No description provided for @whPickerTitle.
  ///
  /// In vi, this message translates to:
  /// **'Chọn hàng'**
  String get whPickerTitle;

  /// No description provided for @whPickerGroupAll.
  ///
  /// In vi, this message translates to:
  /// **'Tất cả nhóm'**
  String get whPickerGroupAll;

  /// No description provided for @whKindAll.
  ///
  /// In vi, this message translates to:
  /// **'Tất cả loại'**
  String get whKindAll;

  /// No description provided for @whKindProduct.
  ///
  /// In vi, this message translates to:
  /// **'Thành phẩm'**
  String get whKindProduct;

  /// No description provided for @whKindItem.
  ///
  /// In vi, this message translates to:
  /// **'Vật tư'**
  String get whKindItem;

  /// No description provided for @whPickerSelected.
  ///
  /// In vi, this message translates to:
  /// **'Đã chọn {count} hàng'**
  String whPickerSelected(int count);

  /// No description provided for @whPickerAdd.
  ///
  /// In vi, this message translates to:
  /// **'Thêm {count} hàng'**
  String whPickerAdd(int count);

  /// No description provided for @whPageOf.
  ///
  /// In vi, this message translates to:
  /// **'Trang {page} / {pages}'**
  String whPageOf(int page, int pages);

  /// No description provided for @whColCode.
  ///
  /// In vi, this message translates to:
  /// **'Mã'**
  String get whColCode;

  /// No description provided for @whColName.
  ///
  /// In vi, this message translates to:
  /// **'Tên'**
  String get whColName;

  /// No description provided for @whColUnit.
  ///
  /// In vi, this message translates to:
  /// **'Đơn vị'**
  String get whColUnit;

  /// No description provided for @whColStock.
  ///
  /// In vi, this message translates to:
  /// **'Tồn kho'**
  String get whColStock;

  /// No description provided for @whColGroup.
  ///
  /// In vi, this message translates to:
  /// **'Nhóm'**
  String get whColGroup;

  /// No description provided for @whCancel.
  ///
  /// In vi, this message translates to:
  /// **'Huỷ'**
  String get whCancel;

  /// No description provided for @whTotalItems.
  ///
  /// In vi, this message translates to:
  /// **'{count} hàng'**
  String whTotalItems(int count);

  /// No description provided for @whDocReceipt.
  ///
  /// In vi, this message translates to:
  /// **'Phiếu nhập'**
  String get whDocReceipt;

  /// No description provided for @whDocIssue.
  ///
  /// In vi, this message translates to:
  /// **'Phiếu xuất'**
  String get whDocIssue;

  /// No description provided for @whDocTransfer.
  ///
  /// In vi, this message translates to:
  /// **'Phiếu chuyển kho'**
  String get whDocTransfer;

  /// No description provided for @whDocCount.
  ///
  /// In vi, this message translates to:
  /// **'Phiếu tồn'**
  String get whDocCount;

  /// No description provided for @whDocShortReceipt.
  ///
  /// In vi, this message translates to:
  /// **'Nhập'**
  String get whDocShortReceipt;

  /// No description provided for @whDocShortIssue.
  ///
  /// In vi, this message translates to:
  /// **'Xuất'**
  String get whDocShortIssue;

  /// No description provided for @whDocShortTransfer.
  ///
  /// In vi, this message translates to:
  /// **'Chuyển'**
  String get whDocShortTransfer;

  /// No description provided for @whDocShortCount.
  ///
  /// In vi, this message translates to:
  /// **'Tồn'**
  String get whDocShortCount;

  /// No description provided for @whStatusDraft.
  ///
  /// In vi, this message translates to:
  /// **'Nháp'**
  String get whStatusDraft;

  /// No description provided for @whStatusPosted.
  ///
  /// In vi, this message translates to:
  /// **'Đã ghi sổ'**
  String get whStatusPosted;

  /// No description provided for @whStatusCancelled.
  ///
  /// In vi, this message translates to:
  /// **'Đã huỷ'**
  String get whStatusCancelled;

  /// No description provided for @whAllWarehouses.
  ///
  /// In vi, this message translates to:
  /// **'Tất cả kho'**
  String get whAllWarehouses;

  /// No description provided for @whFrom.
  ///
  /// In vi, this message translates to:
  /// **'Từ ngày'**
  String get whFrom;

  /// No description provided for @whTo.
  ///
  /// In vi, this message translates to:
  /// **'Đến ngày'**
  String get whTo;

  /// No description provided for @whColDate.
  ///
  /// In vi, this message translates to:
  /// **'Ngày'**
  String get whColDate;

  /// No description provided for @whColDocNo.
  ///
  /// In vi, this message translates to:
  /// **'Số phiếu'**
  String get whColDocNo;

  /// No description provided for @whColStatus.
  ///
  /// In vi, this message translates to:
  /// **'Tình trạng'**
  String get whColStatus;

  /// No description provided for @whStockEmpty.
  ///
  /// In vi, this message translates to:
  /// **'Chưa có tồn kho'**
  String get whStockEmpty;

  /// No description provided for @whGroupByItem.
  ///
  /// In vi, this message translates to:
  /// **'Gộp theo hàng'**
  String get whGroupByItem;

  /// No description provided for @whColumns.
  ///
  /// In vi, this message translates to:
  /// **'Cột'**
  String get whColumns;

  /// No description provided for @whColAvgCost.
  ///
  /// In vi, this message translates to:
  /// **'Giá vốn'**
  String get whColAvgCost;

  /// No description provided for @whColValue.
  ///
  /// In vi, this message translates to:
  /// **'Trị giá'**
  String get whColValue;

  /// No description provided for @whColQuantity.
  ///
  /// In vi, this message translates to:
  /// **'Số lượng'**
  String get whColQuantity;

  /// No description provided for @whColWarehouse.
  ///
  /// In vi, this message translates to:
  /// **'Kho'**
  String get whColWarehouse;

  /// No description provided for @whColKind.
  ///
  /// In vi, this message translates to:
  /// **'Loại hàng'**
  String get whColKind;

  /// No description provided for @whColMinStatus.
  ///
  /// In vi, this message translates to:
  /// **'Mức tối thiểu'**
  String get whColMinStatus;

  /// No description provided for @whStatusOk.
  ///
  /// In vi, this message translates to:
  /// **'Bình thường'**
  String get whStatusOk;

  /// No description provided for @whStatusBelowMin.
  ///
  /// In vi, this message translates to:
  /// **'Dưới mức'**
  String get whStatusBelowMin;

  /// No description provided for @whStatusNegative.
  ///
  /// In vi, this message translates to:
  /// **'Đang âm'**
  String get whStatusNegative;

  /// No description provided for @whFilterAll.
  ///
  /// In vi, this message translates to:
  /// **'Tất cả'**
  String get whFilterAll;

  /// No description provided for @whFilterBelowMin.
  ///
  /// In vi, this message translates to:
  /// **'Dưới mức tối thiểu'**
  String get whFilterBelowMin;

  /// No description provided for @whFilterNegative.
  ///
  /// In vi, this message translates to:
  /// **'Đang âm'**
  String get whFilterNegative;

  /// No description provided for @whOpenLedger.
  ///
  /// In vi, this message translates to:
  /// **'Xem thẻ kho'**
  String get whOpenLedger;

  /// No description provided for @whLedgerTitle.
  ///
  /// In vi, this message translates to:
  /// **'Thẻ kho'**
  String get whLedgerTitle;

  /// No description provided for @whLedgerOpening.
  ///
  /// In vi, this message translates to:
  /// **'Tồn đầu kỳ'**
  String get whLedgerOpening;

  /// No description provided for @whLedgerClosing.
  ///
  /// In vi, this message translates to:
  /// **'Tồn cuối kỳ'**
  String get whLedgerClosing;

  /// No description provided for @whColDescription.
  ///
  /// In vi, this message translates to:
  /// **'Diễn giải'**
  String get whColDescription;

  /// No description provided for @whColIn.
  ///
  /// In vi, this message translates to:
  /// **'Nhập'**
  String get whColIn;

  /// No description provided for @whColOut.
  ///
  /// In vi, this message translates to:
  /// **'Xuất'**
  String get whColOut;

  /// No description provided for @whColBalance.
  ///
  /// In vi, this message translates to:
  /// **'Tồn sau'**
  String get whColBalance;

  /// No description provided for @whColUnitPrice.
  ///
  /// In vi, this message translates to:
  /// **'Đơn giá'**
  String get whColUnitPrice;

  /// No description provided for @whColPostedBy.
  ///
  /// In vi, this message translates to:
  /// **'Người ghi sổ'**
  String get whColPostedBy;

  /// No description provided for @whForProduct.
  ///
  /// In vi, this message translates to:
  /// **'xuất cho {product}'**
  String whForProduct(String product);

  /// No description provided for @whPickItemFirst.
  ///
  /// In vi, this message translates to:
  /// **'Chọn một hàng để xem thẻ kho'**
  String get whPickItemFirst;

  /// No description provided for @whUsageTitle.
  ///
  /// In vi, this message translates to:
  /// **'Mức dùng thực tế'**
  String get whUsageTitle;

  /// No description provided for @whGroupDay.
  ///
  /// In vi, this message translates to:
  /// **'Ngày'**
  String get whGroupDay;

  /// No description provided for @whGroupWeek.
  ///
  /// In vi, this message translates to:
  /// **'Tuần'**
  String get whGroupWeek;

  /// No description provided for @whGroupMonth.
  ///
  /// In vi, this message translates to:
  /// **'Tháng'**
  String get whGroupMonth;

  /// No description provided for @whGroupQuarter.
  ///
  /// In vi, this message translates to:
  /// **'Quý'**
  String get whGroupQuarter;

  /// No description provided for @whGroupYear.
  ///
  /// In vi, this message translates to:
  /// **'Năm'**
  String get whGroupYear;

  /// No description provided for @whGroupBy.
  ///
  /// In vi, this message translates to:
  /// **'Nhóm theo'**
  String get whGroupBy;

  /// No description provided for @whColCountOpening.
  ///
  /// In vi, this message translates to:
  /// **'Đếm đầu kỳ'**
  String get whColCountOpening;

  /// No description provided for @whColReceived.
  ///
  /// In vi, this message translates to:
  /// **'Nhập thêm'**
  String get whColReceived;

  /// No description provided for @whColCountClosing.
  ///
  /// In vi, this message translates to:
  /// **'Đếm cuối kỳ'**
  String get whColCountClosing;

  /// No description provided for @whColActualUsage.
  ///
  /// In vi, this message translates to:
  /// **'Dùng thực tế'**
  String get whColActualUsage;

  /// No description provided for @whColRecorded.
  ///
  /// In vi, this message translates to:
  /// **'Đã ghi nhận'**
  String get whColRecorded;

  /// No description provided for @whColUnrecorded.
  ///
  /// In vi, this message translates to:
  /// **'Chưa ghi nhận'**
  String get whColUnrecorded;

  /// No description provided for @whColWarning.
  ///
  /// In vi, this message translates to:
  /// **'Cảnh báo'**
  String get whColWarning;

  /// No description provided for @whWarnNegative.
  ///
  /// In vi, this message translates to:
  /// **'Tồn tăng, không có phiếu nhập'**
  String get whWarnNegative;

  /// No description provided for @whWarnUnrecorded.
  ///
  /// In vi, this message translates to:
  /// **'Chưa ghi nhận lớn'**
  String get whWarnUnrecorded;

  /// No description provided for @whWarnNoCount.
  ///
  /// In vi, this message translates to:
  /// **'Chưa đủ số đếm'**
  String get whWarnNoCount;

  /// No description provided for @whOnlyWarnings.
  ///
  /// In vi, this message translates to:
  /// **'Chỉ cảnh báo'**
  String get whOnlyWarnings;

  /// No description provided for @whUsageEmpty.
  ///
  /// In vi, this message translates to:
  /// **'Chưa có số đếm trong kỳ'**
  String get whUsageEmpty;

  /// No description provided for @whDashItems.
  ///
  /// In vi, this message translates to:
  /// **'Mặt hàng'**
  String get whDashItems;

  /// No description provided for @whDashWarehouses.
  ///
  /// In vi, this message translates to:
  /// **'Kho'**
  String get whDashWarehouses;

  /// No description provided for @whDashDrafts.
  ///
  /// In vi, this message translates to:
  /// **'Phiếu nháp chờ ghi sổ'**
  String get whDashDrafts;

  /// No description provided for @whDashBelowMin.
  ///
  /// In vi, this message translates to:
  /// **'Dưới mức tối thiểu'**
  String get whDashBelowMin;

  /// No description provided for @whDashNegative.
  ///
  /// In vi, this message translates to:
  /// **'Đang âm'**
  String get whDashNegative;

  /// No description provided for @whDashNothing.
  ///
  /// In vi, this message translates to:
  /// **'Không có'**
  String get whDashNothing;

  /// No description provided for @whTemplateAdd.
  ///
  /// In vi, this message translates to:
  /// **'Thêm mẫu'**
  String get whTemplateAdd;

  /// No description provided for @whTemplateNewTitle.
  ///
  /// In vi, this message translates to:
  /// **'Thêm mẫu phiếu'**
  String get whTemplateNewTitle;

  /// No description provided for @whTemplatesEmpty.
  ///
  /// In vi, this message translates to:
  /// **'Chưa có mẫu phiếu'**
  String get whTemplatesEmpty;

  /// No description provided for @whTemplateName.
  ///
  /// In vi, this message translates to:
  /// **'Tên mẫu'**
  String get whTemplateName;

  /// No description provided for @whTemplateDescription.
  ///
  /// In vi, this message translates to:
  /// **'Mô tả'**
  String get whTemplateDescription;

  /// No description provided for @whTemplateDocType.
  ///
  /// In vi, this message translates to:
  /// **'Loại phiếu'**
  String get whTemplateDocType;

  /// No description provided for @whTemplateItems.
  ///
  /// In vi, this message translates to:
  /// **'Hàng'**
  String get whTemplateItems;

  /// No description provided for @whTemplateFields.
  ///
  /// In vi, this message translates to:
  /// **'Trường'**
  String get whTemplateFields;

  /// No description provided for @whTemplateInfo.
  ///
  /// In vi, this message translates to:
  /// **'Thông tin'**
  String get whTemplateInfo;

  /// No description provided for @whTemplateItemCount.
  ///
  /// In vi, this message translates to:
  /// **'{n} hàng'**
  String whTemplateItemCount(int n);

  /// No description provided for @whTemplateFieldCount.
  ///
  /// In vi, this message translates to:
  /// **'{n} trường'**
  String whTemplateFieldCount(int n);

  /// No description provided for @whTemplateActive.
  ///
  /// In vi, this message translates to:
  /// **'Đang dùng'**
  String get whTemplateActive;

  /// No description provided for @whTemplateClone.
  ///
  /// In vi, this message translates to:
  /// **'Nhân bản'**
  String get whTemplateClone;

  /// No description provided for @whTemplateDelete.
  ///
  /// In vi, this message translates to:
  /// **'Xoá mẫu'**
  String get whTemplateDelete;

  /// No description provided for @whTemplateDeleteConfirm.
  ///
  /// In vi, this message translates to:
  /// **'Xoá mẫu phiếu này? Phiếu đã lập từ mẫu vẫn giữ nguyên.'**
  String get whTemplateDeleteConfirm;

  /// No description provided for @whTemplateItemsEmpty.
  ///
  /// In vi, this message translates to:
  /// **'Mẫu chưa có hàng nào'**
  String get whTemplateItemsEmpty;

  /// No description provided for @whTemplateAddItems.
  ///
  /// In vi, this message translates to:
  /// **'Thêm hàng'**
  String get whTemplateAddItems;

  /// No description provided for @whTemplateRemoveItems.
  ///
  /// In vi, this message translates to:
  /// **'Bỏ khỏi mẫu'**
  String get whTemplateRemoveItems;

  /// No description provided for @whTemplateItemsAdded.
  ///
  /// In vi, this message translates to:
  /// **'Đã thêm {n} hàng'**
  String whTemplateItemsAdded(int n);

  /// No description provided for @whFieldAdd.
  ///
  /// In vi, this message translates to:
  /// **'Thêm trường'**
  String get whFieldAdd;

  /// No description provided for @whFieldEdit.
  ///
  /// In vi, this message translates to:
  /// **'Sửa trường'**
  String get whFieldEdit;

  /// No description provided for @whFieldsEmpty.
  ///
  /// In vi, this message translates to:
  /// **'Chưa có trường tuỳ chọn'**
  String get whFieldsEmpty;

  /// No description provided for @whFieldScope.
  ///
  /// In vi, this message translates to:
  /// **'Vị trí'**
  String get whFieldScope;

  /// No description provided for @whFieldScopeHeader.
  ///
  /// In vi, this message translates to:
  /// **'Đầu phiếu'**
  String get whFieldScopeHeader;

  /// No description provided for @whFieldScopeLine.
  ///
  /// In vi, this message translates to:
  /// **'Dòng hàng'**
  String get whFieldScopeLine;

  /// No description provided for @whFieldKey.
  ///
  /// In vi, this message translates to:
  /// **'Mã trường'**
  String get whFieldKey;

  /// No description provided for @whFieldLabel.
  ///
  /// In vi, this message translates to:
  /// **'Nhãn (tiếng Việt)'**
  String get whFieldLabel;

  /// No description provided for @whFieldLabelEn.
  ///
  /// In vi, this message translates to:
  /// **'Nhãn (tiếng Anh)'**
  String get whFieldLabelEn;

  /// No description provided for @whFieldType.
  ///
  /// In vi, this message translates to:
  /// **'Kiểu dữ liệu'**
  String get whFieldType;

  /// No description provided for @whFieldTypeText.
  ///
  /// In vi, this message translates to:
  /// **'Văn bản'**
  String get whFieldTypeText;

  /// No description provided for @whFieldTypeNumber.
  ///
  /// In vi, this message translates to:
  /// **'Số'**
  String get whFieldTypeNumber;

  /// No description provided for @whFieldTypeDate.
  ///
  /// In vi, this message translates to:
  /// **'Ngày'**
  String get whFieldTypeDate;

  /// No description provided for @whFieldTypeSelect.
  ///
  /// In vi, this message translates to:
  /// **'Lựa chọn'**
  String get whFieldTypeSelect;

  /// No description provided for @whFieldTypeBoolean.
  ///
  /// In vi, this message translates to:
  /// **'Có / không'**
  String get whFieldTypeBoolean;

  /// No description provided for @whFieldRequired.
  ///
  /// In vi, this message translates to:
  /// **'Bắt buộc'**
  String get whFieldRequired;

  /// No description provided for @whFieldShowInPrint.
  ///
  /// In vi, this message translates to:
  /// **'In ra phiếu'**
  String get whFieldShowInPrint;

  /// No description provided for @whFieldFilter.
  ///
  /// In vi, this message translates to:
  /// **'Cho lọc'**
  String get whFieldFilter;

  /// No description provided for @whFieldOptions.
  ///
  /// In vi, this message translates to:
  /// **'Các lựa chọn (mỗi dòng: giá trị|nhãn)'**
  String get whFieldOptions;

  /// No description provided for @whFieldMoveUp.
  ///
  /// In vi, this message translates to:
  /// **'Lên'**
  String get whFieldMoveUp;

  /// No description provided for @whFieldMoveDown.
  ///
  /// In vi, this message translates to:
  /// **'Xuống'**
  String get whFieldMoveDown;

  /// No description provided for @whTemplateSaved.
  ///
  /// In vi, this message translates to:
  /// **'Đã lưu mẫu'**
  String get whTemplateSaved;

  /// No description provided for @whTemplateUnsaved.
  ///
  /// In vi, this message translates to:
  /// **'Có thay đổi chưa lưu'**
  String get whTemplateUnsaved;

  /// No description provided for @whTemplateCodeNameRequired.
  ///
  /// In vi, this message translates to:
  /// **'Cần nhập mã và tên mẫu'**
  String get whTemplateCodeNameRequired;

  /// No description provided for @whVouchersEmpty.
  ///
  /// In vi, this message translates to:
  /// **'Chưa có phiếu'**
  String get whVouchersEmpty;

  /// No description provided for @whVoucherNew.
  ///
  /// In vi, this message translates to:
  /// **'Lập phiếu'**
  String get whVoucherNew;

  /// No description provided for @whVoucherNewTitle.
  ///
  /// In vi, this message translates to:
  /// **'Lập phiếu mới'**
  String get whVoucherNewTitle;

  /// No description provided for @whVoucherType.
  ///
  /// In vi, this message translates to:
  /// **'Loại phiếu'**
  String get whVoucherType;

  /// No description provided for @whVoucherWarehouse.
  ///
  /// In vi, this message translates to:
  /// **'Kho'**
  String get whVoucherWarehouse;

  /// No description provided for @whVoucherFromWarehouse.
  ///
  /// In vi, this message translates to:
  /// **'Kho đi'**
  String get whVoucherFromWarehouse;

  /// No description provided for @whVoucherToWarehouse.
  ///
  /// In vi, this message translates to:
  /// **'Kho nhận'**
  String get whVoucherToWarehouse;

  /// No description provided for @whVoucherDate.
  ///
  /// In vi, this message translates to:
  /// **'Ngày phiếu'**
  String get whVoucherDate;

  /// No description provided for @whVoucherCounterparty.
  ///
  /// In vi, this message translates to:
  /// **'Đối tác / người nhận'**
  String get whVoucherCounterparty;

  /// No description provided for @whVoucherReason.
  ///
  /// In vi, this message translates to:
  /// **'Lý do'**
  String get whVoucherReason;

  /// No description provided for @whVoucherTemplate.
  ///
  /// In vi, this message translates to:
  /// **'Mẫu phiếu'**
  String get whVoucherTemplate;

  /// No description provided for @whNoTemplate.
  ///
  /// In vi, this message translates to:
  /// **'Không dùng mẫu'**
  String get whNoTemplate;

  /// No description provided for @whVoucherCreate.
  ///
  /// In vi, this message translates to:
  /// **'Tạo phiếu'**
  String get whVoucherCreate;

  /// No description provided for @whAllTypesFilter.
  ///
  /// In vi, this message translates to:
  /// **'Mọi loại phiếu'**
  String get whAllTypesFilter;

  /// No description provided for @whAllStatuses.
  ///
  /// In vi, this message translates to:
  /// **'Mọi trạng thái'**
  String get whAllStatuses;

  /// No description provided for @whColLines.
  ///
  /// In vi, this message translates to:
  /// **'Số dòng'**
  String get whColLines;

  /// No description provided for @whColCounterparty.
  ///
  /// In vi, this message translates to:
  /// **'Đối tác / lý do'**
  String get whColCounterparty;

  /// No description provided for @whPost.
  ///
  /// In vi, this message translates to:
  /// **'Ghi sổ'**
  String get whPost;

  /// No description provided for @whCancelVoucher.
  ///
  /// In vi, this message translates to:
  /// **'Huỷ phiếu'**
  String get whCancelVoucher;

  /// No description provided for @whDeleteVoucher.
  ///
  /// In vi, this message translates to:
  /// **'Xoá nháp'**
  String get whDeleteVoucher;

  /// No description provided for @whPrint.
  ///
  /// In vi, this message translates to:
  /// **'In phiếu'**
  String get whPrint;

  /// No description provided for @whConfirmPost.
  ///
  /// In vi, this message translates to:
  /// **'Ghi sổ phiếu này? Sau khi ghi sổ không sửa được.'**
  String get whConfirmPost;

  /// No description provided for @whConfirmCancel.
  ///
  /// In vi, this message translates to:
  /// **'Huỷ phiếu này? Hệ thống tạo phiếu đảo để trả lại tồn.'**
  String get whConfirmCancel;

  /// No description provided for @whConfirmDelete.
  ///
  /// In vi, this message translates to:
  /// **'Xoá phiếu nháp này?'**
  String get whConfirmDelete;

  /// No description provided for @whPostedOk.
  ///
  /// In vi, this message translates to:
  /// **'Đã ghi sổ'**
  String get whPostedOk;

  /// No description provided for @whCancelledOk.
  ///
  /// In vi, this message translates to:
  /// **'Đã huỷ phiếu'**
  String get whCancelledOk;

  /// No description provided for @whSummaryLines.
  ///
  /// In vi, this message translates to:
  /// **'{count} dòng'**
  String whSummaryLines(int count);

  /// No description provided for @whSummaryTotal.
  ///
  /// In vi, this message translates to:
  /// **'Tổng số lượng {total}'**
  String whSummaryTotal(String total);

  /// No description provided for @whSummaryNegative.
  ///
  /// In vi, this message translates to:
  /// **'{count} hàng sẽ âm tồn'**
  String whSummaryNegative(int count);

  /// No description provided for @whSummaryUncounted.
  ///
  /// In vi, this message translates to:
  /// **'{count} chưa nhập'**
  String whSummaryUncounted(int count);

  /// No description provided for @whOnlyUncounted.
  ///
  /// In vi, this message translates to:
  /// **'Chỉ chưa nhập'**
  String get whOnlyUncounted;

  /// No description provided for @whPickFromList.
  ///
  /// In vi, this message translates to:
  /// **'Chọn từ danh sách'**
  String get whPickFromList;

  /// No description provided for @whPasteExcel.
  ///
  /// In vi, this message translates to:
  /// **'Dán / Nhập từ Excel'**
  String get whPasteExcel;

  /// No description provided for @whPasteTitle.
  ///
  /// In vi, this message translates to:
  /// **'Dán dòng hàng'**
  String get whPasteTitle;

  /// No description provided for @whPasteHint.
  ///
  /// In vi, this message translates to:
  /// **'Mỗi dòng: mã hàng, số lượng, đơn giá (nếu là phiếu nhập), cách nhau bằng Tab hoặc dấu phẩy'**
  String get whPasteHint;

  /// No description provided for @whPastePreview.
  ///
  /// In vi, this message translates to:
  /// **'Xem trước'**
  String get whPastePreview;

  /// No description provided for @whPasteApply.
  ///
  /// In vi, this message translates to:
  /// **'Thêm {count} dòng'**
  String whPasteApply(int count);

  /// No description provided for @whPasteOk.
  ///
  /// In vi, this message translates to:
  /// **'{count} hợp lệ'**
  String whPasteOk(int count);

  /// No description provided for @whPasteNotFound.
  ///
  /// In vi, this message translates to:
  /// **'{count} không thấy mã'**
  String whPasteNotFound(int count);

  /// No description provided for @whPasteAmbiguous.
  ///
  /// In vi, this message translates to:
  /// **'{count} trùng nghĩa'**
  String whPasteAmbiguous(int count);

  /// No description provided for @whPasteStatusOk.
  ///
  /// In vi, this message translates to:
  /// **'Khớp'**
  String get whPasteStatusOk;

  /// No description provided for @whPasteStatusNotFound.
  ///
  /// In vi, this message translates to:
  /// **'Không thấy mã'**
  String get whPasteStatusNotFound;

  /// No description provided for @whPasteStatusAmbiguous.
  ///
  /// In vi, this message translates to:
  /// **'Chọn một'**
  String get whPasteStatusAmbiguous;

  /// No description provided for @whPasteStatusInvalid.
  ///
  /// In vi, this message translates to:
  /// **'Không hợp lệ'**
  String get whPasteStatusInvalid;

  /// No description provided for @whColNote.
  ///
  /// In vi, this message translates to:
  /// **'Ghi chú'**
  String get whColNote;

  /// No description provided for @whColBookQty.
  ///
  /// In vi, this message translates to:
  /// **'Tồn sổ sách'**
  String get whColBookQty;

  /// No description provided for @whColCountedQty.
  ///
  /// In vi, this message translates to:
  /// **'Số đếm'**
  String get whColCountedQty;

  /// No description provided for @whVoucherReversalOf.
  ///
  /// In vi, this message translates to:
  /// **'Phiếu đảo của #{id}'**
  String whVoucherReversalOf(String id);

  /// No description provided for @whHeaderFields.
  ///
  /// In vi, this message translates to:
  /// **'Thông tin thêm'**
  String get whHeaderFields;

  /// No description provided for @whLinesAdded.
  ///
  /// In vi, this message translates to:
  /// **'Đã thêm {added}, cộng dồn {merged}'**
  String whLinesAdded(String added, String merged);

  /// No description provided for @whVoucherFromTemplate.
  ///
  /// In vi, this message translates to:
  /// **'Từ mẫu: {name}'**
  String whVoucherFromTemplate(String name);

  /// No description provided for @whWillBeNegative.
  ///
  /// In vi, this message translates to:
  /// **'Sẽ âm tồn'**
  String get whWillBeNegative;

  /// No description provided for @whAddLineHint.
  ///
  /// In vi, this message translates to:
  /// **'Gõ mã hoặc tên rồi chọn, hoặc quét mã vạch'**
  String get whAddLineHint;

  /// No description provided for @whLineDeleteTitle.
  ///
  /// In vi, this message translates to:
  /// **'Xoá dòng'**
  String get whLineDeleteTitle;

  /// No description provided for @whBackToList.
  ///
  /// In vi, this message translates to:
  /// **'Danh sách phiếu'**
  String get whBackToList;

  /// No description provided for @whPrintFailed.
  ///
  /// In vi, this message translates to:
  /// **'Chưa in được phiếu'**
  String get whPrintFailed;

  /// No description provided for @whWarehousesEmpty.
  ///
  /// In vi, this message translates to:
  /// **'Chưa có kho'**
  String get whWarehousesEmpty;

  /// No description provided for @whWarehouseAdd.
  ///
  /// In vi, this message translates to:
  /// **'Thêm kho'**
  String get whWarehouseAdd;

  /// No description provided for @whWarehouseNewTitle.
  ///
  /// In vi, this message translates to:
  /// **'Thêm kho'**
  String get whWarehouseNewTitle;

  /// No description provided for @whWarehouseEditTitle.
  ///
  /// In vi, this message translates to:
  /// **'Sửa kho'**
  String get whWarehouseEditTitle;

  /// No description provided for @whFieldAddress.
  ///
  /// In vi, this message translates to:
  /// **'Địa chỉ'**
  String get whFieldAddress;

  /// No description provided for @whFieldWarehouseType.
  ///
  /// In vi, this message translates to:
  /// **'Loại kho'**
  String get whFieldWarehouseType;

  /// No description provided for @whNoType.
  ///
  /// In vi, this message translates to:
  /// **'Không phân loại'**
  String get whNoType;

  /// No description provided for @whAllTypes.
  ///
  /// In vi, this message translates to:
  /// **'Mọi loại kho'**
  String get whAllTypes;

  /// No description provided for @whTypesManage.
  ///
  /// In vi, this message translates to:
  /// **'Loại kho'**
  String get whTypesManage;

  /// No description provided for @whTypeAdd.
  ///
  /// In vi, this message translates to:
  /// **'Thêm loại kho'**
  String get whTypeAdd;

  /// No description provided for @whTypeCode.
  ///
  /// In vi, this message translates to:
  /// **'Mã loại'**
  String get whTypeCode;

  /// No description provided for @whTypeName.
  ///
  /// In vi, this message translates to:
  /// **'Tên loại'**
  String get whTypeName;

  /// No description provided for @whMembers.
  ///
  /// In vi, this message translates to:
  /// **'Người được gán'**
  String get whMembers;

  /// No description provided for @whMembersTitle.
  ///
  /// In vi, this message translates to:
  /// **'Người được gán vào kho'**
  String get whMembersTitle;

  /// No description provided for @whMemberCount.
  ///
  /// In vi, this message translates to:
  /// **'{count} người'**
  String whMemberCount(int count);

  /// No description provided for @whColAddress.
  ///
  /// In vi, this message translates to:
  /// **'Địa chỉ'**
  String get whColAddress;

  /// No description provided for @whColType.
  ///
  /// In vi, this message translates to:
  /// **'Loại kho'**
  String get whColType;

  /// No description provided for @whUserSearch.
  ///
  /// In vi, this message translates to:
  /// **'Tìm tài khoản'**
  String get whUserSearch;
}

class _WarehouseLocalizationsDelegate
    extends LocalizationsDelegate<WarehouseLocalizations> {
  const _WarehouseLocalizationsDelegate();

  @override
  Future<WarehouseLocalizations> load(Locale locale) {
    return SynchronousFuture<WarehouseLocalizations>(
        lookupWarehouseLocalizations(locale));
  }

  @override
  bool isSupported(Locale locale) =>
      <String>['en', 'vi'].contains(locale.languageCode);

  @override
  bool shouldReload(_WarehouseLocalizationsDelegate old) => false;
}

WarehouseLocalizations lookupWarehouseLocalizations(Locale locale) {
  // Lookup logic when only language code is specified.
  switch (locale.languageCode) {
    case 'en':
      return WarehouseLocalizationsEn();
    case 'vi':
      return WarehouseLocalizationsVi();
  }

  throw FlutterError(
      'WarehouseLocalizations.delegate failed to load unsupported locale "$locale". This is likely '
      'an issue with the localizations generation tool. Please file an issue '
      'on GitHub with a reproducible sample app and the gen-l10n configuration '
      'that was used.');
}
