// ignore: unused_import
import 'package:intl/intl.dart' as intl;
import 'app_localizations.dart';

// ignore_for_file: type=lint

/// The translations for English (`en`).
class AppLocalizationsEn extends AppLocalizations {
  AppLocalizationsEn([String locale = 'en']) : super(locale);

  @override
  String get appName => 'BossKin';

  @override
  String get dashboard => 'Dashboard';

  @override
  String get roles => 'Roles';

  @override
  String get logout => 'Logout';

  @override
  String get save => 'Save';

  @override
  String get cancel => 'Cancel';

  @override
  String get confirm => 'Confirm';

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

  @override
  String get demoDataTitle => 'Sample data';

  @override
  String get demoDataNone => 'No sample data';

  @override
  String get demoDataPresent => 'Sample data is present';

  @override
  String get demoDataRunning => 'Creating sample data…';

  @override
  String get demoDataFailed => 'Could not create sample data';

  @override
  String get demoDataAdd => 'Add sample data';

  @override
  String get demoDataClear => 'Delete sample data';

  @override
  String get demoDataClearTitle => 'Delete sample data?';

  @override
  String demoDataClearBody(int count) {
    return 'This will delete $count rows of sample data. Data you entered yourself is kept.';
  }

  @override
  String demoDataClearKept(int count) {
    return '$count items are kept because they are in use.';
  }

  @override
  String get demoDataClearConfirm => 'Delete';

  @override
  String get demoDataCleared => 'Sample data deleted';

  @override
  String get menu => 'Menu';

  @override
  String get notifications => 'Notifications';

  @override
  String get employees => 'Employees';

  @override
  String get departments => 'Departments';

  @override
  String get shifts => 'Shifts';

  @override
  String get attendanceRequests => 'Attendance requests';

  @override
  String get leaves => 'Leaves';

  @override
  String get payroll => 'Payroll';

  @override
  String get profile => 'Profile';

  @override
  String get editRequests => 'Edit requests';

  @override
  String get personalInfo => 'Personal info';

  @override
  String get language => 'Language';

  @override
  String get vietnamese => 'Vietnamese';

  @override
  String get english => 'English';

  @override
  String get selectLanguage => 'Select language';

  @override
  String get retry => 'Retry';

  @override
  String get send => 'Send';

  @override
  String get sendRequest => 'Send request';

  @override
  String get saveChanges => 'Save changes';

  @override
  String get editInfoTitle => 'Edit personal information';

  @override
  String get editInfoAdminTitle => 'Edit personal information';

  @override
  String get editInfoSubtitle => 'Changes will be sent for admin approval';

  @override
  String get workInfo => 'Work information';

  @override
  String get employeeCode => 'Employee code';

  @override
  String get address => 'Address';

  @override
  String get workEmail => 'Work email';

  @override
  String get joinDate => 'Join date';

  @override
  String get gender => 'Gender';

  @override
  String get genderMale => 'Male';

  @override
  String get genderFemale => 'Female';

  @override
  String get genderOther => 'Other';

  @override
  String get dateOfBirth => 'Date of birth';

  @override
  String get phone => 'Phone number';

  @override
  String get personalEmail => 'Personal email';

  @override
  String get avatarUrl => 'Avatar URL';

  @override
  String get updateAvatarTitle => 'Update avatar';

  @override
  String get avatarUrlLabel => 'Avatar URL';

  @override
  String get avatarUrlHint => 'https://...';

  @override
  String get passwordNote =>
      'The new password will take effect on the next login';

  @override
  String get noChanges => 'No changes to submit';

  @override
  String get chooseDate => 'Select date';

  @override
  String get dateCancel => 'Cancel';

  @override
  String get dateOk => 'OK';

  @override
  String get chooseLanguage => 'Choose language';

  @override
  String get vietnameseShort => 'Vietnamese';

  @override
  String get englishShort => 'English';

  @override
  String get admin => 'Admin';

  @override
  String get employee => 'Employee';

  @override
  String get profileLoadError => 'Unable to load profile';

  @override
  String get avatarUpdatedSuccess => 'Avatar updated successfully';

  @override
  String get saveSuccess => 'Saved successfully';

  @override
  String get requestSentSuccess =>
      'A new request was sent, any old pending request has been canceled automatically';

  @override
  String get companyManagementTitle => 'Company management';

  @override
  String get companyManagementSubtitle =>
      'Manage all companies on the BossKin platform';

  @override
  String get createCompany => 'Create company';

  @override
  String get createCompanyNew => 'Create new company';

  @override
  String get companyInfoSection => 'Company information';

  @override
  String get adminAccountSection => 'Company admin account';

  @override
  String get accountUsedToLoginSystem =>
      'Account used to sign in to the system';

  @override
  String get companyCodeHint => 'Uppercase, no accents';

  @override
  String get phoneNumber => 'Phone number';

  @override
  String get domain => 'Domain';

  @override
  String get contactEmail => 'Contact email';

  @override
  String get adminEmailLabel => 'Admin email *';

  @override
  String get atLeast6Chars => 'At least 6 characters';

  @override
  String get genericError => 'An error occurred';

  @override
  String get companyLoadError => 'Unable to load company list';

  @override
  String get companyLoginError => 'Unable to sign in to company';

  @override
  String get requiredField => 'Required';

  @override
  String get noCompaniesYet => 'No companies yet';

  @override
  String get impersonatingCompanyNotice =>
      'You are logged in as system administrator.\nThis screen is only available for company employees.';

  @override
  String get todayAttendance => 'Today\'s attendance';

  @override
  String get viewAll => 'View all';

  @override
  String get recentPayroll => 'Recent payroll';

  @override
  String get viewDetails => 'View details';

  @override
  String get totalSalary => 'Total salary';

  @override
  String get paidStatus => 'Paid';

  @override
  String get present => 'Present';

  @override
  String get leave => 'Leave';

  @override
  String get absent => 'Absent';

  @override
  String get late => 'Late';

  @override
  String get onTime => 'On time';

  @override
  String get workStatus => 'Status';

  @override
  String get earlyIn => 'Early in';

  @override
  String get lateIn => 'Late in';

  @override
  String get earlyOut => 'Early out';

  @override
  String get lateOut => 'Late out';

  @override
  String get overtime => 'Overtime';

  @override
  String get statistics => 'statistics';

  @override
  String get adminLoginTitle => 'Admin sign in';

  @override
  String get systemAdministrator => 'SYSTEM ADMINISTRATOR';

  @override
  String get adminLoginSubtitle => 'For BossKin system administrators only.';

  @override
  String get backToCompanyLogin => '← Back to company sign in';

  @override
  String get loadRequestsError => 'Unable to load list';

  @override
  String approveRequestFor(Object name) {
    return 'Approved request for $name';
  }

  @override
  String rejectRequestFor(Object name) {
    return 'Rejected request for $name';
  }

  @override
  String rejectRequestTitle(Object name) {
    return 'Reject request for $name';
  }

  @override
  String get rejectionReasonLabel => 'Rejection reason';

  @override
  String get enterReason => 'Enter reason...';

  @override
  String get noPendingRequests => 'No requests waiting for approval';

  @override
  String get noProcessedRequests => 'No processed requests yet';

  @override
  String get chooseTime => 'Choose time';

  @override
  String get shiftAssignmentsTab => 'Shift assignments';

  @override
  String get shiftListTab => 'Shift list';

  @override
  String get createShiftTitle => 'Create shift';

  @override
  String get editShiftTitle => 'Edit shift';

  @override
  String get createShift => 'Create shift';

  @override
  String get deleteShiftAssignmentWarning =>
      'This shift may have attendance records and edit requests linked to it. Deleting it will remove all related data. Are you sure?';

  @override
  String get deleteShiftTitle => 'Delete shift';

  @override
  String deleteShiftPrompt(Object name) {
    return 'Delete shift \"$name\"?';
  }

  @override
  String get shiftNameLabel => 'Shift name *';

  @override
  String get shiftNameRequired => 'Enter shift name';

  @override
  String get enterShiftName => 'Enter shift name';

  @override
  String get shiftCodeLabel => 'Shift code *';

  @override
  String get shiftCodeRequired => 'Enter shift code';

  @override
  String get enterShiftCode => 'Enter shift code';

  @override
  String get shiftTypeLabel => 'Shift type';

  @override
  String get shiftStartLabel => 'Start time';

  @override
  String get shiftEndLabel => 'End time';

  @override
  String get shiftBreakStartLabel => 'Break from';

  @override
  String get shiftBreakEndLabel => 'Break to';

  @override
  String get displayColor => 'Display color';

  @override
  String get applyToDepartments => 'Apply to departments';

  @override
  String get noDepartments => 'No departments';

  @override
  String get workingHours => 'Working hours';

  @override
  String get shiftEditTooltip => 'Edit';

  @override
  String get shiftDeleteTooltip => 'Delete';

  @override
  String get noShiftsYet => 'No shifts yet. Create a new shift to get started.';

  @override
  String get shift => 'Shift';

  @override
  String get breakTime => 'Break';

  @override
  String get totalTime => 'Total time';

  @override
  String get dayHours => 'Day hours';

  @override
  String get dayOT => 'Day OT';

  @override
  String get nightHours => 'Night hours';

  @override
  String get nightOT => 'Night OT';

  @override
  String get createdAt => 'Created at';

  @override
  String get note => 'Note';

  @override
  String get chooseMonth => 'Choose month';

  @override
  String get refresh => 'Refresh';

  @override
  String get edit => 'Edit';

  @override
  String get departmentShort => 'Department';

  @override
  String get employeeShort => 'Employee';

  @override
  String get selectEmployeeToViewTimesheet =>
      'Choose an employee to view the timesheet';

  @override
  String get checkIn => 'Check-in';

  @override
  String get checkOut => 'Check-out';

  @override
  String get request => 'Request';

  @override
  String get extraHours => 'Extra hours (non-OT)';

  @override
  String get extraHoursDayNight => 'Day / night';

  @override
  String get extraHoursDuration => 'Extra hours duration';

  @override
  String get processingBy => 'Processed by';

  @override
  String get approvedBy => 'Approved by';

  @override
  String get rejectedBy => 'Rejected by';

  @override
  String get cancelledBy => 'Cancelled by';

  @override
  String get insideShift => 'In shift';

  @override
  String get outsideShift => 'Outside shift';

  @override
  String get night => 'Night';

  @override
  String get unknown => 'Unknown';

  @override
  String get noAttendanceDataForThisDay => 'No attendance data for this day';

  @override
  String get checkInRequest => 'Check-in request';

  @override
  String get checkOutRequest => 'Check-out request';

  @override
  String get requestedTime => 'Requested time';

  @override
  String get status => 'Status';

  @override
  String get addEmployee => 'Add employee';

  @override
  String get initialPassword => 'Initial password *';

  @override
  String get confirmPasswordLabel => 'Confirm password *';

  @override
  String get employeeSearchHint => 'Search by name, email, employee code...';

  @override
  String get noEmployeesFound => 'No employees found';

  @override
  String get employeeDeleteTitle => 'Retire employee';

  @override
  String employeeDeletePrompt(Object name) {
    return 'Mark \"$name\" as no longer working?';
  }

  @override
  String get employeeResignLastDay => 'Last working day';

  @override
  String get employeeReinstateTitle => 'Reinstate';

  @override
  String employeeReinstatePrompt(Object name) {
    return 'Reinstate \"$name\"? Status changes to Active and the login account is unlocked.';
  }

  @override
  String get auditActEmployeeResign => 'Employee resigned';

  @override
  String get auditActEmployeeReinstate => 'Employee reinstated';

  @override
  String get employeeStatusActive => 'Active';

  @override
  String get employeeStatusInactive => 'Inactive';

  @override
  String get employeeStatusOnLeave => 'On leave';

  @override
  String get chooseTimeRange => 'Choose time range';

  @override
  String get viewRange => 'View by';

  @override
  String get viewRangePayroll => 'Pay period';

  @override
  String get viewRangeWeek => 'Week';

  @override
  String get viewRangeCustom => 'Custom range';

  @override
  String get fromDate => 'From date';

  @override
  String get toDate => 'To date';

  @override
  String get parentDepartment => 'Parent department';

  @override
  String get noParentDepartment => '— None (top level) —';

  @override
  String get dayOvertime => 'Day overtime';

  @override
  String get nightOvertime => 'Night overtime';

  @override
  String get otTime => 'OT time';

  @override
  String get noApprovedRequests => 'No approved requests';

  @override
  String get createAttendanceRequestTitle => 'Create attendance / OT request';

  @override
  String get chooseShiftApply => 'Choose shift to apply';

  @override
  String get requestType => 'Request type';

  @override
  String get leaveAllDay => 'All day';

  @override
  String get searchHint => 'Name, department, note...';

  @override
  String get filterType => 'Type';

  @override
  String get clearFilters => 'Clear filters';

  @override
  String get approve => 'Approve';

  @override
  String get unapprove => 'Unapprove';

  @override
  String get selectAll => 'Select all';

  @override
  String get deselectAll => 'Deselect all';

  @override
  String selectedCount(int count) {
    return '$count selected';
  }

  @override
  String get bulkApprove => 'Bulk approve';

  @override
  String get bulkUnapprove => 'Bulk unapprove';

  @override
  String get bulkEdit => 'Bulk edit';

  @override
  String bulkActionDone(int success, int total) {
    return 'Done $success/$total';
  }

  @override
  String get dayShifts => 'Shifts of the day';

  @override
  String get otDayNight => 'Day / night OT';

  @override
  String get overtimeFromTime => 'From';

  @override
  String get overtimeToTime => 'To';

  @override
  String get otScope => 'OT scope';

  @override
  String get overtimeDuration => 'OT duration';

  @override
  String get timeFormatHint => 'HH:mm';

  @override
  String get pleaseChooseShift => 'Please choose a shift';

  @override
  String get pleaseEnterCheckInTime => 'Please enter check-in time';

  @override
  String get pleaseEnterCheckOutTime => 'Please enter check-out time';

  @override
  String get pleaseEnterOvertimeDuration => 'Please enter OT duration';

  @override
  String get validHhmmFormat => 'Valid format: HH:mm';

  @override
  String get requestSent => 'Request sent';

  @override
  String get rejectRequest => 'Reject request';

  @override
  String get reason => 'Reason';

  @override
  String get enterRejectionReason => 'Enter rejection reason';

  @override
  String get reject => 'Reject';

  @override
  String get durationMustBeHHmm => 'Duration must be in HH:mm format';

  @override
  String get invalidDuration => 'Invalid duration';

  @override
  String get chooseShift => 'Choose shift';

  @override
  String get noShiftsToday => 'No shifts assigned for today';

  @override
  String get attendanceAccountNotLinked =>
      'This account is not linked to any employee';

  @override
  String get attendanceCheckInOutDisabled => 'Check-in/out is disabled';

  @override
  String get attendanceNoShiftsOnDate =>
      'No shift has been assigned for this date';

  @override
  String get loggedInEmployee => 'Logged-in employee';

  @override
  String get todayShift => 'Today\'s shifts';

  @override
  String get checkInSuccess => 'Check-in successful';

  @override
  String get checkOutSuccess => 'Check-out successful';

  @override
  String get locationUnavailable => 'Location unavailable';

  @override
  String get outsideAllowedZone => 'You are outside the allowed check-in zone';

  @override
  String get locationCheckEnabled => 'Enable location-based check-in';

  @override
  String get useCurrentLocation => 'Use current location';

  @override
  String get radius => 'Radius';

  @override
  String get clearLocation => 'Clear location';

  @override
  String get noLocations => 'No work locations set';

  @override
  String get addLocation => 'Add location';

  @override
  String get editLocation => 'Edit location';

  @override
  String get locationName => 'Location name';

  @override
  String get locationRequired => 'Please select a location on the map';

  @override
  String get deleteLocationConfirm => 'Delete location';

  @override
  String get checkInRadius => 'Check-in location';

  @override
  String get checkInTime => 'Check-in time';

  @override
  String get checkOutTime => 'Check-out time';

  @override
  String get workedHours => 'Worked hours';

  @override
  String get historyTitle => 'Attendance history';

  @override
  String get noHistoryThisMonth => 'No attendance history this month';

  @override
  String get createRequest => 'Create request';

  @override
  String get pendingTab => 'Pending';

  @override
  String get apply => 'Apply';

  @override
  String get byDay => 'By day';

  @override
  String get byMonth => 'By month';

  @override
  String get processedTab => 'Processed';

  @override
  String get checkInRequestTime => 'Requested check-in time';

  @override
  String get checkOutRequestTime => 'Requested check-out time';

  @override
  String get updatePasswordSuccess => 'Password changed. Please sign in again';

  @override
  String get errorPrefix => 'Error';

  @override
  String get deleteDepartmentTitle => 'Delete department';

  @override
  String deleteDepartmentPrompt(String name) {
    return 'Delete \"$name\"? Department must not have sub-departments or employees.';
  }

  @override
  String get addDepartment => 'Add department';

  @override
  String get noDepartmentsYet => 'No departments yet';

  @override
  String get createFirstDepartment => 'Create first department';

  @override
  String get managePositions => 'Manage positions';

  @override
  String get addSubDepartment => 'Add sub-department';

  @override
  String get editDepartment => 'Edit department';

  @override
  String get departmentNameLabel => 'Department name *';

  @override
  String get departmentCodeLabel => 'Department code *';

  @override
  String get departmentCodeHintAlt => 'e.g. IT, HR';

  @override
  String get descriptionLabel => 'Description';

  @override
  String get create => 'Create';

  @override
  String get deletePositionTitle => 'Delete position';

  @override
  String deletePositionPrompt(String name) {
    return 'Delete position \"$name\"?';
  }

  @override
  String positionsOfDepartment(String name) {
    return 'Positions — $name';
  }

  @override
  String get addPosition => 'Add position';

  @override
  String get noPositionsYet => 'No positions yet';

  @override
  String get editPosition => 'Edit position';

  @override
  String get positionNameLabel => 'Position name *';

  @override
  String get positionCodeLabel => 'Position code *';

  @override
  String get positionCodeHintText => 'e.g. CEO, SE_SR';

  @override
  String employeeCountLabel(int count) {
    return '$count employees';
  }

  @override
  String get departmentUnassignedDefault => 'Unassigned (default)';

  @override
  String get pleaseChooseDepartment => 'Please choose a department';

  @override
  String get pleaseChoosePosition => 'Please choose a position';

  @override
  String get deleteRoleTitle => 'Delete role';

  @override
  String deleteRolePrompt(String name) {
    return 'Are you sure you want to delete role \"$name\"?';
  }

  @override
  String get addRole => 'Add role';

  @override
  String get editRole => 'Edit role';

  @override
  String get noRolesYet => 'No roles yet';

  @override
  String get roleNameLabel => 'Role name';

  @override
  String get roleNameRequired => 'Role name cannot be empty';

  @override
  String get permissionsLabel => 'Permissions';

  @override
  String get roleGroupsTab => 'Role groups';

  @override
  String get directPermissionsTab => 'Direct permissions';

  @override
  String get noUsersYet => 'No users yet';

  @override
  String get noResults => 'No matching results';

  @override
  String get scopeDepartmentLabel => 'Department scope';

  @override
  String get scopeCompanyLabel => 'Entire company';

  @override
  String get scopeCompanyDesc => 'Not limited to a department';

  @override
  String get scopeSelfLabel => 'Only myself';

  @override
  String get scopeSelfDesc => 'Only view data of the current account';

  @override
  String get scopeMyDepartmentLabel => 'Only my department';

  @override
  String get scopeMyDepartmentDesc =>
      'Limit to exactly the department of the current account';

  @override
  String get scopeMyDepartmentAndBelowLabel => 'My department and below';

  @override
  String get scopeMyDepartmentAndBelowDesc =>
      'Include my department and all descendant departments';

  @override
  String scopeSelfPlusDepartments(int count) {
    return 'Only myself + $count departments';
  }

  @override
  String get scopeOneDepartment => '1 department';

  @override
  String scopeDepartments(int count) {
    return '$count departments';
  }

  @override
  String get orSelectSpecificDepartment => 'Or select a specific department:';

  @override
  String get permUiDashboardView => 'Show Dashboard on menu';

  @override
  String get permUiEmployeeView => 'Show Employees on menu';

  @override
  String get permUiEmployeeCreate => 'Add employee button';

  @override
  String get permUiEmployeeUpdate => 'Edit employee button';

  @override
  String get permUiEmployeeDelete => 'Terminate employee button';

  @override
  String get permUiDepartmentView => 'Show Departments on menu';

  @override
  String get permUiDepartmentManage => 'Add/edit/delete department button';

  @override
  String get permUiPositionManage => 'Add/edit/delete position button';

  @override
  String get permUiAttendanceView => 'Show Attendance on menu';

  @override
  String get permUiAttendanceManage => 'Attendance management button';

  @override
  String get permUiAttendanceSelf => 'Show Personal Attendance menu';

  @override
  String get permUiAttendanceApprove => 'Approve attendance requests';

  @override
  String get permUiShiftView => 'Show Shifts on menu';

  @override
  String get permUiShiftManage => 'Add/edit/delete shift button';

  @override
  String get permUiPayrollView => 'Show Payroll on menu';

  @override
  String get permUiPayrollCreate => 'Create payroll button';

  @override
  String get permUiPayrollApprove => 'Approve payroll button';

  @override
  String get permUiPayrollPay => 'Pay payroll button';

  @override
  String get permUiRoleView => 'Show Roles on menu';

  @override
  String get permUiRoleManage => 'Add/edit/delete role button';

  @override
  String get permUiUserManage => 'Add/edit/delete user button';

  @override
  String get permUiCompanyManage => 'Manage company button';

  @override
  String get permUiLeaveCreateForOthers => 'Create leave request for others';

  @override
  String get permUiLeaveView => 'Display Leave menu and screens';

  @override
  String get permUiLeaveRequestCreate => 'Create leave requests';

  @override
  String get permUiLeaveRequestApprove => 'Approve/reject leave requests';

  @override
  String get permUiLeaveGrantManual => 'Grant leave balance manually';

  @override
  String get permUiLeaveTypeView => 'View leave types list';

  @override
  String get permUiLeaveTypeManage => 'Create/update/delete leave types';

  @override
  String get permUiLeaveAccrualView => 'View accrual rule settings';

  @override
  String get permUiLeaveAccrualManage => 'Manage automatic accrual rules';

  @override
  String get permUiCompanySettingView => 'View company-wide settings';

  @override
  String get permUiCompanySettingManage => 'Manage company-wide settings';

  @override
  String get permDescEmployeeView => 'View employee list';

  @override
  String get permDescEmployeeCreate => 'Create a new employee';

  @override
  String get permDescEmployeeUpdate => 'Update employee information';

  @override
  String get permDescEmployeeDelete => 'Delete/disable employee';

  @override
  String get permDescDepartmentView => 'View department structure';

  @override
  String get permDescDepartmentManage => 'Create/edit/delete department';

  @override
  String get permDescPositionManage => 'Create/edit/delete position';

  @override
  String get permDescAttendanceView => 'View attendance data';

  @override
  String get permDescAttendanceManage => 'Edit attendance';

  @override
  String get permDescAttendanceSelf => 'Self check-in/check-out';

  @override
  String get permDescAttendanceApprove => 'Approve attendance requests';

  @override
  String get permDescShiftView => 'View shifts';

  @override
  String get permDescShiftManage => 'Manage shifts';

  @override
  String get permDescPayrollView => 'View payroll';

  @override
  String get permDescPayrollCreate => 'Create payroll';

  @override
  String get permDescPayrollApprove => 'Approve payroll';

  @override
  String get permDescPayrollPay => 'Mark payroll as paid';

  @override
  String get permDescRoleView => 'View role list';

  @override
  String get permDescRoleManage => 'Create/edit/delete role';

  @override
  String get permDescUserManage => 'Manage user accounts';

  @override
  String get permDescCompanyManage => 'Full company administration';

  @override
  String get permDescLeaveCreateForOthers =>
      'Create leave requests on behalf of other employees within granted scope';

  @override
  String get permDescLeaveView => 'View leave requests and leave balances';

  @override
  String get permDescLeaveRequestCreate => 'Create leave requests';

  @override
  String get permDescLeaveRequestApprove => 'Approve or reject leave requests';

  @override
  String get permDescLeaveGrantManual =>
      'Grant leave balances manually to employees';

  @override
  String get permDescLeaveTypeView => 'View leave type list';

  @override
  String get permDescLeaveTypeManage => 'Create/update/delete leave types';

  @override
  String get permDescLeaveAccrualView => 'View accrual rule configuration';

  @override
  String get permDescLeaveAccrualManage =>
      'Manage automatic leave accrual rules';

  @override
  String get permDescCompanySettingView => 'View company general settings';

  @override
  String get permDescCompanySettingManage => 'Update company general settings';

  @override
  String get permDescDashboardView => 'Show Dashboard on menu';

  @override
  String get assignedShifts => 'Assigned shifts';

  @override
  String get maxShiftsPerDay => 'Maximum 2 shifts per day reached';

  @override
  String get addSecondShift => 'Add second shift';

  @override
  String get customHoursLabel => 'Custom hours';

  @override
  String get shiftTemplatesLabel => 'Shift templates';

  @override
  String get noShiftsAvailable => 'No shifts available';

  @override
  String get editShiftAssignment => 'Edit shift assignment';

  @override
  String get startLabel => 'Start';

  @override
  String get endLabel => 'End';

  @override
  String adminNoteReason(String note) {
    return 'Reason: $note';
  }

  @override
  String get noChangesContent => 'No changes';

