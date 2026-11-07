import 'dart:async';

import 'package:flutter/foundation.dart';
import 'package:flutter/widgets.dart';
import 'package:flutter_localizations/flutter_localizations.dart';
import 'package:intl/intl.dart' as intl;

import 'core_localizations_en.dart';
import 'core_localizations_vi.dart';

// ignore_for_file: type=lint

/// Callers can lookup localized strings with an instance of CoreLocalizations
/// returned by `CoreLocalizations.of(context)`.
///
/// Applications need to include `CoreLocalizations.delegate()` in their app's
/// `localizationDelegates` list, and the locales they support in the app's
/// `supportedLocales` list. For example:
///
/// ```dart
/// import 'l10n/core_localizations.dart';
///
/// return MaterialApp(
///   localizationsDelegates: CoreLocalizations.localizationsDelegates,
///   supportedLocales: CoreLocalizations.supportedLocales,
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
/// be consistent with the languages listed in the CoreLocalizations.supportedLocales
/// property.
abstract class CoreLocalizations {
  CoreLocalizations(String locale)
      : localeName = intl.Intl.canonicalizedLocale(locale.toString());

  final String localeName;

  static CoreLocalizations of(BuildContext context) {
    return Localizations.of<CoreLocalizations>(context, CoreLocalizations)!;
  }

  static const LocalizationsDelegate<CoreLocalizations> delegate =
      _CoreLocalizationsDelegate();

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

  /// No description provided for @appName.
  ///
  /// In vi, this message translates to:
  /// **'BossKin'**
  String get appName;

  /// No description provided for @dashboard.
  ///
  /// In vi, this message translates to:
  /// **'Tổng quan'**
  String get dashboard;

  /// No description provided for @roles.
  ///
  /// In vi, this message translates to:
  /// **'Phân quyền'**
  String get roles;

  /// No description provided for @attendance.
  ///
  /// In vi, this message translates to:
  /// **'Chấm công'**
  String get attendance;

  /// No description provided for @checkInOut.
  ///
  /// In vi, this message translates to:
  /// **'Check-in / Check-out'**
  String get checkInOut;

  /// No description provided for @logout.
  ///
  /// In vi, this message translates to:
  /// **'Đăng xuất'**
  String get logout;

  /// No description provided for @save.
  ///
  /// In vi, this message translates to:
  /// **'Lưu'**
  String get save;

  /// No description provided for @cancel.
  ///
  /// In vi, this message translates to:
  /// **'Hủy'**
  String get cancel;

  /// No description provided for @confirm.
  ///
  /// In vi, this message translates to:
  /// **'Xác nhận'**
  String get confirm;

  /// No description provided for @close.
  ///
  /// In vi, this message translates to:
  /// **'Đóng'**
  String get close;

  /// No description provided for @loading.
  ///
  /// In vi, this message translates to:
  /// **'Đang tải...'**
  String get loading;

  /// No description provided for @department.
  ///
  /// In vi, this message translates to:
  /// **'Phòng ban'**
  String get department;

  /// No description provided for @position.
  ///
  /// In vi, this message translates to:
  /// **'Chức vụ'**
  String get position;

  /// No description provided for @fullName.
  ///
  /// In vi, this message translates to:
  /// **'Họ và tên'**
  String get fullName;

  /// No description provided for @currentPassword.
  ///
  /// In vi, this message translates to:
  /// **'Mật khẩu hiện tại'**
  String get currentPassword;

  /// No description provided for @newPassword.
  ///
  /// In vi, this message translates to:
  /// **'Mật khẩu mới'**
  String get newPassword;

  /// No description provided for @confirmPassword.
  ///
  /// In vi, this message translates to:
  /// **'Xác nhận mật khẩu mới'**
  String get confirmPassword;

  /// No description provided for @changePassword.
  ///
  /// In vi, this message translates to:
  /// **'Đổi mật khẩu'**
  String get changePassword;

  /// No description provided for @user.
  ///
  /// In vi, this message translates to:
  /// **'Người dùng'**
  String get user;

  /// No description provided for @companyName.
  ///
  /// In vi, this message translates to:
  /// **'Tên công ty *'**
  String get companyName;

  /// No description provided for @companyCode.
  ///
  /// In vi, this message translates to:
  /// **'Mã công ty * (VD: ACME)'**
  String get companyCode;

  /// No description provided for @passwordLabel.
  ///
  /// In vi, this message translates to:
  /// **'Mật khẩu *'**
  String get passwordLabel;

