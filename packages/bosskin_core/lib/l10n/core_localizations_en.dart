// ignore: unused_import
import 'package:intl/intl.dart' as intl;
import 'core_localizations.dart';

// ignore_for_file: type=lint

/// The translations for English (`en`).
class CoreLocalizationsEn extends CoreLocalizations {
  CoreLocalizationsEn([String locale = 'en']) : super(locale);

  @override
  String get appName => 'BossKin';

  @override
  String get dashboard => 'Dashboard';

  @override
  String get roles => 'Roles';

  @override
  String get attendance => 'Attendance';

  @override
  String get checkInOut => 'Check-in / Check-out';

  @override
  String get logout => 'Logout';

  @override
  String get save => 'Save';

  @override
  String get cancel => 'Cancel';

  @override
  String get confirm => 'Confirm';

  @override
  String get close => 'Close';

  @override
  String get loading => 'Loading...';

  @override
  String get department => 'Department';

  @override
  String get position => 'Position';

  @override
  String get fullName => 'Full name';

  @override
  String get currentPassword => 'Current password';

  @override
  String get newPassword => 'New password';

  @override
  String get confirmPassword => 'Confirm new password';

  @override
  String get changePassword => 'Change password';

  @override
  String get user => 'User';

  @override
  String get companyName => 'Company name *';

  @override
  String get companyCode => 'Company code * (e.g. ACME)';

  @override
  String get passwordLabel => 'Password *';

  @override
  String get invalidEmail => 'Invalid email';

  @override
  String get signIn => 'Sign in';

  @override
  String get welcomeBack => 'Welcome back! Please sign in.';

  @override
  String get serverSettings => 'Server settings';

  @override
  String get serverAddress => 'Server address';

  @override
  String get enterServerAddress => 'Enter the server IP or domain:';

  @override
  String get serverHint => 'http://192.168.x.x:8080';

  @override
  String get loginFailed => 'Incorrect email or password';

  @override
  String get loginCompanyInactive =>
      'This company has been deactivated. Please contact the administrator.';

  @override
  String get loginTooManyAttempts =>
      'This account is temporarily locked after too many failed attempts. Please try again in 15 minutes or ask an administrator to reset the password.';

  @override
  String get passwordMinLength => 'Password must be at least 6 characters';

  @override
  String get employeeCount => 'Employees';

  @override
  String get email => 'Email';

  @override
  String get action => 'Action';

  @override
  String get date => 'Date';

  @override
  String get response => 'Response';

  @override
  String get year => 'Year';

  @override
  String get month => 'Month';

  @override
  String get delete => 'Delete';

  @override
  String get rowsPerPage => 'Rows / page';

  @override
  String get previousPage => 'Previous page';

  @override
  String get nextPage => 'Next page';

  @override
  String get all => 'All';

  @override
  String get day => 'Day';

  @override
  String get search => 'Search';

  @override
  String get approved => 'Approved';

  @override
  String get rejected => 'Rejected';

  @override
  String get cancelled => 'Cancelled';

  @override
  String get latitude => 'Latitude';

  @override
  String get longitude => 'Longitude';

  @override
  String get add => 'Add';

  @override
  String get pending => 'Pending';

  @override
  String get fillAllPasswordFields => 'Please enter all password fields';

  @override
  String get newPasswordMinLength =>
      'New password must be at least 8 characters with letters and digits';

  @override
  String get passwordMismatch => 'Password confirmation does not match';

  @override
  String get company => 'Company';

  @override
  String get rememberMe => 'Remember me';

  @override
  String adminStatsMonth(int month, int year) {
    return 'Month $month/$year';
  }

  @override
  String get shiftReminderTitle => 'Shift reminder';

  @override
  String get uiJustNow => 'Just now';

  @override
  String uiMinutesAgo(String minutes) {
    return '$minutes min ago';
  }

  @override
  String uiHoursAgo(String hours) {
    return '$hours h ago';
  }

  @override
  String uiDaysAgo(String days) {
    return '$days days ago';
  }

  @override
  String get uiCheckResultChannelName => 'Check-in/out results';