  @override
  String get sentAtLabel => 'Sent at:';

  @override
  String get goBack => 'Go back';

  @override
  String get processedTabLabel => 'Processed';

  @override
  String get defaultLabel => 'Default';

  @override
  String get loginToCompany => 'Login to company';

  @override
  String get activate => 'Activate';

  @override
  String get deactivate => 'Deactivate';

  @override
  String get stopped => 'Stopped';

  @override
  String get basicInfo => 'Basic information';

  @override
  String get departmentAndPosition => 'Department & Position';

  @override
  String get additionalInfo => 'Additional information';

  @override
  String get bankInfo => 'Bank information';

  @override
  String get identityCardLabel => 'ID card';

  @override
  String get bankAccountLabel => 'Bank account';

  @override
  String get bankNameLabel => 'Bank';

  @override
  String get monday => 'Monday';

  @override
  String get tuesday => 'Tuesday';

  @override
  String get wednesday => 'Wednesday';

  @override
  String get thursday => 'Thursday';

  @override
  String get friday => 'Friday';

  @override
  String get saturday => 'Saturday';

  @override
  String get sunday => 'Sunday';

  @override
  String applyTimeRange(String from, String to) {
    return 'Apply $from – $to';
  }

  @override
  String get invalidData => 'Invalid data';

  @override
  String get sessionExpired => 'Session expired, please sign in again';

  @override
  String get noPermissionForAction => 'No permission for this action';

  @override
  String get dataNotFound => 'Data not found';

  @override
  String get dataConflict => 'Data conflict, please check again';

  @override
  String get serverErrorTryLater => 'Server error, please try again later';

  @override
  String cannotConnectServerCode(String code) {
    return 'Cannot connect to server (error code $code)';
  }

  @override
  String get leaveApplyDepartment => 'Apply department';

  @override
  String get leaveAllCompany => 'All company';

  @override
  String get leaveTypeLabel => 'Leave type';

  @override
  String get leaveTypeCode => 'Leave type code';

  @override
  String get leaveTypeName => 'Leave type name';

  @override
  String get leaveCreateRequest => 'Create leave request';

  @override
  String get leaveManualGrant => 'Manual grant';

  @override
  String get leaveRequestsTab => 'Leave requests';

  @override
  String get leaveTypesTab => 'Leave types';

  @override
  String get leaveRulesTab => 'Accrual settings';

  @override
  String get leaveRequestHistory => 'Request history';

  @override
  String get leaveCurrentBalance => 'Current leave balance';

  @override
  String get leaveRemaining => 'Remaining';

  @override
  String get leaveValidity => 'Validity';

  @override
  String get leaveAddType => 'Add leave type';

  @override
  String get leaveEditType => 'Update leave type';

  @override
  String get leaveUnit => 'Unit';

  @override
  String get leaveDeductPerDay => 'Deduct per day';

  @override
  String get leavePaid => 'Paid leave';

  @override
  String get leaveUnpaid => 'Unpaid leave';

  @override
  String get leaveAddRule => 'Add accrual rule';

  @override
  String get leaveEditRule => 'Update accrual rule';

  @override
  String get leaveRunNow => 'Run now';

  @override
  String get leaveUnitDay => 'day(s)';

  @override
  String get leaveUnitHour => 'hour(s)';

  @override
  String get leaveGrantAmount => 'Grant amount';

  @override
  String get leaveFrequency => 'Frequency';

  @override
  String get leaveDayOfMonth => 'Day of month';

  @override
  String get leaveMonthOfYear => 'Month of year';

  @override
  String get leaveMinTenure => 'Minimum tenure years';

  @override
  String get leaveExpireAfterDays => 'Expire after X days (optional)';

  @override
  String get leaveUnlimited => 'Unlimited';

  @override
  String get leaveValidFrom => 'Valid from';

  @override
  String get leaveValidTo => 'Valid to';

  @override
  String get leaveByDay => 'By day';

  @override
  String get leaveByHour => 'By hour';

  @override
  String get leaveFromTime => 'From time';

  @override
  String get leaveToTime => 'To time';

  @override
  String get leaveRequestMode => 'Request mode';

  @override
  String get leaveAmount => 'Amount';

  @override
  String get leaveAmountGtZero => 'Amount must be > 0';

  @override
  String get leaveRuleName => 'Rule name';

  @override
  String get leaveRequestCreated => 'Leave request created';

  @override
  String get leaveManualGrantCreated => 'Manual leave grant created';

  @override
  String get leaveRequestApproved => 'Leave request approved';

  @override
  String get leaveRejectRequest => 'Reject request';

  @override
  String get leaveRequestRejected => 'Leave request rejected';

  @override
  String get leaveTypeCreated => 'Leave type created';

  @override
  String get leaveTypeUpdated => 'Leave type updated';

  @override
  String get leaveTypeDeleted => 'Leave type deleted';

  @override
  String get leaveRuleCreated => 'Accrual rule created';

  @override
  String get leaveRuleUpdated => 'Accrual rule updated';

  @override
  String get leaveRuleDeleted => 'Accrual rule deleted';

  @override
  String get leaveDeleteTypeConfirm =>
      'Are you sure you want to delete this leave type?';

  @override
  String get leaveDeleteRuleConfirm =>
      'Are you sure you want to delete this accrual rule?';

  @override
  String get leaveAccrualRunDone => 'Auto accrual executed';

  @override
  String get leaveCompanySettingTitle => 'Company leave settings';

  @override
  String get leaveHoursPerDay => 'How many hours per day';

  @override
  String get payrollSettings => 'Payroll';

  @override
  String get standardWorkDaysLabel => 'Standard work days / month';

  @override
  String get payrollCutoffDayLabel => 'Payroll cutoff day (period start)';

  @override
  String get daysSuffix => 'days';

  @override
  String get hourSuffix => 'hours';

  @override
  String get companySettings => 'Company settings';

  @override
  String get companySettingDayNightMode => 'Enable day/night mode';

  @override
  String get companySettingOtMode => 'Enable OT mode';

  @override
  String get companySettingDayFrom => 'Day starts at';

  @override
  String get companySettingDayTo => 'Day ends at';

  @override
  String companySettingNightSummary(String end, String start) {
    return 'Night: $end ~ $start';
  }

  @override
  String get companySettingAttendanceWindowTitle => 'Check-in/out time window';

  @override
  String get companySettingCheckInBefore => 'Check-in before shift';

  @override
  String get companySettingCheckInAfter => 'Check-in after shift';

  @override
  String get companySettingCheckOutBefore => 'Check-out before shift';

  @override
  String get companySettingCheckOutAfter => 'Check-out after shift';

  @override
  String get invalidTimeFormat => 'Invalid time format (use HH:mm)';

  @override
  String get companySettingLeaveTitle => 'Leave settings';

  @override
  String get leaveRemainingDays => 'Remaining leave days';

  @override
  String get leaveRemainingBalance => 'Leave balance';

  @override
  String get leaveCancelRequest => 'Cancel request';

  @override
  String get leaveCancelConfirm =>
      'Are you sure you want to cancel this leave request? Your balance will be restored.';

  @override
  String get leaveCancelledSuccess => 'Leave request cancelled';

  @override
  String get cannotConnectServer =>
      'Cannot connect to server, please check your network';

  @override
  String get leaveDepleted => 'Depleted';

  @override
  String get leaveExpired => 'Expired';

  @override
  String get payrollList => 'Payroll list';

  @override
  String get payrollGenerate => 'Generate payroll';

  @override
  String get payrollGenerateBtn => 'Generate payroll';

  @override
  String get exportPayroll => 'Export Payroll Excel';

  @override
  String get exportPayrollSuccess => 'Payroll exported successfully';

  @override
  String get exportPayslips => 'Export Payslips';

  @override
  String exportPayslipsSelected(int count) {
    return 'Export payslips ($count)';
  }

  @override
  String get exportPayslipsSuccess => 'Payslips exported successfully';

  @override
  String monthLabel(int month) {
    return 'Month $month';
  }

  @override
  String get searchEmployeeHint => 'Search employees to add...';

  @override
  String get incomeSection => 'Income';

  @override
  String get allowanceSection => 'Allowance';

  @override
  String get deductionSection => 'Deductions';

  @override
  String payrollDeleteConfirm(int month, int year, String employee) {
    return 'Delete payroll for $month/$year for \"$employee\"?';
  }

  @override
  String get payrollDeleteAction => 'Delete';

  @override
  String get payrollRecalculateDone => 'Payroll recalculated';

  @override
  String get payrollRecalculateTooltip => 'Recalculate using formula';

  @override
  String get payrollPickFormulaTitle => 'Choose payroll formula';

  @override
  String get payrollPickFormulaCustomSubtitle =>
      'Edited formula · applies only to this payroll';

  @override
  String payrollPickFormulaDateSubtitle(String date) {
    return 'Effective: $date';
  }

  @override
  String get payrollPickFormulaRecentNote => 'Closest to the selected month';

  @override
  String get payrollRecalculateAction => 'Recalculate';

  @override
  String get payslip => 'Payslip';

  @override
  String get payrollStatusDraft => 'Draft';

  @override
  String get payrollStatusApproved => 'Approved';

  @override
  String get payrollStatusPaid => 'Paid';

  @override
  String get payrollApprove => 'Approve';

  @override
  String get payrollPay => 'Mark as paid';

  @override
  String get payrollEdit => 'Edit';

  @override
  String get baseSalary => 'Base salary';

  @override
  String get baseSalaryMonthly => 'Grade salary / month';

  @override
  String get baseSalaryPerDay => 'Rate per day';

  @override
  String get baseSalaryPerHour => 'Grade salary / hour';

  @override
  String get actualWorkDays => 'Actual work days';

  @override
  String get actualWorkHours => 'Actual work hours';

  @override
  String get grossSalary => 'Gross salary';

  @override
  String get netSalary => 'Net salary';

  @override
  String get allowance => 'Allowance';

  @override
  String get bonus => 'Bonus';

  @override
  String get overtimePay => 'Overtime pay';

  @override
  String get socialInsurance => 'Social insurance (8%)';

  @override
  String get healthInsurance => 'Health insurance (1.5%)';

  @override
  String get unemploymentInsurance => 'Unemployment insurance (1%)';

  @override
  String get personalIncomeTax => 'Personal income tax';

  @override
  String get otherDeductions => 'Other deductions';

  @override
  String get presentDays => 'Working days';

  @override
  String get overtimeHours => 'Overtime hours';

  @override
  String get dayShiftHours => 'Day shift hours';

  @override
  String get nightShiftHours => 'Night shift hours';

  @override
  String get otDayShift => 'OT day shift';

  @override
  String get otNightShift => 'OT night shift';

  @override
  String get salaryHistory => 'Salary history';

  @override
  String get salaryHistoryAdd => 'Add salary level';

  @override
  String get effectiveDate => 'Effective date';

  @override
  String get payrollMonthlyHistory => 'Payroll history';

  @override
  String get salaryGradeHistory => 'Salary grade history';

  @override
  String get actualSalary => 'Actual salary';

  @override
  String get totalDeductions => 'Total deductions';

  @override
  String get payrollNoSalaryConfig => 'No salary configured for this employee';

  @override
  String get payrollConfirmApprove => 'Confirm payroll approval?';

  @override
  String get payrollConfirmPay => 'Confirm payment?';

  @override
  String get selfPayroll => 'My payslips';

  @override
  String get salaryGrade => 'Salary Grade';

  @override
  String get salaryGradeAdd => 'Add grade';

  @override
  String get salaryGradeEdit => 'Edit grade';

  @override
  String get salaryGradeCode => 'Code';

  @override
  String get salaryGradeName => 'Name';

  @override
  String get payTypeDaily => 'Daily';

  @override
  String get payTypeHourly => 'Hourly';

  @override
  String get payTypeMonthly => 'Monthly';

  @override
  String get payMonthShort => 'Monthly';

  @override
  String get unitMonth => 'month';

  @override
  String get baseRate => 'Base rate';

  @override
  String get salaryFormula => 'Salary Formula';

  @override
  String get formulaGross => 'Gross formula';

  @override
  String get formulaNet => 'Net formula';

  @override
  String get formulaVariables => 'Variables';

  @override
  String get formulaValidate => 'Validate';

  @override
  String get formulaValid => 'Formula is valid';

  @override
  String get formulaInvalid => 'Formula has errors';

  @override
  String get formulaTabGrade => 'Salary Grades';

  @override
  String get formulaTabFormula => 'Formulas';

  @override
  String get formulaTabPayroll => 'Payroll';

  @override
  String get formulaTabVariables => 'Variables';

  @override
  String get varColName => 'Variable';

  @override
  String get varColDesc => 'Description';

  @override
  String get varColExpr => 'Expression';

  @override
  String get varColScope => 'Scope';

  @override
  String get varColActions => 'Actions';

  @override
  String get varAddGlobal => 'Add Global Variable';

  @override
  String get varScopeSystem => 'System';

  @override
  String get varScopeGlobal => 'Company-wide';

  @override
  String get varEditGlobal => 'Edit Global Variable';

  @override
  String get varAddGlobalTitle => 'Add Global Variable';

  @override
  String get varNameHint => 'E.g. BONUS_RATE';

  @override
  String get varNameLabel => 'Variable name (A-Z, 0-9, _)';

  @override
  String get varDescLabel => 'Description (optional)';

  @override
  String get varExprLabel => 'Expression';

  @override
  String get varExprHint => 'E.g. BASE_RATE * 0.5';

  @override
  String get varExprValid => 'Expression is valid';

  @override
  String get varChipInsertHint => 'Tap a chip to insert into expression';

  @override
  String get varCannotDelete => 'Cannot delete';

  @override
  String varUsedInFormulas(Object count) {
    return 'is used in $count formula(s)';
  }

  @override
  String get varFixFormulasFirst =>
      'Please remove this variable from the formulas above first.';

  @override
  String get varPrivateSection => 'Private Variables (this formula)';

  @override
  String get varGlobalSection => 'Global Variables (company-wide)';

  @override
  String get varNoPrivate => 'No private variables yet';

  @override
  String get varNoGlobal => 'No global variables yet';

  @override
  String get varAddPrivate => 'Add private variable';

  @override
  String get varEditPrivate => 'Edit private variable';

  @override
  String get disableUserTitle => 'Disable account';

  @override
  String disableUserPrompt(Object name) {
    return 'Are you sure you want to disable $name\'s account?';
  }

  @override
  String get disable => 'Disable';

  @override
  String get quickFillPanel => 'Quick fill shift';

  @override
  String get quickFillHint => 'Select a shift below then tap a cell to assign';

  @override
  String get quickFillClearSelection => 'Clear selection';

  @override
  String get quickFillCustomHours => 'Custom hours';

  @override
  String get quickFillNoShifts => 'No shifts available';

  @override
  String get shiftGroup => 'Group';

  @override
  String get shiftGroupHint => 'e.g. Office shift, Technical shift...';

  @override
  String get shiftGroupUngrouped => 'Ungrouped';

  @override
  String get adminOverrideTitle => 'Admin override';

  @override
  String get adminOverrideHint => 'Leave blank to use actual data';

  @override
  String get adminOverrideOtDay => 'OT day (minutes)';

  @override
  String get adminOverrideOtNight => 'OT night (minutes)';

  @override
  String get adminOverrideBreak => 'Break (minutes)';

  @override
  String get adminOverrideNote => 'Override note';

  @override
  String get adminOverrideClear => 'Clear override';

  @override
  String get adminOverrideActive => 'Override active';

  @override
  String get shiftAssignmentApproved => 'Shift approved';

  @override
  String get shiftAssignmentApprovedCannotDelete =>
      'This shift has been approved. Please unapprove it before deleting.';

  @override
  String get exportExcel => 'Export Excel';

  @override
  String get exportSuccess => 'File exported successfully';

  @override
  String get importExcel => 'Import Excel';

  @override
  String get importSuccess => 'Data imported successfully';

  @override
  String get importPreviewRow => 'Row';

  @override
  String get importPreviewTitle => 'Preview changes';

  @override
  String get importPreviewCreate => 'New';

  @override
  String get importPreviewUpdate => 'Update';

  @override
  String get importPreviewMerge => 'Merge';

  @override
  String get importPreviewWarn => 'Warning';

  @override
  String get importPreviewNoChange => 'No change';

  @override
  String get importPreviewEmpty => 'No changes detected';

  @override
  String get importConfirm => 'Confirm import';

  @override
  String get importPreviewOld => 'Old';

  @override
  String get importPreviewNew => 'New';

  @override
  String get importPreviewDelete => 'Delete';

  @override
  String get importPreviewDeleteWarning => 'Impact warning';

  @override
  String get exportAttendance => 'Export Attendance Excel';

  @override
  String get importAttendance => 'Import Attendance Excel';

  @override
  String get importAttendanceSuccess => 'Attendance imported successfully';

  @override
  String get excelScreenTitle => 'Import / Export Data';

  @override
  String get excelExportTitle => 'Export Data';

  @override
  String get excelExportSubtitle =>
      'Select modules to export. Leave empty to export all.';

  @override
  String get excelExportButton => 'Select & Export';

  @override
  String excelExportButtonN(int n) {
    return 'Select & Export ($n)';
  }

  @override
  String get excelExportHint =>
      'The exported Excel file contains a \"Command\" column. Fill in CREATE / UPDATE / MERGE / DELETE then re-import to apply bulk changes.';

  @override
  String get excelModuleEmployee => 'Employees';

  @override
  String get excelModuleDepartment => 'Departments';

  @override
  String get excelModulePosition => 'Positions';

  @override
  String get excelModuleShift => 'Work Shifts';

  @override
  String get excelModuleShiftAssignment => 'Shift Assignments';

  @override
  String get excelImportTitle => 'Import Data';

  @override
  String get excelImportSubtitle =>
      'Select an Excel file (with Command column filled) to preview and import.';

  @override
  String get excelImportDropzone => 'Click to select .xlsx file';

  @override
  String get excelImportPreviewBtn => 'Preview & Import';

  @override
  String get excelImportClearFile => 'Clear file';

  @override
  String get excelImportResultDownload => 'Download result file';

  @override
  String excelImportResultOk(int n) {
    return '$n succeeded';
  }

  @override
  String excelImportResultError(int n) {
    return '$n errors';
  }

  @override
  String excelImportResultSkip(int n) {
    return '$n skipped';
  }

  @override
  String get excelStepExport => 'Export sample above';

  @override
  String get excelStepFill =>
      'Fill Command:\nCREATE / UPDATE /\nMERGE / DELETE';

  @override
  String get excelStepPick => 'Select filled file';

  @override
  String get excelStepPreview => 'Preview changes';

  @override
  String get excelStepConfirm => 'Confirm → get result file';

  @override
  String get excelHistoryTitle => 'History';

  @override
  String get excelHistoryEmpty => 'No history yet.';

  @override
  String get excelHistoryTypeExport => 'Export';

  @override
  String get excelHistoryTypeImport => 'Import';

  @override
  String get excelHistoryFilterType => 'Type';

  @override
  String get excelHistoryFilterModule => 'Module';

  @override
  String get excelHistoryFilterFrom => 'From date';

  @override
  String get excelHistoryFilterTo => 'To date';

  @override
  String get excelHistoryModuleAll => 'All';

  @override
  String get excelHistoryModuleEmployee => 'Employee';

  @override
  String get excelHistoryModuleDepartment => 'Department';

  @override
  String get excelHistoryModulePosition => 'Position';

  @override
  String get excelHistoryModuleShift => 'Shift';

  @override
  String get excelHistoryModuleAttendance => 'Attendance';

  @override
  String get excelHistoryModulePayroll => 'Payroll';

  @override
  String get excelHistoryDownload => 'Re-download';

  @override
  String excelHistoryOk(int n) {
    return '$n succeeded';
  }

  @override
  String excelHistoryError(int n) {
    return '$n errors';
  }

  @override
  String excelHistorySkip(int n) {
    return '$n skipped';
  }

  @override
  String get excelHistoryTypeReport => 'Report';

  @override
  String get excelModulePayroll => 'Payroll';

  @override
  String get excelModuleLeaveRequest => 'Leave requests';

  @override
  String get excelModuleAttendanceRequest => 'Attendance requests';

  @override
  String get excelModuleTimeclockPunch => 'Time clock punches';

  @override
  String get excelModuleAttendance => 'Attendance';

  @override
  String get excelModuleUniversal => 'Data';

  @override
  String get excelModuleSalaryGrade => 'Salary Grades';

  @override
  String get excelModuleSalaryFormula => 'Salary Formulas';

  @override
  String get excelModuleFormulaVariable => 'Formula Variables';

  @override
  String get excelModuleLeaveType => 'Leave Types';

  @override
  String get excelModuleLeaveGrant => 'Leave Balances';

  @override
  String get reportScreenTitle => 'Reports';

  @override
  String get reportScreenSubtitle => 'Export business reports to Excel';

  @override
  String get reportGroupEmployee => 'Employee Reports';

  @override
  String get reportGroupAttendance => 'Attendance Reports';

  @override
  String get reportGroupPayroll => 'Payroll Reports';

  @override
  String get reportGroupLeave => 'Leave Reports';

  @override
  String get reportEmployee => 'Employee Headcount';

  @override
  String get reportEmployeeDesc => 'Active/inactive employees by department';

  @override
  String get reportNewHires => 'New Hires';

  @override
  String get reportNewHiresDesc =>
      'New employees joined in the selected period';

  @override
  String get reportResigned => 'Resigned Employees';

  @override
  String get reportResignedDesc => 'Employees who left in the selected period';

  @override
  String get reportAttendanceSummary => 'Attendance Summary';

  @override
  String get reportAttendanceSummaryDesc =>
      'Present, absent, late counts per employee over a date range';

  @override
  String get reportLateCheckin => 'Late Check-in Report';

  @override
  String get reportLateCheckinDesc => 'Employees with late check-in frequency';

  @override
  String get reportOvertimeSummary => 'Overtime Summary';

  @override
  String get reportOvertimeSummaryDesc =>
      'Total OT hours per employee over a date range';

  @override
  String get reportPayrollSummary => 'Payroll Cost Summary';

  @override
  String get reportPayrollSummaryDesc =>
      'Monthly payroll cost breakdown by department';

  @override
  String get reportPayrollDetail => 'Payroll Detail';

  @override
  String get reportPayrollDetailDesc =>
      'Full salary detail for all employees in selected month';

  @override
  String get reportLeaveBalance => 'Leave Balance Summary';

  @override
  String get reportLeaveBalanceDesc =>
      'Remaining leave days per employee per leave type';

  @override
  String get reportLeaveUsage => 'Leave Usage';

  @override
  String get reportLeaveUsageDesc =>
      'Leave requests and consumption in the selected period';

  @override
  String get reportFilterYear => 'Year';

  @override
  String get reportFilterMonth => 'Month';

  @override
  String get reportFilterDepartment => 'Department';

  @override
  String get reportFilterAllDepts => 'All departments';

  @override
  String get reportExportBtn => 'Export to Excel';

  @override
  String get reportExporting => 'Exporting...';

  @override
  String get reportExportSuccess => 'Report exported successfully';

  @override
  String get reportExportOptions => 'Export options';

  @override
  String get reportGroupYearly => 'Yearly Overview';

  @override
  String get reportYearlyOverview => 'Yearly Overview Report';

  @override
  String get reportYearlyOverviewDesc =>
      'Full-year management report — payroll, HR, attendance & leave trends with embedded charts';

  @override
  String get dashboardErrorLoad => 'Failed to load dashboard data';

  @override
  String get dashboardOnLeave => 'On Leave';

  @override
  String get dashboardPayrollDraft => 'Draft';

  @override
  String get dashboardPayrollApproved => 'Approved';

  @override
  String get dashboardPayrollPaid => 'Paid';

  @override
  String get dashboardNoPayroll => 'No payroll yet';

  @override
  String get dashboardNoAttendance => 'No attendance records today';

  @override
  String dashboardCheckIn(String time) {
    return 'In: $time';
  }

  @override
  String dashboardCheckOut(String time) {
    return 'Out: $time';
  }

  @override
  String get dashboardNotCheckedIn => 'Not checked in';

  @override
  String get dashboardFilterDepartment => 'Filter by department';

  @override
  String get today => 'Today';

  @override
  String get dashboardTabAnalytics => 'Analytics';

  @override
  String get dashboardAnalyticsSalaryTrend => 'Monthly payroll';

  @override
  String get dashboardAnalyticsAttendanceTrend => 'Attendance trend (90 days)';

  @override
  String get dashboardAnalyticsTopLate => 'Most late arrivals';

  @override
  String get dashboardAnalyticsOverall => 'Summary';

  @override
  String get dashboardAnalyticsLateDays => 'late days';

  @override
  String get dashboardAnalyticsNoData => 'No analytics data yet';

  @override
  String get dashboardAnalyticsDailyTimeline => 'Daily hours & cost trend';

  @override
  String get dashboardAnalyticsDailyTimelineSubtitle =>
      'Solid: work hours — Dashed: estimated cost';

  @override
  String get dashboardAnalyticsHours => 'Work hours';

  @override
  String get dashboardTabDay => 'Day';

  @override
  String get dashboardTabMonth => 'Month';

  @override
  String get dashboardTabRange => 'Range';

  @override
  String get dashboardRangeTotalWorkDays => 'Total work days';

  @override
  String get dashboardRangeTotalLate => 'Late';

  @override
  String get dashboardRangeTotalAbsent => 'Absent';

  @override
  String get dashboardRangeTotalLeave => 'On leave';

  @override
  String get dashboardRangePresent => 'Present';

  @override
  String get dashboardRangeFrom => 'From';