  /// No description provided for @invalidEmail.
  ///
  /// In vi, this message translates to:
  /// **'Email không hợp lệ'**
  String get invalidEmail;

  /// No description provided for @signIn.
  ///
  /// In vi, this message translates to:
  /// **'Đăng nhập'**
  String get signIn;

  /// No description provided for @welcomeBack.
  ///
  /// In vi, this message translates to:
  /// **'Chào mừng trở lại! Vui lòng đăng nhập.'**
  String get welcomeBack;

  /// No description provided for @serverSettings.
  ///
  /// In vi, this message translates to:
  /// **'Cài đặt server'**
  String get serverSettings;

  /// No description provided for @serverAddress.
  ///
  /// In vi, this message translates to:
  /// **'Địa chỉ server'**
  String get serverAddress;

  /// No description provided for @enterServerAddress.
  ///
  /// In vi, this message translates to:
  /// **'Nhập IP hoặc domain của server:'**
  String get enterServerAddress;

  /// No description provided for @serverHint.
  ///
  /// In vi, this message translates to:
  /// **'http://192.168.x.x:8080'**
  String get serverHint;

  /// No description provided for @loginFailed.
  ///
  /// In vi, this message translates to:
  /// **'Email hoặc mật khẩu không đúng'**
  String get loginFailed;

  /// No description provided for @loginCompanyInactive.
  ///
  /// In vi, this message translates to:
  /// **'Công ty đã bị vô hiệu hóa. Vui lòng liên hệ quản trị viên.'**
  String get loginCompanyInactive;

  /// No description provided for @loginTooManyAttempts.
  ///
  /// In vi, this message translates to:
  /// **'Tài khoản tạm khoá do nhập sai nhiều lần. Vui lòng thử lại sau 15 phút hoặc nhờ quản trị đặt lại mật khẩu.'**
  String get loginTooManyAttempts;

  /// No description provided for @passwordMinLength.
  ///
  /// In vi, this message translates to:
  /// **'Mật khẩu ít nhất 6 ký tự'**
  String get passwordMinLength;

  /// No description provided for @employeeCount.
  ///
  /// In vi, this message translates to:
  /// **'Số nhân viên'**
  String get employeeCount;

  /// No description provided for @email.
  ///
  /// In vi, this message translates to:
  /// **'Email'**
  String get email;

  /// No description provided for @action.
  ///
  /// In vi, this message translates to:
  /// **'Hành động'**
  String get action;

  /// No description provided for @date.
  ///
  /// In vi, this message translates to:
  /// **'Ngày'**
  String get date;

  /// No description provided for @response.
  ///
  /// In vi, this message translates to:
  /// **'Phản hồi'**
  String get response;

  /// No description provided for @year.
  ///
  /// In vi, this message translates to:
  /// **'Năm'**
  String get year;

  /// No description provided for @month.
  ///
  /// In vi, this message translates to:
  /// **'Tháng'**
  String get month;

  /// No description provided for @delete.
  ///
  /// In vi, this message translates to:
  /// **'Xóa'**
  String get delete;

  /// No description provided for @rowsPerPage.
  ///
  /// In vi, this message translates to:
  /// **'Số hàng / trang'**
  String get rowsPerPage;

  /// No description provided for @previousPage.
  ///
  /// In vi, this message translates to:
  /// **'Trang trước'**
  String get previousPage;

  /// No description provided for @nextPage.
  ///
  /// In vi, this message translates to:
  /// **'Trang sau'**
  String get nextPage;

  /// No description provided for @all.
  ///
  /// In vi, this message translates to:
  /// **'Tất cả'**
  String get all;

  /// No description provided for @day.
  ///
  /// In vi, this message translates to:
  /// **'Ngày'**
  String get day;

  /// No description provided for @search.
  ///
  /// In vi, this message translates to:
  /// **'Tìm kiếm'**
  String get search;

  /// No description provided for @approved.
  ///
  /// In vi, this message translates to:
  /// **'Đã duyệt'**
  String get approved;

  /// No description provided for @rejected.
  ///
  /// In vi, this message translates to:
  /// **'Đã từ chối'**
  String get rejected;

  /// No description provided for @cancelled.
  ///
  /// In vi, this message translates to:
  /// **'Đã hủy'**
  String get cancelled;

  /// No description provided for @latitude.
  ///
  /// In vi, this message translates to:
  /// **'Vĩ độ'**
  String get latitude;