  @override
  String get uiNotifSessionExpired => 'Session expired — please open the app';

  @override
  String get uiNotifCheckInSuccess => 'Checked in successfully!';

  @override
  String get uiNotifCheckOutSuccess => 'Checked out successfully!';

  @override
  String get uiNotifConnectionError =>
      'Connection error — please check in the app';

  @override
  String get uiNotifOpenAndCheckIn => 'Open & Check in';

  @override
  String get uiNotifOpenAndCheckOut => 'Open & Check out';

  @override
  String get uiNotifGpsRequiredCheckIn =>
      'Your company requires GPS — tap to check in when the app opens';

  @override
  String get uiNotifGpsRequiredCheckOut =>
      'Your company requires GPS — tap to check out when the app opens';

  @override
  String get uiNotifCheckInFailed => 'Unable to check in';

  @override
  String get uiNotifCheckOutFailed => 'Unable to check out';

  @override
  String get forceChangePasswordTitle => 'Change your password';

  @override
  String get forceChangePasswordDesc =>
      'Your password was set by an administrator. Please choose a new password to continue.';

  @override
  String get passwordPolicyHint =>
      'At least 8 characters, with letters and digits';

  @override
  String get passwordSameAsCurrent =>
      'New password must differ from the current one';

  @override
  String get twoFactorTitle => 'Two-factor authentication';

  @override
  String get twoFactorSetupDesc =>
      'Scan the QR code with an authenticator app (Google Authenticator, Microsoft Authenticator…), then enter the 6-digit code it shows.';

  @override
  String get twoFactorVerifyDesc =>
      'Enter the 6-digit code from your authenticator app.';

  @override
  String get twoFactorManualKey => 'Can\'t scan? Enter this key in the app:';

  @override
  String get twoFactorCodeLabel => 'Verification code';

  @override
  String get twoFactorRecoveryHint => 'Lost your phone? Enter a recovery code';

  @override
  String get twoFactorEnableButton => 'Turn on two-factor';

  @override
  String get twoFactorVerifyButton => 'Verify';

  @override
  String get twoFactorRecoveryTitle => 'Save your recovery codes';

  @override
  String get twoFactorRecoveryDesc =>
      'Each code works once if you lose your phone. They are shown only now — copy them somewhere safe.';

  @override
  String get twoFactorCopyCodes => 'Copy codes';

  @override
  String get twoFactorSavedContinue => 'Saved, continue';

  @override
  String get dowMon => 'Mon';

  @override
  String get dowTue => 'Tue';

  @override
  String get dowWed => 'Wed';

  @override
  String get dowThu => 'Thu';

  @override
  String get dowFri => 'Fri';

  @override
  String get dowSat => 'Sat';

  @override
  String get dowSun => 'Sun';

  @override
  String approvalAwaitingManager(String name) {
    return 'Awaiting manager: $name';
  }

  @override
  String approvalManagerApproved(String name) {
    return 'Manager approved: $name';
  }

  @override
  String get defaultRoleEmployeeDesc =>
      'Default role for new employees — self check-in, leave requests';

  @override
  String get defaultRoleAdminDesc => 'Company administrator — full access';

  @override
  String get defaultDocCCCD => 'National ID card (both sides)';

  @override
  String get defaultDocSYLL => 'Curriculum vitae';

  @override
  String get defaultDocBangCap => 'Degrees';

  @override
  String get defaultDocChungChi => 'Certificates';

  @override
  String get defaultDocHdDaKy => 'Signed contract / appendix';

  @override
  String get defaultDocKhamSk => 'Health check certificate';

  @override
  String get defaultRoleEmployeeName => 'Employee';

  @override
  String get wfNoMatch => 'No match';

  @override
  String get wfClearSelection => 'Clear selection';

  @override
  String get appModuleHrm => 'HR';

  @override
  String get appModuleSales => 'Sales';

  @override
  String get appModuleWarehouse => 'Warehouse';

  @override
  String get appModuleAccounting => 'Accounting';

  @override
  String get moduleNotActivated =>
      'This module is not activated for your company. Contact BossKin to enable it.';
}