  @override
  String get dashboardRangeTo => 'To';

  @override
  String get dashboardRangeNoData => 'No data for this period';

  @override
  String get dashboardTooltipGrade => 'Grade';

  @override
  String get dashboardTooltipHours => 'Hours';

  @override
  String get dashboardTooltipAmount => 'Amount';

  @override
  String get dashboardTooltipTotal => 'Total';

  @override
  String get dashboardTabOverview => 'Overview';

  @override
  String get dashboardTabAttendance => 'Attendance';

  @override
  String get dashboardKpiNewHires => 'New Hires';

  @override
  String get dashboardKpiResigned => 'Resigned';

  @override
  String get dashboardKpiAttendanceRate => 'Attendance Rate';

  @override
  String get dashboardKpiAttritionRate => 'Attrition';

  @override
  String get dashboardKpiCurrentPayroll => 'Latest payroll';

  @override
  String get dashboardKpiThisMonth => 'this month';

  @override
  String get dashboardKpiVsLastMonth => 'vs last month';

  @override
  String get dashboardKpiNoChange => 'no change';

  @override
  String get dashboardRisks => 'Risks & Warnings';

  @override
  String get dashboardRisksRepeatedLate => 'Repeated Lateness';

  @override
  String get dashboardRisksMissingCheckout => 'Missing Checkout';

  @override
  String get dashboardRisksProbationEnding => 'Probation Ending';

  @override
  String get dashboardRisksNoSalaryGrade => 'No Salary Config';

  @override
  String get dashboardRisksNoContract => 'No Contract';

  @override
  String get dashboardRisksNoWarnings => 'No active warnings';

  @override
  String dashboardRisksTimeThisMonth(int n) {
    return '$n× this month';
  }

  @override
  String dashboardRisksDaysLeft(int n) {
    return '$n days left';
  }

  @override
  String dashboardRisksCheckedInAt(String time) {
    return 'In: $time';
  }

  @override
  String dashboardRisksJoinedOn(String date) {
    return 'Joined: $date';
  }

  @override
  String get dashboardAttendancePeriodWeek => 'Last 7 days';

  @override
  String get dashboardAttendancePeriodMonth => 'This month';

  @override
  String get dashboardAttendancePeriodCustom => 'Custom range';

  @override
  String get unitHour => 'Hour';

  @override
  String get unitDay => 'Day';

  @override
  String get adminTabCompanies => 'Companies';

  @override
  String get adminTabOverview => 'Overview';

  @override
  String get adminStatsTotalCompanies => 'Total Companies';

  @override
  String get adminStatsActiveCompanies => 'Active';

  @override
  String get adminStatsInactiveCompanies => 'Inactive';

  @override
  String get adminStatsTotalEmployees => 'Total Employees';

  @override
  String get adminStatsTotalUsers => 'Total Accounts';

  @override
  String adminStatsPayrollThisMonth(int month, int year) {
    return 'Payroll $month/$year';
  }

  @override
  String get adminStatsCompanyGrowth => 'Company Growth';

  @override
  String get adminStatsPayrollByCompany => 'Payroll by Company';

  @override
  String get adminStatsPickMonth => 'Select month';

  @override
  String get adminStatsNoPayroll => 'No payroll data this month';

  @override
  String adminStatsEmployees(int count) {
    return '$count employees';
  }

  @override
  String adminStatsPayrolls(int count) {
    return '$count payslips';
  }

  @override
  String get adminStatsLoadError => 'Failed to load system stats';

  @override
  String adminCompanyCount(int count) {
    return '$count companies';
  }

  @override
  String get excelColEmployeeCode => 'Employee Code';

  @override
  String get excelColEmployeeFullName => 'Full Name';

  @override
  String get excelColEmployeeEmail => 'Email';

  @override
  String get excelColEmployeePhone => 'Phone Number';

  @override
  String get excelColEmployeeGender => 'Gender';

  @override
  String get excelColEmployeeDateOfBirth => 'Date of Birth';

  @override
  String get excelColEmployeeJoinDate => 'Join Date';

  @override
  String get excelColEmployeeLeaveDate => 'Leave Date';

  @override
  String get excelColEmployeeStatus => 'Status';

  @override
  String get excelColEmployeeDepartmentCode => 'Department';

  @override
  String get excelColEmployeePositionCode => 'Position';

  @override
  String get excelColEmployeeSalaryGradeCode => 'Salary Grade';

  @override
  String get excelColEmployeeContractSalary => 'Contract Salary';

  @override
  String get excelColEmployeeIdentityCard => 'ID Card';

  @override
  String get excelColEmployeeAddress => 'Address';

  @override
  String get excelColEmployeePersonalEmail => 'Personal Email';

  @override
  String get excelColEmployeeBankAccount => 'Bank Account';

  @override
  String get excelColEmployeeBankName => 'Bank Name';

  @override
  String get excelColAttendanceDate => 'Date (*)';

  @override
  String get excelColAttendanceEmployeeCode => 'Employee Code (*)';

  @override
  String get excelColAttendanceEmployeeName => 'Full Name';

  @override
  String get excelColAttendanceDepartmentName => 'Department';

  @override
  String get excelColAttendanceStatus => 'Status';

  @override
  String get excelColAttendanceCheckIn => 'Check-in';

  @override
  String get excelColAttendanceCheckOut => 'Check-out';

  @override
  String get excelColAttendanceNote => 'Note';

  @override
  String get excelColAttendanceSnapActualHours => 'Actual Hours';

  @override
  String get excelColAttendanceSnapDayOt => 'Day OT';

  @override
  String get excelColAttendanceSnapNightOt => 'Night OT';

  @override
  String get excelColAttendanceApproved => 'Approved';

  @override
  String get excelColAttendanceOverrideCheckIn => 'Override Check-in';

  @override
  String get excelColAttendanceOverrideCheckOut => 'Override Check-out';

  @override
  String get excelColAttendanceOverrideBreakMinutes => 'Override Break (min)';

  @override
  String get excelColAttendanceOverrideOtDayMinutes => 'Override Day OT (min)';

  @override
  String get excelColAttendanceOverrideOtNightMinutes =>
      'Override Night OT (min)';

  @override
  String get excelColPayrollYear => 'Year';

  @override
  String get excelColPayrollMonth => 'Month';

  @override
  String get excelColPayrollEmployeeCode => 'Employee Code';

  @override
  String get excelColPayrollEmployeeName => 'Full Name';

  @override
  String get excelColPayrollDepartmentName => 'Department';

  @override
  String get excelColPayrollPositionName => 'Position';

  @override
  String get excelColPayrollSalaryGradeCode => 'Salary Grade';

  @override
  String get excelColPayrollPayType => 'Pay Type';

  @override
  String get excelColPayrollBaseSalary => 'Base Salary';

  @override
  String get excelColPayrollAllowance => 'Allowance';

  @override
  String get excelColPayrollBonus => 'Bonus';

  @override
  String get excelColPayrollOvertimePay => 'Overtime Pay';

  @override
  String get excelColPayrollGrossSalary => 'Gross Salary';

  @override
  String get excelColPayrollSocialInsurance => 'Social Insurance';

  @override
  String get excelColPayrollHealthInsurance => 'Health Insurance';

  @override
  String get excelColPayrollUnemploymentInsurance => 'Unemployment Insurance';

  @override
  String get excelColPayrollPersonalIncomeTax => 'Personal Income Tax';

  @override
  String get excelColPayrollOtherDeductions => 'Other Deductions';

  @override
  String get excelColPayrollNetSalary => 'Net Salary';

  @override
  String get excelColPayrollStatus => 'Status';

  @override
  String get excelColPayrollNote => 'Note';

  @override
  String get excelColPayrollPeriodFrom => 'Period From';

  @override
  String get excelColPayrollPeriodTo => 'Period To';

  @override
  String get excelColPayrollStandardWorkDays => 'Standard Work Days';

  @override
  String get excelColPayrollPresentDays => 'Present Days';

  @override
  String get excelColPayrollDayHours => 'Day Hours';

  @override
  String get excelColPayrollNightHours => 'Night Hours';

  @override
  String get excelColPayrollDayOt => 'Day OT';

  @override
  String get excelColPayrollNightOt => 'Night OT';

  @override
  String get excelFilterDepartment => 'Department';

  @override
  String get excelFilterYear => 'Year';

  @override
  String get excelFilterMonth => 'Month';

  @override
  String get excelFilterStatus => 'Status';

  @override
  String get excelFilterAll => 'All';

  @override
  String get shiftReminderDesc =>
      'Receive a notification before your shift starts';

  @override
  String get shiftReminderMinutesLabel => 'Remind before (minutes)';

  @override
  String get notificationSaveSuccess => 'Notification settings saved';

  @override
  String get notificationTestNoDevice =>
      'This device has no notification token yet — check the app\'s notification permission and your connection';

  @override
  String get notificationRegisterButton => 'Register this device';

  @override
  String get notificationRegisterHint =>
      'Register so this device receives push notifications. An account can register several devices.';

  @override
  String get notificationRegisterDone =>
      'This device is now registered for notifications';

  @override
  String get notificationRegisteredButton => 'This device is registered';

  @override
  String get notificationThisRegistered =>
      'This device is receiving push notifications';

  @override
  String get notificationThisNotRegistered =>
      'This device is not registered for push notifications — click \"Register this device\"';

  @override
  String get notificationThisNoPermission =>
      'This device has no notification permission yet — click \"Register this device\" to turn it on';

  @override
  String get notificationTestPermissionDenied =>
      'Notifications are turned off for this app — enable them in your phone\'s Settings → Apps → BossKin → Notifications';

  @override
  String get notificationPermissionDeniedWeb =>
      'Your browser is blocking BossKin notifications — click the lock icon next to the address → Notifications → Allow, then try again';

  @override
  String get errorAttendanceLocationRequired =>
      'Company requires GPS for check-in — please open the app';

  @override
  String get checkInOutNotifTitle => 'Quick check-in / check-out notification';

  @override
  String get checkInOutNotifDesc =>
      'Get a check-in button before shift and check-out button after shift';

  @override
  String get checkInOutNotifMinutesLabel => 'Time window (minutes)';

  @override
  String minutesBefore(int minutes) {
    return '$minutes minutes before';
  }

  @override
  String get markAllAsRead => 'Mark all as read';

  @override
  String get noNotificationsYet => 'No notifications yet';

  @override
  String impersonationBanner(String company) {
    return 'Viewing company $company as system administrator';
  }

  @override
  String get impersonationExit => 'Exit';

  @override
  String get periodLockButton => 'Lock periods';

  @override
  String periodLockTitle(String year) {
    return 'Attendance periods $year';
  }

  @override
  String periodLabel(String month, String year) {
    return 'Period $month/$year';
  }

  @override
  String get periodLocked => 'Locked';

  @override
  String get periodOpen => 'Open';

  @override
  String get periodLockAction => 'Lock';

  @override
  String get periodUnlockAction => 'Reopen';

  @override
  String periodLockConfirm(String period, String from, String to) {
    return 'Lock period $period ($from – $to)? After locking, nobody can change attendance, requests, leave or shift assignments in this range.';
  }

  @override
  String get periodUnlockReasonHint => 'Reason for reopening (required)';

  @override
  String periodLockedAt(String time) {
    return 'Locked at $time';
  }

  @override
  String periodReopened(String reason) {
    return 'Reopened: $reason';
  }

  @override
  String get periodLockDone => 'Period locked';

  @override
  String get periodUnlockDone => 'Period reopened';

  @override
  String get leaveRequiresBalance => 'Deduct from leave balance';

  @override
  String get leaveRequiresBalanceHint =>
      'Turn off for unlimited types (unpaid, sick, statutory…): no balance needed, nothing is deducted';

  @override
  String get leaveNoBalance => 'No balance';

  @override
  String get permModuleExcel => 'Combined Excel';

  @override
  String get permUiAttendanceRecordApprove =>
      'Approve / unapprove buttons on the timesheet';

  @override
  String get permDescAttendanceRecordApprove =>
      'Approve / unapprove timesheet entries';

  @override
  String get permUiAttendancePeriodLock =>
      'Lock periods button on the Attendance screen';

  @override
  String get permDescAttendancePeriodLock => 'Lock / reopen attendance periods';

  @override
  String get permUiExcelExport =>
      'Export the combined Excel file (only sheets for permitted modules)';

  @override
  String get permDescExcelExport => 'Export combined Excel';

  @override
  String get permUiExcelImport =>
      'Import the combined Excel file (only sheets for permitted modules)';

  @override
  String get permDescExcelImport => 'Import combined Excel';

  @override
  String get payQuickAddItem => 'Quick add item';

  @override
  String get payManualItemAmount => 'Amount';

  @override
  String get auditActPayrollManualItemAdd => 'Quick add item to payslip';

  @override
  String get auditActPayrollManualItemRemove =>
      'Remove quick item from payslip';

  @override
  String payAddItemTitle(String item) {
    return 'Add $item';
  }

  @override
  String payEditItemTitle(String item) {
    return 'Edit $item';
  }

  @override
  String get payAmountExprHint => 'E.g. 500000   or   ABSENT_DAYS * 50000';

  @override
  String get payAmountExprLabel => 'Expression (amount or formula)';

  @override
  String get payCustomVarAddTitle => 'Add custom variable';

  @override
  String get payCustomVarEditTitle => 'Edit custom variable';

  @override
  String get payHourShort => 'Hourly';

  @override
  String get payDayShort => 'Daily';

  @override
  String payDeductionDeleteConfirm(String name) {
    return 'Delete deduction \"$name\"?';
  }

  @override
  String get payDeductionItemsTitle => 'Deductions';

  @override
  String get payDeductionKeyHint => 'E.g. ADVANCE_DEDUCT';

  @override
  String payDeleteNamed(String name) {
    return 'Delete $name';
  }

  @override
  String payEditNamed(String name) {
    return 'Edit $name';
  }

  @override
  String get payDuplicate => 'Duplicate';

  @override
  String get payExprRequired => 'Please enter an expression';

  @override
  String get payFillAllFields => 'Please fill in all fields';

  @override
  String get payFillAllInfo => 'Please fill in all required information';

  @override
  String get payFormulaAddTitle => 'Add salary formula';

  @override
  String get payFormulaCustomizeTitle => 'Customize salary formula';

  @override
  String get payFormulaEditTitle => 'Edit salary formula';

  @override
  String get payFormulaDuplicateTitle => 'Duplicate salary formula';

  @override
  String payFormulaDeleteConfirm(String name) {
    return 'Delete salary formula \"$name\"?';
  }

  @override
  String payFormulaEditedName(String name) {
    return '$name (edited)';
  }

  @override
  String get payFormulaIncomplete => 'Please enter both formulas';

  @override
  String get payFormulaInlineNote =>
      'Changes apply to this payroll only. The original formula is not affected.';

  @override
  String get payFormulaNameHint => 'E.g. Monthly salary — day shift';

  @override
  String get payFormulaNameLabel => 'Formula name';

  @override
  String get payFormulaNameRequired => 'Please enter a formula name';

  @override
  String payFormulaVarsChipHint(String label) {
    return '$label — tap a chip to insert it into the focused formula';
  }

  @override
  String payFromDate(String date) {
    return 'From $date';
  }

  @override
  String get payGlobalVarGroup => 'Global variables';

  @override
  String payGradeDeleteConfirm(String name) {
    return 'Delete salary grade \"$name\"?';
  }

  @override
  String get payGradeRequired => 'Please select a salary grade';

  @override
  String get payGrossFormulaHint =>
      'E.g. BASE_RATE / 22 * PRESENT_DAYS + DAY_OT * BASE_RATE / 8 * 1.5';

  @override
  String get payNetFormulaHint =>
      'E.g. GROSS - GROSS * SOCIAL_INS_RATE - GROSS * HEALTH_INS_RATE';

  @override
  String get payGrossVarsHint =>
      'Use the variable name in the Gross formula to add it; shown separately on the payslip';

  @override
  String get payDisplaySection => 'Payslip header items';

  @override
  String get payDisplaySectionHint =>
      'Display only at the top of the payslip; not added to pay and not usable as variables. Leave empty to show the 5 default rows (work days, shift hours, OT)';

  @override
  String get payNetVarsHint =>
      'Use the variable name in the Net formula to subtract it; shown separately on the payslip';

  @override
  String get payHideFromFormula => 'Hide from formula editor';

  @override
  String get payShowInFormula => 'Show in formula editor';

  @override
  String get payInvalidRate => 'Invalid rate';

  @override
  String get payNameFormatError =>
      'Name must start with an uppercase letter and use only A-Z, 0-9, _';

  @override
  String get payVarNameFormatError =>
      'Variable name must start with an uppercase letter and contain only A-Z, 0-9, _';

  @override
  String get payNoItems => 'No items yet';

  @override
  String get payPayslipLabel => 'Name shown on payslip';

  @override
  String get payPayslipLabelHint => 'E.g. May advance';

  @override
  String get payPrivateVarNameHint => 'E.g. COMMISSION';

  @override
  String get payPrivateVarExprHint => 'E.g. BASE_RATE * 0.1';

  @override
  String get payUnderstood => 'Got it';

  @override
  String get payUpdateAction => 'Update';

  @override
  String get payVarCategoryLabel => 'Group / Module (optional)';

  @override
  String get payVarCategoryHint => 'E.g. Insurance, Allowances, Tax...';

  @override
  String get payVarCategoryOther => 'Other';

  @override
  String payVarDeleteConfirm(String name) {
    return 'Delete variable \"$name\"?';
  }

  @override
  String get payVarGroup => 'Group';

  @override
  String payVarNameExists(String name) {
    return 'Variable name \"$name\" already exists';
  }

  @override
  String get payVarNameExistsPlain => 'Variable name already exists';

  @override
  String get payVarNameRequired => 'Please enter a variable name';

  @override
  String get payVarSearchHint => 'Search name, description, expression...';

  @override
  String payVarUsedInFormulas(String name, String count) {
    return 'Variable \"$name\" is used in $count formula(s):';
  }

  @override
  String xlColumnsOfType(String count, String type) {
    return '$count $type columns';
  }

  @override
  String get xlSelectExportColumns => 'Columns to export';

  @override
  String get xlRequiredForReimport => '(*) Required for re-import';

  @override
  String get xlNoFilters => 'No filters';

  @override
  String get xlFilters => 'Filters';

  @override
  String get xlExportOnlyTooltip => 'Export only, not importable';

  @override
  String get xlGroupContractSalary => 'Contract & Salary';

  @override
  String get xlGroupComputed => 'Computed data';

  @override
  String get xlGroupOverride => 'Manual overrides';

  @override
  String get xlGroupIdentification => 'Identification';

  @override
  String get xlGroupDeductions => 'Deductions & Net';

  @override
  String get xlGroupPeriodHours => 'Pay period & Work hours';

  @override
  String get xlFilterStatusInactive => 'Resigned';

  @override
  String get xlFilterHalfDay => 'Half day';

  @override
  String get xlFilterPayType => 'Pay type';

  @override
  String get xlFilterVariableCategory => 'Variable group';

  @override
  String get xlSearchNameOrCode => 'Search name or code...';

  @override
  String xlErrorsCount(String count) {
    return 'Errors ($count)';
  }

  @override
  String get xlWarnEmployeeExistsSkipped => 'Employee already exists — skipped';

  @override
  String get xlErrEmployeeNotFound => 'Employee not found';

  @override
  String get xlErrEmployeeAlreadyExists => 'Employee already exists';

  @override
  String xlChangesCount(String count) {
    return '$count changes';
  }

  @override
  String get empDeleteSalaryConfirm => 'Delete this salary entry?';

  @override
  String get empSalaryMustBePositive => 'Salary must be > 0';

  @override
  String get empContractSalaryVnd => 'Contract salary (VND)';

  @override
  String get empContractSalaryHint => 'e.g. 20000000';

  @override
  String dashDateFromLabel(String date) {
    return 'From: $date';
  }

  @override
  String dashDateToLabel(String date) {
    return 'To: $date';
  }

  @override
  String dashMonthShort(String month) {
    return 'M$month';
  }

  @override
  String dashMonthYearShort(String month, String year) {
    return '$month/$year';
  }

  @override
  String uiRowsEditing(String count) {
    return '$count rows being edited';
  }

  @override
  String uiApproveAttendanceConfirm(String name, String date) {
    return 'Approve attendance for $name on $date?';
  }

  @override
  String uiUnapproveAttendanceConfirm(String name, String date) {
    return 'Unapprove attendance for $name on $date? The data will be recalculated.';
  }

  @override
  String get uiToleranceMustBeNonNegative => 'Tolerance must be a number >= 0';

  @override
  String get uiPayrollCutoffDayHelper =>
      '1–28. E.g. 25 → May period = 25/4–24/5';

  @override
  String get uiCheckInToleranceMinutes => 'Check-in tolerance (minutes)';

  @override
  String get uiCheckOutToleranceMinutes => 'Check-out tolerance (minutes)';

  @override
  String get uiRoundCheckIn => 'Check-in rounding';

  @override
  String get uiRoundCheckOut => 'Check-out rounding';

  @override
  String get uiRoundWorkHours => 'Day/night/OT hours rounding';

  @override
  String get uiNotApplied => 'Not applied';

  @override
  String uiMinutesValue(String minutes) {
    return '$minutes min';
  }

  @override
  String uiLeaveHistoryTitle(String name) {
    return 'Leave history — $name';
  }

  @override
  String get uiGrantDate => 'Granted on';

  @override
  String get uiSource => 'Source';

  @override
  String get uiGranted => 'Granted';

  @override
  String get uiUsed => 'Used';

  @override
  String get uiRemaining => 'Remaining';

  @override
  String get uiManual => 'Manual';

  @override
  String get uiAutomatic => 'Automatic';

  @override
  String uiHoursMinutesShort(String hours, String minutes) {
    return '${hours}h${minutes}m';
  }

  @override
  String get shiftTypeFixed => 'Fixed hours';

  @override
  String get shiftTypeFlexible => 'Flexible';

  @override
  String get shiftFlexibleHint =>
      'Employees may come and go any time within the window below as long as they work the required hours. Working fewer hours counts as late.';

  @override
  String get shiftRequiredHoursLabel => 'Required hours';

  @override
  String get shiftRequiredHoursInvalid => 'Enter hours between 0 and 24';

  @override
  String shiftFlexibleWindow(String window) {
    return 'Flexible within $window';
  }

  @override
  String get rotationTab => 'Rotations';

  @override
  String get rotationIntro =>
      'Rotation patterns: a cycle of days, each with one or more shifts or a day off. Apply one to generate assignments for many employees.';

  @override
  String get rotationAdd => 'Add rotation';

  @override
  String get rotationEdit => 'Edit rotation';

  @override
  String get rotationEmpty => 'No rotation patterns yet';

  @override
  String get rotationName => 'Pattern name';

  @override
  String get rotationDaysHint =>
      'Pick shifts for each day of the cycle; no shift = day off.';

  @override
  String rotationDayN(String n) {
    return 'Day $n';
  }

  @override
  String get rotationDayOff => 'Off';

  @override
  String get rotationAddDay => 'Add day';

  @override
  String rotationCycleDays(String n) {
    return '$n-day cycle';
  }

  @override
  String get rotationNeedNameAndShift =>
      'Enter a name and pick at least one shift';

  @override
  String get rotationDeleteTitle => 'Delete rotation';

  @override
  String rotationDeleteConfirm(String name) {
    return 'Delete \"$name\"? Assignments already generated are kept.';
  }

  @override
  String get rotationApply => 'Apply to employees';

  @override
  String rotationApplyTitle(String name) {
    return 'Apply \"$name\"';
  }

  @override
  String get rotationStartAt => 'Start date maps to';

  @override
  String get rotationStagger => 'Offset per next person';

  @override
  String get rotationStaggerNone => 'No offset';

  @override
  String rotationStaggerDays(String n) {
    return '$n day(s)';
  }

  @override
  String rotationSelectedCount(String n) {
    return '$n selected';
  }

  @override
  String get rotationOrderHint =>
      'Selection order sets the offset: earlier picks get smaller offsets. Days that already have attendance are kept.';

  @override
  String get rotationResultTitle => 'Rotation result';

  @override
  String rotationResultSummary(
      String assigned, String cleared, String unchanged) {
    return 'Assigned $assigned days, cleared $cleared days off, $unchanged unchanged.';
  }

  @override
  String rotationResultConflicts(String n) {
    return '$n days could not be assigned:';
  }

  @override
  String get swapMenu => 'Shift swaps';

  @override
  String get swapCreate => 'Request swap / give away';

  @override
  String get swapEmpty => 'No swap requests';

  @override
  String get swapMyShift => 'My shift';

  @override
  String get swapNoUpcoming =>
      'You have no upcoming shifts that can be swapped';

  @override
  String get swapPickColleague => 'Choose a colleague';

  @override
  String get swapGiveOption => 'Give this shift to them';

  @override
  String swapWithShift(String shift) {
    return 'Swap for their $shift';
  }

  @override
  String get swapSend => 'Send request';

  @override
  String get swapSent => 'Request sent, waiting for approval';

  @override
  String swapGiveTitle(String from, String to) {
    return '$from gives a shift to $to';
  }

  @override
  String swapSwapTitle(String from, String to) {
    return '$from swaps shifts with $to';
  }

  @override
  String get swapReject => 'Reject';

  @override
  String get swapRejectTitle => 'Reject swap request';

  @override
  String get swapApproved => 'Approved, assignments updated';

  @override
  String get swapRejected => 'Rejected';

  @override
  String get swapCancelled => 'Request cancelled';

  @override
  String get permUiShiftSwapApprove =>
      'Approve / reject buttons on the Shift swaps screen';