  /// No description provided for @longitude.
  ///
  /// In vi, this message translates to:
  /// **'Kinh độ'**
  String get longitude;

  /// No description provided for @add.
  ///
  /// In vi, this message translates to:
  /// **'Thêm'**
  String get add;

  /// No description provided for @pending.
  ///
  /// In vi, this message translates to:
  /// **'Chờ duyệt'**
  String get pending;

  /// No description provided for @fillAllPasswordFields.
  ///
  /// In vi, this message translates to:
  /// **'Vui lòng nhập đầy đủ mật khẩu'**
  String get fillAllPasswordFields;

  /// No description provided for @newPasswordMinLength.
  ///
  /// In vi, this message translates to:
  /// **'Mật khẩu mới phải có ít nhất 8 ký tự, gồm cả chữ và số'**
  String get newPasswordMinLength;

  /// No description provided for @passwordMismatch.
  ///
  /// In vi, this message translates to:
  /// **'Mật khẩu xác nhận không khớp'**
  String get passwordMismatch;

  /// No description provided for @company.
  ///
  /// In vi, this message translates to:
  /// **'Công ty'**
  String get company;

  /// No description provided for @rememberMe.
  ///
  /// In vi, this message translates to:
  /// **'Ghi nhớ đăng nhập'**
  String get rememberMe;

  /// No description provided for @adminStatsMonth.
  ///
  /// In vi, this message translates to:
  /// **'Tháng {month}/{year}'**
  String adminStatsMonth(int month, int year);

  /// No description provided for @shiftReminderTitle.
  ///
  /// In vi, this message translates to:
  /// **'Nhắc nhở ca làm'**
  String get shiftReminderTitle;

  /// No description provided for @uiJustNow.
  ///
  /// In vi, this message translates to:
  /// **'Vừa xong'**
  String get uiJustNow;

  /// No description provided for @uiMinutesAgo.
  ///
  /// In vi, this message translates to:
  /// **'{minutes} phút trước'**
  String uiMinutesAgo(String minutes);

  /// No description provided for @uiHoursAgo.
  ///
  /// In vi, this message translates to:
  /// **'{hours} giờ trước'**
  String uiHoursAgo(String hours);

  /// No description provided for @uiDaysAgo.
  ///
  /// In vi, this message translates to:
  /// **'{days} ngày trước'**
  String uiDaysAgo(String days);

  /// No description provided for @uiCheckResultChannelName.
  ///
  /// In vi, this message translates to:
  /// **'Kết quả check-in/out'**
  String get uiCheckResultChannelName;

  /// No description provided for @uiNotifSessionExpired.
  ///
  /// In vi, this message translates to:
  /// **'Phiên đăng nhập hết hạn — vui lòng mở app'**
  String get uiNotifSessionExpired;

  /// No description provided for @uiNotifCheckInSuccess.
  ///
  /// In vi, this message translates to:
  /// **'Check-in thành công!'**
  String get uiNotifCheckInSuccess;

  /// No description provided for @uiNotifCheckOutSuccess.
  ///
  /// In vi, this message translates to:
  /// **'Check-out thành công!'**
  String get uiNotifCheckOutSuccess;

  /// No description provided for @uiNotifConnectionError.
  ///
  /// In vi, this message translates to:
  /// **'Lỗi kết nối — vui lòng kiểm tra trong app'**
  String get uiNotifConnectionError;

  /// No description provided for @uiNotifOpenAndCheckIn.
  ///
  /// In vi, this message translates to:
  /// **'Mở & Check-in'**
  String get uiNotifOpenAndCheckIn;

  /// No description provided for @uiNotifOpenAndCheckOut.
  ///
  /// In vi, this message translates to:
  /// **'Mở & Check-out'**
  String get uiNotifOpenAndCheckOut;

  /// No description provided for @uiNotifGpsRequiredCheckIn.
  ///
  /// In vi, this message translates to:
  /// **'Công ty yêu cầu GPS — nhấn để check-in ngay khi mở app'**
  String get uiNotifGpsRequiredCheckIn;

  /// No description provided for @uiNotifGpsRequiredCheckOut.
  ///
  /// In vi, this message translates to:
  /// **'Công ty yêu cầu GPS — nhấn để check-out ngay khi mở app'**
  String get uiNotifGpsRequiredCheckOut;

  /// No description provided for @uiNotifCheckInFailed.
  ///
  /// In vi, this message translates to:
  /// **'Không thể check-in'**
  String get uiNotifCheckInFailed;

