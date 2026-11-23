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
  /// **'Định mức vật tư (cho 1 sản phẩm)'**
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
  /// **'Kho'**
  String get whAppTitle;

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
  /// **'Cá nhân'**
  String get whNavProfile;

  /// No description provided for @whMenuSection.
  ///
  /// In vi, this message translates to:
  /// **'KHO'**
  String get whMenuSection;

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
  /// **'Sản phẩm'**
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

  /// No description provided for @whClose.
  ///
  /// In vi, this message translates to:
  /// **'Đóng'**
  String get whClose;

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