  @override
  String get permDescShiftSwapApprove =>
      'Approve shift swap / give-away requests';

  @override
  String get deviceBindingEnabled =>
      'Only allow check-in from the bound device';

  @override
  String get deviceBindingHint =>
      'The first check-in binds the phone in use; when an employee changes phones, a manager unbinds it in the employee profile.';

  @override
  String get checkInWithoutShiftEnabled =>
      'Allow check-in / check-out without a scheduled shift';

  @override
  String get checkInWithoutShiftHint =>
      'On days without a shift, employees can still check in and out once; the record has no shift, lateness is not checked, hours follow actual times and still need approval.';

  @override
  String get attendanceNoShiftFreeCheckIn =>
      'You have no shift today — you can still check in / out; hours follow your actual times.';

  @override
  String get deviceBoundLabel => 'Check-in device bound';

  @override
  String get deviceNotBoundLabel => 'No check-in device bound';

  @override
  String deviceBoundSince(String time) {
    return 'Bound at $time';
  }

  @override
  String get deviceUnbind => 'Unbind device';

  @override
  String get deviceUnbound =>
      'Device unbound; the next check-in will bind the new phone';

  @override
  String get leaveCommonPool => 'Shared pool';

  @override
  String get leaveGrantTypeLabel => 'Pool for leave type';

  @override
  String get leaveCommonPoolHint => 'Shared pool (any balance-based type)';

  @override
  String get leaveLedgerTab => 'Deduction ledger';

  @override
  String get leaveGrantsTab => 'Grants';

  @override
  String get leaveLedgerDeduct => 'Deducted';

  @override
  String get leaveLedgerRefund => 'Refunded';

  @override
  String leaveLedgerRequest(String type, String range) {
    return 'Request $type $range';
  }

  @override
  String leaveLedgerPool(String pool, String date) {
    return 'Pool: $pool (granted $date)';
  }

  @override
  String get formulaDeductionRest => 'Insurance, tax & formula deductions';

  @override
  String get auditActAttendanceApprove => 'Attendance approved';

  @override
  String get auditActAttendanceUnapprove => 'Attendance unapproved';

  @override
  String get auditActAttendanceOverride => 'Attendance edited';

  @override
  String get auditActAttendanceDelete => 'Attendance deleted';

  @override
  String get auditActAttendanceManualCheckIn => 'Manual check-in';

  @override
  String get auditActAttendanceManualCheckOut => 'Manual check-out';

  @override
  String get auditActAttendanceImport => 'Attendance imported';

  @override
  String get auditActAttendanceImportTimesheet => 'Timesheet imported';

  @override
  String get auditActAttendanceRequestApprove => 'Time request approved';

  @override
  String get auditActAttendanceRequestReject => 'Time request rejected';

  @override
  String get auditActPeriodLock => 'Period locked';

  @override
  String get auditActPeriodUnlock => 'Period unlocked';

  @override
  String get auditActPayrollGenerate => 'Payroll generated';

  @override
  String get auditActPayrollUpdate => 'Draft payroll edited';

  @override
  String get auditActPayrollRecalculate => 'Payroll recalculated';

  @override
  String get auditActPayrollApprove => 'Payroll approved';

  @override
  String get auditActPayrollPay => 'Payroll paid';

  @override
  String get auditActStorageFileDownload => 'Storage file downloaded';

  @override
  String get storageFilesTitle => 'Data management';

  @override
  String get storageFilesSearchHint => 'Search by file name';

  @override
  String get storageFilesAll => 'All files';

  @override
  String get storageFilesFolders => 'Folders';

  @override
  String get storageFilesEmpty => 'No files';

  @override
  String get storageFilesDownload => 'Download';

  @override
  String get auditActStorageFileDelete => 'Storage file deleted';

  @override
  String get storageFilesDownloadZip => 'Download selected';

  @override
  String get storageFilesDelete => 'Delete';

  @override
  String get storageFilesSelected => 'Selected';

  @override
  String get storageFilesSelectAll => 'Select all';

  @override
  String get storageSelectMode => 'Select multiple';

  @override
  String get storageSort => 'Sort';

  @override
  String get storageSortNewest => 'Newest';

  @override
  String get storageSortOldest => 'Oldest';

  @override
  String get storageSortNameAsc => 'Name A → Z';

  @override
  String get storageSortNameDesc => 'Name Z → A';

  @override
  String get storageSortSizeDesc => 'Largest';

  @override
  String get storageSortSizeAsc => 'Smallest';

  @override
  String get storageFilesDeleteTitle => 'Delete the selected files?';

  @override
  String get storageFilesDeleteBody =>
      'The files are permanently removed from storage and cannot be restored. Deleted employee documents disappear from the employee\'s record.';

  @override
  String get storageFilesDeleted => 'Deleted';

  @override
  String get storageFilesSkipped => 'skipped';

  @override
  String get auditActStorageFolderCreate => 'File folder created';

  @override
  String get auditActStorageFolderRename => 'File folder renamed';

  @override
  String get auditActStorageFileRename => 'File renamed';

  @override
  String get storageFileName => 'File name';

  @override
  String get storageFileDeleteTitle => 'Delete file?';

  @override
  String get auditActStorageFolderDelete => 'File folder deleted';

  @override
  String get auditActStorageFileUpload => 'File uploaded to storage';

  @override
  String get storageMyFiles => 'Company files';

  @override
  String get storageNewFolder => 'New folder';

  @override
  String get storageFolderName => 'Folder name';

  @override
  String get storageRename => 'Rename';

  @override
  String get storageAddSubfolder => 'Add subfolder';

  @override
  String get storageDeleteFolder => 'Delete folder';

  @override
  String get storageDeleteFolderTitle => 'Delete folder?';

  @override
  String get storageUpload => 'Upload';

  @override
  String get storageUploaded => 'Uploaded';

  @override
  String get auditActPayrollPdf => 'Payslip PDF downloaded';

  @override
  String get auditActPayrollDelete => 'Draft payroll deleted';

  @override
  String get auditActRoleCreate => 'Role created';

  @override
  String get auditActRoleUpdate => 'Role edited';

  @override
  String get auditActRolePermissions => 'Role permissions changed';

  @override
  String get auditActRoleDelete => 'Role deleted';

  @override
  String get auditActUserCreate => 'Account created';

  @override
  String get auditActUserSyncFromEmployees => 'Accounts created in bulk';

  @override
  String get auditActUserRoles => 'Account roles changed';

  @override
  String get auditActUserPermissions => 'Account permissions changed';

  @override
  String get auditActUserDeptScopes => 'Permission scope changed';

  @override
  String get auditActUserEnable => 'Account enabled';

  @override
  String get auditActUserDisable => 'Account disabled';

  @override
  String get auditActDeviceUnbind => 'Check-in device unbound';

  @override
  String get auditActImpersonateStart => 'System admin accessed company';

  @override
  String get auditActCompanyCreate => 'Company created';

  @override
  String get auditActCompanyUpdate => 'Company edited';

  @override
  String get auditActCompanyToggleActive => 'Company enabled/disabled';

  @override
  String get auditLogTitle => 'Audit log';

  @override
  String get auditAllActions => 'All actions';

  @override
  String get auditActorFilter => 'Actor (email)';

  @override
  String get auditImpersonated => 'System admin';

  @override
  String get auditDetail => 'Details';

  @override
  String auditRequestId(String id) {
    return 'Request id: $id';
  }

  @override
  String auditIp(String ip) {
    return 'IP: $ip';
  }

  @override
  String get auditLoadMore => 'Load more';

  @override
  String get auditEmpty => 'No actions in this range';

  @override
  String get permUiAuditView => 'Opens the Audit log screen';

  @override
  String get permDescAuditView =>
      'View the audit log (who edited attendance, approved payroll, changed permissions…)';

  @override
  String get bulkApproveMonthButton => 'Approve period';

  @override
  String get bulkApproveMonthTitle => 'Approve a whole period';

  @override
  String get bulkApproveMonthDesc =>
      'Approves every unapproved shift on past days of the period for the selected department. Skips today and later days, rows missing a check-in or check-out (review them one by one), your own attendance, locked periods and days without shifts.';

  @override
  String get bulkApprovePeriod => 'Period';

  @override
  String get bulkApproveAllDepartments => 'All departments in your scope';

  @override
  String get bulkApproveRun => 'Approve';

  @override
  String get bulkApproveRunning => 'Approving… (may take up to a minute)';

  @override
  String bulkApproveResult(String approved, String already, String locked,
      String failed, String notEnded, String incomplete) {
    return 'Approved $approved · already approved $already · not ended yet $notEnded · missing check-in/out $incomplete · locked $locked · failed $failed';
  }

  @override
  String get bulkApproveErrors => 'Rows with errors';

  @override
  String get auditActAttendanceBulkApprove => 'Attendance approved in bulk';

  @override
  String get twoFactorDisableButton => 'Turn off two-factor';

  @override
  String get twoFactorOn => 'On';

  @override
  String get twoFactorOff => 'Off';

  @override
  String get twoFactorProfileDesc =>
      'When on, signing in also needs a code from the authenticator app on your phone.';

  @override
  String twoFactorCodesLeft(String count) {
    return '$count recovery codes left';
  }

  @override
  String get twoFactorRequiredByCompany =>
      'Your company requires two-factor for administrators.';

  @override
  String get twoFactorDisabled => 'Two-factor authentication turned off';

  @override
  String get twoFactorResetTooltip => 'Reset two-factor';

  @override
  String twoFactorResetConfirm(String name) {
    return 'Reset two-factor for $name? Their next sign-in needs only the password; they can turn it on again in Profile.';
  }

  @override
  String get twoFactorCompanyRequiredOn =>
      'Admins must use 2FA — click to stop requiring';

  @override
  String get twoFactorCompanyRequiredOff => 'Require 2FA for admins';

  @override
  String get auditAct2faEnable => 'Two-factor turned on';

  @override
  String get auditAct2faDisable => 'Two-factor turned off';

  @override
  String get auditAct2faReset => 'Two-factor reset for a user';

  @override
  String get auditActCompanyRequire2fa => 'Admin 2FA requirement changed';

  @override
  String get adminTabTrialRequests => 'Trial requests';

  @override
  String get trialStatusNew => 'New';

  @override
  String get trialStatusContacted => 'Contacted';

  @override
  String get trialStatusTrial => 'On trial';

  @override
  String get trialStatusRejected => 'Not a fit';

  @override
  String get trialSearchHint => 'Search name, company, phone, email';

  @override
  String get trialEmpty => 'No trial requests yet';

  @override
  String trialEmployees(String size) {
    return '$size employees';
  }

  @override
  String trialNoteLine(String note, String by) {
    return 'Note: $note — $by';
  }

  @override
  String get trialStatusLabel => 'Status';

  @override
  String get trialNote => 'Handling note';

  @override
  String get auditActTrialRequestUpdate => 'Trial request handled';

  @override
  String get adminTabSystemAdmins => 'Administrators';

  @override
  String get sysAdminIntro =>
      'System administrator accounts (/admin). Passwords are generated and shown once; two-factor setup is required at first sign-in.';

  @override
  String get sysAdminAdd => 'Add administrator';

  @override
  String get sysAdminAddNote =>
      'A password is generated and shown once after creating.';

  @override
  String get sysAdminCreate => 'Create account';

  @override
  String get sysAdminPasswordTitle => 'Sign-in password';

  @override
  String sysAdminPasswordDesc(String email) {
    return 'Password for $email. Copy it and send it privately — it is shown only once.';
  }

  @override
  String get sysAdminCopyPassword => 'Copy password';

  @override
  String get sysAdminYou => 'You';

  @override
  String get sysAdmin2faOn => '2FA on';

  @override
  String get sysAdmin2faPending => '2FA not set';

  @override
  String get sysAdminResetPassword => 'Reset password';

  @override
  String sysAdminDisableConfirm(String email) {
    return 'Disable $email? They will no longer be able to sign in.';
  }

  @override
  String sysAdminResetPasswordConfirm(String email) {
    return 'Generate a new password for $email? The old one stops working.';
  }

  @override
  String sysAdminReset2faConfirm(String email) {
    return 'Reset two-factor for $email? They must set it up again at next sign-in.';
  }

  @override
  String get auditActSysadminCreate => 'System admin created';

  @override
  String get auditActSysadminEnable => 'System admin enabled';

  @override
  String get auditActSysadminDisable => 'System admin disabled';

  @override
  String get auditActSysadminResetPassword => 'System admin password reset';

  @override
  String get auditActSysadminReset2fa => 'System admin 2FA reset';

  @override
  String get profileAccountTitle => 'Account';

  @override
  String get profileNoEmployeeNote =>
      'This administrator account is not linked to an employee — only sign-in security settings apply.';

  @override
  String get adminTabTaxPolicies => 'Tax & insurance';

  @override
  String get taxPolicyIntro =>
      'Personal income tax and insurance parameters shared by all companies. Each payroll period uses the latest policy effective on or before the period end; approved payslips do not change.';

  @override
  String get taxPolicyAdd => 'Add policy';

  @override
  String get taxPolicyEdit => 'Edit policy';

  @override
  String get taxPolicyEmpty =>
      'No tax policy yet — payroll cannot be calculated.';

  @override
  String get taxPolicyCurrent => 'In effect';

  @override
  String taxPolicyFrom(String date) {
    return 'Effective from $date';
  }

  @override
  String taxPolicyDeleteConfirm(String date) {
    return 'Delete the policy effective from $date? Later payroll periods will fall back to the previous policy when recalculated.';
  }

  @override
  String taxPolicyUpdatedBy(String by) {
    return 'Updated by $by';
  }

  @override
  String get taxPersonalDeduction => 'Personal deduction / month';

  @override
  String get taxDependentDeduction => 'Deduction per dependant / month';

  @override
  String get taxBrackets => 'Progressive tax brackets';

  @override
  String get taxBracketsHint =>
      'By monthly taxable income; the last bracket applies to the remainder.';

  @override
  String taxBracketUpTo(String amount, String rate) {
    return 'up to $amount: $rate';
  }

  @override
  String taxBracketAbove(String amount, String rate) {
    return 'above $amount: $rate';
  }

  @override
  String get taxBracketUpToLabel => 'Up to (taxable income)';

  @override
  String get taxBracketRest => 'Remainder';

  @override
  String get taxBracketRate => 'Rate';

  @override
  String get taxBracketAdd => 'Add bracket';

  @override
  String get taxReferenceWage => 'Reference wage (base salary)';

  @override
  String taxInsuranceCap(String amount, String multiplier) {
    return 'social/health insurance cap $amount ($multiplier ×)';
  }

  @override
  String get taxCapMultiplier => 'Social/health cap';

  @override
  String get taxMinWages => 'Regional minimum wage';

  @override
  String get taxUnemploymentCap => 'Unemployment insurance cap';

  @override
  String taxUnemploymentCapValue(String multiplier) {
    return '$multiplier × the company region minimum wage';
  }

  @override
  String get taxUnemploymentCapMultiplier =>
      'Unemployment cap (× regional minimum wage)';

  @override
  String get taxPolicyNote => 'Note / legal basis';

  @override
  String get taxPolicyFormInvalid =>
      'Please fill in all amounts, multipliers and rates.';

  @override
  String get minWageRegionLabel => 'Minimum wage region';

  @override
  String minWageRegionOption(int region) {
    return 'Region $region';
  }

  @override
  String minWageRegionShort(int region) {
    return 'Region $region';
  }

  @override
  String get minWageRegionHelper =>
      'Used for the unemployment insurance cap (20 × regional minimum wage). Rates are maintained by the system administrator.';

  @override
  String get payslipInsuranceBase => 'Salary for social/health insurance';

  @override
  String get payslipFamilyDeduction => 'Family deduction';

  @override
  String get auditActTaxPolicyCreate => 'Add tax / insurance policy';

  @override
  String get auditActTaxPolicyUpdate => 'Edit tax / insurance policy';

  @override
  String get auditActTaxPolicyDelete => 'Delete tax / insurance policy';

  @override
  String get currencyVndSuffix => '₫';

  @override
  String get multiplierSuffix => '×';

  @override
  String get adminTabHolidays => 'Holiday template';

  @override
  String get auditActHolidayCreate => 'Add holiday';

  @override
  String get auditActHolidayUpdate => 'Edit holiday';

  @override
  String get auditActHolidayDelete => 'Delete holiday';

  @override
  String get auditActHolidayImport => 'Import holidays from Excel';

  @override
  String get auditActHolidayTemplateCreate => 'Add template holiday';

  @override
  String get auditActHolidayTemplateUpdate => 'Edit template holiday';

  @override
  String get auditActHolidayTemplateDelete => 'Delete template holiday';

  @override
  String get auditActWorkCalendarCreate => 'Add work calendar';

  @override
  String get auditActWorkCalendarUpdate => 'Edit work calendar';

  @override
  String get auditActWorkCalendarDelete => 'Delete work calendar';

  @override
  String get calPrevYear => 'Previous year';

  @override
  String get calNextYear => 'Next year';

  @override
  String get companySettingsGeneralTab => 'General';

  @override
  String get workCalendarTab => 'Work calendar';

  @override
  String get workDayFull => 'Full day';

  @override
  String get workDayHalf => 'Half day';

  @override
  String get workDayOff => 'Day off';

  @override
  String get holidayTitle => 'Holidays';

  @override
  String get holidayAdd => 'Add holiday';

  @override
  String get holidayEdit => 'Edit holiday';

  @override
  String get holidayDate => 'Date';

  @override
  String get holidayName => 'Holiday name';

  @override
  String get holidayNameRequired => 'Holiday name is required';

  @override
  String get holidayType => 'Type';

  @override
  String get holidayTypeHoliday => 'Holiday';

  @override
  String get holidayTypeCompensatory => 'Compensatory day off';

  @override
  String get holidayTypeSwapWorkday => 'Swapped workday';

  @override
  String get holidayTypeHolidayHint =>
      'Public holiday. Turn off \"paid\" for a swapped day off.';

  @override
  String get holidayTypeCompensatoryHint =>
      'Day off in lieu when a holiday falls on a weekly day off.';

  @override
  String get holidayTypeSwapWorkdayHint =>
      'A weekly day off becomes a full working day (in exchange for a swapped day off).';

  @override
  String get holidayPaid => 'Paid';

  @override
  String get holidayUnpaid => 'Unpaid';

  @override
  String get holidayPaidLabel => 'Paid';

  @override
  String get holidayPaidHint =>
      'Paid days still count toward standard days and the HOLIDAY_DAYS variable.';

  @override
  String get holidayUsingTemplate => 'Using system template';

  @override
  String get holidayCustomized => 'Customized by company';

  @override
  String get holidayTemplateHint =>
      'This year follows the system template. Adding, editing or deleting a day copies the template to your company, which then manages this year on its own.';

  @override
  String get holidayCustomizedHint =>
      'Your company manages this year\'s list; changes to the system template no longer apply.';

  @override
  String get holidayTemplateAdminHint =>
      'Default list for every company. A company that has customized a year keeps its own list for that year.';

  @override
  String get holidayEmpty => 'No holidays this year';

  @override
  String get rotationSkipHolidays =>
      'Skip holidays (no shifts on holiday days off)';

  @override
  String get rotationSkipRestDays =>
      'Skip days off in the work calendar (not counted in the rotation)';

  @override
  String get standardDaysFromCalendar => 'Standard days from work calendar';

  @override
  String get standardDaysFromCalendarHint =>
      'Counts working days in the period from the department\'s weekly calendar (half day = 0.5); paid holidays still count. Turn off to use a fixed number.';

  @override
  String get workCalendarWeekTitle => 'Weekly work calendar';

  @override
  String get workCalendarWeekHint =>
      'Departments without a calendar use their parent\'s, then the default calendar.';

  @override
  String get workCalendarDefaultName => 'Default calendar';

  @override
  String get workCalendarDefaultHint =>
      'Applies to every department without its own calendar';

  @override
  String get workCalendarNoDepartments => 'No departments assigned';

  @override
  String get workCalendarAdd => 'Add calendar';

  @override
  String get workCalendarEdit => 'Edit calendar';

  @override
  String get workCalendarName => 'Calendar name';

  @override
  String get workCalendarNameRequired => 'Calendar name is required';

  @override
  String get workCalendarPatternHint =>
      'Tap a day to cycle: full day → half day → off.';

  @override
  String get workCalendarDepartments => 'Departments';

  @override
  String get workCalendarDepartmentsHint =>
      'Child departments without a calendar follow it.';

  @override
  String get workCalendarDeptHasOther =>
      'Uses another calendar — selecting moves it here';

  @override
  String get permModuleCalendar => 'Work calendar';

  @override
  String get permUiCalendarView =>
      'Opens the Work calendar tab in Company settings';

  @override
  String get permUiCalendarManage => 'Add / edit holidays and weekly calendars';

  @override
  String get permDescCalendarView => 'View holidays and weekly work calendars';

  @override
  String get permDescCalendarManage =>
      'Edit holidays, import from Excel, edit company and department weekly calendars';

  @override
  String holidayDeleteConfirm(String name, String date) {
    return 'Delete holiday \"$name\" ($date)?';
  }

  @override
  String workCalendarDeleteConfirm(String name) {
    return 'Delete calendar \"$name\"? Its departments fall back to their parent\'s / the default calendar.';
  }

  @override
  String workCalendarWeekDays(String days) {
    return '$days days / week';
  }

  @override
  String get orgChartTitle => 'Org chart';

  @override
  String get orgChartByPerson => 'By person';

  @override
  String get orgChartByDepartment => 'By department';

  @override
  String get orgChartSearch => 'Search by name or code';

  @override
  String orgChartPeopleCount(int count) {
    return '$count people';
  }

  @override
  String orgChartManagerOf(String name) {
    return 'Manager: $name';
  }

  @override
  String orgChartReports(int count) {
    return '$count direct reports';
  }

  @override
  String get orgChartDepartmentHead => 'Head';

  @override
  String get teamApprovalsTitle => 'Team approvals';

  @override
  String get teamApprovalsHint =>
      'Requests from your direct reports. You approve first, then HR gives the final approval; rejecting ends the request.';

  @override
  String get teamApprovalsApproveTitle => 'Approve (manager step)';

  @override
  String get teamApprovalsRejectTitle => 'Reject request';

  @override
  String get teamApprovalsApproved => 'Approved, sent on to HR';

  @override
  String get teamApprovalsRejected => 'Request rejected';

  @override
  String get teamApprovalsDisabled =>
      'Your company approves by permission; there is no direct-manager step.';

  @override
  String get teamApprovalsNoReports => 'You are nobody\'s direct manager yet.';

  @override
  String teamApprovalsEmpty(int count) {
    return 'Nothing waiting for you ($count direct reports).';
  }

  @override
  String teamApprovalsMinutes(int minutes) {
    return '$minutes min';
  }

  @override
  String get approvalModeTitle => 'Request approval';

  @override
  String get approvalModeLabel =>
      'Who approves leave, attendance and shift-swap requests';

  @override
  String get approvalModePermission =>
      'Anyone with the approve permission (by department scope)';

  @override
  String get approvalModeManagerThenHr => 'Direct manager first, then HR';

  @override
  String get approvalModeHelper =>
      'When on, employees who have a direct manager get the manager\'s approval first (\"Team approvals\" screen); HR can only give the final approval after that. Employees without a manager are approved as before.';

  @override
  String get directManager => 'Direct manager';

  @override
  String get directManagerNone => 'None';

  @override
  String get jobChangeHire => 'Hired';

  @override
  String get jobChangeTransfer => 'Transfer';

  @override
  String get jobChangePromotion => 'Position change';

  @override
  String get jobChangeSalary => 'Salary grade change';

  @override
  String get jobChangeManager => 'Manager change';

  @override
  String get jobChangeOther => 'Other';

  @override
  String get jobHistoryTitle => 'Job history';

  @override
  String get jobHistoryAdd => 'Add change';

  @override
  String get jobHistoryDepartmentDeleted => 'deleted';

  @override
  String get empGradeEffectiveFrom => 'Effective from';

  @override
  String get jobHistoryHint =>
      'Each entry is the department, position, salary grade and manager from its effective date. Future entries apply automatically on their date; payroll uses the entry effective at the end of the period.';

  @override
  String get jobHistoryDeleteConfirm => 'Delete this upcoming change?';

  @override
  String get jobHistoryCurrent => 'Current';

  @override
  String get jobHistoryUpcoming => 'Upcoming';

  @override
  String jobHistoryBy(String name) {
    return 'Recorded by $name';
  }

  @override
  String get jobHistoryChangeType => 'Change type';

  @override
  String get auditActJobHistoryCreate => 'Job history added';

  @override
  String get auditActJobHistoryDelete => 'Job history deleted';

  @override
  String get auditActManagerApprove => 'Direct manager approved';

  @override
  String get auditActManagerReject => 'Direct manager rejected';

  @override
  String get contractsTitle => 'Labor contracts';

  @override
  String get contractNo => 'Contract no.';

  @override
  String get contractType => 'Contract type';

  @override
  String get contractTypeProbation => 'Probation';

  @override
  String get contractTypeFixedTerm => 'Fixed term';

  @override
  String get contractTypeIndefinite => 'Indefinite term';

  @override
  String get contractTypeSeasonal => 'Seasonal';

  @override
  String get contractTypeService => 'Service / freelance';

  @override
  String get contractStatusDraft => 'Draft';

  @override
  String get contractStatusActive => 'Active';

  @override
  String get contractStatusExpired => 'Expired';

  @override
  String get contractStatusTerminated => 'Terminated';