  /// No description provided for @uiNotifCheckOutFailed.
  ///
  /// In vi, this message translates to:
  /// **'Không thể check-out'**
  String get uiNotifCheckOutFailed;

  /// No description provided for @forceChangePasswordTitle.
  ///
  /// In vi, this message translates to:
  /// **'Đổi mật khẩu lần đầu'**
  String get forceChangePasswordTitle;

  /// No description provided for @forceChangePasswordDesc.
  ///
  /// In vi, this message translates to:
  /// **'Mật khẩu của bạn do quản trị viên đặt. Vui lòng đặt mật khẩu mới để tiếp tục sử dụng.'**
  String get forceChangePasswordDesc;

  /// No description provided for @passwordPolicyHint.
  ///
  /// In vi, this message translates to:
  /// **'Ít nhất 8 ký tự, gồm cả chữ và số'**
  String get passwordPolicyHint;

  /// No description provided for @passwordSameAsCurrent.
  ///
  /// In vi, this message translates to:
  /// **'Mật khẩu mới phải khác mật khẩu hiện tại'**
  String get passwordSameAsCurrent;

  /// No description provided for @twoFactorTitle.
  ///
  /// In vi, this message translates to:
  /// **'Xác thực 2 lớp'**
  String get twoFactorTitle;

  /// No description provided for @twoFactorSetupDesc.
  ///
  /// In vi, this message translates to:
  /// **'Quét mã QR bằng ứng dụng xác thực (Google Authenticator, Microsoft Authenticator…), rồi nhập mã 6 số đang hiện.'**
  String get twoFactorSetupDesc;

  /// No description provided for @twoFactorVerifyDesc.
  ///
  /// In vi, this message translates to:
  /// **'Nhập mã 6 số trong ứng dụng xác thực.'**
  String get twoFactorVerifyDesc;

  /// No description provided for @twoFactorManualKey.
  ///
  /// In vi, this message translates to:
  /// **'Không quét được? Nhập khoá này vào ứng dụng:'**
  String get twoFactorManualKey;

  /// No description provided for @twoFactorCodeLabel.
  ///
  /// In vi, this message translates to:
  /// **'Mã xác thực'**
  String get twoFactorCodeLabel;

  /// No description provided for @twoFactorRecoveryHint.
  ///
  /// In vi, this message translates to:
  /// **'Mất điện thoại? Nhập một mã dự phòng'**
  String get twoFactorRecoveryHint;

  /// No description provided for @twoFactorEnableButton.
  ///
  /// In vi, this message translates to:
  /// **'Bật xác thực 2 lớp'**
  String get twoFactorEnableButton;

  /// No description provided for @twoFactorVerifyButton.
  ///
  /// In vi, this message translates to:
  /// **'Xác nhận'**
  String get twoFactorVerifyButton;

  /// No description provided for @twoFactorRecoveryTitle.
  ///
  /// In vi, this message translates to:
  /// **'Lưu mã dự phòng'**
  String get twoFactorRecoveryTitle;

  /// No description provided for @twoFactorRecoveryDesc.
  ///
  /// In vi, this message translates to:
  /// **'Mỗi mã dùng được một lần khi mất điện thoại. Mã chỉ hiện lúc này — hãy chép lại và cất ở nơi an toàn.'**
  String get twoFactorRecoveryDesc;

  /// No description provided for @twoFactorCopyCodes.
  ///
  /// In vi, this message translates to:
  /// **'Chép mã'**
  String get twoFactorCopyCodes;

  /// No description provided for @twoFactorSavedContinue.
  ///
  /// In vi, this message translates to:
  /// **'Đã lưu, tiếp tục'**
  String get twoFactorSavedContinue;

  /// No description provided for @dowMon.
  ///
  /// In vi, this message translates to:
  /// **'T2'**
  String get dowMon;

  /// No description provided for @dowTue.
  ///
  /// In vi, this message translates to:
  /// **'T3'**
  String get dowTue;

  /// No description provided for @dowWed.
  ///
  /// In vi, this message translates to:
  /// **'T4'**
  String get dowWed;

  /// No description provided for @dowThu.
  ///
  /// In vi, this message translates to:
  /// **'T5'**
  String get dowThu;

  /// No description provided for @dowFri.
  ///
  /// In vi, this message translates to:
  /// **'T6'**
  String get dowFri;

  /// No description provided for @dowSat.
  ///
  /// In vi, this message translates to:
  /// **'T7'**
  String get dowSat;

