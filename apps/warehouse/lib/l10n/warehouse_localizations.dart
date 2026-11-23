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