  @override
  String get contractNeedsRenewal => 'Needs renewal';

  @override
  String contractRenewalBanner(int count) {
    return '$count contracts are expiring or overdue without a follow-up contract — tap to view';
  }

  @override
  String get contractSignDate => 'Sign date';

  @override
  String get contractStartDate => 'Start date';

  @override
  String get contractEndDate => 'End date';

  @override
  String get contractBaseSalary => 'Base salary';

  @override
  String get contractInsuranceSalary => 'Insurance salary';

  @override
  String get contractInsuranceSalaryHint =>
      'Blank = salary + insurable allowances';

  @override
  String get contractPositionTitle => 'Job title';

  @override
  String get contractCurrentSalary => 'Current salary';

  @override
  String get contractAllowances => 'Allowances';

  @override
  String get contractAllowanceAdd => 'Add allowance';

  @override
  String get contractAllowanceCode => 'Code';

  @override
  String get contractAllowanceName => 'Allowance name';

  @override
  String get contractAllowanceAmount => 'Amount';

  @override
  String get contractAllowanceInsurable => 'Insurable';

  @override
  String get contractAllowanceTaxable => 'Taxable';

  @override
  String get contractAllowanceNonTaxable => 'Non-taxable';

  @override
  String get contractAllowanceCodeHint =>
      'Code uses A–Z, 0–9, _ — use it in payroll formulas as ALLOWANCE_<code>';

  @override
  String get contractAppendices => 'Appendices';

  @override
  String get contractAppendixAdd => 'Add appendix';

  @override
  String get contractAppendixEdit => 'Edit appendix';

  @override
  String get contractAppendixNo => 'Appendix no.';

  @override
  String contractAppendixCount(int count) {
    return '$count appendices';
  }

  @override
  String get contractAppendixKeepHint =>
      'Blank fields keep the previous value. The new salary applies from the effective date; a pay period with a change is averaged by standard work days.';

  @override
  String get contractAppendixOverridesAllowances =>
      'Replace allowances from this date';

  @override
  String contractEffectiveFrom(String date) {
    return 'from $date';
  }

  @override
  String get contractAdd => 'Add contract';

  @override
  String get contractEdit => 'Edit contract';

  @override
  String get contractActivate => 'Activate';

  @override
  String contractActivateConfirm(String no) {
    return 'Activate contract $no? The employee\'s contract salary will follow this contract.';
  }

  @override
  String get contractTerminate => 'Terminate';

  @override
  String contractTerminateTitle(String no) {
    return 'Terminate contract $no';
  }

  @override
  String get contractTerminationDate => 'Termination date (last working day)';

  @override
  String contractDeleteConfirm(String no) {
    return 'Delete contract $no? Unapproved pay periods will no longer use it.';
  }

  @override
  String contractAppendixDeleteConfirm(String no) {
    return 'Delete appendix $no?';
  }

  @override
  String contractDaysLeft(int days) {
    return '$days days left';
  }

  @override
  String contractOverdue(int days) {
    return '$days days overdue';
  }

  @override
  String get contractNoEnd => 'No end date';

  @override
  String get contractEmpty => 'No contracts yet';

  @override
  String get contractSearchHint =>
      'Search contract no., name, code, department';

  @override
  String get contractSaved => 'Contract saved';

  @override
  String get contractRequiredFields => 'Fill in all fields marked *';

  @override
  String get dashboardRisksContractExpiring => 'Contracts to renew';

  @override
  String get companyContractWarningDays => 'Contract expiry warning (days)';

  @override
  String get companyContractWarningDaysHelper =>
      'Contracts ending within this many days show under \"Needs renewal\" and on the Overview; HR is notified at this mark, 7 days and the last day.';

  @override
  String get permModuleContract => 'Labor contracts';

  @override
  String get permUiContractView =>
      'Open the Contracts screen and see expiring contracts on the Overview';

  @override
  String get permUiContractEdit =>
      'Add, edit, activate, terminate contracts and appendices, import Excel';

  @override
  String get permUiContractDelete => 'Delete contracts';

  @override
  String get permDescContractView =>
      'View labor contracts, appendices and allowances (within department scope)';

  @override
  String get permDescContractEdit =>
      'Create and edit contracts and appendices; contract salary feeds payroll';

  @override
  String get permDescContractDelete => 'Delete labor contracts';

  @override
  String get auditActContractCreate => 'Contract created';

  @override
  String get auditActContractUpdate => 'Contract updated';

  @override
  String get auditActContractActivate => 'Contract activated';

  @override
  String get auditActContractTerminate => 'Contract terminated';

  @override
  String get auditActContractDelete => 'Contract deleted';

  @override
  String get auditActContractAppendixCreate => 'Contract appendix added';

  @override
  String get auditActContractAppendixUpdate => 'Contract appendix updated';

  @override
  String get auditActContractAppendixDelete => 'Contract appendix deleted';

  @override
  String get auditActContractImport => 'Contracts imported from Excel';

  @override
  String get permUiEmployeeSensitiveView =>
      'See full ID card, bank account, tax code and social insurance number (otherwise shown as ****1234)';

  @override
  String get permDescEmployeeSensitiveView => 'View employee sensitive data';

  @override
  String get taxInsuranceInfo => 'Tax & insurance';

  @override
  String get empTaxCode => 'Personal tax code';

  @override
  String get empSocialInsuranceNo => 'Social insurance number';

  @override
  String get empHealthInsurancePlace => 'Primary health care registration';

  @override
  String get empInsuranceJoinDate => 'Insurance join date';

  @override
  String get sensitiveMaskedHint =>
      'Some fields are masked because you cannot view sensitive data. Leave them as is to keep the old value, or type a new one to replace it.';

  @override
  String get dependentsTitle => 'Dependents';

  @override
  String get dependentsHint =>
      'Family deduction follows the payroll period month. \"Not registered\" dependents are not deducted.';

  @override
  String get dependentAdd => 'Add dependent';

  @override
  String get dependentEdit => 'Edit dependent';

  @override
  String get dependentEmpty => 'No dependents yet';

  @override
  String get dependentName => 'Dependent\'s full name';

  @override
  String get dependentRelationship => 'Relationship';

  @override
  String get dependentRelChild => 'Child';

  @override
  String get dependentRelSpouse => 'Spouse';

  @override
  String get dependentRelParent => 'Parent';

  @override
  String get dependentRelOther => 'Other';

  @override
  String get dependentTaxCode => 'Dependent tax code';

  @override
  String get dependentIdentityNo => 'ID card / personal ID';

  @override
  String get dependentFrom => 'Deduction from month';

  @override
  String get dependentTo => 'To month';

  @override
  String get dependentNoEnd => 'ongoing';

  @override
  String get dependentPeriod => 'Deduction';

  @override
  String get dependentMonthHint =>
      'Pick any day in the month; the whole month counts. Leave \"To month\" empty if ongoing.';

  @override
  String get dependentStatus => 'Registration status';

  @override
  String get dependentStatusNotRegistered => 'Not registered';

  @override
  String get dependentStatusPending => 'Submitted, awaiting tax code';

  @override
  String get dependentStatusRegistered => 'Registered';

  @override
  String get dependentActiveNow => 'Deducting now';

  @override
  String get payslipEmployerInsurance =>
      'Employer insurance (social / health / unemployment)';

  @override
  String get employerInsuranceTitle => 'Employer insurance rates';

  @override
  String get employerSocialPercent => 'Social (incl. accident)';

  @override
  String get employerHealthPercent => 'Health';

  @override
  String get employerUnemploymentPercent => 'Unemployment';

  @override
  String get employerInsuranceHelper =>
      'Defaults 17.5% / 3% / 1%. Applied to the payslip insurance salary for the company cost columns of the payroll report; not deducted from employee pay.';

  @override
  String get reportInsured => 'Insured employees';

  @override
  String get reportInsuredDesc =>
      'Tax code, social insurance number, health care registration, join date and current insurance salary';

  @override
  String get reportDependents => 'Dependents';

  @override
  String get reportDependentsDesc =>
      'Dependents for family deduction, start / end month and registration status';

  @override
  String get auditActDependentCreate => 'Dependent added';

  @override
  String get auditActDependentUpdate => 'Dependent updated';

  @override
  String get auditActDependentDelete => 'Dependent deleted';

  @override
  String payslipDependents(int count) {
    String _temp0 = intl.Intl.pluralLogic(
      count,
      locale: localeName,
      other: '$count dependents',
      one: '1 dependent',
    );
    return '$_temp0';
  }

  @override
  String dependentDeleteConfirm(String name) {
    return 'Delete dependent $name? Payrolls recalculated afterwards no longer deduct for this person.';
  }

  @override
  String get docScreenTitle => 'HR documents';

  @override
  String get docTitleDialog => 'Documents';

  @override
  String get docMyTitle => 'My documents';

  @override
  String get docStatusPending => 'Pending review';

  @override
  String get docStatusApproved => 'Approved';

  @override
  String get docStatusRejected => 'Rejected';

  @override
  String get docExpired => 'Expired';

  @override
  String docExpiresInDays(int days) {
    return '$days days left';
  }

  @override
  String get docExpiresOn => 'Expires';

  @override
  String get docIssuedOn => 'Issued on';

  @override
  String get docContract => 'Contract';

  @override
  String get docNoContract => 'No contract';

  @override
  String get docReviewNote => 'Review note';

  @override
  String get docDownload => 'Download';

  @override
  String docDownloaded(String name) {
    return 'Downloaded $name';
  }

  @override
  String get docUpload => 'Upload document';

  @override
  String get docSubmit => 'Submit document';

  @override
  String get docSubmitted => 'Submitted, waiting for HR review';

  @override
  String get docEdit => 'Edit document details';

  @override
  String get docType => 'Document type';

  @override
  String get docTitle => 'Title / document number';

  @override
  String get docNoFile => 'No file selected';

  @override
  String get docChooseFile => 'Choose file';

  @override
  String get docFileHint =>
      'PDF, image (JPG, PNG, WEBP) or Word, up to 10 MB. On phones only images can be picked.';

  @override
  String get docSelfHint =>
      'Documents you submit count as filed only after HR approves them. Pending ones can be withdrawn.';

  @override
  String get docEmpty => 'No documents yet';

  @override
  String docMissingRequired(String types) {
    return 'Missing: $types';
  }

  @override
  String docDeleteConfirm(String name) {
    return 'Delete document $name? It can be restored from the database if needed.';
  }

  @override
  String get docTabExpiring => 'Expiring';

  @override
  String get docTabMissing => 'Missing required';

  @override
  String get docTabPending => 'Pending review';

  @override
  String get docTabTypes => 'Document types';

  @override
  String get docExpiringHint =>
      'Latest copy of each type that expires within the company\'s warning window (same setting as contracts) or has expired.';

  @override
  String get docExpiringEmpty => 'No documents expiring soon';

  @override
  String get docMissingEmpty => 'All employees have the required documents';

  @override
  String get docPendingEmpty => 'No documents waiting for review';

  @override
  String get docTypeEmpty => 'No document types yet';

  @override
  String get docTypeAdd => 'Add document type';

  @override
  String get docTypeEdit => 'Edit document type';

  @override
  String get docTypeCode => 'Code';

  @override
  String get docTypeName => 'Type name';

  @override
  String get docTypeOrder => 'Order';

  @override
  String get docTypeRequired => 'Required';

  @override
  String get docTypeRequiredHint =>
      'Employees without it appear in the missing list';

  @override
  String get docTypeHasExpiry => 'Has expiry';

  @override
  String get docTypeHasExpiryHint =>
      'Requires an expiry date and warns before it expires';

  @override
  String docTypeDeleteConfirm(String name) {
    return 'Delete document type $name? Uploaded documents are kept.';
  }

  @override
  String get dashboardRisksDocumentExpiring => 'Documents expiring';

  @override
  String get permUiEmployeeDocumentView =>
      'View HR documents and expiring / missing lists';

  @override
  String get permUiEmployeeDocumentEdit =>
      'Upload, edit, delete, review documents; configure document types';

  @override
  String get permDescEmployeeDocumentView => 'View employees\' HR documents';

  @override
  String get permDescEmployeeDocumentEdit =>
      'Upload / edit / delete / review HR documents, configure document types';

  @override
  String get auditActDocumentTypeCreate => 'Create document type';

  @override
  String get auditActDocumentTypeUpdate => 'Update document type';

  @override
  String get auditActDocumentTypeDelete => 'Delete document type';

  @override
  String get auditActDocumentUpload => 'Upload document';

  @override
  String get auditActDocumentUpdate => 'Update document';

  @override
  String get auditActDocumentDelete => 'Delete document';

  @override
  String get auditActDocumentApprove => 'Approve document';

  @override
  String get auditActDocumentReject => 'Reject document';

  @override
  String get auditActDocumentView => 'View / download document';

  @override
  String get appearanceTitle => 'Appearance';

  @override
  String get appearanceHint =>
      'Choose light, dark or follow the device setting. Saved on this device.';

  @override
  String get appearanceSystem => 'System';

  @override
  String get appearanceLight => 'Light';

  @override
  String get appearanceDark => 'Dark';

  @override
  String get excelColLeaveGrantDays => 'Grant days';

  @override
  String get excelColLeaveGrantHours => 'Grant hours';

  @override
  String get permUiReportView => 'Show the Reports menu item';

  @override
  String get permDescReportView =>
      'View and export HR reports (each report also needs view access to its module)';

  @override
  String get navGroupSelf => 'My space';

  @override
  String get navGroupRequests => 'Requests & approvals';

  @override
  String get navGroupHr => 'People';

  @override
  String get navGroupTime => 'Shifts & attendance';

  @override
  String get navGroupPayReports => 'Payroll & reports';

  @override
  String get navGroupSystem => 'Settings & system';

  @override
  String get navImportExport => 'Import / Export';

  @override
  String get userResetPasswordTitle => 'Reset password';

  @override
  String userResetPasswordConfirm(String name) {
    return 'Issue a new temporary password for $name? The current password stops working and open sessions are signed out.';
  }

  @override
  String get userResetPasswordDoneTitle => 'Temporary password';

  @override
  String userResetPasswordDoneHint(String name) {
    return 'Send this password to $name. It is shown only once; they must change it at sign-in.';
  }

  @override
  String get userInitialPasswordsButton => 'Export temporary passwords';

  @override
  String get userInitialPasswordsTitle => 'Export temporary passwords';

  @override
  String get userInitialPasswordsConfirm =>
      'Issue new temporary passwords for every account in your scope that has not changed its first password yet (e.g. just imported from Excel), and download an Excel file to hand out. Previously issued temporary passwords stop working.';

  @override
  String get auditActUserResetPassword => 'Account password reset';

  @override
  String get auditActUserIssueInitialPasswords =>
      'Temporary passwords exported';

  @override
  String get auditActProfileEditApprove => 'Profile edit request approved';

  @override
  String get auditActProfileEditReject => 'Profile edit request rejected';

  @override
  String get excelDownloadTemplate => 'Download template';

  @override
  String get excelDownloadTemplateHint =>
      'An empty Excel file with exactly the import columns, plus a Guide sheet with an example for each column';

  @override
  String get excelTemplateIntro =>
      'Importing for the first time? Download the template, fill it in using the Guide sheet, then choose the file below.';

  @override
  String get companyPlan => 'Usage status';

  @override
  String get companyPlanActive => 'In use';

  @override
  String get companyPlanTrial => 'Trial';

  @override
  String get companyTrialExpiresAt => 'Trial expires';

  @override
  String companyTrialUntil(String date) {
    return 'Trial until $date';
  }

  @override
  String companyTrialExpiredOn(String date) {
    return 'Trial expired $date';
  }

  @override
  String get editCompany => 'Edit company';

  @override
  String get companyCodeRule =>
      '2–12 uppercase letters / digits, starting with a letter. Used as the employee code prefix (e.g. TH → TH00001); cannot be changed after creation.';

  @override
  String get companyCodeInvalid =>
      'Company code must be 2–12 uppercase letters / digits, starting with a letter';

  @override
  String get companyCodeLocked =>
      'The company code is the employee code prefix and cannot be changed';

  @override
  String get emailDomain => 'Email domain';

  @override
  String get emailDomainExample => 'e.g. th.com';

  @override
  String get emailDomainInvalid => 'Invalid email domain (e.g. th.com)';

  @override
  String get emailDomainChangeRule =>
      'Every account in the company must use this domain. It can only be changed when no account still uses the old domain.';

  @override
  String emailDomainMismatch(String domain) {
    return 'Email must look like name@$domain (e.g. an.nguyen@$domain)';
  }

  @override
  String emailDomainHint(String domain) {
    return 'e.g. name@$domain';
  }

  @override
  String get shiftRegMenu => 'Schedule registration';

  @override
  String get shiftRegTab => 'Registration';

  @override
  String get shiftRegSettingEnabled =>
      'Let employees register their work schedule';

  @override
  String get shiftRegSettingHelper =>
      'Shows the \"Shift registration\" menu for employees.';

  @override
  String get shiftRegTabHelper =>
      'Open a round for employees to register work days and hours; approve by day to create shift assignments.';

  @override
  String get shiftRegCreate => 'New registration round';

  @override
  String get shiftRegEdit => 'Edit registration round';

  @override
  String get shiftRegEmpty => 'No registration rounds yet';

  @override
  String get shiftRegStatusDraft => 'Draft';

  @override
  String get shiftRegStatusOpen => 'Open';

  @override
  String get shiftRegStatusClosed => 'Closed';

  @override
  String get shiftRegOpen => 'Open';

  @override
  String get shiftRegReopen => 'Reopen';

  @override
  String get shiftRegClose => 'Close';

  @override
  String get shiftRegOpened => 'Round opened';

  @override
  String get shiftRegClosed => 'Round closed';

  @override
  String get shiftRegDeleteTitle => 'Delete registration round';

  @override
  String shiftRegDeleteConfirm(String name) {
    return 'Delete round \"$name\" and its registrations?';
  }

  @override
  String get shiftRegDeleted => 'Round deleted';

  @override
  String shiftRegDeadline(String time) {
    return 'Deadline $time';
  }

  @override
  String get shiftRegNoDeadline => 'No deadline';

  @override
  String get shiftRegDeadlineLabel => 'Deadline — closes automatically';

  @override
  String shiftRegRegistered(int count, int total) {
    return '$count / $total registered';
  }

  @override
  String get shiftRegName => 'Round name';

  @override
  String get shiftRegRange => 'Date range';

  @override
  String get shiftRegPresetNextWeek => 'Next week';

  @override
  String get shiftRegPresetNext2Weeks => 'Next 2 weeks';

  @override
  String get shiftRegPresetNextMonth => 'Next month';

  @override
  String get shiftRegPresetCustom => 'Custom';

  @override
  String get shiftRegLimits => 'Limits (optional)';

  @override
  String get shiftRegEarliest => 'Earliest time (HH:mm)';

  @override
  String get shiftRegLatest => 'Latest time (HH:mm)';

  @override
  String get shiftRegMinHours => 'Min hours per slot';

  @override
  String get shiftRegMaxHours => 'Max hours per slot';

  @override
  String get shiftRegMinDays => 'Min days per person';

  @override
  String get shiftRegNeededPerDay => 'People needed per day';

  @override
  String get shiftRegFormHelper =>
      'Only employees in the selected departments (including sub-departments) can register. Opening the round notifies them. Time limits apply to custom hours only.';

  @override
  String get shiftRegFormRequired =>
      'Enter a name, a date range and choose departments';

  @override
  String get shiftRegSaveDraft => 'Save draft';

  @override
  String get shiftRegSaveOpen => 'Save and open';

  @override
  String get shiftRegBoardHelper =>
      'Tap a pending cell to approve / change hours / reject; tap a day to see people per hour.';

  @override
  String get shiftRegBoardEmpty => 'No employees in this round';

  @override
  String shiftRegPeople(int count) {
    return '$count people';
  }

  @override
  String shiftRegPeopleNeed(int count, int need) {
    return '$count / need $need';
  }

  @override
  String shiftRegApproveDay(int count) {
    return 'Approve ($count)';
  }

  @override
  String shiftRegApprovedCount(int count) {
    return 'Approved $count registrations → shift assignments';
  }

  @override
  String shiftRegSkippedTitle(int count) {
    return '$count registrations could not be approved:';
  }

  @override
  String get shiftRegRejectedOne => 'Registration rejected';

  @override
  String get shiftRegAnyPickTitle =>
      'Pick a shift for people available all day';

  @override
  String get shiftRegSkipAny => 'Skip them';

  @override
  String get shiftRegShift => 'Shift';

  @override
  String get shiftRegKeep => 'As registered';

  @override
  String shiftRegRegisteredAs(String slot) {
    return 'Registered: $slot';
  }

  @override
  String get shiftRegKindShift => 'Existing shift';

  @override
  String get shiftRegKindCustom => 'Custom hours';

  @override
  String get shiftRegKindAny => 'Available all day';

  @override
  String get shiftRegAnyShort => 'All day';

  @override
  String get shiftRegAnyTime => 'Available all day — any shift works';

  @override
  String get shiftRegAnyHelper =>
      'Your manager will choose the shift when scheduling.';

  @override
  String shiftRegDaysOf(int days, int min) {
    return 'only $days/$min days';
  }

  @override
  String shiftRegChartTitle(String day) {
    return '$day — people per hour';
  }

  @override
  String get shiftRegChartHelper =>
      'People available all day count for every hour.';

  @override
  String shiftRegChartNeedHelper(int need) {
    return 'Red bars: hours with fewer than $need people. People available all day count for every hour.';
  }

  @override
  String get shiftRegNoOpenRound =>
      'There is no registration round for you right now';

  @override
  String get shiftRegRound => 'Registration round';

  @override
  String shiftRegWindow(String from, String to) {
    return 'Hours $from–$to';
  }

  @override
  String get shiftRegClosedHint => 'This round is closed — view only.';

  @override
  String get shiftRegNotWorking => 'Not working';

  @override
  String get shiftRegAddSlot => 'Add 2nd slot';

  @override
  String shiftRegHours(String hours) {
    return '$hours h';
  }

  @override
  String shiftRegTotals(int days, String hours) {
    return '$days days · $hours h';
  }

  @override
  String shiftRegMinDaysHint(int days) {
    return 'At least $days days required';
  }

  @override
  String get shiftRegSubmit => 'Submit';

  @override
  String get shiftRegUpdate => 'Update';

  @override
  String get shiftRegSaved => 'Registration submitted';

  @override
  String get shiftRegPickShift => 'Pick a shift';

  @override
  String get shiftRegTooManySlots => 'At most 2 slots per day';

  @override
  String get shiftRegAnyAlone =>
      '\"Available all day\" cannot be combined with other slots';

  @override
  String get shiftRegOverlap => 'Time slots overlap';

  @override
  String get shiftRegInvalidTime => 'Invalid time';

  @override
  String get permUiShiftRegistrationSelf =>
      'Schedule registration menu (when enabled)';

  @override
  String get permDescShiftRegistrationSelf =>
      'Register own work days and hours in open rounds';

  @override
  String get permUiShiftRegistrationManage => 'Registration tab in Shifts';

  @override
  String get permDescShiftRegistrationManage =>
      'Create / open / close registration rounds, approve registrations into shift assignments';

  @override
  String get auditActShiftRegRoundCreate => 'Create registration round';

  @override
  String get auditActShiftRegRoundUpdate => 'Update registration round';

  @override
  String get auditActShiftRegRoundDelete => 'Delete registration round';

  @override
  String get auditActShiftRegRoundOpen => 'Open registration round';

  @override
  String get auditActShiftRegRoundClose => 'Close registration round';

  @override
  String get auditActShiftRegSubmit => 'Submit schedule registration';

  @override
  String get auditActShiftRegApprove =>
      'Approve registration → shift assignment';

  @override
  String get auditActShiftRegReject => 'Reject schedule registration';

  @override
  String get companyFeaturesTitle => 'Features';

  @override
  String get companyFeaturesHelper =>
      'A disabled feature is unavailable to the company (menus and buttons hidden, API blocked; existing data is kept). Takes effect immediately. Employees, departments, roles, settings and audit log are always available.';

  @override
  String companyFeatureNeeds(String name) {
    return 'Requires $name';
  }

  @override
  String get auditActCompanyFeatures => 'Change company features';

  @override
  String get featureGroupAttendance => 'Attendance';

  @override
  String get featureGroupShift => 'Shifts & schedule';

  @override
  String get featureGroupLeave => 'Leave';

  @override
  String get featureGroupPayroll => 'Payroll';

  @override
  String get featureGroupContract => 'Contracts & documents';

  @override
  String get featureGroupOrg => 'Organization & performance';

  @override
  String get featureGroupFlow => 'Workflows & approvals';

  @override
  String get featureGroupUtility => 'AI & utilities';

  @override
  String get excelGroupCore => 'People & system';

  @override
  String get excelGroupKpiFlow => 'KPI & workflows';

  @override
  String get featureGroupReport => 'Reports & data';

  @override
  String get featureAttSheet => 'Timesheet & approval';

  @override
  String get featureAttSelf => 'Self check-in / check-out';

  @override
  String get featureAttGeofence => 'GPS location check';

  @override
  String get featureAttDevice => 'Check-in device binding';

  @override
  String get featureAttNoshift => 'Check-in without a shift';

  @override
  String get featureAttRequest => 'Attendance & overtime requests';

  @override
  String get featureShiftBasic => 'Shifts & assignments';

  @override
  String get featureShiftAdvanced => 'Flexible, split & overnight shifts';

  @override
  String get featureShiftRotation => 'Shift rotation';

  @override
  String get featureShiftSwap => 'Shift swaps';