  /// No description provided for @dowSun.
  ///
  /// In vi, this message translates to:
  /// **'CN'**
  String get dowSun;

  /// No description provided for @approvalAwaitingManager.
  ///
  /// In vi, this message translates to:
  /// **'Chờ quản lý: {name}'**
  String approvalAwaitingManager(String name);

  /// No description provided for @approvalManagerApproved.
  ///
  /// In vi, this message translates to:
  /// **'Quản lý đã duyệt: {name}'**
  String approvalManagerApproved(String name);

  /// No description provided for @defaultRoleEmployeeDesc.
  ///
  /// In vi, this message translates to:
  /// **'Vai trò mặc định của nhân viên mới — tự chấm công, xin nghỉ phép'**
  String get defaultRoleEmployeeDesc;

  /// No description provided for @defaultRoleAdminDesc.
  ///
  /// In vi, this message translates to:
  /// **'Quản trị viên công ty — toàn quyền'**
  String get defaultRoleAdminDesc;

  /// No description provided for @defaultDocCCCD.
  ///
  /// In vi, this message translates to:
  /// **'Căn cước công dân (2 mặt)'**
  String get defaultDocCCCD;

  /// No description provided for @defaultDocSYLL.
  ///
  /// In vi, this message translates to:
  /// **'Sơ yếu lý lịch'**
  String get defaultDocSYLL;

  /// No description provided for @defaultDocBangCap.
  ///
  /// In vi, this message translates to:
  /// **'Bằng cấp'**
  String get defaultDocBangCap;

  /// No description provided for @defaultDocChungChi.
  ///
  /// In vi, this message translates to:
  /// **'Chứng chỉ'**
  String get defaultDocChungChi;

  /// No description provided for @defaultDocHdDaKy.
  ///
  /// In vi, this message translates to:
  /// **'Hợp đồng / phụ lục đã ký'**
  String get defaultDocHdDaKy;

  /// No description provided for @defaultDocKhamSk.
  ///
  /// In vi, this message translates to:
  /// **'Giấy khám sức khoẻ'**
  String get defaultDocKhamSk;

  /// No description provided for @defaultRoleEmployeeName.
  ///
  /// In vi, this message translates to:
  /// **'Nhân viên'**
  String get defaultRoleEmployeeName;

  /// No description provided for @wfNoMatch.
  ///
  /// In vi, this message translates to:
  /// **'Không có kết quả'**
  String get wfNoMatch;

  /// No description provided for @wfClearSelection.
  ///
  /// In vi, this message translates to:
  /// **'Bỏ chọn'**
  String get wfClearSelection;

  /// No description provided for @appModuleHrm.
  ///
  /// In vi, this message translates to:
  /// **'Nhân sự'**
  String get appModuleHrm;

  /// No description provided for @appModuleSales.
  ///
  /// In vi, this message translates to:
  /// **'Bán hàng'**
  String get appModuleSales;

  /// No description provided for @appModuleWarehouse.
  ///
  /// In vi, this message translates to:
  /// **'Kho'**
  String get appModuleWarehouse;

  /// No description provided for @appModuleAccounting.
  ///
  /// In vi, this message translates to:
  /// **'Kế toán'**
  String get appModuleAccounting;

  /// No description provided for @moduleNotActivated.
  ///
  /// In vi, this message translates to:
  /// **'Công ty chưa kích hoạt module này. Liên hệ quản trị BossKin để bật.'**
  String get moduleNotActivated;
}

class _CoreLocalizationsDelegate
    extends LocalizationsDelegate<CoreLocalizations> {
  const _CoreLocalizationsDelegate();

  @override
  Future<CoreLocalizations> load(Locale locale) {
    return SynchronousFuture<CoreLocalizations>(
        lookupCoreLocalizations(locale));
  }

  @override
  bool isSupported(Locale locale) =>
      <String>['en', 'vi'].contains(locale.languageCode);

  @override
  bool shouldReload(_CoreLocalizationsDelegate old) => false;
}

CoreLocalizations lookupCoreLocalizations(Locale locale) {
  // Lookup logic when only language code is specified.
  switch (locale.languageCode) {
    case 'en':
      return CoreLocalizationsEn();
    case 'vi':
      return CoreLocalizationsVi();
  }

  throw FlutterError(
      'CoreLocalizations.delegate failed to load unsupported locale "$locale". This is likely '
      'an issue with the localizations generation tool. Please file an issue '
      'on GitHub with a reproducible sample app and the gen-l10n configuration '
      'that was used.');
}