  @override
  String get featureShiftRegistration => 'Schedule registration';

  @override
  String get featureShiftReminder => 'Shift & check-in reminders';

  @override
  String get featureCalWorkcal => 'Work calendars by department';

  @override
  String get featureCalHoliday => 'Holidays';

  @override
  String get featureLeaveBasic => 'Leave requests & approval';

  @override
  String get featureLeaveBalance => 'Leave balances & ledger';

  @override
  String get featureLeaveAccrual => 'Automatic leave accrual';

  @override
  String get featurePayBasic => 'Payroll & payslips';

  @override
  String get featurePayFormula => 'Custom pay variables & formulas';

  @override
  String get featurePayBand =>
      'Pay by time band (time bands in hourly pay grades, per-band rates)';

  @override
  String get featurePayTaxIns => 'Income tax & insurance';

  @override
  String get featurePayDependent => 'Dependents, tax code, insurance book';

  @override
  String get featurePayEmployerCost => 'Employer insurance & total cost';

  @override
  String get featureHrContract => 'Labor contracts & appendices';

  @override
  String get featureHrContractAlert => 'Contract expiry alerts';

  @override
  String get featureHrDocument => 'HR documents';

  @override
  String get featureHrDocumentAlert => 'Document expiry alerts';

  @override
  String get featureHrOrgchart => 'Org chart & direct managers';

  @override
  String get featureHrJobhistory => 'Job history';

  @override
  String get featureHrManagerApproval => 'Two-step approval (manager → HR)';

  @override
  String get featureRptOverview => 'HR & attendance reports';

  @override
  String get featureRptPayroll => 'Payroll reports';

  @override
  String get featureRptInsurance => 'Insurance & dependents reports';

  @override
  String get featureAiPack =>
      'AI pack (export a context pack, import the AI\'s result)';

  @override
  String get featureDataExcel => 'Excel import / export';

  @override
  String attendanceDayOffsetTooltip(String days) {
    return '$days day(s) from the work date';
  }

  @override
  String get freqMonthly => 'Monthly';

  @override
  String get freqYearly => 'Yearly';

  @override
  String get scopeSystemLabel => 'System';

  @override
  String get pasteMapsLink => 'Paste Google Maps link';

  @override
  String get mapsLinkTitle => 'Get coordinates from a Google Maps link';

  @override
  String get mapsLinkHint =>
      'Paste a Google Maps link (short maps.app.goo.gl links work too) or coordinates like 10.77, 106.70';

  @override
  String get mapsLinkField => 'Link or coordinates';

  @override
  String get mapsLinkApply => 'Get coordinates';

  @override
  String get mapsLinkPaste => 'Paste from clipboard';

  @override
  String get mapsLinkNotFound => 'No coordinates found in this text';

  @override
  String get roleSystemLocked =>
      'The default Admin role is locked — its permissions, name and deletion cannot be changed';

  @override
  String get roleSystemBadge => 'System';

  @override
  String get navCheckInShort => 'Check-in';

  @override
  String get navRequestsShort => 'Requests';

  @override
  String get navProfileShort => 'Profile';

  @override
  String get commonPositions => 'Common positions';

  @override
  String get commonPositionsHint =>
      'Common positions can be used in every department (e.g. Manager, Staff). Positions specific to this department are managed here.';

  @override
  String get commonPositionsNote =>
      'Common position — not tied to any department';

  @override
  String get regionalSettings => 'Region & currency';

  @override
  String get currencyLabel => 'Currency';

  @override
  String get currencyHint =>
      'Unit used to display amounts (pay, costs, reports). Existing figures are not converted.';

  @override
  String get timezoneLabel => 'Time zone';

  @override
  String get timezoneHint =>
      'Check-in, shifts and work days follow the company local time. Changing the time zone with existing data only applies from the change onward.';

  @override
  String empContractSalaryIn(String currency) {
    return 'Contract salary ($currency)';
  }

  @override
  String get attendanceLocationTitle => 'Attendance location';

  @override
  String get notificationsInboxTab => 'Inbox';

  @override
  String get notificationsSettingsTab => 'Settings';

  @override
  String get notificationsMarkAllRead => 'Mark all as read';

  @override
  String get notificationsClearAll => 'Clear all';

  @override
  String get notificationsClearConfirm =>
      'Delete all notifications? This applies to all your devices.';

  @override
  String get notificationsSharedHint =>
      'The inbox and settings are shared across every device signed in to this account — every push alert can be read again in the inbox. Push alerts go to every device where you turned them on; signing out on a device stops it receiving them.';

  @override
  String get notificationsSharedHintShort =>
      'The inbox is shared across every device signed in to this account.';

  @override
  String get notificationsPushOn =>
      'Receiving push alerts on the devices you turned them on';

  @override
  String get notificationsNoDevice =>
      'No device receives push alerts yet — turn on a reminder below and save on your phone.';

  @override
  String get checkInAlertTitle => 'Employee checks in';

  @override
  String get checkInAlertDesc =>
      'Notify every time someone you manage checks in.';

  @override
  String get checkOutAlertTitle => 'Employee checks out';

  @override
  String get checkOutAlertDesc =>
      'Notify every time someone you manage checks out.';

  @override
  String get lateAlertTitle => 'Employee is late';

  @override
  String get lateAlertDesc =>
      'Notify when someone you manage checks in late for their shift.';

  @override
  String get earlyLeaveAlertTitle => 'Employee leaves early';

  @override
  String get earlyLeaveAlertDesc =>
      'Notify when someone you manage checks out before the shift ends.';

  @override
  String get absentAlertTitle => 'Employee is absent';

  @override
  String get absentAlertDesc =>
      'Notify when someone you manage has not checked in after their shift has started.';

  @override
  String get absentMinutesLabel => 'Alert after shift start (minutes)';

  @override
  String get absentMinutesInvalid => 'Enter a number of minutes from 5 to 120';

  @override
  String get missedCheckoutAlertTitle => 'Employee forgot to check out';

  @override
  String get missedCheckoutAlertDesc =>
      'Notify when someone you manage checked in but has not checked out after their shift ended.';

  @override
  String get missedCheckoutMinutesLabel => 'Alert after shift end (minutes)';

  @override
  String get notificationsNothingToSet =>
      'This account is not linked to an employee, so there are no shift or check-in / check-out reminders. The late / early-leave / absence / missed check-out alerts appear only when you are the direct manager of at least one employee (set under Employees → Direct manager). Your inbox still works as usual.';

  @override
  String get noShiftMaxSessionHours => 'Max hours per punch (no shift)';

  @override
  String get noShiftMaxSessionHint =>
      'Past this many hours after check-in, the employee can no longer check out — the punch counts as having no check-out. Empty = 24 hours.';

  @override
  String get noShiftMaxCountedHours => 'Max counted hours per punch';

  @override
  String get noShiftMaxCountedHint =>
      'Later check-outs still count at most this many hours (e.g. 8: checking out after 11 hours still counts 8). Empty = no limit.';

  @override
  String get noShiftLimitInvalid => 'Session hours 1–48, counted hours 1–24';

  @override
  String get workLocationsTitle => 'Work locations';

  @override
  String get workLocationLabel => 'Work location';

  @override
  String get workLocationNone => 'No location';

  @override
  String get workLocationCreate => 'Add location';

  @override
  String get workLocationBackfill => 'Reassign past punches';

  @override
  String get workLocationBackfillTitle => 'Reassign past punches';

  @override
  String get workLocationBackfillAction => 'Reassign';

  @override
  String workLocationBackfillDone(int count) {
    return 'Location set on $count punches';
  }

  @override
  String get workLocationEdit => 'Edit location';

  @override
  String get workLocationCode => 'Location code *';

  @override
  String get workLocationCodeInvalid =>
      'Letters, digits, _ . - only (max 20 characters)';

  @override
  String get workLocationName => 'Location name *';

  @override
  String get workLocationNameRequired => 'Enter the location name';

  @override
  String get workLocationType => 'Location type';

  @override
  String get workLocationTypeOffice => 'Office / store';

  @override
  String get workLocationTypeWarehouse => 'Warehouse';

  @override
  String get workLocationTypeSite => 'Job site / outside location';

  @override
  String get workLocationTypeHome => 'Work from home';

  @override
  String get workLocationTypeOther => 'Other';

  @override
  String get workLocationAddress => 'Address';

  @override
  String get workLocationColor => 'Display color';

  @override
  String get workLocationCoordinates => 'Map position (optional)';

  @override
  String get workLocationCoordinatesHint =>
      'With coordinates, employees can only check in / out within this radius when working a shift at this location (replacing the company / department position for that shift). Leave empty = no position limit.';

  @override
  String get workLocationNote => 'Note';

  @override
  String get workLocationActive => 'In use';

  @override
  String get workLocationActiveHint =>
      'Off = inactive: cannot be picked when assigning shifts, but past shifts keep the location name.';

  @override
  String get workLocationInactive => 'Inactive';

  @override
  String get workLocationShowInactive => 'Show inactive locations';

  @override
  String workLocationUsedIn(Object count) {
    return 'Used in $count shift assignments';
  }

  @override
  String get workLocationInUseHint =>
      'In use by shift assignments — deactivate instead of deleting';

  @override
  String workLocationDeletePrompt(Object name) {
    return 'Delete location \"$name\"?';
  }

  @override
  String get workLocationEmpty =>
      'No locations yet. Add a home, warehouse, store, job site… to assign employees to.';

  @override
  String get workLocationTabHelper =>
      'Where people work (home, warehouse, store, site A / B / C…). Pick a location when assigning shifts; it appears in timesheets and reports.';

  @override
  String get workLocationQuickFill => 'Location for quick fill';

  @override
  String get workLocationOnlyChange => 'Change location only';

  @override
  String get workLocationBulkTitle => 'Set location in bulk';

  @override
  String get workLocationBulkHint =>
      'Set the location on the already assigned shifts of the selected employees within the date range; days without a shift are skipped. Choose \"No location\" to clear it.';

  @override
  String get workLocationBulkSkipDays => 'Skip weekdays';

  @override
  String get workLocationBulkSelectAll => 'Select all';

  @override
  String get workLocationBulkUnselectAll => 'Unselect all';

  @override
  String workLocationBulkSelected(Object count) {
    return '$count employees selected';
  }

  @override
  String get workLocationBulkApply => 'Apply';

  @override
  String workLocationBulkDone(Object count) {
    return 'Updated the location of $count shifts';
  }

  @override
  String get workLocationsManageTitle => 'Location management';

  @override
  String get workLocationsSettingEnabled => 'Show the Work locations menu';

  @override
  String get shiftLocationSettingEnabled => 'Assign work locations to shifts';

  @override
  String get shiftLocationSettingHelper =>
      'Pick or enter a location when assigning shifts.';

  @override
  String get featureWorkLocation => 'Location management';

  @override
  String get featureShiftLocation => 'Assign locations to shifts';

  @override
  String get permUiWorkLocationView => 'View work locations';

  @override
  String get permUiWorkLocationManage => 'Create / edit / delete locations';

  @override
  String get permUiWorkLocationAssign => 'Assign locations when scheduling';

  @override
  String get permDescWorkLocationView =>
      'View the work location list and the shift-by-location report (requires shift view)';

  @override
  String get permDescWorkLocationManage =>
      'Create, edit, deactivate and delete work locations';

  @override
  String get permDescWorkLocationAssign =>
      'Set / change the work location on shifts (also requires shift management)';

  @override
  String get excelModuleWorkLocation => 'Work locations';

  @override
  String get reportWorkLocations => 'Shifts by location';

  @override
  String get reportWorkLocationsDesc =>
      'Employees, shifts, planned and actual hours per location; shift-level details';

  @override
  String get auditActWorkLocationCreate => 'Create work location';

  @override
  String get auditActWorkLocationUpdate => 'Update work location';

  @override
  String get auditActWorkLocationDelete => 'Delete work location';

  @override
  String get auditActWorkLocationBackfill =>
      'Reassign location on past punches';

  @override
  String get auditActShiftLocationSet => 'Set shift location';

  @override
  String get auditActShiftLocationBulkSet => 'Bulk set shift locations';

  @override
  String workLocationCheckInZone(Object name, Object radius) {
    return 'Check-in area: $name · $radius m radius';
  }

  @override
  String outsideWorkLocationZone(Object name) {
    return 'You are outside this shift\'s work location ($name). Go to the right place to check in.';
  }

  @override
  String get openInGoogleMaps => 'Open in Google Maps';

  @override
  String get openGoogleMapsFailed => 'Could not open Google Maps';

  @override
  String get punchNoteLabel => 'Note (optional)';

  @override
  String get punchNoteHint => 'Saved with this check-in / check-out';

  @override
  String get auditActTimeBandCreate => 'Create pay time band';

  @override
  String get auditActTimeBandUpdate => 'Update pay time band';

  @override
  String get auditActTimeBandRates => 'Update salary grade rates per band';

  @override
  String get payrollModeMonth => 'By month';

  @override
  String get payrollModeRange => 'By date range';

  @override
  String get payrollRangeFrom => 'From date';

  @override
  String get payrollRangeTo => 'To date';

  @override
  String get payrollRangeInvalid =>
      'The end date must be on or after the start date';

  @override
  String get payrollRangeHelper =>
      'Up to 93 days. Standard days follow the work calendar; the range must not overlap another payslip of the same employee.';

  @override
  String get auditActAttendanceRecalcBands => 'Recalculate time-band hours';

  @override
  String get auditActAttendanceHourBackfill =>
      'Backfill hourly slots for approved attendance';

  @override
  String get showPunchLocationEnabled => 'Show check-in location to managers';

  @override
  String get showPunchLocationHint =>
      'Shows a 📍 pin on the check-in / check-out cells of the timesheet and daily view so managers can see where staff checked in. When off, the server does not return coordinates; employees still see their own location.';

  @override
  String get punchDetailRaw => 'Actual punch time';

  @override
  String get punchDetailCounted => 'Counted time';

  @override
  String get punchDetailManual => 'Manually edited time';

  @override
  String get punchDetailManualNote => 'Edit note';

  @override
  String get punchDetailApprovedBy => 'Approved by';

  @override
  String get moreActions => 'More actions';

  @override
  String get quickSetupTitle => 'Quick setup';

  @override
  String get quickSetupIntro =>
      'Enter your starting data in 5 steps. Best done in order, and every step can be skipped.';

  @override
  String quickSetupStepOf(int n, int total) {
    return 'Step $n of $total';
  }

  @override
  String get quickSetupStepCompany => 'Company info';

  @override
  String get quickSetupStepDepartments => 'Departments';

  @override
  String get quickSetupStepPositions => 'Positions';

  @override
  String get quickSetupStepPayShift => 'Salary grades and shifts';

  @override
  String get quickSetupStepEmployees => 'Employees';

  @override
  String get quickSetupStepOptional => 'Optional';

  @override
  String get quickSetupModeGrid => 'Table';

  @override
  String get quickSetupModeExcel => 'Excel file';

  @override
  String get quickSetupModeForm => 'One by one';

  @override
  String get quickSetupGridHint =>
      'Type directly, or paste several rows from Excel into the first cell of the table.';

  @override
  String get quickSetupAddRows => 'Add 5 rows';

  @override
  String get quickSetupClearRows => 'Clear all';

  @override
  String quickSetupRowCount(int count) {
    return '$count rows';
  }

  @override
  String get quickSetupPreview => 'Preview';

  @override
  String get quickSetupSkip => 'Skip this step';

  @override
  String get quickSetupBack => 'Back';

  @override
  String get quickSetupNext => 'Continue';

  @override
  String get quickSetupFinish => 'Finish';

  @override
  String get quickSetupExcelHint =>
      'Download the template, fill it in, then pick the file to preview before saving.';

  @override
  String get quickSetupFormHint =>
      'Open the management screen to add items one by one with a form.';

  @override
  String get quickSetupOpenScreen => 'Open management screen';

  @override
  String get quickSetupGrades => 'Salary grades';

  @override
  String get quickSetupShifts => 'Shifts';

  @override
  String quickSetupExisting(int count) {
    return '$count rows already in the system. Entering an existing code updates that row; view or edit it on the management screen.';
  }

  @override
  String quickSetupSaved(int count) {
    return 'Saved $count rows';
  }

  @override
  String get quickSetupAllDone =>
      'All 5 steps are done. Your company is ready to use.';

  @override
  String quickSetupCardTitle(int done, int total) {
    return 'Finish setup: $done of $total steps';
  }

  @override
  String get quickSetupCardBody =>
      'Once done, you can track attendance and run payroll right away.';

  @override
  String get quickSetupCardAction => 'Continue setup';

  @override
  String get quickSetupCardHide => 'Hide';

  @override
  String get quickSetupPaste => 'Paste from Excel';

  @override
  String get punchNoteEnabled =>
      'Let employees add a note when checking in / out';

  @override
  String get attendanceNotesSearchHint => 'Search by employee name or code';

  @override
  String get attendanceNotesEmpty => 'No notes in this date range';

  @override
  String get attendanceNotesColKind => 'Type';

  @override
  String get attendanceNotesColTime => 'Time';

  @override
  String get featureAttNoteHandle => 'Punch note handling';

  @override
  String get permUiAttendanceNoteHandle => 'Handle attendance notes';

  @override
  String get permDescAttendanceNoteHandle =>
      'Mark attendance notes as handled, with a handling note';

  @override
  String get auditActAttNoteHandle => 'Handle attendance note';

  @override
  String get auditActAttNoteUnhandle => 'Unmark attendance note as handled';

  @override
  String get attendanceNotesColStatus => 'Status';

  @override
  String get attendanceNotesStatusAll => 'All';

  @override
  String get attendanceNotesStatusOpen => 'Open';

  @override
  String get attendanceNotesStatusDone => 'Handled';

  @override
  String get attendanceNotesMarkDone => 'Mark as handled';

  @override
  String get attendanceNotesHandleNoteLabel => 'Handling note';

  @override
  String get attendanceNotesUndo => 'Unmark';

  @override
  String attendanceNotesHandledBy(String name, String time) {
    return '$name · $time';
  }

  @override
  String get attendanceSheetTab => 'Timesheet';

  @override
  String get companyGroupWorkTime => 'Work hours & time bands';

  @override
  String get companyGroupPunchMode => 'How employees check in';

  @override
  String get companyGroupLocationDevice => 'Location & device';

  @override
  String get companyGroupShiftSchedule => 'Shifts & scheduling';

  @override
  String get notifGroupMine => 'Mine';

  @override
  String get notifGroupManager => 'Manager';

  @override
  String get notifGroupHr => 'HR & admin';

  @override
  String notifGroupCount(int on, int total) {
    return '$on/$total on';
  }

  @override
  String get notifCatRequestResultTitle => 'Request results';

  @override
  String get notifCatRequestResultDesc =>
      'Leave, attendance correction, shift swap, profile change and document approved or rejected';

  @override
  String get notifCatPayrollTitle => 'Payslip';

  @override
  String get notifCatPayrollDesc => 'Payslip approved, salary paid';

  @override
  String get notifCatShiftChangedTitle => 'Shift changed';

  @override
  String get notifCatShiftChangedDesc =>
      'A colleague swapped a shift with you and it was approved';

  @override
  String get notifCatShiftRegistrationTitle => 'Schedule registration open';

  @override
  String get notifCatShiftRegistrationDesc =>
      'A new work schedule registration round opened';

  @override
  String get notifCatTeamApprovalTitle => 'Requests waiting for me';

  @override
  String get notifCatTeamApprovalDesc =>
      'Leave, attendance correction and shift swap from people you manage';

  @override
  String get notifCatContractExpiringTitle => 'Contracts expiring';

  @override
  String get notifCatContractExpiringDesc =>
      'At the warning days, 7 days and 0 days left';

  @override
  String get notifCatDocumentExpiringTitle => 'Documents expiring';

  @override
  String get notifCatDocumentExpiringDesc =>
      'At the warning days, 7 days and 0 days left';

  @override
  String get notifCatProfileEditTitle => 'New profile change request';

  @override
  String get notifCatProfileEditDesc =>
      'An employee requested a change to their profile';

  @override
  String get featureWorkflow =>
      'Custom workflows (request templates + approval chain)';

  @override
  String get featureKpi =>
      'Custom KPI (indicators, targets, entries, variables for payroll formulas)';

  @override
  String get featurePiece =>
      'Piece-rate pay (products, unit prices, output, variables for payroll formulas)';

  @override
  String get pieceTitle => 'Output';

  @override
  String get pieceSettingEnabled => 'Enable piece-rate pay for the company';

  @override
  String get pieceTabEntries => 'Output';

  @override
  String get pieceTabProducts => 'Products & unit prices';

  @override
  String get pieceAddEntry => 'Record output';

  @override
  String get pieceEditEntry => 'Edit output';

  @override
  String get pieceDeleteEntryConfirm => 'Delete this output record?';

  @override
  String get pieceNoEntries => 'No output recorded yet';

  @override
  String get pieceSearchEmployee => 'Search employee';

  @override
  String get pieceNoEmployees => 'No employee is on a Piece salary grade yet';

  @override
  String get pieceProduct => 'Product';

  @override
  String get pieceQuantity => 'Quantity';

  @override
  String get pieceAmount => 'Amount';

  @override
  String get pieceFillAll => 'Please fill in all required fields';

  @override
  String get pieceRejectTitle => 'Reject output';

  @override
  String get pieceRejectReason => 'Rejection reason';

  @override
  String get pieceApproveAll => 'Approve all pending';

  @override
  String get pieceApproveAllConfirm =>
      'Approve all pending output in the selected date range?';

  @override
  String pieceApproveAllDone(int approved, int skipped) {
    return 'Approved $approved records, skipped $skipped';
  }

  @override
  String get pieceAddProduct => 'Add product';

  @override
  String get pieceEditProduct => 'Edit product';

  @override
  String get pieceNoProducts => 'No products yet';

  @override
  String get pieceDeleteProductConfirm => 'Delete this product?';

  @override
  String get pieceProductCode => 'Product code';

  @override
  String get pieceProductName => 'Product name';

  @override
  String get pieceProductUnit => 'Unit';

  @override
  String get pieceProductActive => 'Active';

  @override
  String get pieceInactive => 'Inactive';

  @override
  String get piecePrices => 'Unit prices';

  @override
  String get piecePrice => 'Unit price';

  @override
  String get pieceNoPrice => 'No unit price yet';

  @override
  String get pieceEffectiveFrom => 'Effective from';

  @override
  String get pieceAddPrice => 'Add unit price';

  @override
  String get salaryGradePayType => 'Pay type';

  @override
  String get payTypePiece => 'Piece';

  @override
  String get payPieceShort => 'Piece';

  @override
  String get pieceCoefficient => 'Piece-rate coefficient';

  @override
  String get pieceCoefficientInvalid =>
      'The coefficient must be greater than 0 and at most 10';

  @override
  String pieceGradeCoefficient(String coef) {
    return 'Coefficient $coef';
  }

  @override
  String get permModulePiece => 'Output';

  @override
  String get permUiPieceSelf => 'My output menu';

  @override
  String get permDescPieceSelf => 'Record and view your own output';

  @override
  String get permUiPieceView => 'View employee output';

  @override
  String get permDescPieceView =>
      'View employees\' output within the department scope';

  @override
  String get permUiPieceEdit => 'Record for others and approve output';

  @override
  String get permDescPieceEdit =>
      'Record on behalf of, edit, approve and reject output of employees in the department scope';

  @override
  String get permUiPieceManage => 'Manage products and unit prices';

  @override
  String get permDescPieceManage =>
      'Manage products, unit prices and turn piece-rate pay on / off';

  @override
  String get notifCatPieceTitle => 'Output';

  @override
  String get notifCatPieceDesc => 'When your output is approved or rejected';

  @override
  String get auditActPieceProductCreate => 'Add product';

  @override
  String get auditActPieceProductUpdate => 'Edit product';

  @override
  String get auditActPieceProductDelete => 'Delete product';

  @override
  String get auditActPiecePriceCreate => 'Add product unit price';

  @override
  String get auditActPiecePriceDelete => 'Delete product unit price';

  @override
  String get auditActPieceEntryCreate => 'Record output';

  @override
  String get auditActPieceEntryUpdate => 'Edit output';

  @override
  String get auditActPieceEntryDelete => 'Delete output';

  @override
  String get auditActPieceEntryApprove => 'Approve output';

  @override
  String get auditActPieceEntryReject => 'Reject output';

  @override
  String get kpiTitle => 'KPI';

  @override
  String get kpiTabEntries => 'Entries & results';

  @override
  String get kpiTabSets => 'KPI sets';

  @override
  String get kpiTabAssign => 'Assignment & targets';

  @override
  String get kpiSettingEnabled => 'Enable KPI for the company';

  @override
  String get kpiSelectSet => 'KPI set';

  @override
  String get kpiPeriod => 'Period';

  @override
  String kpiPeriodItem(int month, int year) {
    return 'Month $month / $year';
  }

  @override
  String get kpiAllEmployees => 'All employees';

  @override
  String get kpiAddEntry => 'Add entry';

  @override
  String get kpiEditEntry => 'Edit entry';

  @override
  String get kpiDeleteEntryConfirm => 'Delete this KPI entry?';

  @override
  String get kpiNoSets => 'No KPI sets yet';

  @override
  String get kpiNoEntries => 'No entries yet';

  @override
  String get kpiNoResults => 'No employee is assigned KPI in this period';

  @override
  String get kpiDate => 'Date';

  @override
  String get kpiEmployee => 'Employee';

  @override
  String get kpiFiles => 'Files';

  @override
  String get kpiAddFile => 'Add file';

  @override
  String kpiGradeFactor(String grade, String factor) {
    return 'Grade $grade · factor $factor';
  }

  @override
  String kpiBelowScale(String factor) {
    return 'Below scale · factor $factor';
  }

  @override
  String kpiIndicatorProgress(
      String label, String actual, String target, String percent) {
    return '$label $actual / $target ($percent%)';
  }

  @override
  String kpiIndicatorNoTarget(String label) {
    return '$label: no target set';
  }

  @override
  String get kpiAddSet => 'Add KPI set';

  @override
  String kpiDeleteSetConfirm(String name) {
    return 'Delete KPI set \"$name\"?';
  }

  @override
  String get kpiSetCode => 'KPI set code';

  @override
  String get kpiSetName => 'KPI set name';

  @override
  String get kpiPeriodType => 'Period type';

  @override
  String get kpiPeriodMonthly => 'Monthly';

  @override
  String get kpiPeriodQuarterly => 'Quarterly';

  @override
  String get kpiPeriodYearly => 'Yearly';

  @override
  String get kpiCalcMonths => 'Result months';

  @override
  String get kpiActive => 'In use';

  @override
  String get kpiInactive => 'Inactive';

  @override
  String get kpiSelfEntry => 'Let employees record for themselves';

  @override
  String get kpiSectionFields => 'Content (entry fields)';

  @override
  String get kpiAddField => 'Add field';

  @override
  String get kpiFieldLabel => 'Field name';

  @override
  String get kpiFieldCode => 'Variable code';

  @override
  String get kpiFieldType => 'Type';

  @override
  String get kpiFieldAgg => 'Aggregation';

  @override
  String get kpiRequired => 'Required';

  @override
  String get kpiOptionsLabel => 'Options (one per line: name=numeric value)';

  @override
  String get kpiTypeNumber => 'Number';

  @override
  String get kpiTypeMoney => 'Money';

  @override
  String get kpiTypePercent => 'Percent';

  @override
  String get kpiTypeText => 'Short text';

  @override
  String get kpiTypeTextarea => 'Long text';

  @override
  String get kpiTypeDate => 'Date';

  @override
  String get kpiTypeBool => 'Yes / no';

  @override
  String get kpiTypeSelect => 'Select one';

  @override
  String get kpiTypeFile => 'Image / file';

  @override
  String get kpiAggSum => 'Sum';

  @override
  String get kpiAggAvg => 'Average';

  @override
  String get kpiAggCount => 'Count';

  @override
  String get kpiAggMin => 'Minimum';

  @override
  String get kpiAggMax => 'Maximum';

  @override
  String get kpiAggLast => 'Latest';

  @override
  String get kpiSectionIndicators => 'Targets (indicators, weights total 100%)';

  @override
  String get kpiAddIndicator => 'Add indicator';

  @override
  String get kpiIndicatorLabel => 'Indicator name';

  @override
  String get kpiIndicatorCode => 'Indicator code';

  @override
  String get kpiIndicatorField => 'Source field';

  @override
  String get kpiWeight => 'Weight (%)';

  @override
  String get kpiDirection => 'Direction';

  @override
  String get kpiHigherBetter => 'Higher is better';

  @override
  String get kpiLowerBetter => 'Lower is better';

  @override
  String get kpiCapPercent => 'Completion cap (%)';

  @override
  String get kpiSectionScale => 'Reward scale';

  @override
  String get kpiAddScaleStep => 'Add step';

  @override
  String get kpiScaleFrom => 'From score ≥ (%)';

  @override
  String get kpiScaleFactor => 'Factor';

  @override
  String get kpiScaleLabel => 'Grade';

  @override
  String get kpiViewRoles => 'Roles that can view (empty = KPI managers only)';

  @override
  String get kpiWriteRoles =>
      'Roles that can record (empty = KPI managers only)';

  @override
  String get kpiAssignEmployee => 'Assign employee';

  @override
  String get kpiFromDate => 'From date';

  @override
  String get kpiToDate => 'To date';

  @override
  String get kpiColRange => 'Applies from – to';

  @override
  String get kpiUntilNow => 'now';

  @override
  String get kpiTargetNotSet => 'not set';

  @override
  String get kpiSetTargets => 'Set targets';

  @override
  String kpiTargetsOf(String name) {
    return 'Targets: $name';
  }

  @override
  String kpiUnassignConfirm(String name) {
    return 'Remove KPI assignment of $name?';
  }

  @override
  String get kpiNoAssignments => 'No employees assigned';

  @override
  String get permModuleKpi => 'KPI';

  @override
  String get permUiKpiSelf => 'My KPI menu';

  @override
  String get permDescKpiSelf => 'View your own KPI';

  @override
  String get permUiKpiView => 'View employee KPI';

  @override
  String get permDescKpiView =>
      'View employees\' KPI within the department scope (and each set\'s viewer roles)';

  @override
  String get permUiKpiManage => 'Manage KPI';

  @override
  String get permDescKpiManage =>
      'Build KPI sets, assign KPI to employees, set targets, turn KPI on / off';

  @override
  String get auditActKpiSetCreate => 'Create KPI set';

  @override
  String get auditActKpiSetUpdate => 'Update KPI set';

  @override
  String get auditActKpiSetDelete => 'Delete KPI set';

  @override
  String get auditActKpiAssign => 'Assign KPI to employee';

  @override
  String get auditActKpiUnassign => 'Unassign KPI';

  @override
  String get auditActKpiTargetSet => 'Set KPI target';

  @override
  String get auditActKpiEntryCreate => 'Add KPI entry';

  @override
  String get auditActKpiEntryUpdate => 'Edit KPI entry';

  @override
  String get auditActKpiEntryDelete => 'Delete KPI entry';

  @override
  String get auditActKpiFileView => 'View KPI file';

  @override
  String get wfTitle => 'Workflows';

  @override
  String get wfTemplatesTitle => 'Request templates & workflows';

  @override
  String get wfTabMine => 'My requests';

  @override
  String get wfTabPending => 'Waiting for me';

  @override
  String get wfSearchHint => 'Search by request or requester';

  @override
  String get wfSettingEnabled =>
      'Enable custom workflows (request templates, multi-step approval)';

  @override
  String get wfFilterScope => 'Show';

  @override
  String get wfFilterStatus => 'Status';

  @override
  String get wfFilterTemplate => 'Template';

  @override
  String get wfFilterAll => 'All';

  @override
  String get wfTabAll => 'All requests';

  @override
  String get wfCreate => 'New request';

  @override
  String get wfPickTemplate => 'Choose a template';

  @override
  String get wfNoTemplates => 'No active request template yet';

  @override
  String get wfEmptyMine => 'You have not submitted any request';

  @override
  String get wfEmptyPending => 'No request is waiting for your approval';

  @override
  String get wfEmptyAll => 'No request yet';

  @override
  String get wfStatusPending => 'Pending';

  @override
  String get wfStatusNeedsInfo => 'Needs info';

  @override
  String get wfStatusApproved => 'Approved';

  @override
  String get wfStatusRejected => 'Rejected';

  @override
  String get wfStatusCancelled => 'Cancelled';

  @override
  String get wfSubmit => 'Submit';

  @override
  String get wfResubmit => 'Resubmit';

  @override
  String get wfCancelRequest => 'Cancel request';

  @override
  String get wfCancelConfirm => 'Cancel this request?';

  @override
  String get wfApprove => 'Approve';

  @override
  String get wfReject => 'Reject';

  @override
  String get wfRequestInfo => 'Request more info';

  @override
  String get wfNoteLabel => 'Note';

  @override
  String get wfFiles => 'Attachments';

  @override
  String get wfAddFile => 'Add file / photo';

  @override
  String get wfPath => 'Request path';

  @override
  String get wfHistory => 'History';

  @override
  String wfStepOf(int current, int total, String name) {
    return 'Step $current/$total: $name';
  }

  @override
  String get wfActionSubmit => 'Submitted';

  @override
  String get wfActionApprove => 'Approved';

  @override
  String get wfActionReject => 'Rejected';

  @override
  String get wfActionRequestInfo => 'Requested more info';

  @override
  String get wfActionResubmit => 'Resubmitted';

  @override
  String get wfActionCancel => 'Cancelled';

  @override
  String get wfYes => 'Yes';

  @override
  String get wfNo => 'No';

  @override
  String get wfAddTemplate => 'Add workflow';

  @override
  String get wfTemplatesEmpty =>
      'No workflow yet. Click \"Add workflow\" to build your first request template.';

  @override
  String wfDeleteTemplateConfirm(String name) {
    return 'Delete workflow \"$name\"? Requests already submitted stay viewable.';
  }

  @override
  String get wfTplName => 'Workflow name';

  @override
  String get wfTplDescription => 'Description';

  @override
  String get wfTplActive => 'In use';

  @override
  String get wfTplSubmitRoles => 'Roles who can submit (empty = everyone)';

  @override
  String get wfTplViewRoles => 'Roles who can view (empty = everyone)';

  @override
  String get wfTplInactive => 'Paused';

  @override
  String get wfSectionFields => 'Form';

  @override
  String get wfSectionSteps => 'Approval chain';

  @override
  String get wfAddField => 'Add field';

  @override
  String get wfAddStep => 'Add approval step';

  @override
  String get wfFieldLabel => 'Field name';

  @override
  String get wfFieldType => 'Field type';

  @override
  String get wfFieldRequired => 'Required';

  @override
  String get wfFieldOptions => 'Options (one per line)';

  @override
  String get wfTypeText => 'Short text';

  @override
  String get wfTypeTextarea => 'Long text';

  @override
  String get wfTypeNumber => 'Number';

  @override
  String get wfTypeMoney => 'Money';

  @override
  String get wfTypeDate => 'Date';

  @override
  String get wfTypeSelect => 'Choose one';

  @override
  String get wfTypeBool => 'Yes / no';

  @override
  String get wfTypeFile => 'File / photo';

  @override
  String get wfTypeEmployee => 'Employee';

  @override
  String get wfStepName => 'Step name';

  @override
  String get wfStepKind => 'Approver';

  @override
  String get wfStepLevel => 'Manager level';

  @override
  String get wfStepRole => 'Pick a role';

  @override
  String get wfStepUser => 'Pick a person';

  @override
  String get wfKindDirectManager => 'Direct manager';

  @override
  String get wfKindManagerLevel => 'Manager\'s manager';

  @override
  String get wfKindRole => 'A role';

  @override
  String get wfKindUser => 'A specific person';

  @override
  String get wfNameRequired => 'Please enter a workflow name';

  @override
  String get wfFieldNameRequired => 'Please name every field';

  @override
  String wfFieldsCount(int count) {
    return '$count fields';
  }

  @override
  String wfStepsCount(int count) {
    return '$count approval steps';
  }

  @override
  String get notifCatWorkflowTitle => 'Workflow requests';

  @override
  String get notifCatWorkflowDesc =>
      'A request is waiting for you, results of requests you submitted';

  @override
  String get permUiWorkflowSubmit => 'Workflows menu (submit requests)';

  @override
  String get permUiWorkflowView => 'View all workflow requests';

  @override
  String get permDescWorkflowView =>
      'See every workflow request in the company, within the department scope';

  @override
  String get permUiWorkflowManage => 'Build request templates and workflows';

  @override
  String get permDescWorkflowSubmit =>
      'Submit requests from the company\'s own workflows, see your own requests';

  @override
  String get permDescWorkflowManage =>
      'Create / edit workflows and request templates';

  @override
  String get auditActWorkflowTemplateCreate => 'Create workflow';

  @override
  String get auditActWorkflowTemplateUpdate => 'Edit workflow';

  @override
  String get auditActWorkflowTemplateDelete => 'Delete workflow';

  @override
  String get auditActWorkflowSubmit => 'Submit workflow request';

  @override
  String get auditActWorkflowResubmit => 'Resubmit workflow request';

  @override
  String get auditActWorkflowApprove => 'Approve workflow request';

  @override
  String get auditActWorkflowReject => 'Reject workflow request';

  @override
  String get auditActWorkflowRequestInfo => 'Request info on workflow request';

  @override
  String get auditActWorkflowCancel => 'Cancel workflow request';

  @override
  String get auditActWorkflowFileView => 'View workflow request file';

  @override
  String get wfSource => 'Options source';

  @override
  String get wfSourceCustom => 'Type my own list';

  @override
  String get wfSourceDepartment => 'Departments';

  @override
  String get wfSourcePosition => 'Positions';

  @override
  String get wfSourceSalaryGrade => 'Salary grades';

  @override
  String get wfSourceLeaveType => 'Leave types';

  @override
  String get wfSourceWorkShift => 'Shifts';

  @override
  String get wfSourceWorkLocation => 'Work locations';

  @override
  String get wfStatusActionFailed => 'Action failed';

  @override
  String get wfActionDone => 'Action executed';

  @override
  String get wfActionFailed => 'Action failed';

  @override
  String get wfAddAction => 'Add action';

  @override
  String get wfActionKind => 'Action';

  @override
  String get wfActKindSalaryGrade => 'Change salary grade';

  @override
  String get wfActKindPosition => 'Change position';

  @override
  String get wfActKindTransfer => 'Transfer department';

  @override
  String get wfActEmployeeField => 'Employee from field';

  @override
  String get wfActValueField => 'New value from field';

  @override
  String get wfActDateField => 'Effective date from field';

  @override
  String get wfRetryAction => 'Retry action';

  @override
  String get auditActWorkflowActionDone => 'Workflow action executed';

  @override
  String get auditActWorkflowActionFailed => 'Workflow action failed';

  @override
  String get auditActWorkflowActionRetry => 'Workflow action retried';

  @override
  String get featureFacePunch => 'Face punch';

  @override
  String get featureTimeclock => 'Time clock devices';

  @override
  String get permModuleTimeclock => 'Time clocks';

  @override
  String get permUiTimeclockView => 'View time clocks and punches';

  @override
  String get permDescTimeclockView =>
      'See the time clock devices and employees\' punches within the selected department scope';

  @override
  String get permUiTimeclockManage => 'Manage time clocks';

  @override
  String get permDescTimeclockManage =>
      'Add / edit / disable time clocks, assign unmapped codes to employees, reprocess punches (needs company-wide view)';

  @override
  String get permModuleStorage => 'Data management';

  @override
  String get permUiStorageView => 'View company files';

  @override
  String get permDescStorageView =>
      'View and download files in Company files (File manager)';

  @override
  String get permUiStorageUpload => 'Upload files';

  @override
  String get permDescStorageUpload =>
      'Create folders and upload files to Company files';

  @override
  String get permUiStorageManage => 'Rename and delete files';

  @override
  String get permDescStorageManage =>
      'Rename and delete files and folders in Company files';

  @override
  String get auditActTimeclockDeviceCreate => 'Add time clock';

  @override
  String get auditActTimeclockDeviceUpdate => 'Edit time clock';

  @override
  String get auditActTimeclockDeviceDelete => 'Delete time clock';

  @override
  String get auditActTimeclockAssign => 'Assign time clock code to employee';

  @override
  String get auditActTimeclockReprocess => 'Reprocess time clock punches';

  @override
  String get timeclockTitle => 'Time clocks';

  @override
  String get timeclockTabPunches => 'Punches';

  @override
  String get timeclockTabDevices => 'Devices';

  @override
  String get timeclockTabUnmapped => 'Unmapped codes';

  @override
  String get timeclockStatusApplied => 'Recorded';

  @override
  String get timeclockStatusDuplicate => 'Duplicate';

  @override
  String get timeclockStatusUnmapped => 'Unmapped';

  @override
  String get timeclockStatusRejected => 'Rejected';

  @override
  String get timeclockDevice => 'Device';

  @override
  String get timeclockReprocess => 'Reprocess';

  @override
  String get timeclockPunchesEmpty => 'No punches in this range';

  @override
  String get timeclockDeviceAdd => 'Add device';

  @override
  String get timeclockDeviceEdit => 'Edit device';

  @override
  String get timeclockSerial => 'Serial number';

  @override
  String get timeclockSerialInvalid =>
      'Serial number: letters, digits and _ . - (4–40 characters)';

  @override
  String get timeclockDeviceName => 'Device name';

  @override
  String get timeclockAcceptFrom => 'Accept punches from';

  @override
  String get timeclockDeviceActive => 'In use';

  @override
  String get timeclockDeviceInactive => 'Disabled';

  @override
  String get timeclockDevicesEmpty => 'No time clocks yet';

  @override
  String get timeclockUnmappedEmpty => 'No unmapped codes';

  @override
  String get timeclockAssign => 'Assign employee';

  @override
  String get empTimeclockCode => 'Time clock code';

  @override
  String timeclockReprocessResult(int applied, int rejected) {
    return '$applied recorded, $rejected still rejected';
  }

  @override
  String timeclockDeviceDeletePrompt(String name) {
    return 'Delete device \"$name\"?';
  }

  @override
  String timeclockLastSeen(String time) {
    return 'Last connected: $time';
  }

  @override
  String timeclockAcceptFromValue(String date) {
    return 'Accepting punches from $date';
  }

  @override
  String timeclockAssignTitle(String code) {
    return 'Assign code $code to an employee';
  }

  @override
  String timeclockUnmappedInfo(int count, String time) {
    return '$count punches · latest $time';
  }

  @override
  String get timeclockModePush => 'Device pushes to server';

  @override
  String get timeclockModePull => 'Server calls the device';

  @override
  String get timeclockTemplate => 'Template';

  @override
  String get timeclockTemplateCustom => 'Custom';

  @override
  String get timeclockTplZktecoAdms => 'ZKTeco (ADMS)';

  @override
  String get timeclockTplJsonFlat => 'JSON';

  @override
  String get timeclockTplCsvHeader => 'CSV';

  @override
  String get timeclockTplQueryParams => 'URL parameters';

  @override
  String get timeclockTplHikvision => 'Hikvision (ISAPI)';

  @override
  String get timeclockTplZkbio => 'ZKBio Time';

  @override
  String get timeclockTplBiostar => 'Suprema BioStar 2';

  @override
  String get timeclockFieldScheme => 'Protocol';

  @override
  String get timeclockTplZktecoTcp => 'ZKTeco (TCP 4370)';

  @override
  String get timeclockTplWebSocket => 'WebSocket (continuous messages)';

  @override
  String get timeclockTplSocket => 'TCP / UDP (send a command, read the reply)';

  @override
  String get timeclockVendorSocket => 'TCP / UDP';

  @override
  String get timeclockPullErrEmpty => 'The device returned nothing';

  @override
  String get timeclockMapTextLayout => 'Text layout';

  @override
  String get timeclockMapTextKeyValue => 'key=value pairs';

  @override
  String get timeclockMapTextFixed => 'Fixed columns (a-b)';

  @override
  String get timeclockPullTimeout => 'Request timeout (s)';

  @override
  String get timeclockPullRetries => 'Retries';

  @override
  String get timeclockFieldRequest => 'Request';

  @override
  String get timeclockFieldReadUntil => 'End marker';

  @override
  String get timeclockFieldProtocol => 'Protocol';

  @override
  String get timeclockSyncHistory => 'Sync history';

  @override
  String get timeclockSyncEmpty => 'No sync yet';

  @override
  String get timeclockSyncOk => 'Success';

  @override
  String get timeclockSyncFailed => 'Failed';

  @override
  String get timeclockSyncManual => 'Manual';

  @override
  String get timeclockSyncAuto => 'Automatic';

  @override
  String timeclockSyncReceived(int n) {
    return 'Received $n';
  }

  @override
  String timeclockSyncApplied(int n) {
    return 'Applied $n';
  }

  @override
  String timeclockSyncExisting(int n) {
    return 'Existing $n';
  }

  @override
  String timeclockSyncDuplicate(int n) {
    return 'Duplicate $n';
  }

  @override
  String timeclockSyncUnmapped(int n) {
    return 'Unmapped $n';
  }

  @override
  String timeclockSyncRejected(int n) {
    return 'Rejected $n';
  }

  @override
  String timeclockSyncInvalid(int n) {
    return 'Unreadable $n';
  }

  @override
  String get timeclockTplZkbioJwt => 'ZKBio Time (JWT login)';

  @override
  String get timeclockTplMqtt => 'MQTT (subscribe to a topic on a broker)';

  @override
  String get timeclockFieldPort => 'Port';

  @override
  String get timeclockFieldCommKey => 'Device connection password (if any)';

  @override
  String get timeclockFieldUrl => 'Address (ws:// or wss://)';

  @override
  String get timeclockFieldToken => 'Token (if any)';

  @override
  String get timeclockFieldBrokerUrl => 'Broker address (tcp:// or ssl://)';

  @override
  String get timeclockFieldTopic => 'Topic';

  @override
  String get timeclockTestConnection => 'Test connection';

  @override
  String get timeclockTestOk => 'Connected';

  @override
  String timeclockTestOkRows(int count) {
    return 'Connected, the device holds $count records';
  }

  @override
  String get timeclockTestOkNoMessages => 'Connected, no messages received yet';

  @override
  String get timeclockTestOkBroker =>
      'Connected to the broker (does not prove the timeclock is sending)';

  @override
  String timeclockTestFailed(String detail) {
    return 'Could not connect: $detail';
  }

  @override
  String timeclockLastSyncOk(String time) {
    return 'Last successful sync: $time';
  }

  @override
  String get timeclockFieldHostName => 'Device address (IP or name)';

  @override
  String get timeclockFieldHost => 'Device address (IP:port)';

  @override
  String get timeclockFieldUsername => 'Username';

  @override
  String get timeclockFieldPassword => 'Password';

  @override
  String get timeclockAdvanced => 'Advanced settings';

  @override
  String get timeclockMappingTitle => 'How to read the data';

  @override
  String get timeclockMapFormat => 'Data format';

  @override
  String get timeclockMapFormatQuery => 'URL / form parameters';

  @override
  String get timeclockMapRecordsPath => 'Records list path';

  @override
  String get timeclockMapCodeField => 'Employee code field';

  @override
  String get timeclockMapTimeField => 'Time field';

  @override
  String get timeclockMapDateField => 'Date field (if separate)';

  @override
  String get timeclockMapDelimiter => 'Delimiter';

  @override
  String get timeclockMapHasHeader => 'Has header row';

  @override
  String get timeclockMapTimeFormat => 'Time format';

  @override
  String get timeclockMapTimeFormatEpochS => 'Epoch (seconds)';

  @override
  String get timeclockMapTimeFormatEpochMs => 'Epoch (milliseconds)';

  @override
  String get timeclockMapTimeFormatPattern => 'Custom pattern';

  @override
  String get timeclockMapTimePattern => 'Time pattern';

  @override
  String get timeclockMapTimeZone => 'Data time zone';

  @override
  String get timeclockPullTitle => 'How to call the device';

  @override
  String get timeclockPullUrl => 'Request URL (http or https)';

  @override
  String get timeclockPullMethod => 'Method';

  @override
  String get timeclockPullHeaders => 'Headers';

  @override
  String get timeclockPullQueryParams => 'URL parameters';

  @override
  String get keyValueName => 'Name';

  @override
  String get keyValueLock => 'Protect value (lock)';

  @override
  String get keyValueUnlock => 'Protected — tap to unlock';

  @override
  String get keyValueValue => 'Value';

  @override
  String get timeclockPullBody => 'Request body';

  @override
  String get timeclockPullAuth => 'Authentication';

  @override
  String get timeclockPullAuthNone => 'None';

  @override
  String get timeclockPullPassword => 'Password / token';

  @override
  String get timeclockPullInterval => 'Call interval (seconds)';

  @override
  String get timeclockPullWindow => 'Fetch window (min)';

  @override
  String get timeclockPullLoginUrl => 'Login URL for a token';

  @override
  String get timeclockPullLoginBody => 'Login request body';

  @override
  String get timeclockPullTokenPath => 'Token path in the response';

  @override
  String get timeclockPullTokenHeader => 'Or response header holding the token';

  @override
  String get timeclockPullPageSize => 'Records per page';

  @override
  String get timeclockPullMaxPages => 'Max pages';

  @override
  String get timeclockTestTitle => 'Test the configuration';

  @override
  String get timeclockTestSample => 'Sample data from the device';

  @override
  String get timeclockTestRun => 'Test';

  @override
  String timeclockTestResult(int valid, int total) {
    return 'Read $valid/$total rows';
  }

  @override
  String get timeclockDevStatusDisabled => 'Disabled';

  @override
  String get timeclockDevStatusNever => 'Never connected';

  @override
  String get timeclockDevStatusOnline => 'Online';

  @override
  String get timeclockDevStatusOffline => 'Offline';

  @override
  String get timeclockDevStatusError => 'Error';

  @override
  String get timeclockVendorZk => 'ZKTeco';

  @override
  String get timeclockVendorGeneric => 'HTTP';

  @override
  String get timeclockVendorPull => 'Pull';

  @override
  String get timeclockPollNow => 'Call now';

  @override
  String timeclockPollResult(int received, int applied) {
    return 'Received $received punches, applied $applied';
  }

  @override
  String timeclockLastPoll(String time) {
    return 'Last call: $time';
  }

  @override
  String get timeclockRegenToken => 'Regenerate token';

  @override
  String get timeclockRegenPrompt =>
      'The old token will stop working. Generate a new one?';

  @override
  String get timeclockTokenTitle => 'Data receiving URL';

  @override
  String get timeclockCopy => 'Copy';

  @override
  String get timeclockCopied => 'Copied';

  @override
  String timeclockPullErrHttp(String code) {
    return 'Device returned $code';
  }

  @override
  String get timeclockPullErrTimeout => 'Timed out';

  @override
  String get timeclockPullErrConnect => 'Cannot connect to the device';

  @override
  String get timeclockPullErrBlocked => 'Address is blocked';

  @override
  String get timeclockPullErrDns => 'Host not found';

  @override
  String get timeclockPullErrBody => 'Response could not be read';

  @override
  String timeclockPullErrLogin(String detail) {
    return 'Login failed: $detail';
  }

  @override
  String get timeclockPullErrTruncated =>
      'Not fully fetched (page limit reached)';

  @override
  String get timeclockPullErrSecret => 'Password must be re-entered';

  @override
  String timeclockPullErrOther(String code) {
    return 'Error: $code';
  }

  @override
  String get timeclockPullErrAuth => 'Wrong password or not authorised';

  @override
  String get timeclockPullErrClosed => 'Connection closed';

  @override
  String get timeclockPullErrProtocol =>
      'The device sent data that does not follow the protocol';

  @override
  String get timeclockPullErrDevice => 'The device reported an error';

  @override
  String get timeclockPullErrTooLarge => 'Data too large';

  @override
  String get timeclockPullErrIngest => 'Saving the punch failed';

  @override
  String get timeclockPullErrConfig => 'The configuration is not valid';

  @override
  String get timeclockPullErrTls => 'Security certificate (TLS) error';

  @override
  String get timeclockVendorZkTcp => 'ZKTeco (TCP 4370)';

  @override
  String get timeclockVendorWebSocket => 'WebSocket';

  @override
  String get timeclockVendorMqtt => 'MQTT';

  @override
  String get auditActTimeclockDeviceTest => 'Test timeclock connection';

  @override
  String get timeclockPullLogin => 'Log in to get a token';

  @override
  String get timeclockPullPaging => 'Paging';

  @override
  String get kpiViewResults => 'Results';

  @override
  String get kpiViewEntries => 'Entries';

  @override
  String get kpiSearchEmployee => 'Employee name / code';

  @override
  String kpiSummaryHigh(String n) {
    return '≥100%: $n';
  }

  @override
  String kpiSummaryMid(String n) {
    return '60–99%: $n';
  }

  @override
  String kpiSummaryLow(String n) {
    return '<60%: $n';
  }

  @override
  String kpiSummaryNoTarget(String n) {
    return 'No target: $n';
  }

  @override
  String get kpiOpenEntries => 'View entries';

  @override
  String get kpiRowNoTarget => 'no target set';

  @override
  String kpiFilterEmployee(String name) {
    return 'Employee: $name';
  }

  @override
  String kpiSelectAllShown(String n) {
    return 'Select all ($n people)';
  }

  @override
  String kpiSelectedCount(String n) {
    return '$n selected';
  }

  @override
  String kpiAssignSkippedTitle(String created, String skipped) {
    return 'Assigned $created, skipped $skipped';
  }

  @override
  String get adminTabLogs => 'Server logs';

  @override
  String get adminLogsNone => 'The server is not writing logs to a file';

  @override
  String get adminLogsDownload => 'Download';

  @override
  String get adminLogsSearch => 'Search';

  @override
  String get adminLogsSearchHint => 'Request ID or text to find';

  @override
  String get adminTabStorage => 'Storage';

  @override
  String get adminStorageTotal => 'Total size';

  @override
  String get adminStorageFilesUnit => 'files';

  @override
  String get adminStorageScan => 'Rescan storage';

  @override
  String get adminStorageScanning => 'Scanning…';

  @override
  String get adminStorageLastScan => 'Last scan';

  @override
  String get adminStorageEmpty => 'No storage data yet';

  @override
  String get storageCategoryDocument => 'Documents';

  @override
  String get storageCategoryKpi => 'KPI';

  @override
  String get storageCategoryWorkflow => 'Workflows';

  @override
  String get storageCategoryExcelHistory => 'Excel history';

  @override
  String get storageCategoryUpload => 'Images & uploads';

  @override
  String get storageCategoryAvatar => 'Profile photos';

  @override
  String get storageCategoryAttPhoto => 'Attendance photos';

  @override
  String get storageCategoryOther => 'Other';

  @override
  String get adminLogsEmpty => 'No matching entries';

  @override
  String get aiPackTitle => 'Create a pack for AI';

  @override
  String get aiPackMode => 'Purpose';

  @override
  String get aiPackModeSetup => 'New setup';

  @override
  String get aiPackModeAdjust => 'Adjust';

  @override
  String get aiPackNeed => 'Your request';

  @override
  String get aiPackIncludeMoney => 'Include existing pay rates and amounts';

  @override
  String get aiPackRiskTitle => 'Risks of using AI';

  @override
  String get aiPackRiskBody =>
      'AI may invent variables, codes or figures and misread the business rules; a syntactically valid formula can still calculate pay wrongly.\nAlways preview, check against real numbers, choose the right effective date and have accounting / HR review it.\nThe pack contains company configuration and amounts: giving it to an external AI service sends that data outside BossKin — use only services you trust.\nIf you include personal data, real employee information also leaves BossKin — tick it only when really needed.\nAI results are never applied automatically; they take effect only when you confirm.';

  @override
  String get aiPackConsent => 'I understand and agree';

  @override
  String get aiPackBuild => 'Create pack';

  @override
  String aiPackReady(String n) {
    return 'Pack created ($n characters)';
  }

  @override
  String get aiPackDownload => 'Download pack (.md)';

  @override
  String get aiPackCopy => 'Copy';

  @override
  String get aiPackCopied => 'Pack copied';

  @override
  String get aiPackImportTitle => 'Import the AI\'s result';

  @override
  String get aiPackPaste => 'Paste the JSON returned by the AI';

  @override
  String get aiPackPreview => 'Preview';

  @override
  String get aiPackEffectiveDate => 'Formula effective date';

  @override
  String get aiPackAssumptions => 'AI assumptions';

  @override
  String get aiPackReviewConsent =>
      'I have reviewed the result and take responsibility for importing it';

  @override
  String aiPackImported(String n) {
    return '$n rows imported';
  }

  @override
  String get aiPackAttachNote =>
      'Have an old Excel file? Attach it with the pack when you send it to the AI so it can convert it.';

  @override
  String get aiPackIncludePersonal =>
      'Include personal data (employees, shifts, attendance, payroll, leave balances)';

  @override
  String get excelModuleShiftRotation => 'Shift rotations';

  @override
  String get excelModuleDocumentType => 'Document types';

  @override
  String get excelModuleDependent => 'Dependents';

  @override
  String get excelModuleJobHistory => 'Job history';

  @override
  String get excelModuleContract => 'Labor contracts';

  @override
  String get excelModuleContractAllowance => 'Contract allowances';

  @override
  String get excelModuleHoliday => 'Holidays';

  @override
  String get excelModulePieceProduct => 'Piece-rate products';

  @override
  String get excelModulePiecePrice => 'Piece-rate prices';

  @override
  String get excelModulePieceEntry => 'Piece output';

  @override
  String get excelModuleKpiSet => 'KPI sets';

  @override
  String get excelModuleKpiAssignment => 'KPI assignments';

  @override
  String get excelModuleKpiTarget => 'KPI targets';

  @override
  String get excelModuleWorkflowTemplate => 'Workflow templates';

  @override
  String get excelModuleRole => 'Roles';

  @override
  String get excelModuleUserRole => 'Account roles';

  @override
  String get excelModuleKpiEntry => 'KPI entries';

  @override
  String get excelModuleShiftRound => 'Shift registration rounds';

  @override
  String get excelModuleTimeclockCode => 'Time clock codes';

  @override
  String get excelModuleLeaveAccrual => 'Leave accrual rules';

  @override
  String get excelModuleCompanySetting => 'Company settings';

  @override
  String get excelModuleTimeclock => 'Time clocks';

  @override
  String get excelModuleWorkCalendar => 'Work calendars';

  @override
  String get departmentUseCompany => 'Inherit from parent / company';

  @override
  String get departmentAttendanceSettings =>
      'Set attendance separately for this department';

  @override
  String get appModulesTitle => 'Modules';

  @override
  String get auditActCompanyAppModules => 'Change company modules';

  @override
  String get attendance => 'Attendance';

  @override
  String get checkInOut => 'Check-in / Check-out';

  @override
  String get close => 'Close';

  @override
  String adminStatsMonth(int month, int year) {
    return 'Month $month/$year';
  }

  @override
  String get shiftReminderTitle => 'Shift reminder';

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
  String get createCompanySampleData => 'Create sample data';

  @override
  String get auditActDemoDataSeed => 'Add sample data';

  @override
  String get auditActDemoDataClear => 'Delete sample data';

  @override
  String get adminTabBilling => 'Payment requests';

  @override
  String get billingViewRequests => 'Requests';

  @override
  String get billingViewPlans => 'Company plans';

  @override
  String get billingViewPrices => 'Price list';

  @override
  String get billingSumOutstanding => 'To collect';

  @override
  String get billingSumOverdue => 'Overdue';

  @override
  String get billingSumPaid => 'Collected';

  @override
  String get billingSumDraft => 'Drafts';

  @override
  String billingCount(int n) {
    return '$n requests';
  }

  @override
  String get billingStatusDraft => 'Draft';

  @override
  String get billingStatusSent => 'Sent';

  @override
  String get billingStatusPaid => 'Paid';

  @override
  String get billingStatusCancelled => 'Cancelled';

  @override
  String get billingNew => 'New request';

  @override
  String get billingSearchHint => 'Search by customer or number…';

  @override
  String get billingEmpty => 'No payment requests yet';

  @override
  String billingPeriodLine(String from, String to) {
    return 'Period $from – $to';
  }

  @override
  String billingDueOn(String date) {
    return 'Due $date';
  }

  @override
  String billingDueInDays(int n) {
    return '$n days left';
  }

  @override
  String billingOverdueDays(int n) {
    return '$n days overdue';
  }

  @override
  String get billingCustomer => 'Customer';

  @override
  String get billingCompanyOutside => 'Customer outside BossKin';

  @override
  String get billingCompanyPick => 'Company on BossKin';

  @override
  String get billingCustomerName => 'Customer name';

  @override
  String get billingTaxCode => 'Tax code';

  @override
  String get billingAddress => 'Address';

  @override
  String get billingIssueDate => 'Issue date';

  @override
  String get billingDueDate => 'Due date';

  @override
  String get billingPeriodFrom => 'Period from';

  @override
  String get billingPeriodTo => 'Period to';

  @override
  String get billingTaxPercent => 'VAT';

  @override
  String get billingLines => 'Services';

  @override
  String get billingAddLine => 'Add line';

  @override
  String get billingLineItem => 'Item';

  @override
  String get billingLineCustom => 'Other (type in)';

  @override
  String get billingLineName => 'Description';

  @override
  String get billingLineSeats => 'People';

  @override
  String get billingLineUnitPrice => 'Unit price';

  @override
  String get billingLineMonths => 'Months';

  @override
  String get billingLineAmount => 'Amount';

  @override
  String get billingSubtotal => 'Service fee (before tax)';

  @override
  String billingTax(int p) {
    return 'VAT $p%';
  }

  @override
  String get billingTotal => 'Total due';

  @override
  String get billingInWords => 'In words';

  @override
  String get billingNote => 'Note';

  @override
  String get billingEinvoice => 'E-invoice number';

  @override
  String get billingSend => 'Send';

  @override
  String get billingPay => 'Record payment';

  @override
  String get billingCancelRequest => 'Cancel request';

  @override
  String get billingPrint => 'Print';

  @override
  String get downloadPdf => 'Download PDF';

  @override
  String get billingEditRequest => 'Edit request';

  @override
  String get billingDeleteRequest => 'Delete draft';

  @override
  String get billingConfirmSend =>
      'Send the request and assign its number? It cannot be edited afterwards.';

  @override
  String get billingConfirmDelete => 'Delete this draft?';

  @override
  String get billingConfirmCancel => 'Cancel this request?';

  @override
  String get billingCancelReason => 'Reason';

  @override
  String get billingPaidAt => 'Payment date';

  @override
  String get billingPaidAmount => 'Amount received';

  @override
  String get billingPayMethod => 'Method';

  @override
  String get billingMethodTransfer => 'Bank transfer';

  @override
  String get billingMethodCash => 'Cash';

  @override
  String get billingMethodEwallet => 'E-wallet';

  @override
  String get billingMethodOther => 'Other';

  @override
  String get billingPayNote => 'Payment note';

  @override
  String billingPaidOn(String date) {
    return 'Paid on $date';
  }

  @override
  String get billingSavedNote => 'Saved';

  @override
  String billingPlanSeats(int n) {
    return '$n people';
  }

  @override
  String billingPlanMonthly(String amount) {
    return '$amount / month';
  }

  @override
  String get billingPlanNone => 'No plan yet';

  @override
  String get billingPlanEdit => 'Set plan';

  @override
  String billingPlanTrialUntil(String date) {
    return 'Trial until $date';
  }

  @override
  String get billingPlanActive => 'In use';

  @override
  String billingPlanEndsIn(int n) {
    return '$n days left';
  }

  @override
  String billingPlanEnded(int n) {
    return 'Ended $n days ago';
  }

  @override
  String get billingPlanSeatsField => 'People';

  @override
  String get billingPlanItems => 'Services in the plan';

  @override
  String get billingPlanMonths => 'Months';

  @override
  String get billingPlanSearchHint => 'Search by company name or code…';

  @override
  String get billingPriceAdd => 'Add price item';

  @override
  String get billingPriceEdit => 'Edit price item';

  @override
  String get billingPriceCode => 'Code';

  @override
  String get billingPriceName => 'Item name';

  @override
  String get billingPriceUnit => 'Unit price (VND / person / month)';

  @override
  String get billingPriceActive => 'Active';

  @override
  String get billingPriceEmpty => 'No price items yet';

  @override
  String get billingPriceInactive => 'Inactive';

  @override
  String get companyActiveUntil => 'Active until';

  @override
  String get billingColNumber => 'Number';

  @override
  String get billingColPeriod => 'Usage period';

  @override
  String get adminNavCustomers => 'Customers';

  @override
  String get adminNavSystem => 'System';

  @override
  String get rememberLoginTitle => 'Stay signed in';

  @override
  String get rememberLoginDesc =>
      'Skip the password prompt when you haven\'t opened the app for a while.';

  @override
  String get rememberLoginOff => 'Off';

  @override
  String get rememberLoginDays30 => '30 days';

  @override
  String get rememberLoginDays90 => '90 days';

  @override
  String get rememberLoginForever => 'Forever';

  @override
  String get rememberLoginConfirmDesc =>
      'Enter your current password to change how long you stay signed in.';

  @override
  String get companyLoginTitle => 'Sign-in';

  @override
  String get companyRememberLoginSwitch =>
      'Let accounts choose to stay signed in longer';

  @override
  String get auditActRememberLoginSet => 'Changed stay-signed-in setting';

  @override
  String get auditActCompanyLoginPolicy => 'Changed sign-in policy';

  @override
  String get featureFileStorage => 'File storage (company file usage)';

  @override
  String get featurePdfExport =>
      'PDF download (payslips, contracts, timesheets)';

  @override
  String get featureRememberLogin =>
      'Stay signed in longer (accounts choose 30 / 90 days / forever)';

  @override
  String get punchDetailSavedLocation => 'Saved location';

  @override
  String get currentLocationLocating => 'Locating…';

  @override
  String get currentLocationUnavailable => 'Location unavailable';

  @override
  String get faceCardTitle => 'Face punch';

  @override
  String get faceStatusNotEnrolled => 'Not enrolled';

  @override
  String faceStatusEnrolled(String date) {
    return 'Enrolled · $date';
  }

  @override
  String get faceEnrollCard => 'Enrol face';

  @override
  String get faceEnrollAction => 'Enrol';

  @override
  String get faceReenroll => 'Enrol again';

  @override
  String get faceDelete => 'Delete template';

  @override
  String get faceDeleteTitle => 'Delete face template';

  @override
  String get faceDeleteConfirm =>
      'Delete your enrolled face template? You will need to enrol again if the company requires face punching.';

  @override
  String get faceDeleteSuccess => 'Face template deleted';

  @override
  String get faceEnrollSuccess => 'Face enrolled';

  @override
  String get faceEnrollTitle => 'Enrol face';

  @override
  String get facePunchTitle => 'Face recognition';

  @override
  String get faceLoading => 'Loading…';

  @override
  String get faceLookStraight => 'Look straight at the camera';

  @override
  String get faceDetected => 'Face detected';

  @override
  String get faceCameraError => 'Cannot open the camera';

  @override
  String get faceModelError => 'Cannot load the recognition model';

  @override
  String get faceConsent =>
      'I agree that BossKin stores my face template (biometric data) for punching in and out.';

  @override
  String get faceNotSupported =>
      'Face punch is only available in the web browser';

  @override
  String get faceRequiredTitle => 'Face enrolment required';

  @override
  String get faceRequiredEnrollFirst =>
      'The company requires you to enrol your face before punching. Enrol now?';

  @override
  String get faceResultLabel => 'Face';

  @override
  String get faceResultMatch => 'Match';

  @override
  String get faceResultMismatch => 'No match';

  @override
  String get faceResultNoTemplate => 'Not enrolled';

  @override
  String get faceSettingsTitle => 'Face';

  @override
  String get faceSettingEnabled => 'Face punch';

  @override
  String get faceSettingRequired => 'Require face when punching';

  @override
  String get faceSettingThreshold => 'Match threshold';

  @override
  String get faceSettingStrict => 'Strict';

  @override
  String get faceSettingLoose => 'Loose';

  @override
  String get faceSettingOnMismatch => 'When the face does not match';

  @override
  String get faceOnMismatchFlag => 'Allow and flag';

  @override
  String get faceOnMismatchBlock => 'Block punch';

  @override
  String get faceCapture => 'Capture';

  @override
  String get faceSettingPhoto => 'Store a photo when punching by face';

  @override
  String get faceSettingPhotoDays => 'Days to keep punch photos';

  @override
  String get punchPhotoError => 'Cannot load the punch photo';

  @override
  String get punchPhotoView => 'View punch photo';

  @override
  String get punchDetailIp => 'Network IP';

  @override
  String get punchDetailIpInside => 'in network';

  @override
  String get punchDetailIpOutside => 'off network';

  @override
  String get ipCheckEnabled => 'Check network IP on check-in';

  @override
  String get allowedIpsLabel => 'Allowed network IPs (one per line)';

  @override
  String get ipAddCurrent => 'Add current IP';

  @override
  String get featureAttIp => 'Network IP check';

  @override
  String get ipCheckEnforced => 'Block check-in when IP does not match';

  @override
  String get auditActGradeBandsSave => 'Edit pay time bands of salary grade';

  @override
  String get gradeBandSwitch => 'Pay by time band';

  @override
  String get gradeBandCode => 'Band code';

  @override
  String get gradeBandFrom => 'From';

  @override
  String get gradeBandTo => 'To';

  @override
  String get baseOtRate => 'Base OT rate';

  @override
  String get gradeBandOtRate => 'OT rate';

  @override
  String get gradeBandRate => 'Rate / hour';

  @override
  String get gradeBandAdd => 'Add band';

  @override
  String get excelModuleGradeBand => 'Pay time bands of salary grade';

  @override
  String get adminTabMcpKeys => 'MCP keys';

  @override
  String get mcpIntro =>
      'Keys that let Claude (or another MCP tool) act on behalf of an administrator. Each key can only work in the companies and with the permissions selected.';

  @override
  String get mcpAdd => 'Create key';

  @override
  String get mcpName => 'Key name';

  @override
  String get mcpCompanies => 'Allowed companies';

  @override
  String get mcpPermissions => 'Allowed permissions';

  @override
  String get mcpExpiry => 'Validity';

  @override
  String get mcpNoExpiry => 'No expiry';

  @override
  String mcpExpiryDays(int n) {
    return '$n days';
  }

  @override
  String mcpExpiresOn(String date) {
    return 'Expires $date';
  }

  @override
  String mcpLastUsed(String date) {
    return 'Last used $date';
  }

  @override
  String get mcpNeverUsed => 'Never used';

  @override
  String mcpCompaniesCount(int n) {
    return '$n companies';
  }

  @override
  String mcpPermissionsCount(int n) {
    return '$n permissions';
  }

  @override
  String get mcpSelectAll => 'Select all';

  @override
  String get mcpClearAll => 'Clear';

  @override
  String get mcpViewOnly => 'View permissions only';

  @override
  String get mcpCreate => 'Create key';

  @override
  String get mcpKeyTitle => 'New MCP key';

  @override
  String get mcpKeyDesc =>
      'Copy this key now. It is shown only once and cannot be viewed again.';

  @override
  String get mcpCopyKey => 'Copy key';

  @override
  String get mcpServerUrl => 'MCP server address';

  @override
  String mcpDeleteConfirm(String name) {
    return 'Delete key $name? Tools using this key lose access immediately.';
  }

  @override
  String get mcpEmpty => 'No MCP keys yet';

  @override
  String get navGroupData => 'Data';

  @override
  String get ctTitle => 'Data tables';

  @override
  String get ctAdd => 'Add table';

  @override
  String get ctEmpty => 'No tables yet';

  @override
  String ctColumnsCount(int n) {
    return '$n columns';
  }

  @override
  String get ctShowInMenu => 'Show in menu';

  @override
  String ctDeleteConfirm(String name) {
    return 'Delete table \"$name\"? Its rows will no longer be accessible.';
  }

  @override
  String get ctDialogAdd => 'Add table';

  @override
  String get ctDialogEdit => 'Edit table';

  @override
  String get ctName => 'Table name';

  @override
  String get ctCode => 'Table code';

  @override
  String ctColumnsTitle(int n) {
    return 'Columns · $n';
  }

  @override
  String get ctAddColumn => 'Add column';

  @override
  String get ctColName => 'Column name';

  @override
  String get ctColType => 'Type';

  @override
  String get ctRequired => 'Required';

  @override
  String get ctOptions => 'Options (one per line)';

  @override
  String get ctDecimals => 'Decimals';

  @override
  String get ctMoveUp => 'Move up';

  @override
  String get ctMoveDown => 'Move down';

  @override
  String get ctTypeText => 'Text';

  @override
  String get ctTypeTextarea => 'Long text';

  @override
  String get ctTypeNumber => 'Number';

  @override
  String get ctTypeMoney => 'Money';

  @override
  String get ctTypeDate => 'Date';

  @override
  String get ctTypeTime => 'Time';

  @override
  String get ctTypeBool => 'Yes / no';

  @override
  String get ctTypeSelect => 'Choice';

  @override
  String get ctTypeEmployee => 'Employee';

  @override
  String get ctTypeDepartment => 'Department';

  @override
  String get ctSelfEntry => 'Employees enter their own rows';

  @override
  String get ctSelfNone => 'No';

  @override
  String get ctSelfView => 'View own rows only';

  @override
  String get ctSelfEnter => 'View and enter own rows';

  @override
  String get ctViewRoles =>
      'Roles allowed in (empty = any role with permission)';

  @override
  String get ctEditRoles =>
      'Roles allowed to edit rows (empty = any role with permission)';

  @override
  String get ctAddLabel => 'Add button label';

  @override
  String get ctFilter => 'Filters';

  @override
  String get ctColumns => 'Columns';

  @override
  String get ctMoreActions => 'More actions';

  @override
  String get ctYes => 'Yes';

  @override
  String get ctNo => 'No';

  @override
  String get ctChoiceSearchHint => 'Type to search';

  @override
  String get companyCustomTableLimit => 'Maximum data tables';

  @override
  String get companyCustomTableLimitInvalid => 'Enter a number from 0 to 200';

  @override
  String get ctColDescription => 'Description';

  @override
  String get ctColGroup => 'Header group';

  @override
  String get ctAddRow => 'Add row';

  @override
  String ctEditRowTitle(String name) {
    return 'Edit row · $name';
  }

  @override
  String get ctNoRows => 'No rows yet';

  @override
  String get ctDateFrom => 'From date';

  @override
  String get ctDateTo => 'To date';

  @override
  String get ctEmployeeField => 'Employee';

  @override
  String get ctAllEmployees => 'All employees';

  @override
  String get ctSearchHint => 'Type to search';

  @override
  String get ctEmployeeSearchHint => 'Type employee name or code';

  @override
  String get ctNoMatch => 'No results';

  @override
  String ctLoadMore(int shown, int total) {
    return 'Load more · showing $shown / $total';
  }

  @override
  String get ctDeleteRowConfirm => 'Delete this row?';

  @override
  String ctRowsShown(int from, int to, int total) {
    return '$from–$to / $total';
  }

  @override
  String get featureCustomTable =>
      'Custom data tables (companies build their own tables, columns, enter and view data)';

  @override
  String get permModuleCustomTable => 'Data tables';

  @override
  String get permUiCustomTableView => 'View data tables';

  @override
  String get permDescCustomTableView =>
      'View custom table data (by department scope)';

  @override
  String get permUiCustomTableEdit => 'Edit data tables';

  @override
  String get permDescCustomTableEdit =>
      'Add, edit and delete rows of custom tables';

  @override
  String get permUiCustomTableSelf => 'Enter my own data';

  @override
  String get permDescCustomTableSelf =>
      'Enter / view your own rows in tables that allow it';

  @override
  String get permUiCustomTableManage => 'Manage data tables';

  @override
  String get permDescCustomTableManage =>
      'Create and edit custom tables (columns, menu, per-table access)';

  @override
  String get ctClear => 'Clear';

  @override
  String get markPresent => 'Mark present';

  @override
  String get manualPresentEnabled =>
      'Allow marking present (no shift, no check-in / out)';

  @override
  String get gpsMaxAccuracyMeters => 'Max GPS error when punching (meters)';
}
