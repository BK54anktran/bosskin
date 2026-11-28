// ignore: unused_import
import 'package:intl/intl.dart' as intl;
import 'app_localizations.dart';

// ignore_for_file: type=lint

/// The translations for Vietnamese (`vi`).
class AppLocalizationsVi extends AppLocalizations {
  AppLocalizationsVi([String locale = 'vi']) : super(locale);

  @override
  String get appName => 'BossKin';

  @override
  String get dashboard => 'Tổng quan';

  @override
  String get roles => 'Phân quyền';

  @override
  String get logout => 'Đăng xuất';

  @override
  String get save => 'Lưu';

  @override
  String get cancel => 'Hủy';

  @override
  String get confirm => 'Xác nhận';

  @override
  String get loading => 'Đang tải...';

  @override
  String get department => 'Phòng ban';

  @override
  String get position => 'Chức vụ';

  @override
  String get fullName => 'Họ và tên';

  @override
  String get currentPassword => 'Mật khẩu hiện tại';

  @override
  String get newPassword => 'Mật khẩu mới';

  @override
  String get confirmPassword => 'Xác nhận mật khẩu mới';

  @override
  String get changePassword => 'Đổi mật khẩu';

  @override
  String get user => 'Người dùng';

  @override
  String get companyName => 'Tên công ty *';

  @override
  String get companyCode => 'Mã công ty * (VD: ACME)';

  @override
  String get passwordLabel => 'Mật khẩu *';

  @override
  String get invalidEmail => 'Email không hợp lệ';

  @override
  String get signIn => 'Đăng nhập';

  @override
  String get welcomeBack => 'Chào mừng trở lại! Vui lòng đăng nhập.';

  @override
  String get serverSettings => 'Cài đặt server';

  @override
  String get serverAddress => 'Địa chỉ server';

  @override
  String get enterServerAddress => 'Nhập IP hoặc domain của server:';

  @override
  String get serverHint => 'http://192.168.x.x:8080';

  @override
  String get loginFailed => 'Email hoặc mật khẩu không đúng';

  @override
  String get loginCompanyInactive =>
      'Công ty đã bị vô hiệu hóa. Vui lòng liên hệ quản trị viên.';

  @override
  String get loginTooManyAttempts =>
      'Tài khoản tạm khoá do nhập sai nhiều lần. Vui lòng thử lại sau 15 phút hoặc nhờ quản trị đặt lại mật khẩu.';

  @override
  String get passwordMinLength => 'Mật khẩu ít nhất 6 ký tự';

  @override
  String get employeeCount => 'Số nhân viên';

  @override
  String get email => 'Email';

  @override
  String get action => 'Hành động';

  @override
  String get date => 'Ngày';

  @override
  String get response => 'Phản hồi';

  @override
  String get year => 'Năm';

  @override
  String get month => 'Tháng';

  @override
  String get delete => 'Xóa';

  @override
  String get rowsPerPage => 'Số hàng / trang';

  @override
  String get previousPage => 'Trang trước';

  @override
  String get nextPage => 'Trang sau';

  @override
  String get all => 'Tất cả';

  @override
  String get day => 'Ngày';

  @override
  String get search => 'Tìm kiếm';

  @override
  String get approved => 'Đã duyệt';

  @override
  String get rejected => 'Đã từ chối';

  @override
  String get cancelled => 'Đã hủy';

  @override
  String get latitude => 'Vĩ độ';

  @override
  String get longitude => 'Kinh độ';

  @override
  String get add => 'Thêm';

  @override
  String get pending => 'Chờ duyệt';

  @override
  String get fillAllPasswordFields => 'Vui lòng nhập đầy đủ mật khẩu';

  @override
  String get newPasswordMinLength =>
      'Mật khẩu mới phải có ít nhất 8 ký tự, gồm cả chữ và số';

  @override
  String get passwordMismatch => 'Mật khẩu xác nhận không khớp';

  @override
  String get company => 'Công ty';

  @override
  String get rememberMe => 'Ghi nhớ đăng nhập';

  @override
  String get uiJustNow => 'Vừa xong';

  @override
  String uiMinutesAgo(String minutes) {
    return '$minutes phút trước';
  }

  @override
  String uiHoursAgo(String hours) {
    return '$hours giờ trước';
  }

  @override
  String uiDaysAgo(String days) {
    return '$days ngày trước';
  }

  @override
  String get forceChangePasswordTitle => 'Đổi mật khẩu lần đầu';

  @override
  String get forceChangePasswordDesc =>
      'Mật khẩu của bạn do quản trị viên đặt. Vui lòng đặt mật khẩu mới để tiếp tục sử dụng.';

  @override
  String get passwordPolicyHint => 'Ít nhất 8 ký tự, gồm cả chữ và số';

  @override
  String get passwordSameAsCurrent =>
      'Mật khẩu mới phải khác mật khẩu hiện tại';

  @override
  String get twoFactorTitle => 'Xác thực 2 lớp';

  @override
  String get twoFactorSetupDesc =>
      'Quét mã QR bằng ứng dụng xác thực (Google Authenticator, Microsoft Authenticator…), rồi nhập mã 6 số đang hiện.';

  @override
  String get twoFactorVerifyDesc => 'Nhập mã 6 số trong ứng dụng xác thực.';

  @override
  String get twoFactorManualKey =>
      'Không quét được? Nhập khoá này vào ứng dụng:';

  @override
  String get twoFactorCodeLabel => 'Mã xác thực';

  @override
  String get twoFactorRecoveryHint => 'Mất điện thoại? Nhập một mã dự phòng';

  @override
  String get twoFactorEnableButton => 'Bật xác thực 2 lớp';

  @override
  String get twoFactorVerifyButton => 'Xác nhận';

  @override
  String get twoFactorRecoveryTitle => 'Lưu mã dự phòng';

  @override
  String get twoFactorRecoveryDesc =>
      'Mỗi mã dùng được một lần khi mất điện thoại. Mã chỉ hiện lúc này — hãy chép lại và cất ở nơi an toàn.';

  @override
  String get twoFactorCopyCodes => 'Chép mã';

  @override
  String get twoFactorSavedContinue => 'Đã lưu, tiếp tục';

  @override
  String get dowMon => 'T2';

  @override
  String get dowTue => 'T3';

  @override
  String get dowWed => 'T4';

  @override
  String get dowThu => 'T5';

  @override
  String get dowFri => 'T6';

  @override
  String get dowSat => 'T7';

  @override
  String get dowSun => 'CN';

  @override
  String approvalAwaitingManager(String name) {
    return 'Chờ quản lý: $name';
  }

  @override
  String approvalManagerApproved(String name) {
    return 'Quản lý đã duyệt: $name';
  }

  @override
  String get defaultRoleEmployeeDesc =>
      'Vai trò mặc định của nhân viên mới — tự chấm công, xin nghỉ phép';

  @override
  String get defaultRoleAdminDesc => 'Quản trị viên công ty — toàn quyền';

  @override
  String get defaultDocCCCD => 'Căn cước công dân (2 mặt)';

  @override
  String get defaultDocSYLL => 'Sơ yếu lý lịch';

  @override
  String get defaultDocBangCap => 'Bằng cấp';

  @override
  String get defaultDocChungChi => 'Chứng chỉ';

  @override
  String get defaultDocHdDaKy => 'Hợp đồng / phụ lục đã ký';

  @override
  String get defaultDocKhamSk => 'Giấy khám sức khoẻ';

  @override
  String get defaultRoleEmployeeName => 'Nhân viên';

  @override
  String get wfNoMatch => 'Không có kết quả';

  @override
  String get wfClearSelection => 'Bỏ chọn';

  @override
  String get appModuleHrm => 'Nhân sự';

  @override
  String get appModuleSales => 'Bán hàng';

  @override
  String get appModuleWarehouse => 'Kho';

  @override
  String get appModuleAccounting => 'Kế toán';

  @override
  String get moduleNotActivated =>
      'Công ty chưa kích hoạt module này. Liên hệ quản trị BossKin để bật.';

  @override
  String get demoDataTitle => 'Dữ liệu mẫu';

  @override
  String get demoDataNone => 'Chưa có dữ liệu mẫu';

  @override
  String get demoDataPresent => 'Đang có dữ liệu mẫu';

  @override
  String get demoDataRunning => 'Đang tạo dữ liệu mẫu…';

  @override
  String get demoDataFailed => 'Không tạo được dữ liệu mẫu';

  @override
  String get demoDataAdd => 'Thêm dữ liệu mẫu';

  @override
  String get demoDataClear => 'Xóa dữ liệu mẫu';

  @override
  String get demoDataClearTitle => 'Xóa dữ liệu mẫu?';

  @override
  String demoDataClearBody(int count) {
    return 'Sẽ xóa $count dòng dữ liệu mẫu. Dữ liệu bạn tự nhập được giữ nguyên.';
  }

  @override
  String demoDataClearKept(int count) {
    return '$count mục được giữ lại vì đang được sử dụng.';
  }

  @override
  String get demoDataClearConfirm => 'Xóa';

  @override
  String get demoDataCleared => 'Đã xóa dữ liệu mẫu';

  @override
  String get menu => 'Menu';

  @override
  String get notifications => 'Thông báo';

  @override
  String get employees => 'Nhân viên';

  @override
  String get departments => 'Phòng ban';

  @override
  String get shifts => 'Ca làm';

  @override
  String get attendanceRequests => 'Yêu cầu chấm công';

  @override
  String get leaves => 'Nghỉ phép';

  @override
  String get payroll => 'Bảng lương';

  @override
  String get profile => 'Thông tin cá nhân';

  @override
  String get editRequests => 'Yêu cầu chỉnh sửa';

  @override
  String get personalInfo => 'Thông tin cá nhân';

  @override
  String get language => 'Ngôn ngữ';

  @override
  String get vietnamese => 'Tiếng Việt';

  @override
  String get english => 'English';

  @override
  String get selectLanguage => 'Chọn ngôn ngữ';

  @override
  String get retry => 'Thử lại';

  @override
  String get send => 'Gửi';

  @override
  String get sendRequest => 'Gửi yêu cầu chỉnh sửa';

  @override
  String get saveChanges => 'Lưu thay đổi';

  @override
  String get editInfoTitle => 'Yêu cầu chỉnh sửa thông tin cá nhân';

  @override
  String get editInfoAdminTitle => 'Chỉnh sửa thông tin cá nhân';

  @override
  String get editInfoSubtitle => 'Thay đổi sẽ được gửi cho admin duyệt';

  @override
  String get workInfo => 'Thông tin công việc';

  @override
  String get employeeCode => 'Mã nhân viên';

  @override
  String get address => 'Địa chỉ';

  @override
  String get workEmail => 'Email công việc';

  @override
  String get joinDate => 'Ngày vào làm';

  @override
  String get gender => 'Giới tính';

  @override
  String get genderMale => 'Nam';

  @override
  String get genderFemale => 'Nữ';

  @override
  String get genderOther => 'Khác';

  @override
  String get dateOfBirth => 'Ngày sinh';

  @override
  String get phone => 'Số điện thoại';

  @override
  String get personalEmail => 'Email cá nhân';

  @override
  String get avatarUrl => 'URL ảnh đại diện';

  @override
  String get updateAvatarTitle => 'Cập nhật ảnh đại diện';

  @override
  String get avatarUrlLabel => 'URL ảnh đại diện';

  @override
  String get avatarUrlHint => 'https://...';

  @override
  String get passwordNote =>
      'Mật khẩu mới sẽ có hiệu lực cho lần đăng nhập tiếp theo';

  @override
  String get noChanges => 'Không có thông tin nào thay đổi';

  @override
  String get chooseDate => 'Chọn ngày';

  @override
  String get dateCancel => 'Hủy';

  @override
  String get dateOk => 'OK';

  @override
  String get chooseLanguage => 'Chọn ngôn ngữ';

  @override
  String get vietnameseShort => 'Tiếng Việt';

  @override
  String get englishShort => 'English';

  @override
  String get admin => 'Quản trị viên';

  @override
  String get employee => 'Nhân viên';

  @override
  String get profileLoadError => 'Không thể tải thông tin';

  @override
  String get avatarUpdatedSuccess => 'Cập nhật ảnh đại diện thành công';

  @override
  String get saveSuccess => 'Lưu thành công';

  @override
  String get requestSentSuccess =>
      'Đã gửi yêu cầu mới, đơn chờ cũ (nếu có) đã được hủy tự động';

  @override
  String get companyManagementTitle => 'Quản lý công ty';

  @override
  String get companyManagementSubtitle =>
      'Quản lý tất cả công ty trên nền tảng BossKin';

  @override
  String get createCompany => 'Tạo công ty';

  @override
  String get createCompanyNew => 'Tạo công ty mới';

  @override
  String get companyInfoSection => 'Thông tin công ty';

  @override
  String get adminAccountSection => 'Tài khoản Admin công ty';

  @override
  String get accountUsedToLoginSystem =>
      'Tài khoản dùng để đăng nhập vào hệ thống';

  @override
  String get companyCodeHint => 'Viết hoa, không dấu';

  @override
  String get phoneNumber => 'Số điện thoại';

  @override
  String get domain => 'Domain';

  @override
  String get contactEmail => 'Email liên hệ';

  @override
  String get adminEmailLabel => 'Email admin *';

  @override
  String get atLeast6Chars => 'Ít nhất 6 ký tự';

  @override
  String get genericError => 'Đã có lỗi xảy ra';

  @override
  String get companyLoadError => 'Không thể tải danh sách công ty';

  @override
  String get companyLoginError => 'Không thể đăng nhập vào công ty';

  @override
  String get requiredField => 'Bắt buộc';

  @override
  String get noCompaniesYet => 'Chưa có công ty nào';

  @override
  String get impersonatingCompanyNotice =>
      'Bạn đang đăng nhập với vai trò quản trị viên hệ thống.\nMàn hình này chỉ dành cho nhân viên của công ty.';

  @override
  String get todayAttendance => 'Chấm công hôm nay';

  @override
  String get viewAll => 'Xem tất cả';

  @override
  String get recentPayroll => 'Bảng lương gần đây';

  @override
  String get viewDetails => 'Xem chi tiết';

  @override
  String get totalSalary => 'Tổng chi lương';

  @override
  String get paidStatus => 'Đã thanh toán';

  @override
  String get present => 'Có mặt';

  @override
  String get leave => 'Nghỉ phép';

  @override
  String get absent => 'Vắng mặt';

  @override
  String get late => 'Đi muộn';

  @override
  String get onTime => 'Đúng giờ';

  @override
  String get workStatus => 'Trạng thái';

  @override
  String get earlyIn => 'Vào sớm';

  @override
  String get lateIn => 'Vào muộn';

  @override
  String get earlyOut => 'Về sớm';

  @override
  String get lateOut => 'Về muộn';

  @override
  String get overtime => 'Tăng ca';

  @override
  String get statistics => 'Thống kê';

  @override
  String get adminLoginTitle => 'Đăng nhập quản trị';

  @override
  String get systemAdministrator => 'SYSTEM ADMINISTRATOR';

  @override
  String get adminLoginSubtitle =>
      'Chỉ dành cho quản trị viên hệ thống BossKin.';

  @override
  String get backToCompanyLogin => '← Quay lại đăng nhập công ty';

  @override
  String get loadRequestsError => 'Không thể tải danh sách';

  @override
  String approveRequestFor(Object name) {
    return 'Đã duyệt yêu cầu của $name';
  }

  @override
  String rejectRequestFor(Object name) {
    return 'Đã từ chối yêu cầu của $name';
  }

  @override
  String rejectRequestTitle(Object name) {
    return 'Từ chối yêu cầu của $name';
  }

  @override
  String get rejectionReasonLabel => 'Lý do từ chối';

  @override
  String get enterReason => 'Nhập lý do...';

  @override
  String get noPendingRequests => 'Không có yêu cầu nào đang chờ';

  @override
  String get noProcessedRequests => 'Chưa có yêu cầu nào được xử lý';

  @override
  String get chooseTime => 'Chọn giờ';

  @override
  String get shiftAssignmentsTab => 'Phân công ca';

  @override
  String get shiftListTab => 'Danh sách ca';

  @override
  String get createShiftTitle => 'Tạo ca làm mới';

  @override
  String get editShiftTitle => 'Sửa ca làm';

  @override
  String get createShift => 'Tạo ca mới';

  @override
  String get deleteShiftAssignmentWarning =>
      'Ca này có thể đã có dữ liệu chấm công và yêu cầu sửa giờ liên quan. Xóa ca sẽ xóa toàn bộ dữ liệu đó. Bạn có chắc muốn xóa?';

  @override
  String get deleteShiftTitle => 'Xóa ca làm';

  @override
  String deleteShiftPrompt(Object name) {
    return 'Xóa ca \"$name\"?';
  }

  @override
  String get shiftNameLabel => 'Tên ca *';

  @override
  String get shiftNameRequired => 'Nhập tên ca';

  @override
  String get enterShiftName => 'Nhập tên ca';

  @override
  String get shiftCodeLabel => 'Mã ca *';

  @override
  String get shiftCodeRequired => 'Nhập mã ca';

  @override
  String get enterShiftCode => 'Nhập mã ca';

  @override
  String get shiftTypeLabel => 'Loại ca';

  @override
  String get shiftStartLabel => 'Giờ bắt đầu';

  @override
  String get shiftEndLabel => 'Giờ kết thúc';

  @override
  String get shiftBreakStartLabel => 'Nghỉ giải lao từ';

  @override
  String get shiftBreakEndLabel => 'Nghỉ giải lao đến';

  @override
  String get displayColor => 'Màu hiển thị';

  @override
  String get applyToDepartments => 'Áp dụng cho phòng ban';

  @override
  String get noDepartments => 'Không có phòng ban';

  @override
  String get workingHours => 'Giờ làm';

  @override
  String get shiftEditTooltip => 'Sửa';

  @override
  String get shiftDeleteTooltip => 'Xóa';

  @override
  String get noShiftsYet => 'Chưa có ca làm nào. Tạo ca mới để bắt đầu.';

  @override
  String get shift => 'Ca làm';

  @override
  String get breakTime => 'Thời gian giải lao';

  @override
  String get totalTime => 'Tổng thời gian';

  @override
  String get dayHours => 'Thời gian ngày';

  @override
  String get dayOT => 'Tăng ca ngày';

  @override
  String get nightHours => 'Thời gian đêm';

  @override
  String get nightOT => 'Tăng ca đêm';

  @override
  String get createdAt => 'Tạo lúc';

  @override
  String get note => 'Ghi chú';

  @override
  String get chooseMonth => 'Chọn tháng';

  @override
  String get refresh => 'Làm mới';

  @override
  String get edit => 'Chỉnh sửa';

  @override
  String get departmentShort => 'Phòng ban';

  @override
  String get employeeShort => 'Nhân viên';

  @override
  String get selectEmployeeToViewTimesheet =>
      'Chọn nhân viên để xem bảng chấm công';

  @override
  String get checkIn => 'Check-in';

  @override
  String get checkOut => 'Check-out';

  @override
  String get request => 'Yêu cầu';

  @override
  String get extraHours => 'Giờ làm thêm (không OT)';

  @override
  String get extraHoursDayNight => 'Ngày / đêm';

  @override
  String get extraHoursDuration => 'Thời lượng giờ làm thêm';

  @override
  String get processingBy => 'Xử lý bởi';

  @override
  String get approvedBy => 'Duyệt bởi';

  @override
  String get rejectedBy => 'Từ chối bởi';

  @override
  String get cancelledBy => 'Hủy bởi';

  @override
  String get insideShift => 'Trong ca';

  @override
  String get outsideShift => 'Ngoài ca';

  @override
  String get night => 'Đêm';

  @override
  String get unknown => 'Không rõ';

  @override
  String get noAttendanceDataForThisDay =>
      'Không có dữ liệu chấm công trong ngày này';

  @override
  String get checkInRequest => 'Yêu cầu check-in';

  @override
  String get checkOutRequest => 'Yêu cầu check-out';

  @override
  String get requestedTime => 'Giờ yêu cầu';

  @override
  String get status => 'Trạng thái';

  @override
  String get addEmployee => 'Thêm nhân viên';

  @override
  String get initialPassword => 'Mật khẩu khởi tạo *';

  @override
  String get confirmPasswordLabel => 'Xác nhận mật khẩu *';

  @override
  String get employeeSearchHint => 'Tìm theo tên, email, mã NV...';

  @override
  String get noEmployeesFound => 'Không tìm thấy nhân viên';

  @override
  String get employeeDeleteTitle => 'Nghỉ việc nhân viên';

  @override
  String employeeDeletePrompt(Object name) {
    return 'Đánh dấu \"$name\" là không còn làm việc?';
  }

  @override
  String get employeeResignLastDay => 'Ngày làm việc cuối';

  @override
  String get employeeReinstateTitle => 'Đi làm lại';

  @override
  String employeeReinstatePrompt(Object name) {
    return 'Cho \"$name\" đi làm lại? Trạng thái đổi thành Đang làm và tài khoản đăng nhập được mở lại.';
  }

  @override
  String get auditActEmployeeResign => 'Cho nhân viên nghỉ việc';

  @override
  String get auditActEmployeeReinstate => 'Cho nhân viên đi làm lại';

  @override
  String get employeeStatusActive => 'Đang làm';

  @override
  String get employeeStatusInactive => 'Nghỉ việc';

  @override
  String get employeeStatusOnLeave => 'Nghỉ phép';

  @override
  String get chooseTimeRange => 'Chọn khoảng thời gian';

  @override
  String get viewRange => 'Xem theo';

  @override
  String get viewRangePayroll => 'Kỳ lương';

  @override
  String get viewRangeWeek => 'Tuần';

  @override
  String get viewRangeCustom => 'Khoảng thời gian';

  @override
  String get fromDate => 'Từ ngày';

  @override
  String get toDate => 'Đến ngày';

  @override
  String get parentDepartment => 'Phòng ban cha';

  @override
  String get noParentDepartment => '— Không có (cấp cao nhất) —';

  @override
  String get dayOvertime => 'Tăng ca ngày';

  @override
  String get nightOvertime => 'Tăng ca đêm';

  @override
  String get otTime => 'Giờ OT';

  @override
  String get noApprovedRequests => 'Không có yêu cầu đã duyệt';

  @override
  String get createAttendanceRequestTitle => 'Tạo yêu cầu chấm công / OT';

  @override
  String get chooseShiftApply => 'Chọn ca áp dụng';

  @override
  String get requestType => 'Loại yêu cầu';

  @override
  String get leaveAllDay => 'Cả ngày';

  @override
  String get searchHint => 'Tên, phòng ban, ghi chú...';

  @override
  String get filterType => 'Loại';

  @override
  String get clearFilters => 'Xóa lọc';

  @override
  String get approve => 'Duyệt';

  @override
  String get unapprove => 'Bỏ duyệt';

  @override
  String get selectAll => 'Chọn tất cả';

  @override
  String get deselectAll => 'Bỏ chọn tất cả';

  @override
  String selectedCount(int count) {
    return '$count đã chọn';
  }

  @override
  String get bulkApprove => 'Duyệt hàng loạt';

  @override
  String get bulkUnapprove => 'Bỏ duyệt hàng loạt';

  @override
  String get bulkEdit => 'Chỉnh sửa hàng loạt';

  @override
  String bulkActionDone(int success, int total) {
    return 'Hoàn thành $success/$total';
  }

  @override
  String get dayShifts => 'Ca làm trong ngày';

  @override
  String get otDayNight => 'OT ngày / đêm';

  @override
  String get overtimeFromTime => 'Từ giờ';

  @override
  String get overtimeToTime => 'Đến giờ';

  @override
  String get otScope => 'Phạm vi OT';

  @override
  String get overtimeDuration => 'Thời lượng OT';

  @override
  String get timeFormatHint => 'HH:mm';

  @override
  String get pleaseChooseShift => 'Vui lòng chọn ca';

  @override
  String get pleaseEnterCheckInTime => 'Vui lòng nhập giờ check-in';

  @override
  String get pleaseEnterCheckOutTime => 'Vui lòng nhập giờ check-out';

  @override
  String get pleaseEnterOvertimeDuration => 'Vui lòng nhập thời lượng OT';

  @override
  String get validHhmmFormat => 'Dạng hợp lệ: HH:mm';

  @override
  String get requestSent => 'Đã gửi yêu cầu';

  @override
  String get rejectRequest => 'Từ chối yêu cầu';

  @override
  String get reason => 'Lý do';

  @override
  String get enterRejectionReason => 'Nhập lý do từ chối';

  @override
  String get reject => 'Từ chối';

  @override
  String get durationMustBeHHmm => 'Thời lượng phải ở dạng HH:mm';

  @override
  String get invalidDuration => 'Thời lượng không hợp lệ';

  @override
  String get chooseShift => 'Chọn ca';

  @override
  String get noShiftsToday => 'Ngày này chưa được xếp ca';

  @override
  String get attendanceAccountNotLinked =>
      'Tài khoản chưa được liên kết với nhân viên nào';

  @override
  String get attendanceCheckInOutDisabled => 'Chức năng check-in/out đang tắt';

  @override
  String get attendanceNoShiftsOnDate => 'Ngày này chưa được xếp ca';

  @override
  String get loggedInEmployee => 'Nhân viên đang đăng nhập';

  @override
  String get todayShift => 'Ca hôm nay';

  @override
  String get checkInSuccess => 'Check-in thành công';

  @override
  String get checkOutSuccess => 'Check-out thành công';

  @override
  String get locationUnavailable => 'Không lấy được vị trí';

  @override
  String get outsideAllowedZone =>
      'Bạn đang nằm ngoài khu vực được phép check-in';

  @override
  String get locationCheckEnabled => 'Bật kiểm tra vị trí check-in';

  @override
  String get useCurrentLocation => 'Lấy vị trí hiện tại';

  @override
  String get radius => 'Bán kính';

  @override
  String get clearLocation => 'Xóa vị trí';

  @override
  String get noLocations => 'Chưa có vị trí làm việc';

  @override
  String get addLocation => 'Thêm vị trí';

  @override
  String get editLocation => 'Sửa vị trí';

  @override
  String get locationName => 'Tên vị trí';

  @override
  String get locationRequired => 'Vui lòng chọn vị trí trên bản đồ';

  @override
  String get deleteLocationConfirm => 'Xóa vị trí';

  @override
  String get checkInRadius => 'Vị trí check-in';

  @override
  String get checkInTime => 'Giờ vào';

  @override
  String get checkOutTime => 'Giờ ra';

  @override
  String get workedHours => 'Giờ công';

  @override
  String get historyTitle => 'Lịch sử chấm công';

  @override
  String get noHistoryThisMonth => 'Không có lịch sử chấm công trong tháng này';

  @override
  String get createRequest => 'Tạo yêu cầu';

  @override
  String get pendingTab => 'Chờ duyệt';

  @override
  String get apply => 'Áp dụng';

  @override
  String get byDay => 'Theo ngày';

  @override
  String get byMonth => 'Theo tháng';

  @override
  String get processedTab => 'Đã xử lý';

  @override
  String get checkInRequestTime => 'Giờ check-in yêu cầu';

  @override
  String get checkOutRequestTime => 'Giờ check-out yêu cầu';

  @override
  String get updatePasswordSuccess => 'Đã đổi mật khẩu. Vui lòng đăng nhập lại';

  @override
  String get errorPrefix => 'Lỗi';

  @override
  String get deleteDepartmentTitle => 'Xóa phòng ban';

  @override
  String deleteDepartmentPrompt(String name) {
    return 'Xóa \"$name\"? Phòng ban không được có phòng con hoặc nhân viên.';
  }

  @override
  String get addDepartment => 'Thêm phòng ban';

  @override
  String get noDepartmentsYet => 'Chưa có phòng ban nào';

  @override
  String get createFirstDepartment => 'Tạo phòng ban đầu tiên';

  @override
  String get managePositions => 'Quản lý chức vụ';

  @override
  String get addSubDepartment => 'Thêm phòng con';

  @override
  String get editDepartment => 'Chỉnh sửa phòng ban';

  @override
  String get departmentNameLabel => 'Tên phòng ban *';

  @override
  String get departmentCodeLabel => 'Mã phòng ban *';

  @override
  String get departmentCodeHintAlt => 'VD: IT, HR';

  @override
  String get descriptionLabel => 'Mô tả';

  @override
  String get create => 'Tạo';

  @override
  String get deletePositionTitle => 'Xóa chức vụ';

  @override
  String deletePositionPrompt(String name) {
    return 'Xóa chức vụ \"$name\"?';
  }

  @override
  String positionsOfDepartment(String name) {
    return 'Chức vụ — $name';
  }

  @override
  String get addPosition => 'Thêm chức vụ';

  @override
  String get noPositionsYet => 'Chưa có chức vụ nào';

  @override
  String get editPosition => 'Chỉnh sửa chức vụ';

  @override
  String get positionNameLabel => 'Tên chức vụ *';

  @override
  String get positionCodeLabel => 'Mã chức vụ *';

  @override
  String get positionCodeHintText => 'VD: CEO, SE_SR';

  @override
  String employeeCountLabel(int count) {
    return '$count nhân viên';
  }

  @override
  String get departmentUnassignedDefault => 'Chưa phân phòng ban (mặc định)';

  @override
  String get pleaseChooseDepartment => 'Vui lòng chọn phòng ban';

  @override
  String get pleaseChoosePosition => 'Vui lòng chọn chức vụ';

  @override
  String get deleteRoleTitle => 'Xóa vai trò';

  @override
  String deleteRolePrompt(String name) {
    return 'Bạn có chắc muốn xóa vai trò \"$name\"?';
  }

  @override
  String get addRole => 'Thêm vai trò';

  @override
  String get editRole => 'Chỉnh sửa vai trò';

  @override
  String get noRolesYet => 'Chưa có vai trò nào';

  @override
  String get roleNameLabel => 'Tên vai trò';

  @override
  String get roleNameRequired => 'Tên vai trò không được để trống';

  @override
  String get permissionsLabel => 'Quyền hạn';

  @override
  String get roleGroupsTab => 'Nhóm quyền';

  @override
  String get directPermissionsTab => 'Quyền riêng';

  @override
  String get noUsersYet => 'Chưa có người dùng nào';

  @override
  String get noResults => 'Không có kết quả phù hợp';

  @override
  String get scopeDepartmentLabel => 'Phạm vi phòng ban';

  @override
  String get scopeCompanyLabel => 'Toàn công ty';

  @override
  String get scopeCompanyDesc => 'Không giới hạn phòng ban';

  @override
  String get scopeSelfLabel => 'Chỉ mình tôi';

  @override
  String get scopeSelfDesc => 'Chỉ xem dữ liệu của tài khoản hiện tại';

  @override
  String get scopeMyDepartmentLabel => 'Chỉ phòng ban của tôi';

  @override
  String get scopeMyDepartmentDesc =>
      'Giới hạn trong đúng phòng ban mà tài khoản thuộc về';

  @override
  String get scopeMyDepartmentAndBelowLabel => 'Phòng ban của tôi và cấp dưới';

  @override
  String get scopeMyDepartmentAndBelowDesc =>
      'Bao gồm phòng ban của tôi và toàn bộ phòng ban con';

  @override
  String scopeSelfPlusDepartments(int count) {
    return 'Chỉ mình tôi + $count phòng ban';
  }

  @override
  String get scopeOneDepartment => '1 phòng ban';

  @override
  String scopeDepartments(int count) {
    return '$count phòng ban';
  }

  @override
  String get orSelectSpecificDepartment => 'Hoặc chọn phòng ban cụ thể:';

  @override
  String get permUiDashboardView => 'Hiển thị mục Tổng quan trên menu';

  @override
  String get permUiEmployeeView => 'Hiển thị mục Nhân viên trên menu';

  @override
  String get permUiEmployeeCreate => 'Nút Thêm nhân viên';

  @override
  String get permUiEmployeeUpdate => 'Nút Chỉnh sửa nhân viên';

  @override
  String get permUiEmployeeDelete => 'Nút Nghỉ việc nhân viên';

  @override
  String get permUiDepartmentView => 'Hiển thị mục Phòng ban trên menu';

  @override
  String get permUiDepartmentManage => 'Nút Thêm/sửa/xóa phòng ban';

  @override
  String get permUiPositionManage => 'Nút Thêm/sửa/xóa chức vụ';

  @override
  String get permUiAttendanceView => 'Hiển thị mục Chấm công trên menu';

  @override
  String get permUiAttendanceManage => 'Nút quản lý chấm công';

  @override
  String get permUiAttendanceSelf => 'Hiển thị mục Chấm công cá nhân';

  @override
  String get permUiAttendanceApprove => 'Duyệt yêu cầu chấm công';

  @override
  String get permUiShiftView => 'Hiển thị mục Ca làm trên menu';

  @override
  String get permUiShiftManage => 'Nút Thêm/sửa/xóa ca làm';

  @override
  String get permUiPayrollView => 'Hiển thị mục Bảng lương trên menu';

  @override
  String get permUiPayrollCreate => 'Nút tạo bảng lương';

  @override
  String get permUiPayrollApprove => 'Nút duyệt bảng lương';

  @override
  String get permUiPayrollPay => 'Nút chi trả bảng lương';

  @override
  String get permUiRoleView => 'Hiển thị mục Phân quyền trên menu';

  @override
  String get permUiRoleManage => 'Nút Thêm/sửa/xóa vai trò';

  @override
  String get permUiUserManage => 'Nút Thêm/sửa/xóa tài khoản';

  @override
  String get permUiCompanyManage => 'Nút Quản lý công ty';

  @override
  String get permUiLeaveCreateForOthers => 'Tạo đơn nghỉ phép hộ nhân viên';

  @override
  String get permUiLeaveView => 'Hiển thị mục Nghỉ phép trên menu';

  @override
  String get permUiLeaveRequestCreate => 'Tạo đơn nghỉ phép';

  @override
  String get permUiLeaveRequestApprove => 'Duyệt/từ chối đơn nghỉ phép';

  @override
  String get permUiLeaveGrantManual => 'Cấp phép thủ công';

  @override
  String get permUiLeaveTypeView => 'Xem danh sách loại nghỉ phép';

  @override
  String get permUiLeaveTypeManage => 'Quản lý loại nghỉ phép';

  @override
  String get permUiLeaveAccrualView => 'Xem rule cộng phép';

  @override
  String get permUiLeaveAccrualManage => 'Quản lý rule cộng phép';

  @override
  String get permUiCompanySettingView => 'Xem cài đặt chung công ty';

  @override
  String get permUiCompanySettingManage => 'Quản lý cài đặt chung công ty';

  @override
  String get permDescEmployeeView => 'Xem danh sách nhân viên';

  @override
  String get permDescEmployeeCreate => 'Thêm nhân viên mới';

  @override
  String get permDescEmployeeUpdate => 'Cập nhật thông tin nhân viên';

  @override
  String get permDescEmployeeDelete => 'Xóa/vô hiệu hóa nhân viên';

  @override
  String get permDescDepartmentView => 'Xem cơ cấu phòng ban';

  @override
  String get permDescDepartmentManage => 'Tạo/sửa/xóa phòng ban';

  @override
  String get permDescPositionManage => 'Tạo/sửa/xóa chức vụ';

  @override
  String get permDescAttendanceView => 'Xem dữ liệu chấm công';

  @override
  String get permDescAttendanceManage => 'Chỉnh sửa chấm công';

  @override
  String get permDescAttendanceSelf => 'Tự check-in/check-out';

  @override
  String get permDescAttendanceApprove => 'Duyệt yêu cầu chấm công';

  @override
  String get permDescShiftView => 'Xem ca làm';

  @override
  String get permDescShiftManage => 'Quản lý ca làm';

  @override
  String get permDescPayrollView => 'Xem bảng lương';

  @override
  String get permDescPayrollCreate => 'Tạo phiếu lương';

  @override
  String get permDescPayrollApprove => 'Phê duyệt bảng lương';

  @override
  String get permDescPayrollPay => 'Đánh dấu đã thanh toán lương';

  @override
  String get permDescRoleView => 'Xem danh sách vai trò';

  @override
  String get permDescRoleManage => 'Tạo/sửa/xóa vai trò';

  @override
  String get permDescUserManage => 'Quản lý tài khoản người dùng';

  @override
  String get permDescCompanyManage => 'Toàn quyền quản trị công ty';

  @override
  String get permDescLeaveCreateForOthers =>
      'Tạo đơn nghỉ phép thay mặt nhân viên khác trong phạm vi được cấp';

  @override
  String get permDescLeaveView => 'Xem đơn nghỉ và số phép';

  @override
  String get permDescLeaveRequestCreate => 'Tạo đơn nghỉ phép';

  @override
  String get permDescLeaveRequestApprove => 'Duyệt hoặc từ chối đơn nghỉ phép';

  @override
  String get permDescLeaveGrantManual => 'Cấp phép thủ công cho nhân viên';

  @override
  String get permDescLeaveTypeView => 'Xem danh sách loại nghỉ phép';

  @override
  String get permDescLeaveTypeManage => 'Tạo/sửa/xóa loại nghỉ phép';

  @override
  String get permDescLeaveAccrualView => 'Xem cấu hình rule cộng phép';

  @override
  String get permDescLeaveAccrualManage => 'Quản lý rule cộng phép tự động';

  @override
  String get permDescCompanySettingView => 'Xem cài đặt chung của công ty';

  @override
  String get permDescCompanySettingManage =>
      'Cập nhật cài đặt chung của công ty';

  @override
  String get permDescDashboardView => 'Hiển thị mục Tổng quan trên menu';

  @override
  String get assignedShifts => 'Ca đã phân công';

  @override
  String get maxShiftsPerDay => 'Đã đạt tối đa 2 ca/ngày';

  @override
  String get addSecondShift => 'Thêm ca thứ 2';

  @override
  String get customHoursLabel => 'Giờ tùy chỉnh';

  @override
  String get shiftTemplatesLabel => 'Ca mẫu';

  @override
  String get noShiftsAvailable => 'Chưa có ca nào';

  @override
  String get editShiftAssignment => 'Chỉnh sửa ca';

  @override
  String get startLabel => 'Bắt đầu';

  @override
  String get endLabel => 'Kết thúc';

  @override
  String adminNoteReason(String note) {
    return 'Lý do: $note';
  }

  @override
  String get noChangesContent => 'Không có thay đổi nào';

  @override
  String get sentAtLabel => 'Gửi lúc:';

  @override
  String get goBack => 'Quay lại';

  @override
  String get processedTabLabel => 'Đã xử lý';

  @override
  String get defaultLabel => 'Mặc định';

  @override
  String get loginToCompany => 'Đăng nhập vào công ty';

  @override
  String get activate => 'Kích hoạt';

  @override
  String get deactivate => 'Vô hiệu hoá';

  @override
  String get stopped => 'Dừng';

  @override
  String get basicInfo => 'Thông tin cơ bản';

  @override
  String get departmentAndPosition => 'Phòng ban & Chức vụ';

  @override
  String get additionalInfo => 'Thông tin bổ sung';

  @override
  String get bankInfo => 'Thông tin ngân hàng';

  @override
  String get identityCardLabel => 'CCCD / CMND';

  @override
  String get bankAccountLabel => 'Số tài khoản';

  @override
  String get bankNameLabel => 'Ngân hàng';

  @override
  String get monday => 'Thứ 2';

  @override
  String get tuesday => 'Thứ 3';

  @override
  String get wednesday => 'Thứ 4';

  @override
  String get thursday => 'Thứ 5';

  @override
  String get friday => 'Thứ 6';

  @override
  String get saturday => 'Thứ 7';

  @override
  String get sunday => 'Chủ nhật';

  @override
  String applyTimeRange(String from, String to) {
    return 'Áp dụng $from – $to';
  }

  @override
  String get invalidData => 'Dữ liệu không hợp lệ';

  @override
  String get sessionExpired =>
      'Phiên đăng nhập hết hạn, vui lòng đăng nhập lại';

  @override
  String get noPermissionForAction => 'Không có quyền thực hiện thao tác này';

  @override
  String get dataNotFound => 'Không tìm thấy dữ liệu';

  @override
  String get dataConflict => 'Xung đột dữ liệu, vui lòng kiểm tra lại';

  @override
  String get serverErrorTryLater => 'Lỗi server, vui lòng thử lại sau';

  @override
  String cannotConnectServerCode(String code) {
    return 'Không thể kết nối server (mã lỗi $code)';
  }

  @override
  String get leaveApplyDepartment => 'Phòng ban áp dụng';

  @override
  String get leaveAllCompany => 'Toàn công ty';

  @override
  String get leaveTypeLabel => 'Loại nghỉ phép';

  @override
  String get leaveTypeCode => 'Mã loại phép';

  @override
  String get leaveTypeName => 'Tên loại phép';

  @override
  String get leaveCreateRequest => 'Tạo đơn nghỉ phép';

  @override
  String get leaveManualGrant => 'Cấp phép thủ công';

  @override
  String get leaveRequestsTab => 'Yêu cầu phép';

  @override
  String get leaveTypesTab => 'Loại nghỉ phép';

  @override
  String get leaveRulesTab => 'Thiết lập cộng phép';

  @override
  String get leaveRequestHistory => 'Lịch sử yêu cầu';

  @override
  String get leaveCurrentBalance => 'Số dư phép hiện tại';

  @override
  String get leaveRemaining => 'Còn';

  @override
  String get leaveValidity => 'Hiệu lực';

  @override
  String get leaveAddType => 'Thêm loại phép';

  @override
  String get leaveEditType => 'Cập nhật loại phép';

  @override
  String get leaveUnit => 'Đơn vị';

  @override
  String get leaveDeductPerDay => 'Trừ mỗi ngày';

  @override
  String get leavePaid => 'Có lương';

  @override
  String get leaveUnpaid => 'Không lương';

  @override
  String get leaveAddRule => 'Thêm rule cộng phép';

  @override
  String get leaveEditRule => 'Cập nhật rule cộng phép';

  @override
  String get leaveRunNow => 'Chạy ngay';

  @override
  String get leaveUnitDay => 'ngày';

  @override
  String get leaveUnitHour => 'tiếng';

  @override
  String get leaveGrantAmount => 'Số lượng cộng';

  @override
  String get leaveFrequency => 'Chu kỳ';

  @override
  String get leaveDayOfMonth => 'Ngày trong tháng';

  @override
  String get leaveMonthOfYear => 'Tháng trong năm';

  @override
  String get leaveMinTenure => 'Số năm kinh nghiệm tối thiểu';

  @override
  String get leaveExpireAfterDays => 'Hết hạn sau X ngày (tùy chọn)';

  @override
  String get leaveUnlimited => 'Không giới hạn';

  @override
  String get leaveValidFrom => 'Hiệu lực từ';

  @override
  String get leaveValidTo => 'Hiệu lực đến';

  @override
  String get leaveByDay => 'Theo ngày';

  @override
  String get leaveByHour => 'Theo giờ';

  @override
  String get leaveFromTime => 'Từ giờ';

  @override
  String get leaveToTime => 'Đến giờ';

  @override
  String get leaveRequestMode => 'Kiểu đơn';

  @override
  String get leaveAmount => 'Số lượng';

  @override
  String get leaveAmountGtZero => 'Số lượng phải > 0';

  @override
  String get leaveRuleName => 'Tên rule';

  @override
  String get leaveRequestCreated => 'Đã tạo đơn nghỉ phép';

  @override
  String get leaveManualGrantCreated => 'Đã cấp phép thủ công';

  @override
  String get leaveRequestApproved => 'Đã duyệt đơn';

  @override
  String get leaveRejectRequest => 'Từ chối đơn';

  @override
  String get leaveRequestRejected => 'Đã từ chối đơn';

  @override
  String get leaveTypeCreated => 'Đã thêm loại phép';

  @override
  String get leaveTypeUpdated => 'Đã cập nhật loại phép';

  @override
  String get leaveTypeDeleted => 'Đã xóa loại phép';

  @override
  String get leaveRuleCreated => 'Đã thêm rule';

  @override
  String get leaveRuleUpdated => 'Đã cập nhật rule';

  @override
  String get leaveRuleDeleted => 'Đã xóa rule';

  @override
  String get leaveDeleteTypeConfirm => 'Bạn có chắc muốn xóa loại phép này?';

  @override
  String get leaveDeleteRuleConfirm => 'Bạn có chắc muốn xóa rule này?';

  @override
  String get leaveAccrualRunDone => 'Đã chạy cộng phép tự động';

  @override
  String get leaveCompanySettingTitle => 'Thiết lập công ty cho phép';

  @override
  String get leaveHoursPerDay => '1 ngày = bao nhiêu giờ';

  @override
  String get payrollSettings => 'Lương';

  @override
  String get standardWorkDaysLabel => 'Số ngày công tiêu chuẩn / tháng';

  @override
  String get payrollCutoffDayLabel => 'Ngày chốt lương (bắt đầu kỳ)';

  @override
  String get daysSuffix => 'ngày';

  @override
  String get hourSuffix => 'giờ';

  @override
  String get companySettings => 'Cài đặt công ty';

  @override
  String get companySettingDayNightMode => 'Phân biệt ngày/đêm';

  @override
  String get companySettingOtMode => 'Bật chế độ OT';

  @override
  String get companySettingDayFrom => 'Ban ngày từ';

  @override
  String get companySettingDayTo => 'Ban ngày đến';

  @override
  String companySettingNightSummary(String end, String start) {
    return 'Ban đêm: $end ~ $start';
  }

  @override
  String get companySettingAttendanceWindowTitle => 'Phạm vi giờ check-in/out';

  @override
  String get companySettingCheckInBefore => 'Check-in trước ca';

  @override
  String get companySettingCheckInAfter => 'Check-in sau ca';

  @override
  String get companySettingCheckOutBefore => 'Check-out trước ca';

  @override
  String get companySettingCheckOutAfter => 'Check-out sau ca';

  @override
  String get invalidTimeFormat =>
      'Định dạng thời gian không hợp lệ (dùng HH:mm)';

  @override
  String get companySettingLeaveTitle => 'Thiết lập phép';

  @override
  String get leaveRemainingDays => 'Số ngày phép còn lại';

  @override
  String get leaveRemainingBalance => 'Số dư phép';

  @override
  String get leaveCancelRequest => 'Hủy yêu cầu';

  @override
  String get leaveCancelConfirm =>
      'Bạn có chắc muốn hủy yêu cầu phép này? Số dư sẽ được hoàn lại.';

  @override
  String get leaveCancelledSuccess => 'Đã hủy yêu cầu phép';

  @override
  String get cannotConnectServer =>
      'Không thể kết nối server, kiểm tra kết nối mạng';

  @override
  String get leaveDepleted => 'Hết ngày';

  @override
  String get leaveExpired => 'Hết hạn';

  @override
  String get payrollList => 'Danh sách bảng lương';

  @override
  String get payrollGenerate => 'Tạo phiếu lương';

  @override
  String get payrollGenerateBtn => 'Tạo phiếu lương';

  @override
  String get exportPayroll => 'Xuất lương Excel';

  @override
  String get exportPayrollSuccess => 'Xuất bảng lương thành công';

  @override
  String get exportPayslips => 'Xuất phiếu lương';

  @override
  String exportPayslipsSelected(int count) {
    return 'Xuất phiếu lương ($count)';
  }

  @override
  String get exportPayslipsSuccess => 'Xuất phiếu lương thành công';

  @override
  String monthLabel(int month) {
    return 'Tháng $month';
  }

  @override
  String get searchEmployeeHint => 'Tìm nhân viên để thêm...';

  @override
  String get incomeSection => 'Thu nhập';

  @override
  String get allowanceSection => 'Trợ cấp';

  @override
  String get deductionSection => 'Khấu trừ';

  @override
  String payrollDeleteConfirm(int month, int year, String employee) {
    return 'Xóa bảng lương tháng $month/$year của \"$employee\"?';
  }

  @override
  String get payrollDeleteAction => 'Xóa';

  @override
  String get payrollRecalculateDone => 'Đã tính lại bảng lương';

  @override
  String get payrollRecalculateTooltip => 'Tính lại theo công thức';

  @override
  String get payrollPickFormulaTitle => 'Chọn công thức tính lương';

  @override
  String get payrollPickFormulaCustomSubtitle =>
      'Công thức đã chỉnh sửa · chỉ áp dụng cho bảng lương này';

  @override
  String payrollPickFormulaDateSubtitle(String date) {
    return 'Hiệu lực: $date';
  }

  @override
  String get payrollPickFormulaRecentNote => 'Gần nhất với tháng được chọn';

  @override
  String get payrollRecalculateAction => 'Tính lại';

  @override
  String get payslip => 'Phiếu lương';

  @override
  String get payrollStatusDraft => 'Nháp';

  @override
  String get payrollStatusApproved => 'Đã duyệt';

  @override
  String get payrollStatusPaid => 'Đã thanh toán';

  @override
  String get payrollApprove => 'Duyệt';

  @override
  String get payrollPay => 'Thanh toán';

  @override
  String get payrollEdit => 'Chỉnh sửa';

  @override
  String get baseSalary => 'Lương cơ bản';

  @override
  String get baseSalaryMonthly => 'Lương bậc / tháng';

  @override
  String get baseSalaryPerDay => 'Đơn giá / ngày';

  @override
  String get baseSalaryPerHour => 'Lương bậc / giờ';

  @override
  String get actualWorkDays => 'Ngày làm thực tế';

  @override
  String get actualWorkHours => 'Giờ làm thực tế';

  @override
  String get grossSalary => 'Tổng lương gộp';

  @override
  String get netSalary => 'Lương thực nhận';

  @override
  String get allowance => 'Phụ cấp';

  @override
  String get bonus => 'Thưởng';

  @override
  String get overtimePay => 'Lương OT';

  @override
  String get socialInsurance => 'BHXH (8%)';

  @override
  String get healthInsurance => 'BHYT (1.5%)';

  @override
  String get unemploymentInsurance => 'BHTN (1%)';

  @override
  String get personalIncomeTax => 'Thuế TNCN';

  @override
  String get otherDeductions => 'Khấu trừ khác';

  @override
  String get presentDays => 'Ngày công';

  @override
  String get overtimeHours => 'Giờ OT';

  @override
  String get dayShiftHours => 'Giờ ca ngày';

  @override
  String get nightShiftHours => 'Giờ ca đêm';

  @override
  String get otDayShift => 'OT ca ngày';

  @override
  String get otNightShift => 'OT ca đêm';

  @override
  String get salaryHistory => 'Lịch sử lương';

  @override
  String get salaryHistoryAdd => 'Thêm mức lương';

  @override
  String get effectiveDate => 'Ngày hiệu lực';

  @override
  String get payrollMonthlyHistory => 'Lịch sử bảng lương';

  @override
  String get salaryGradeHistory => 'Lịch sử bậc lương';

  @override
  String get actualSalary => 'Lương thực tế';

  @override
  String get totalDeductions => 'Tổng khấu trừ';

  @override
  String get payrollNoSalaryConfig => 'Chưa cấu hình lương cho nhân viên này';

  @override
  String get payrollConfirmApprove => 'Xác nhận duyệt bảng lương?';

  @override
  String get payrollConfirmPay => 'Xác nhận đã thanh toán?';

  @override
  String get selfPayroll => 'Phiếu lương của tôi';

  @override
  String get salaryGrade => 'Bậc lương';

  @override
  String get salaryGradeAdd => 'Thêm bậc lương';

  @override
  String get salaryGradeEdit => 'Sửa bậc lương';

  @override
  String get salaryGradeCode => 'Mã bậc';

  @override
  String get salaryGradeName => 'Tên bậc';

  @override
  String get payTypeDaily => 'Ngày công';

  @override
  String get payTypeHourly => 'Giờ công';

  @override
  String get payTypeMonthly => 'Tháng công';

  @override
  String get payMonthShort => 'Tháng';

  @override
  String get unitMonth => 'tháng';

  @override
  String get baseRate => 'Đơn giá cơ bản';

  @override
  String get salaryFormula => 'Công thức lương';

  @override
  String get formulaGross => 'Công thức lương gộp';

  @override
  String get formulaNet => 'Công thức lương thực nhận';

  @override
  String get formulaVariables => 'Biến số';

  @override
  String get formulaValidate => 'Kiểm tra';

  @override
  String get formulaValid => 'Công thức hợp lệ';

  @override
  String get formulaInvalid => 'Công thức có lỗi';

  @override
  String get formulaTabGrade => 'Bậc lương';

  @override
  String get formulaTabFormula => 'Công thức lương';

  @override
  String get formulaTabPayroll => 'Bảng lương';

  @override
  String get formulaTabVariables => 'Biến số';

  @override
  String get varColName => 'Tên biến';

  @override
  String get varColDesc => 'Mô tả';

  @override
  String get varColExpr => 'Biểu thức';

  @override
  String get varColScope => 'Scope';

  @override
  String get varColActions => 'Thao tác';

  @override
  String get varAddGlobal => 'Thêm biến Global';

  @override
  String get varScopeSystem => 'Hệ thống';

  @override
  String get varScopeGlobal => 'Toàn công ty';

  @override
  String get varEditGlobal => 'Sửa biến Global';

  @override
  String get varAddGlobalTitle => 'Thêm biến Global';

  @override
  String get varNameHint => 'VD: THUONG_LE';

  @override
  String get varNameLabel => 'Tên biến (A-Z, 0-9, _)';

  @override
  String get varDescLabel => 'Mô tả (tuỳ chọn)';

  @override
  String get varExprLabel => 'Biểu thức';

  @override
  String get varExprHint => 'VD: BASE_RATE * 0.5';

  @override
  String get varExprValid => 'Biểu thức hợp lệ';

  @override
  String get varChipInsertHint => 'Nhấn chip để chèn vào biểu thức';

  @override
  String get varCannotDelete => 'Không thể xoá';

  @override
  String varUsedInFormulas(Object count) {
    return 'đang được dùng trong $count công thức';
  }

  @override
  String get varFixFormulasFirst =>
      'Vui lòng xoá biến này khỏi các công thức trên trước.';

  @override
  String get varPrivateSection => 'Biến Private (công thức này)';

  @override
  String get varGlobalSection => 'Biến Global (toàn công ty)';

  @override
  String get varNoPrivate => 'Chưa có biến private';

  @override
  String get varNoGlobal => 'Chưa có biến global';

  @override
  String get varAddPrivate => 'Thêm biến private';

  @override
  String get varEditPrivate => 'Sửa biến private';

  @override
  String get disableUserTitle => 'Vô hiệu hóa tài khoản';

  @override
  String disableUserPrompt(Object name) {
    return 'Bạn có chắc muốn vô hiệu hóa tài khoản của $name?';
  }

  @override
  String get disable => 'Vô hiệu hóa';

  @override
  String get quickFillPanel => 'Điền nhanh ca';

  @override
  String get quickFillHint => 'Chọn ca bên dưới rồi nhấn vào ô để gán';

  @override
  String get quickFillClearSelection => 'Bỏ chọn';

  @override
  String get quickFillCustomHours => 'Giờ tùy chỉnh';

  @override
  String get quickFillNoShifts => 'Chưa có ca nào';

  @override
  String get shiftGroup => 'Nhóm ca';

  @override
  String get shiftGroupHint => 'Ví dụ: Ca hành chính, Ca kỹ thuật...';

  @override
  String get shiftGroupUngrouped => 'Chưa phân nhóm';

  @override
  String get adminOverrideTitle => 'Chỉnh sửa toàn quyền';

  @override
  String get adminOverrideHint => 'Bỏ trống để dùng dữ liệu thực tế';

  @override
  String get adminOverrideOtDay => 'OT ngày (phút)';

  @override
  String get adminOverrideOtNight => 'OT đêm (phút)';

  @override
  String get adminOverrideBreak => 'Nghỉ giải lao (phút)';

  @override
  String get adminOverrideNote => 'Ghi chú override';

  @override
  String get adminOverrideClear => 'Xóa override';

  @override
  String get adminOverrideActive => 'Đang override';

  @override
  String get shiftAssignmentApproved => 'Ca đã được duyệt';

  @override
  String get shiftAssignmentApprovedCannotDelete =>
      'Ca này đã được duyệt. Vui lòng bỏ duyệt trước khi xóa.';

  @override
  String get exportExcel => 'Xuất Excel';

  @override
  String get exportSuccess => 'Xuất file thành công';

  @override
  String get importExcel => 'Nhập Excel';

  @override
  String get importSuccess => 'Nhập dữ liệu thành công';

  @override
  String get importPreviewRow => 'Dòng';

  @override
  String get importPreviewTitle => 'Xem trước thay đổi';

  @override
  String get importPreviewCreate => 'Tạo mới';

  @override
  String get importPreviewUpdate => 'Cập nhật';

  @override
  String get importPreviewMerge => 'Hợp nhất';

  @override
  String get importPreviewWarn => 'Cảnh báo';

  @override
  String get importPreviewNoChange => 'Không đổi';

  @override
  String get importPreviewEmpty => 'Không có thay đổi nào';

  @override
  String get importConfirm => 'Xác nhận nhập';

  @override
  String get importPreviewOld => 'Cũ';

  @override
  String get importPreviewNew => 'Mới';

  @override
  String get importPreviewDelete => 'Xóa';

  @override
  String get importPreviewDeleteWarning => 'Cảnh báo liên đới';

  @override
  String get exportAttendance => 'Xuất chấm công Excel';

  @override
  String get importAttendance => 'Nhập chấm công Excel';

  @override
  String get importAttendanceSuccess => 'Nhập chấm công thành công';

  @override
  String get excelScreenTitle => 'Import / Export dữ liệu';

  @override
  String get excelExportTitle => 'Xuất dữ liệu';

  @override
  String get excelExportSubtitle =>
      'Chọn module muốn xuất. Bỏ trống để xuất toàn bộ.';

  @override
  String get excelExportButton => 'Chọn & Xuất';

  @override
  String excelExportButtonN(int n) {
    return 'Chọn & Xuất ($n)';
  }

  @override
  String get excelExportHint =>
      'File Excel xuất ra có cột \"Lệnh\" (hoặc \"Command\"). Điền CREATE / UPDATE / MERGE / DELETE vào cột đó rồi import lại để thực hiện thay đổi hàng loạt.';

  @override
  String get excelModuleEmployee => 'Nhân viên';

  @override
  String get excelModuleDepartment => 'Phòng ban';

  @override
  String get excelModulePosition => 'Chức vụ';

  @override
  String get excelModuleShift => 'Ca làm việc';

  @override
  String get excelModuleShiftAssignment => 'Phân công ca';

  @override
  String get excelImportTitle => 'Nhập dữ liệu';

  @override
  String get excelImportSubtitle =>
      'Chọn file Excel (đã điền cột Lệnh) để xem trước và nhập.';

  @override
  String get excelImportDropzone => 'Nhấn để chọn file .xlsx';

  @override
  String get excelImportPreviewBtn => 'Xem trước & Nhập';

  @override
  String get excelImportClearFile => 'Xóa file';

  @override
  String get excelImportResultDownload => 'Tải file kết quả';

  @override
  String excelImportResultOk(int n) {
    return '$n thành công';
  }

  @override
  String excelImportResultError(int n) {
    return '$n lỗi';
  }

  @override
  String excelImportResultSkip(int n) {
    return '$n bỏ qua';
  }

  @override
  String get excelStepExport => 'Xuất file mẫu ở trên';

  @override
  String get excelStepFill =>
      'Điền cột Lệnh:\nCREATE / UPDATE /\nMERGE / DELETE';

  @override
  String get excelStepPick => 'Chọn file đã điền';

  @override
  String get excelStepPreview => 'Xem trước thay đổi';

  @override
  String get excelStepConfirm => 'Xác nhận → nhận file kết quả';

  @override
  String get excelHistoryTitle => 'Lịch sử';

  @override
  String get excelHistoryEmpty => 'Chưa có lịch sử.';

  @override
  String get excelHistoryTypeExport => 'Xuất';

  @override
  String get excelHistoryTypeImport => 'Nhập';

  @override
  String get excelHistoryFilterType => 'Loại';

  @override
  String get excelHistoryFilterModule => 'Module';

  @override
  String get excelHistoryFilterFrom => 'Từ ngày';

  @override
  String get excelHistoryFilterTo => 'Đến ngày';

  @override
  String get excelHistoryModuleAll => 'Tất cả';

  @override
  String get excelHistoryModuleEmployee => 'Nhân viên';

  @override
  String get excelHistoryModuleDepartment => 'Phòng ban';

  @override
  String get excelHistoryModulePosition => 'Chức vụ';

  @override
  String get excelHistoryModuleShift => 'Ca làm việc';

  @override
  String get excelHistoryModuleAttendance => 'Chấm công';

  @override
  String get excelHistoryModulePayroll => 'Bảng lương';

  @override
  String get excelHistoryDownload => 'Tải lại';

  @override
  String excelHistoryOk(int n) {
    return '$n thành công';
  }

  @override
  String excelHistoryError(int n) {
    return '$n lỗi';
  }

  @override
  String excelHistorySkip(int n) {
    return '$n bỏ qua';
  }

  @override
  String get excelHistoryTypeReport => 'Báo cáo';

  @override
  String get excelModulePayroll => 'Bảng lương';

  @override
  String get excelModuleLeaveRequest => 'Đơn nghỉ phép';

  @override
  String get excelModuleAttendanceRequest => 'Đơn sửa công';

  @override
  String get excelModuleTimeclockPunch => 'Lượt quẹt máy chấm công';

  @override
  String get excelModuleAttendance => 'Chấm công';

  @override
  String get excelModuleUniversal => 'Dữ liệu';

  @override
  String get excelModuleSalaryGrade => 'Bậc lương';

  @override
  String get excelModuleSalaryFormula => 'Công thức lương';

  @override
  String get excelModuleFormulaVariable => 'Biến công thức';

  @override
  String get excelModuleLeaveType => 'Loại nghỉ phép';

  @override
  String get excelModuleLeaveGrant => 'Số dư phép';

  @override
  String get reportScreenTitle => 'Báo cáo';

  @override
  String get reportScreenSubtitle => 'Xuất báo cáo kinh doanh ra Excel';

  @override
  String get reportGroupEmployee => 'Nhân sự';

  @override
  String get reportGroupAttendance => 'Báo cáo chấm công';

  @override
  String get reportGroupPayroll => 'Báo cáo lương';

  @override
  String get reportGroupLeave => 'Báo cáo nghỉ phép';

  @override
  String get reportEmployee => 'Thống kê nhân sự';

  @override
  String get reportEmployeeDesc =>
      'Nhân viên đang làm / đã nghỉ theo phòng ban';

  @override
  String get reportNewHires => 'Nhân viên mới';

  @override
  String get reportNewHiresDesc => 'Nhân viên vào làm trong kỳ được chọn';

  @override
  String get reportResigned => 'Nhân viên nghỉ việc';

  @override
  String get reportResignedDesc => 'Nhân viên đã nghỉ trong kỳ được chọn';

  @override
  String get reportAttendanceSummary => 'Tổng hợp chấm công';

  @override
  String get reportAttendanceSummaryDesc =>
      'Số ngày có mặt, vắng mặt, trễ theo từng nhân viên trong khoảng ngày';

  @override
  String get reportLateCheckin => 'Báo cáo đi trễ';

  @override
  String get reportLateCheckinDesc => 'Nhân viên có tần suất đi trễ cao';

  @override
  String get reportOvertimeSummary => 'Tổng hợp tăng ca';

  @override
  String get reportOvertimeSummaryDesc =>
      'Tổng giờ OT của từng nhân viên trong khoảng ngày';

  @override
  String get reportPayrollSummary => 'Tổng hợp chi phí lương';

  @override
  String get reportPayrollSummaryDesc =>
      'Chi phí lương tháng phân theo phòng ban';

  @override
  String get reportPayrollDetail => 'Chi tiết bảng lương';

  @override
  String get reportPayrollDetailDesc =>
      'Chi tiết lương của tất cả nhân viên trong tháng được chọn';

  @override
  String get reportLeaveBalance => 'Tổng hợp số dư phép';

  @override
  String get reportLeaveBalanceDesc =>
      'Số ngày phép còn lại của từng nhân viên theo loại phép';

  @override
  String get reportLeaveUsage => 'Thống kê sử dụng phép';

  @override
  String get reportLeaveUsageDesc =>
      'Các đơn nghỉ phép và số ngày đã dùng trong kỳ';

  @override
  String get reportFilterYear => 'Năm';

  @override
  String get reportFilterMonth => 'Tháng';

  @override
  String get reportFilterDepartment => 'Phòng ban';

  @override
  String get reportFilterAllDepts => 'Tất cả phòng ban';

  @override
  String get reportExportBtn => 'Xuất Excel';

  @override
  String get reportExporting => 'Đang xuất...';

  @override
  String get reportExportSuccess => 'Xuất báo cáo thành công';

  @override
  String get reportExportOptions => 'Tùy chọn xuất';

  @override
  String get reportGroupYearly => 'Báo cáo năm';

  @override
  String get reportYearlyOverview => 'Báo cáo tổng quan năm';

  @override
  String get reportYearlyOverviewDesc =>
      'Báo cáo quản lý cả năm — lương, nhân sự, chấm công, nghỉ phép kèm biểu đồ xu hướng';

  @override
  String get dashboardErrorLoad => 'Không thể tải dữ liệu tổng quan';

  @override
  String get dashboardOnLeave => 'Nghỉ phép';

  @override
  String get dashboardPayrollDraft => 'Nháp';

  @override
  String get dashboardPayrollApproved => 'Đã duyệt';

  @override
  String get dashboardPayrollPaid => 'Đã thanh toán';

  @override
  String get dashboardNoPayroll => 'Chưa có bảng lương';

  @override
  String get dashboardNoAttendance => 'Chưa có dữ liệu chấm công hôm nay';

  @override
  String dashboardCheckIn(String time) {
    return 'Vào: $time';
  }

  @override
  String dashboardCheckOut(String time) {
    return 'Ra: $time';
  }

  @override
  String get dashboardNotCheckedIn => 'Chưa check-in';

  @override
  String get dashboardFilterDepartment => 'Lọc theo phòng ban';

  @override
  String get today => 'Hôm nay';

  @override
  String get dashboardTabAnalytics => 'Phân tích';

  @override
  String get dashboardAnalyticsSalaryTrend => 'Chi lương theo tháng';

  @override
  String get dashboardAnalyticsAttendanceTrend =>
      'Xu hướng chấm công (90 ngày)';

  @override
  String get dashboardAnalyticsTopLate => 'Đi muộn nhiều nhất';

  @override
  String get dashboardAnalyticsOverall => 'Tổng kết';

  @override
  String get dashboardAnalyticsLateDays => 'ngày muộn';

  @override
  String get dashboardAnalyticsNoData => 'Chưa có dữ liệu phân tích';

  @override
  String get dashboardAnalyticsDailyTimeline =>
      'Xu hướng giờ công & chi phí theo ngày';

  @override
  String get dashboardAnalyticsDailyTimelineSubtitle =>
      'Đường liền: giờ công — Đường đứt: chi phí ước tính';

  @override
  String get dashboardAnalyticsHours => 'Giờ công';

  @override
  String get dashboardTabDay => 'Ngày';

  @override
  String get dashboardTabMonth => 'Tháng';

  @override
  String get dashboardTabRange => 'Khoảng';

  @override
  String get dashboardRangeTotalWorkDays => 'Tổng ngày công';

  @override
  String get dashboardRangeTotalLate => 'Đi muộn';

  @override
  String get dashboardRangeTotalAbsent => 'Vắng mặt';

  @override
  String get dashboardRangeTotalLeave => 'Nghỉ phép';

  @override
  String get dashboardRangePresent => 'Có mặt';

  @override
  String get dashboardRangeFrom => 'Từ ngày';

  @override
  String get dashboardRangeTo => 'Đến ngày';

  @override
  String get dashboardRangeNoData => 'Không có dữ liệu trong khoảng này';

  @override
  String get dashboardTooltipGrade => 'Cấp';

  @override
  String get dashboardTooltipHours => 'Giờ';

  @override
  String get dashboardTooltipAmount => 'Tiền';

  @override
  String get dashboardTooltipTotal => 'Tổng';

  @override
  String get dashboardTabOverview => 'Tổng quan';

  @override
  String get dashboardTabAttendance => 'Chấm công';

  @override
  String get dashboardKpiNewHires => 'Tuyển mới';

  @override
  String get dashboardKpiResigned => 'Nghỉ việc';

  @override
  String get dashboardKpiAttendanceRate => 'Tỷ lệ đi làm';

  @override
  String get dashboardKpiAttritionRate => 'Tỷ lệ nghỉ việc';

  @override
  String get dashboardKpiCurrentPayroll => 'Lương kỳ gần nhất';

  @override
  String get dashboardKpiThisMonth => 'tháng này';

  @override
  String get dashboardKpiVsLastMonth => 'so tháng trước';

  @override
  String get dashboardKpiNoChange => 'không đổi';

  @override
  String get dashboardRisks => 'Cảnh báo & Rủi ro';

  @override
  String get dashboardRisksRepeatedLate => 'Đi trễ nhiều lần';

  @override
  String get dashboardRisksMissingCheckout => 'Chưa chấm ra';

  @override
  String get dashboardRisksProbationEnding => 'Sắp hết thử việc';

  @override
  String get dashboardRisksNoSalaryGrade => 'Chưa có bậc lương';

  @override
  String get dashboardRisksNoContract => 'Chưa có hợp đồng';

  @override
  String get dashboardRisksNoWarnings => 'Không có cảnh báo';

  @override
  String dashboardRisksTimeThisMonth(int n) {
    return '$n× tháng này';
  }

  @override
  String dashboardRisksDaysLeft(int n) {
    return 'còn $n ngày';
  }

  @override
  String dashboardRisksCheckedInAt(String time) {
    return 'Vào: $time';
  }

  @override
  String dashboardRisksJoinedOn(String date) {
    return 'Ngày vào: $date';
  }

  @override
  String get dashboardAttendancePeriodWeek => '7 ngày qua';

  @override
  String get dashboardAttendancePeriodMonth => 'Tháng này';

  @override
  String get dashboardAttendancePeriodCustom => 'Khoảng tùy chọn';

  @override
  String get unitHour => 'Giờ';

  @override
  String get unitDay => 'Ngày';

  @override
  String get adminTabCompanies => 'Công ty';

  @override
  String get adminTabOverview => 'Tổng quan';

  @override
  String get adminStatsTotalCompanies => 'Tổng công ty';

  @override
  String get adminStatsActiveCompanies => 'Đang hoạt động';

  @override
  String get adminStatsInactiveCompanies => 'Đã tắt';

  @override
  String get adminStatsTotalEmployees => 'Tổng nhân viên';

  @override
  String get adminStatsTotalUsers => 'Tổng tài khoản';

  @override
  String adminStatsPayrollThisMonth(int month, int year) {
    return 'Bảng lương tháng $month/$year';
  }

  @override
  String get adminStatsCompanyGrowth => 'Tăng trưởng công ty';

  @override
  String get adminStatsPayrollByCompany => 'Lương theo công ty';

  @override
  String get adminStatsPickMonth => 'Chọn tháng xem';

  @override
  String get adminStatsNoPayroll => 'Chưa có dữ liệu lương tháng này';

  @override
  String adminStatsEmployees(int count) {
    return '$count nhân viên';
  }

  @override
  String adminStatsPayrolls(int count) {
    return '$count phiếu lương';
  }

  @override
  String get adminStatsLoadError => 'Không thể tải thống kê hệ thống';

  @override
  String adminCompanyCount(int count) {
    return '$count công ty';
  }

  @override
  String get excelColEmployeeCode => 'Mã NV';

  @override
  String get excelColEmployeeFullName => 'Họ và tên';

  @override
  String get excelColEmployeeEmail => 'Email';

  @override
  String get excelColEmployeePhone => 'Số điện thoại';

  @override
  String get excelColEmployeeGender => 'Giới tính';

  @override
  String get excelColEmployeeDateOfBirth => 'Ngày sinh';

  @override
  String get excelColEmployeeJoinDate => 'Ngày vào làm';

  @override
  String get excelColEmployeeLeaveDate => 'Ngày nghỉ';

  @override
  String get excelColEmployeeStatus => 'Trạng thái';

  @override
  String get excelColEmployeeDepartmentCode => 'Phòng ban';

  @override
  String get excelColEmployeePositionCode => 'Chức vụ';

  @override
  String get excelColEmployeeSalaryGradeCode => 'Bậc lương';

  @override
  String get excelColEmployeeContractSalary => 'Lương hợp đồng';

  @override
  String get excelColEmployeeIdentityCard => 'CCCD/CMND';

  @override
  String get excelColEmployeeAddress => 'Địa chỉ';

  @override
  String get excelColEmployeePersonalEmail => 'Email cá nhân';

  @override
  String get excelColEmployeeBankAccount => 'Số tài khoản NH';

  @override
  String get excelColEmployeeBankName => 'Ngân hàng';

  @override
  String get excelColAttendanceDate => 'Ngày (*)';

  @override
  String get excelColAttendanceEmployeeCode => 'Mã NV (*)';

  @override
  String get excelColAttendanceEmployeeName => 'Họ và tên';

  @override
  String get excelColAttendanceDepartmentName => 'Phòng ban';

  @override
  String get excelColAttendanceStatus => 'Trạng thái';

  @override
  String get excelColAttendanceCheckIn => 'Check-in';

  @override
  String get excelColAttendanceCheckOut => 'Check-out';

  @override
  String get excelColAttendanceNote => 'Ghi chú';

  @override
  String get excelColAttendanceSnapActualHours => 'Giờ thực tế';

  @override
  String get excelColAttendanceSnapDayOt => 'OT ngày';

  @override
  String get excelColAttendanceSnapNightOt => 'OT đêm';

  @override
  String get excelColAttendanceApproved => 'Đã duyệt';

  @override
  String get excelColAttendanceOverrideCheckIn => 'Override Check-in';

  @override
  String get excelColAttendanceOverrideCheckOut => 'Override Check-out';

  @override
  String get excelColAttendanceOverrideBreakMinutes => 'Override nghỉ (phút)';

  @override
  String get excelColAttendanceOverrideOtDayMinutes =>
      'Override OT ngày (phút)';

  @override
  String get excelColAttendanceOverrideOtNightMinutes =>
      'Override OT đêm (phút)';

  @override
  String get excelColPayrollYear => 'Năm';

  @override
  String get excelColPayrollMonth => 'Tháng';

  @override
  String get excelColPayrollEmployeeCode => 'Mã NV';

  @override
  String get excelColPayrollEmployeeName => 'Họ và tên';

  @override
  String get excelColPayrollDepartmentName => 'Phòng ban';

  @override
  String get excelColPayrollPositionName => 'Chức vụ';

  @override
  String get excelColPayrollSalaryGradeCode => 'Bậc lương';

  @override
  String get excelColPayrollPayType => 'Loại tính';

  @override
  String get excelColPayrollBaseSalary => 'Lương cơ bản';

  @override
  String get excelColPayrollAllowance => 'Trợ cấp';

  @override
  String get excelColPayrollBonus => 'Thưởng';

  @override
  String get excelColPayrollOvertimePay => 'Lương OT';

  @override
  String get excelColPayrollGrossSalary => 'Gross';

  @override
  String get excelColPayrollSocialInsurance => 'BHXH';

  @override
  String get excelColPayrollHealthInsurance => 'BHYT';

  @override
  String get excelColPayrollUnemploymentInsurance => 'BHTN';

  @override
  String get excelColPayrollPersonalIncomeTax => 'Thuế TNCN';

  @override
  String get excelColPayrollOtherDeductions => 'Khấu trừ khác';

  @override
  String get excelColPayrollNetSalary => 'Net (thực lãnh)';

  @override
  String get excelColPayrollStatus => 'Trạng thái';

  @override
  String get excelColPayrollNote => 'Ghi chú';

  @override
  String get excelColPayrollPeriodFrom => 'Kỳ từ ngày';

  @override
  String get excelColPayrollPeriodTo => 'Kỳ đến ngày';

  @override
  String get excelColPayrollStandardWorkDays => 'Ngày công chuẩn';

  @override
  String get excelColPayrollPresentDays => 'Ngày công thực tế';

  @override
  String get excelColPayrollDayHours => 'Giờ ngày';

  @override
  String get excelColPayrollNightHours => 'Giờ đêm';

  @override
  String get excelColPayrollDayOt => 'OT ngày';

  @override
  String get excelColPayrollNightOt => 'OT đêm';

  @override
  String get excelFilterDepartment => 'Phòng ban';

  @override
  String get excelFilterYear => 'Năm';

  @override
  String get excelFilterMonth => 'Tháng';

  @override
  String get excelFilterStatus => 'Trạng thái';

  @override
  String get excelFilterAll => 'Tất cả';

  @override
  String get shiftReminderDesc => 'Nhận thông báo trước khi ca bắt đầu';

  @override
  String get shiftReminderMinutesLabel => 'Nhắc trước (phút)';

  @override
  String get notificationSaveSuccess => 'Đã lưu cài đặt thông báo';

  @override
  String get notificationTestNoDevice =>
      'Thiết bị này chưa lấy được mã nhận thông báo — kiểm tra quyền thông báo của ứng dụng và kết nối mạng';

  @override
  String get notificationRegisterButton => 'Đăng ký thiết bị này';

  @override
  String get notificationRegisterHint =>
      'Đăng ký để thiết bị này nhận thông báo đẩy. Một tài khoản đăng ký được nhiều thiết bị.';

  @override
  String get notificationRegisterDone =>
      'Đã đăng ký thiết bị này nhận thông báo';

  @override
  String get notificationRegisteredButton => 'Đã đăng ký thiết bị này';

  @override
  String get notificationThisRegistered =>
      'Thiết bị này đang nhận thông báo đẩy';

  @override
  String get notificationThisNotRegistered =>
      'Thiết bị này chưa đăng ký nhận thông báo đẩy — bấm \"Đăng ký thiết bị này\"';

  @override
  String get notificationThisNoPermission =>
      'Thiết bị này chưa được cấp quyền thông báo — bấm \"Đăng ký thiết bị này\" để bật';

  @override
  String get notificationTestPermissionDenied =>
      'Ứng dụng đang bị tắt quyền thông báo — vào Cài đặt của điện thoại → Ứng dụng → BossKin → Thông báo để bật';

  @override
  String get notificationPermissionDeniedWeb =>
      'Trình duyệt đang chặn thông báo của BossKin — bấm biểu tượng ổ khoá cạnh địa chỉ trang → Thông báo → Cho phép, rồi thử lại';

  @override
  String get errorAttendanceLocationRequired =>
      'Công ty yêu cầu GPS để check-in — vui lòng mở app';

  @override
  String get checkInOutNotifTitle => 'Thông báo check-in / check-out nhanh';

  @override
  String get checkInOutNotifDesc =>
      'Nhận nút check-in trước ca và check-out sau ca';

  @override
  String get checkInOutNotifMinutesLabel => 'Khoảng thời gian (phút)';

  @override
  String minutesBefore(int minutes) {
    return '$minutes phút trước';
  }

  @override
  String get markAllAsRead => 'Đọc hết';

  @override
  String get noNotificationsYet => 'Chưa có thông báo';

  @override
  String impersonationBanner(String company) {
    return 'Đang xem công ty $company với quyền quản trị hệ thống';
  }

  @override
  String get impersonationExit => 'Thoát';

  @override
  String get periodLockButton => 'Khoá kỳ công';

  @override
  String periodLockTitle(String year) {
    return 'Khoá kỳ công năm $year';
  }

  @override
  String periodLabel(String month, String year) {
    return 'Kỳ $month/$year';
  }

  @override
  String get periodLocked => 'Đã khoá';

  @override
  String get periodOpen => 'Đang mở';

  @override
  String get periodLockAction => 'Khoá';

  @override
  String get periodUnlockAction => 'Mở lại';

  @override
  String periodLockConfirm(String period, String from, String to) {
    return 'Khoá kỳ $period ($from – $to)? Sau khi khoá sẽ không ai sửa được chấm công, đơn từ, nghỉ phép và phân ca trong khoảng này.';
  }

  @override
  String get periodUnlockReasonHint => 'Lý do mở lại kỳ (bắt buộc)';

  @override
  String periodLockedAt(String time) {
    return 'Khoá lúc $time';
  }

  @override
  String periodReopened(String reason) {
    return 'Đã mở lại: $reason';
  }

  @override
  String get periodLockDone => 'Đã khoá kỳ công';

  @override
  String get periodUnlockDone => 'Đã mở lại kỳ công';

  @override
  String get leaveRequiresBalance => 'Trừ vào quỹ phép';

  @override
  String get leaveRequiresBalanceHint =>
      'Tắt cho loại nghỉ không giới hạn (nghỉ không lương, ốm, chế độ…): không cần cấp quỹ, không trừ phép';

  @override
  String get leaveNoBalance => 'Không trừ quỹ';

  @override
  String get permModuleExcel => 'Excel tổng hợp';

  @override
  String get permUiAttendanceRecordApprove =>
      'Nút duyệt / bỏ duyệt trên bảng công';

  @override
  String get permDescAttendanceRecordApprove => 'Duyệt / bỏ duyệt bảng công';

  @override
  String get permUiAttendancePeriodLock =>
      'Nút Khoá kỳ công trên màn Chấm công';

  @override
  String get permDescAttendancePeriodLock => 'Khoá / mở lại kỳ công';

  @override
  String get permUiExcelExport =>
      'Xuất file Excel tổng hợp (chỉ các sheet thuộc module có quyền)';

  @override
  String get permDescExcelExport => 'Xuất Excel tổng hợp';

  @override
  String get permUiExcelImport =>
      'Nhập file Excel tổng hợp (chỉ các sheet thuộc module có quyền)';

  @override
  String get permDescExcelImport => 'Nhập Excel tổng hợp';

  @override
  String get payQuickAddItem => 'Thêm nhanh khoản';

  @override
  String get payManualItemAmount => 'Số tiền';

  @override
  String get auditActPayrollManualItemAdd => 'Thêm nhanh khoản vào phiếu lương';

  @override
  String get auditActPayrollManualItemRemove =>
      'Bỏ khoản thêm nhanh khỏi phiếu lương';

  @override
  String payAddItemTitle(String item) {
    return 'Thêm $item';
  }

  @override
  String payEditItemTitle(String item) {
    return 'Sửa $item';
  }

  @override
  String get payAmountExprHint => 'VD: 500000   hoặc   ABSENT_DAYS * 50000';

  @override
  String get payAmountExprLabel => 'Biểu thức (số tiền hoặc công thức)';

  @override
  String get payCustomVarAddTitle => 'Thêm biến tùy chỉnh';

  @override
  String get payCustomVarEditTitle => 'Sửa biến tùy chỉnh';

  @override
  String get payHourShort => 'Giờ';

  @override
  String get payDayShort => 'Ngày';

  @override
  String payDeductionDeleteConfirm(String name) {
    return 'Xoá khoản khấu trừ \"$name\"?';
  }

  @override
  String get payDeductionItemsTitle => 'Khoản khấu trừ';

  @override
  String get payDeductionKeyHint => 'VD: ADVANCE_DEDUCT';

  @override
  String payDeleteNamed(String name) {
    return 'Xoá $name';
  }

  @override
  String payEditNamed(String name) {
    return 'Sửa $name';
  }

  @override
  String get payDuplicate => 'Nhân bản';

  @override
  String get payExprRequired => 'Vui lòng nhập biểu thức';

  @override
  String get payFillAllFields => 'Vui lòng điền đầy đủ';

  @override
  String get payFillAllInfo => 'Vui lòng điền đầy đủ thông tin';

  @override
  String get payFormulaAddTitle => 'Thêm công thức lương';

  @override
  String get payFormulaCustomizeTitle => 'Chỉnh sửa công thức lương';

  @override
  String get payFormulaEditTitle => 'Sửa công thức lương';

  @override
  String get payFormulaDuplicateTitle => 'Nhân bản công thức lương';

  @override
  String payFormulaDeleteConfirm(String name) {
    return 'Xoá công thức lương \"$name\"?';
  }

  @override
  String payFormulaEditedName(String name) {
    return '$name (đã chỉnh sửa)';
  }

  @override
  String get payFormulaIncomplete => 'Vui lòng nhập đầy đủ công thức';

  @override
  String get payFormulaInlineNote =>
      'Thay đổi chỉ áp dụng cho bảng lương này. Công thức gốc không bị ảnh hưởng.';

  @override
  String get payFormulaNameHint => 'VD: Lương tháng — ca ngày';

  @override
  String get payFormulaNameLabel => 'Tên công thức';

  @override
  String get payFormulaNameRequired => 'Vui lòng nhập tên công thức';

  @override
  String payFormulaVarsChipHint(String label) {
    return '$label — nhấn chip để chèn vào công thức đang focus';
  }

  @override
  String payFromDate(String date) {
    return 'Từ $date';
  }

  @override
  String get payGlobalVarGroup => 'Biến Global';

  @override
  String payGradeDeleteConfirm(String name) {
    return 'Xoá bậc lương \"$name\"?';
  }

  @override
  String get payGradeRequired => 'Vui lòng chọn bậc lương';

  @override
  String get payGrossFormulaHint =>
      'Vd: BASE_RATE / 22 * PRESENT_DAYS + DAY_OT * BASE_RATE / 8 * 1.5';

  @override
  String get payNetFormulaHint =>
      'Vd: GROSS - GROSS * SOCIAL_INS_RATE - GROSS * HEALTH_INS_RATE';

  @override
  String get payGrossVarsHint =>
      'Dùng tên biến trong công thức Gross để cộng, hiển thị riêng trên phiếu lương';

  @override
  String get payDisplaySection => 'Thông tin đầu phiếu lương';

  @override
  String get payDisplaySectionHint =>
      'Chỉ để hiển thị ở đầu phiếu, không cộng vào lương và không dùng làm biến. Để trống = hiện 5 dòng mặc định (ngày công, giờ ca, OT)';

  @override
  String get payNetVarsHint =>
      'Dùng tên biến trong công thức Net để trừ, hiển thị riêng trên phiếu lương';

  @override
  String get payHideFromFormula => 'Ẩn khỏi công thức';

  @override
  String get payShowInFormula => 'Hiện trong công thức';

  @override
  String get payInvalidRate => 'Đơn giá không hợp lệ';

  @override
  String get payNameFormatError =>
      'Tên phải bắt đầu bằng chữ hoa, chỉ dùng A-Z, 0-9, _';

  @override
  String get payVarNameFormatError =>
      'Tên biến phải bắt đầu bằng chữ hoa, chỉ gồm A-Z, 0-9, _';

  @override
  String get payNoItems => 'Chưa có mục nào';

  @override
  String get payPayslipLabel => 'Tên hiển thị trên phiếu lương';

  @override
  String get payPayslipLabelHint => 'VD: Tạm ứng tháng 5';

  @override
  String get payPrivateVarNameHint => 'VD: HOA_HONG';

  @override
  String get payPrivateVarExprHint => 'VD: BASE_RATE * 0.1';

  @override
  String get payUnderstood => 'Đã hiểu';

  @override
  String get payUpdateAction => 'Cập nhật';

  @override
  String get payVarCategoryLabel => 'Nhóm / Module (tuỳ chọn)';

  @override
  String get payVarCategoryHint => 'VD: Bảo hiểm, Phụ cấp, Thuế...';

  @override
  String get payVarCategoryOther => 'Khác';

  @override
  String payVarDeleteConfirm(String name) {
    return 'Xoá biến \"$name\"?';
  }

  @override
  String get payVarGroup => 'Nhóm';

  @override
  String payVarNameExists(String name) {
    return 'Tên biến \"$name\" đã tồn tại';
  }

  @override
  String get payVarNameExistsPlain => 'Tên biến đã tồn tại';

  @override
  String get payVarNameRequired => 'Vui lòng nhập tên biến';

  @override
  String get payVarSearchHint => 'Tìm tên, mô tả, biểu thức...';

  @override
  String payVarUsedInFormulas(String name, String count) {
    return 'Biến \"$name\" đang được dùng trong $count công thức:';
  }

  @override
  String xlColumnsOfType(String count, String type) {
    return '$count cột $type';
  }

  @override
  String get xlSelectExportColumns => 'Chọn cột xuất';

  @override
  String get xlRequiredForReimport => '(*) Bắt buộc để import lại được';

  @override
  String get xlNoFilters => 'Không có bộ lọc';

  @override
  String get xlFilters => 'Bộ lọc';

  @override
  String get xlExportOnlyTooltip => 'Chỉ export, không import';

  @override
  String get xlGroupContractSalary => 'Hợp đồng & Lương';

  @override
  String get xlGroupComputed => 'Dữ liệu tổng hợp';

  @override
  String get xlGroupOverride => 'Ghi đè thủ công';

  @override
  String get xlGroupIdentification => 'Định danh';

  @override
  String get xlGroupDeductions => 'Khấu trừ & Net';

  @override
  String get xlGroupPeriodHours => 'Kỳ lương & Giờ công';

  @override
  String get xlFilterStatusInactive => 'Đã nghỉ';

  @override
  String get xlFilterHalfDay => 'Nửa ngày';

  @override
  String get xlFilterPayType => 'Loại tính lương';

  @override
  String get xlFilterVariableCategory => 'Nhóm biến';

  @override
  String get xlSearchNameOrCode => 'Tìm tên hoặc mã...';

  @override
  String xlErrorsCount(String count) {
    return 'Lỗi ($count)';
  }

  @override
  String get xlWarnEmployeeExistsSkipped => 'Nhân viên đã tồn tại — bỏ qua';

  @override
  String get xlErrEmployeeNotFound => 'Không tìm thấy nhân viên';

  @override
  String get xlErrEmployeeAlreadyExists => 'Nhân viên đã tồn tại';

  @override
  String xlChangesCount(String count) {
    return '$count thay đổi';
  }

  @override
  String get empDeleteSalaryConfirm => 'Xoá mức lương này?';

  @override
  String get empSalaryMustBePositive => 'Lương phải > 0';

  @override
  String get empContractSalaryVnd => 'Lương hợp đồng (VNĐ)';

  @override
  String get empContractSalaryHint => 'VD: 20000000';

  @override
  String dashDateFromLabel(String date) {
    return 'Từ: $date';
  }

  @override
  String dashDateToLabel(String date) {
    return 'Đến: $date';
  }

  @override
  String dashMonthShort(String month) {
    return 'T$month';
  }

  @override
  String dashMonthYearShort(String month, String year) {
    return 'T$month/$year';
  }

  @override
  String uiRowsEditing(String count) {
    return '$count hàng đang sửa';
  }

  @override
  String uiApproveAttendanceConfirm(String name, String date) {
    return 'Phê duyệt chấm công $name ngày $date?';
  }

  @override
  String uiUnapproveAttendanceConfirm(String name, String date) {
    return 'Bỏ phê duyệt chấm công $name ngày $date? Dữ liệu sẽ được tính toán lại.';
  }

  @override
  String get uiToleranceMustBeNonNegative => 'Dung sai phải là số >= 0';

  @override
  String get uiPayrollCutoffDayHelper =>
      '1–28. VD: 25 → kỳ tháng 5 = 25/4–24/5';

  @override
  String get uiCheckInToleranceMinutes => 'Dung sai check-in (phút)';

  @override
  String get uiCheckOutToleranceMinutes => 'Dung sai check-out (phút)';

  @override
  String get uiRoundCheckIn => 'Làm tròn check-in';

  @override
  String get uiRoundCheckOut => 'Làm tròn check-out';

  @override
  String get uiRoundWorkHours => 'Làm tròn giờ ngày/đêm/OT';

  @override
  String get uiNotApplied => 'Không áp dụng';

  @override
  String uiMinutesValue(String minutes) {
    return '$minutes phút';
  }

  @override
  String uiLeaveHistoryTitle(String name) {
    return 'Lịch sử phép — $name';
  }

  @override
  String get uiGrantDate => 'Cấp ngày';

  @override
  String get uiSource => 'Nguồn';

  @override
  String get uiGranted => 'Cấp';

  @override
  String get uiUsed => 'Đã dùng';

  @override
  String get uiRemaining => 'Còn lại';

  @override
  String get uiManual => 'Thủ công';

  @override
  String get uiAutomatic => 'Tự động';

  @override
  String uiHoursMinutesShort(String hours, String minutes) {
    return '${hours}h${minutes}p';
  }

  @override
  String get shiftTypeFixed => 'Giờ cố định';

  @override
  String get shiftTypeFlexible => 'Linh hoạt';

  @override
  String get shiftFlexibleHint =>
      'Nhân viên vào/ra lúc nào cũng được trong khung giờ bên dưới, chỉ cần làm đủ số giờ. Làm thiếu giờ được tính là đi muộn.';

  @override
  String get shiftRequiredHoursLabel => 'Số giờ phải làm';

  @override
  String get shiftRequiredHoursInvalid => 'Nhập số giờ từ 0 đến 24';

  @override
  String shiftFlexibleWindow(String window) {
    return 'Linh hoạt trong khung $window';
  }

  @override
  String get rotationTab => 'Xoay ca';

  @override
  String get rotationIntro =>
      'Mẫu xoay ca: chu kỳ các ngày, mỗi ngày một hoặc nhiều ca hoặc nghỉ. Áp dụng để tự sinh phân ca cho nhiều nhân viên.';

  @override
  String get rotationAdd => 'Thêm mẫu xoay';

  @override
  String get rotationEdit => 'Sửa mẫu xoay';

  @override
  String get rotationEmpty => 'Chưa có mẫu xoay ca';

  @override
  String get rotationName => 'Tên mẫu';

  @override
  String get rotationDaysHint =>
      'Chọn ca cho từng ngày trong chu kỳ; không chọn ca nào = ngày nghỉ.';

  @override
  String rotationDayN(String n) {
    return 'Ngày $n';
  }

  @override
  String get rotationDayOff => 'Nghỉ';

  @override
  String get rotationAddDay => 'Thêm ngày';

  @override
  String rotationCycleDays(String n) {
    return 'Chu kỳ $n ngày';
  }

  @override
  String get rotationNeedNameAndShift => 'Nhập tên và chọn ít nhất một ca';

  @override
  String get rotationDeleteTitle => 'Xoá mẫu xoay ca';

  @override
  String rotationDeleteConfirm(String name) {
    return 'Xoá mẫu \"$name\"? Phân ca đã sinh không bị ảnh hưởng.';
  }

  @override
  String get rotationApply => 'Áp dụng cho nhân viên';

  @override
  String rotationApplyTitle(String name) {
    return 'Áp dụng mẫu \"$name\"';
  }

  @override
  String get rotationStartAt => 'Ngày bắt đầu ứng với';

  @override
  String get rotationStagger => 'Mỗi người sau lệch';

  @override
  String get rotationStaggerNone => 'Không lệch';

  @override
  String rotationStaggerDays(String n) {
    return '$n ngày';
  }

  @override
  String rotationSelectedCount(String n) {
    return 'Đã chọn $n người';
  }

  @override
  String get rotationOrderHint =>
      'Thứ tự chọn quyết định độ lệch: người chọn trước lệch ít hơn. Ngày đã có chấm công được giữ nguyên.';

  @override
  String get rotationResultTitle => 'Kết quả áp dụng mẫu';

  @override
  String rotationResultSummary(
      String assigned, String cleared, String unchanged) {
    return 'Đã xếp $assigned ngày, bỏ ca $cleared ngày nghỉ, giữ nguyên $unchanged ngày.';
  }

  @override
  String rotationResultConflicts(String n) {
    return '$n ngày không xếp được:';
  }

  @override
  String get swapMenu => 'Đổi ca';

  @override
  String get swapCreate => 'Xin đổi / nhường ca';

  @override
  String get swapEmpty => 'Chưa có yêu cầu đổi ca';

  @override
  String get swapMyShift => 'Ca của tôi';

  @override
  String get swapNoUpcoming => 'Bạn không có ca sắp tới nào có thể đổi';

  @override
  String get swapPickColleague => 'Chọn đồng nghiệp';

  @override
  String get swapGiveOption => 'Nhường ca này cho người này';

  @override
  String swapWithShift(String shift) {
    return 'Đổi lấy ca $shift';
  }

  @override
  String get swapSend => 'Gửi yêu cầu';

  @override
  String get swapSent => 'Đã gửi yêu cầu, chờ quản lý duyệt';

  @override
  String swapGiveTitle(String from, String to) {
    return '$from nhường ca cho $to';
  }

  @override
  String swapSwapTitle(String from, String to) {
    return '$from đổi ca với $to';
  }

  @override
  String get swapReject => 'Từ chối';

  @override
  String get swapRejectTitle => 'Từ chối yêu cầu đổi ca';

  @override
  String get swapApproved => 'Đã duyệt, phân ca đã được đổi';

  @override
  String get swapRejected => 'Đã từ chối';

  @override
  String get swapCancelled => 'Đã huỷ yêu cầu';

  @override
  String get permUiShiftSwapApprove => 'Nút duyệt / từ chối trên màn Đổi ca';

  @override
  String get permDescShiftSwapApprove => 'Duyệt yêu cầu đổi ca / nhường ca';

  @override
  String get deviceBindingEnabled => 'Chỉ chấm công trên thiết bị đã gắn';

  @override
  String get deviceBindingHint =>
      'Lần chấm công đầu tiên tự gắn điện thoại đang dùng; đổi máy thì quản lý gỡ gắn trong hồ sơ nhân viên.';

  @override
  String get checkInWithoutShiftEnabled =>
      'Cho chấm vào / ra khi không được xếp ca';

  @override
  String get checkInWithoutShiftHint =>
      'Ngày nhân viên không có ca vẫn chấm vào / ra được một lần; công không gắn ca, không xét đi muộn, giờ làm tính theo giờ thực tế và vẫn cần duyệt.';

  @override
  String get attendanceNoShiftFreeCheckIn =>
      'Hôm nay bạn không có ca — vẫn chấm vào / ra được, công tính theo giờ thực tế.';

  @override
  String get deviceBoundLabel => 'Đã gắn thiết bị chấm công';

  @override
  String get deviceNotBoundLabel => 'Chưa gắn thiết bị chấm công';

  @override
  String deviceBoundSince(String time) {
    return 'Gắn lúc $time';
  }

  @override
  String get deviceUnbind => 'Gỡ thiết bị';

  @override
  String get deviceUnbound =>
      'Đã gỡ thiết bị, lần chấm công sau sẽ gắn máy mới';

  @override
  String get leaveCommonPool => 'Quỹ chung';

  @override
  String get leaveGrantTypeLabel => 'Quỹ cho loại phép';

  @override
  String get leaveCommonPoolHint => 'Quỹ chung (dùng cho mọi loại trừ quỹ)';

  @override
  String get leaveLedgerTab => 'Sổ trừ/hoàn';

  @override
  String get leaveGrantsTab => 'Các đợt cấp';

  @override
  String get leaveLedgerDeduct => 'Trừ';

  @override
  String get leaveLedgerRefund => 'Hoàn';

  @override
  String leaveLedgerRequest(String type, String range) {
    return 'Đơn $type $range';
  }

  @override
  String leaveLedgerPool(String pool, String date) {
    return 'Quỹ: $pool (cấp $date)';
  }

  @override
  String get formulaDeductionRest =>
      'Bảo hiểm, thuế & khoản trừ theo công thức';

  @override
  String get auditActAttendanceApprove => 'Duyệt công';

  @override
  String get auditActAttendanceUnapprove => 'Bỏ duyệt công';

  @override
  String get auditActAttendanceOverride => 'Sửa giờ công';

  @override
  String get auditActAttendanceDelete => 'Xoá bản ghi công';

  @override
  String get auditActAttendanceManualCheckIn => 'Chấm vào hộ';

  @override
  String get auditActAttendanceManualCheckOut => 'Chấm ra hộ';

  @override
  String get auditActAttendanceImport => 'Nhập chấm công từ Excel';

  @override
  String get auditActAttendanceImportTimesheet => 'Nhập bảng công từ Excel';

  @override
  String get auditActAttendanceRequestApprove => 'Duyệt đơn sửa giờ';

  @override
  String get auditActAttendanceRequestReject => 'Từ chối đơn sửa giờ';

  @override
  String get auditActPeriodLock => 'Khoá kỳ công';

  @override
  String get auditActPeriodUnlock => 'Mở lại kỳ công';

  @override
  String get auditActPayrollGenerate => 'Tạo bảng lương';

  @override
  String get auditActPayrollUpdate => 'Sửa bảng lương nháp';

  @override
  String get auditActPayrollRecalculate => 'Tính lại lương';

  @override
  String get auditActPayrollApprove => 'Duyệt lương';

  @override
  String get auditActPayrollPay => 'Đánh dấu đã trả lương';

  @override
  String get auditActStorageFileDownload => 'Tải file lưu trữ';

  @override
  String get storageFilesTitle => 'Quản lý dữ liệu';

  @override
  String get storageFilesSearchHint => 'Tìm theo tên file';

  @override
  String get storageFilesAll => 'Tất cả file';

  @override
  String get storageFilesFolders => 'Thư mục';

  @override
  String get storageFilesEmpty => 'Không có file';

  @override
  String get storageFilesDownload => 'Tải về';

  @override
  String get auditActStorageFileDelete => 'Xoá file lưu trữ';

  @override
  String get storageFilesDownloadZip => 'Tải đã chọn';

  @override
  String get storageFilesDelete => 'Xoá';

  @override
  String get storageFilesSelected => 'Đã chọn';

  @override
  String get storageFilesSelectAll => 'Chọn tất cả';

  @override
  String get storageSelectMode => 'Chọn nhiều';

  @override
  String get storageSort => 'Sắp xếp';

  @override
  String get storageSortNewest => 'Mới nhất';

  @override
  String get storageSortOldest => 'Cũ nhất';

  @override
  String get storageSortNameAsc => 'Tên A → Z';

  @override
  String get storageSortNameDesc => 'Tên Z → A';

  @override
  String get storageSortSizeDesc => 'Lớn nhất';

  @override
  String get storageSortSizeAsc => 'Nhỏ nhất';

  @override
  String get storageFilesDeleteTitle => 'Xoá file đã chọn?';

  @override
  String get storageFilesDeleteBody =>
      'File bị xoá hẳn khỏi kho lưu trữ, không thể khôi phục. Tài liệu nhân sự bị xoá sẽ biến mất khỏi hồ sơ nhân viên.';

  @override
  String get storageFilesDeleted => 'Đã xoá';

  @override
  String get storageFilesSkipped => 'bỏ qua';

  @override
  String get auditActStorageFolderCreate => 'Tạo thư mục file';

  @override
  String get auditActStorageFolderRename => 'Đổi tên thư mục file';

  @override
  String get auditActStorageFileRename => 'Đổi tên file';

  @override
  String get storageFileName => 'Tên file';

  @override
  String get storageFileDeleteTitle => 'Xoá file?';

  @override
  String get auditActStorageFolderDelete => 'Xoá thư mục file';

  @override
  String get auditActStorageFileUpload => 'Tải file lên kho';

  @override
  String get storageMyFiles => 'File của công ty';

  @override
  String get storageNewFolder => 'Thư mục mới';

  @override
  String get storageFolderName => 'Tên thư mục';

  @override
  String get storageRename => 'Đổi tên';

  @override
  String get storageAddSubfolder => 'Thêm thư mục con';

  @override
  String get storageDeleteFolder => 'Xoá thư mục';

  @override
  String get storageDeleteFolderTitle => 'Xoá thư mục?';

  @override
  String get storageUpload => 'Tải lên';

  @override
  String get storageUploaded => 'Đã tải lên';

  @override
  String get auditActPayrollPdf => 'Tải phiếu lương PDF';

  @override
  String get auditActPayrollDelete => 'Xoá bảng lương nháp';

  @override
  String get auditActRoleCreate => 'Tạo vai trò';

  @override
  String get auditActRoleUpdate => 'Sửa vai trò';

  @override
  String get auditActRolePermissions => 'Đổi quyền vai trò';

  @override
  String get auditActRoleDelete => 'Xoá vai trò';

  @override
  String get auditActUserCreate => 'Tạo tài khoản';

  @override
  String get auditActUserSyncFromEmployees => 'Tạo tài khoản hàng loạt';

  @override
  String get auditActUserRoles => 'Đổi vai trò tài khoản';

  @override
  String get auditActUserPermissions => 'Đổi quyền riêng tài khoản';

  @override
  String get auditActUserDeptScopes => 'Đổi phạm vi quyền';

  @override
  String get auditActUserEnable => 'Mở khoá tài khoản';

  @override
  String get auditActUserDisable => 'Khoá tài khoản';

  @override
  String get auditActDeviceUnbind => 'Gỡ thiết bị chấm công';

  @override
  String get auditActImpersonateStart => 'Quản trị hệ thống truy cập công ty';

  @override
  String get auditActCompanyCreate => 'Tạo công ty';

  @override
  String get auditActCompanyUpdate => 'Sửa công ty';

  @override
  String get auditActCompanyToggleActive => 'Bật/tắt công ty';

  @override
  String get auditLogTitle => 'Nhật ký thao tác';

  @override
  String get auditAllActions => 'Tất cả thao tác';

  @override
  String get auditActorFilter => 'Người thực hiện (email)';

  @override
  String get auditImpersonated => 'Quản trị hệ thống';

  @override
  String get auditDetail => 'Chi tiết';

  @override
  String auditRequestId(String id) {
    return 'Mã request: $id';
  }

  @override
  String auditIp(String ip) {
    return 'IP: $ip';
  }

  @override
  String get auditLoadMore => 'Xem thêm';

  @override
  String get auditEmpty => 'Chưa có thao tác nào trong khoảng này';

  @override
  String get permUiAuditView => 'Mở màn Nhật ký thao tác';

  @override
  String get permDescAuditView =>
      'Xem nhật ký thao tác (ai sửa công, duyệt lương, đổi quyền…)';

  @override
  String get bulkApproveMonthButton => 'Duyệt cả kỳ';

  @override
  String get bulkApproveMonthTitle => 'Duyệt công cả kỳ';

  @override
  String get bulkApproveMonthDesc =>
      'Duyệt mọi ca chưa duyệt của các ngày đã qua trong kỳ, theo phòng ban đã chọn. Bỏ qua hôm nay và các ngày sau, dòng chấm thiếu giờ ra/vào (duyệt từng dòng sau khi kiểm tra), công của chính bạn, kỳ đã khoá và ngày không có ca.';

  @override
  String get bulkApprovePeriod => 'Kỳ công';

  @override
  String get bulkApproveAllDepartments => 'Tất cả phòng ban trong phạm vi';

  @override
  String get bulkApproveRun => 'Duyệt';

  @override
  String get bulkApproveRunning => 'Đang duyệt… (có thể mất tới 1 phút)';

  @override
  String bulkApproveResult(String approved, String already, String locked,
      String failed, String notEnded, String incomplete) {
    return 'Đã duyệt $approved · đã duyệt trước $already · chưa hết ngày $notEnded · chấm thiếu giờ ra/vào $incomplete · kỳ khoá $locked · lỗi $failed';
  }

  @override
  String get bulkApproveErrors => 'Các dòng lỗi';

  @override
  String get auditActAttendanceBulkApprove => 'Duyệt công hàng loạt';

  @override
  String get twoFactorDisableButton => 'Tắt xác thực 2 lớp';

  @override
  String get twoFactorOn => 'Đang bật';

  @override
  String get twoFactorOff => 'Đang tắt';

  @override
  String get twoFactorProfileDesc =>
      'Khi bật, đăng nhập cần thêm mã từ ứng dụng xác thực trên điện thoại.';

  @override
  String twoFactorCodesLeft(String count) {
    return 'Còn $count mã dự phòng';
  }

  @override
  String get twoFactorRequiredByCompany =>
      'Công ty bắt buộc quản trị dùng xác thực 2 lớp.';

  @override
  String get twoFactorDisabled => 'Đã tắt xác thực 2 lớp';

  @override
  String get twoFactorResetTooltip => 'Gỡ xác thực 2 lớp';

  @override
  String twoFactorResetConfirm(String name) {
    return 'Gỡ xác thực 2 lớp của $name? Lần đăng nhập tới chỉ cần mật khẩu; họ có thể bật lại trong Hồ sơ.';
  }

  @override
  String get twoFactorCompanyRequiredOn =>
      'Đang bắt buộc quản trị dùng 2FA — bấm để bỏ';

  @override
  String get twoFactorCompanyRequiredOff => 'Bắt buộc quản trị dùng 2FA';

  @override
  String get auditAct2faEnable => 'Bật xác thực 2 lớp';

  @override
  String get auditAct2faDisable => 'Tắt xác thực 2 lớp';

  @override
  String get auditAct2faReset => 'Gỡ xác thực 2 lớp của người khác';

  @override
  String get auditActCompanyRequire2fa => 'Bắt buộc 2FA cho quản trị';

  @override
  String get adminTabTrialRequests => 'Yêu cầu dùng thử';

  @override
  String get trialStatusNew => 'Mới';

  @override
  String get trialStatusContacted => 'Đã liên hệ';

  @override
  String get trialStatusTrial => 'Đang dùng thử';

  @override
  String get trialStatusRejected => 'Không phù hợp';

  @override
  String get trialSearchHint => 'Tìm theo tên, công ty, điện thoại, email';

  @override
  String get trialEmpty => 'Chưa có yêu cầu dùng thử nào';

  @override
  String trialEmployees(String size) {
    return '$size nhân viên';
  }

  @override
  String trialNoteLine(String note, String by) {
    return 'Ghi chú: $note — $by';
  }

  @override
  String get trialStatusLabel => 'Trạng thái';

  @override
  String get trialNote => 'Ghi chú xử lý';

  @override
  String get auditActTrialRequestUpdate => 'Xử lý yêu cầu dùng thử';

  @override
  String get adminTabSystemAdmins => 'Quản trị viên';

  @override
  String get sysAdminIntro =>
      'Tài khoản quản trị hệ thống (trang /admin). Mật khẩu do hệ thống tạo và chỉ hiện một lần; lần đăng nhập đầu phải cài xác thực 2 lớp.';

  @override
  String get sysAdminAdd => 'Thêm quản trị viên';

  @override
  String get sysAdminAddNote =>
      'Mật khẩu sẽ được tạo tự động và hiện một lần sau khi tạo.';

  @override
  String get sysAdminCreate => 'Tạo tài khoản';

  @override
  String get sysAdminPasswordTitle => 'Mật khẩu đăng nhập';

  @override
  String sysAdminPasswordDesc(String email) {
    return 'Mật khẩu cho $email. Chép lại và gửi riêng cho người dùng — mật khẩu chỉ hiện lần này.';
  }

  @override
  String get sysAdminCopyPassword => 'Chép mật khẩu';

  @override
  String get sysAdminYou => 'Bạn';

  @override
  String get sysAdmin2faOn => 'Đã cài 2FA';

  @override
  String get sysAdmin2faPending => 'Chưa cài 2FA';

  @override
  String get sysAdminResetPassword => 'Đặt lại mật khẩu';

  @override
  String sysAdminDisableConfirm(String email) {
    return 'Khoá tài khoản $email? Người này sẽ không đăng nhập được nữa.';
  }

  @override
  String sysAdminResetPasswordConfirm(String email) {
    return 'Tạo mật khẩu mới cho $email? Mật khẩu cũ sẽ không dùng được.';
  }

  @override
  String sysAdminReset2faConfirm(String email) {
    return 'Gỡ xác thực 2 lớp của $email? Lần đăng nhập tới họ phải cài lại.';
  }

  @override
  String get auditActSysadminCreate => 'Thêm quản trị viên hệ thống';

  @override
  String get auditActSysadminEnable => 'Mở khoá quản trị viên hệ thống';

  @override
  String get auditActSysadminDisable => 'Khoá quản trị viên hệ thống';

  @override
  String get auditActSysadminResetPassword => 'Đặt lại mật khẩu quản trị viên';

  @override
  String get auditActSysadminReset2fa => 'Gỡ 2FA quản trị viên';

  @override
  String get profileAccountTitle => 'Tài khoản';

  @override
  String get profileNoEmployeeNote =>
      'Tài khoản quản trị không gắn với hồ sơ nhân viên — chỉ có phần bảo mật đăng nhập.';

  @override
  String get adminTabTaxPolicies => 'Thuế & BH';

  @override
  String get taxPolicyIntro =>
      'Thông số thuế TNCN và bảo hiểm dùng chung cho mọi công ty. Bảng lương mỗi kỳ dùng chính sách có ngày hiệu lực gần nhất trước ngày cuối kỳ; phiếu đã duyệt không đổi.';

  @override
  String get taxPolicyAdd => 'Thêm chính sách';

  @override
  String get taxPolicyEdit => 'Sửa chính sách';

  @override
  String get taxPolicyEmpty =>
      'Chưa có chính sách thuế nào — bảng lương sẽ không tính được.';

  @override
  String get taxPolicyCurrent => 'Đang áp dụng';

  @override
  String taxPolicyFrom(String date) {
    return 'Hiệu lực từ $date';
  }

  @override
  String taxPolicyDeleteConfirm(String date) {
    return 'Xoá chính sách hiệu lực từ $date? Các kỳ lương sau ngày này sẽ dùng chính sách trước đó khi tính lại.';
  }

  @override
  String taxPolicyUpdatedBy(String by) {
    return 'Cập nhật bởi $by';
  }

  @override
  String get taxPersonalDeduction => 'Giảm trừ bản thân / tháng';

  @override
  String get taxDependentDeduction => 'Giảm trừ mỗi người phụ thuộc / tháng';

  @override
  String get taxBrackets => 'Biểu thuế lũy tiến';

  @override
  String get taxBracketsHint =>
      'Theo thu nhập tính thuế mỗi tháng; bậc cuối áp cho phần còn lại.';

  @override
  String taxBracketUpTo(String amount, String rate) {
    return 'đến $amount: $rate';
  }

  @override
  String taxBracketAbove(String amount, String rate) {
    return 'trên $amount: $rate';
  }

  @override
  String get taxBracketUpToLabel => 'Đến (thu nhập tính thuế)';

  @override
  String get taxBracketRest => 'Phần còn lại';

  @override
  String get taxBracketRate => 'Thuế suất';

  @override
  String get taxBracketAdd => 'Thêm bậc';

  @override
  String get taxReferenceWage => 'Mức tham chiếu (lương cơ sở)';

  @override
  String taxInsuranceCap(String amount, String multiplier) {
    return 'trần BHXH/BHYT $amount ($multiplier ×)';
  }

  @override
  String get taxCapMultiplier => 'Trần BHXH/BHYT';

  @override
  String get taxMinWages => 'Lương tối thiểu vùng';

  @override
  String get taxUnemploymentCap => 'Trần BHTN';

  @override
  String taxUnemploymentCapValue(String multiplier) {
    return '$multiplier × lương tối thiểu vùng của công ty';
  }

  @override
  String get taxUnemploymentCapMultiplier =>
      'Trần BHTN (× lương tối thiểu vùng)';

  @override
  String get taxPolicyNote => 'Ghi chú / căn cứ pháp lý';

  @override
  String get taxPolicyFormInvalid =>
      'Vui lòng nhập đủ các số tiền, hệ số và thuế suất.';

  @override
  String get minWageRegionLabel => 'Vùng lương tối thiểu';

  @override
  String minWageRegionOption(int region) {
    return 'Vùng $region';
  }

  @override
  String minWageRegionShort(int region) {
    return 'Vùng $region';
  }

  @override
  String get minWageRegionHelper =>
      'Dùng để tính trần lương đóng BHTN (20 × lương tối thiểu vùng). Thông số do quản trị hệ thống cập nhật.';

  @override
  String get payslipInsuranceBase => 'Lương đóng BHXH/BHYT';

  @override
  String get payslipFamilyDeduction => 'Giảm trừ gia cảnh';

  @override
  String get auditActTaxPolicyCreate => 'Thêm chính sách thuế / BH';

  @override
  String get auditActTaxPolicyUpdate => 'Sửa chính sách thuế / BH';

  @override
  String get auditActTaxPolicyDelete => 'Xoá chính sách thuế / BH';

  @override
  String get currencyVndSuffix => 'đ';

  @override
  String get multiplierSuffix => '×';

  @override
  String get adminTabHolidays => 'Ngày lễ mẫu';

  @override
  String get auditActHolidayCreate => 'Thêm ngày lễ';

  @override
  String get auditActHolidayUpdate => 'Sửa ngày lễ';

  @override
  String get auditActHolidayDelete => 'Xoá ngày lễ';

  @override
  String get auditActHolidayImport => 'Nhập ngày lễ từ Excel';

  @override
  String get auditActHolidayTemplateCreate => 'Thêm ngày lễ mẫu';

  @override
  String get auditActHolidayTemplateUpdate => 'Sửa ngày lễ mẫu';

  @override
  String get auditActHolidayTemplateDelete => 'Xoá ngày lễ mẫu';

  @override
  String get auditActWorkCalendarCreate => 'Thêm lịch làm việc';

  @override
  String get auditActWorkCalendarUpdate => 'Sửa lịch làm việc';

  @override
  String get auditActWorkCalendarDelete => 'Xoá lịch làm việc';

  @override
  String get calPrevYear => 'Năm trước';

  @override
  String get calNextYear => 'Năm sau';

  @override
  String get companySettingsGeneralTab => 'Chung';

  @override
  String get workCalendarTab => 'Lịch làm việc';

  @override
  String get workDayFull => 'Làm cả ngày';

  @override
  String get workDayHalf => 'Làm nửa ngày';

  @override
  String get workDayOff => 'Nghỉ';

  @override
  String get holidayTitle => 'Ngày lễ';

  @override
  String get holidayAdd => 'Thêm ngày lễ';

  @override
  String get holidayEdit => 'Sửa ngày lễ';

  @override
  String get holidayDate => 'Ngày';

  @override
  String get holidayName => 'Tên ngày lễ';

  @override
  String get holidayNameRequired => 'Cần nhập tên ngày lễ';

  @override
  String get holidayType => 'Loại';

  @override
  String get holidayTypeHoliday => 'Ngày lễ';

  @override
  String get holidayTypeCompensatory => 'Nghỉ bù';

  @override
  String get holidayTypeSwapWorkday => 'Làm bù';

  @override
  String get holidayTypeHolidayHint =>
      'Ngày nghỉ lễ / Tết. Tắt \"có lương\" để nhập ngày nghỉ hoán đổi.';

  @override
  String get holidayTypeCompensatoryHint =>
      'Nghỉ bù khi ngày lễ trùng ngày nghỉ hằng tuần.';

  @override
  String get holidayTypeSwapWorkdayHint =>
      'Ngày nghỉ hằng tuần chuyển thành ngày làm cả ngày (đổi lấy ngày nghỉ hoán đổi).';

  @override
  String get holidayPaid => 'Có lương';

  @override
  String get holidayUnpaid => 'Không lương';

  @override
  String get holidayPaidLabel => 'Hưởng lương';

  @override
  String get holidayPaidHint =>
      'Ngày có lương vẫn tính vào công chuẩn và biến HOLIDAY_DAYS.';

  @override
  String get holidayUsingTemplate => 'Đang dùng mẫu hệ thống';

  @override
  String get holidayCustomized => 'Công ty đã chỉnh';

  @override
  String get holidayTemplateHint =>
      'Năm này đang theo danh sách mẫu của hệ thống. Thêm, sửa hoặc xoá một ngày sẽ chép mẫu sang công ty, từ đó công ty tự quản lý năm này.';

  @override
  String get holidayCustomizedHint =>
      'Công ty tự quản lý danh sách năm này; thay đổi ở mẫu hệ thống không còn áp dụng.';

  @override
  String get holidayTemplateAdminHint =>
      'Danh sách mặc định cho mọi công ty. Công ty đã tự chỉnh năm nào thì giữ bản riêng của năm đó.';

  @override
  String get holidayEmpty => 'Chưa có ngày lễ trong năm này';

  @override
  String get rotationSkipHolidays =>
      'Bỏ qua ngày lễ (không xếp ca vào ngày nghỉ lễ)';

  @override
  String get rotationSkipRestDays =>
      'Bỏ qua ngày nghỉ theo lịch làm việc (không tính vào chuỗi ca)';

  @override
  String get standardDaysFromCalendar => 'Công chuẩn theo lịch làm việc';

  @override
  String get standardDaysFromCalendarHint =>
      'Đếm ngày làm trong kỳ theo lịch tuần của phòng ban (nửa ngày = 0,5), ngày lễ có lương vẫn tính. Tắt để dùng số cố định.';

  @override
  String get workCalendarWeekTitle => 'Lịch làm việc trong tuần';

  @override
  String get workCalendarWeekHint =>
      'Phòng ban chưa gán lịch dùng lịch của phòng cha, rồi đến lịch mặc định.';

  @override
  String get workCalendarDefaultName => 'Lịch mặc định';

  @override
  String get workCalendarDefaultHint =>
      'Áp cho mọi phòng ban chưa gán lịch riêng';

  @override
  String get workCalendarNoDepartments => 'Chưa gán phòng ban nào';

  @override
  String get workCalendarAdd => 'Thêm lịch';

  @override
  String get workCalendarEdit => 'Sửa lịch';

  @override
  String get workCalendarName => 'Tên lịch';

  @override
  String get workCalendarNameRequired => 'Cần nhập tên lịch';

  @override
  String get workCalendarPatternHint =>
      'Bấm vào từng ngày để đổi: cả ngày → nửa ngày → nghỉ.';

  @override
  String get workCalendarDepartments => 'Phòng ban áp dụng';

  @override
  String get workCalendarDepartmentsHint =>
      'Phòng con chưa gán lịch sẽ dùng theo.';

  @override
  String get workCalendarDeptHasOther =>
      'Đang dùng lịch khác — chọn sẽ chuyển sang lịch này';

  @override
  String get permModuleCalendar => 'Lịch làm việc';

  @override
  String get permUiCalendarView => 'Mở tab Lịch làm việc trong Cài đặt công ty';

  @override
  String get permUiCalendarManage => 'Thêm / sửa ngày lễ và lịch tuần';

  @override
  String get permDescCalendarView => 'Xem ngày lễ và lịch làm việc tuần';

  @override
  String get permDescCalendarManage =>
      'Sửa ngày lễ, nhập Excel, sửa lịch tuần của công ty và phòng ban';

  @override
  String holidayDeleteConfirm(String name, String date) {
    return 'Xoá ngày lễ \"$name\" ($date)?';
  }

  @override
  String workCalendarDeleteConfirm(String name) {
    return 'Xoá lịch \"$name\"? Phòng ban đang dùng sẽ quay về lịch của phòng cha / mặc định.';
  }

  @override
  String workCalendarWeekDays(String days) {
    return '$days công / tuần';
  }

  @override
  String get orgChartTitle => 'Sơ đồ tổ chức';

  @override
  String get orgChartByPerson => 'Theo người';

  @override
  String get orgChartByDepartment => 'Theo phòng ban';

  @override
  String get orgChartSearch => 'Tìm theo tên hoặc mã NV';

  @override
  String orgChartPeopleCount(int count) {
    return '$count người';
  }

  @override
  String orgChartManagerOf(String name) {
    return 'Quản lý: $name';
  }

  @override
  String orgChartReports(int count) {
    return '$count cấp dưới';
  }

  @override
  String get orgChartDepartmentHead => 'Trưởng phòng';

  @override
  String get teamApprovalsTitle => 'Duyệt cho nhóm';

  @override
  String get teamApprovalsHint =>
      'Đơn của nhân viên bạn quản lý trực tiếp. Bạn duyệt trước, sau đó HR duyệt cuối; từ chối thì đơn kết thúc luôn.';

  @override
  String get teamApprovalsApproveTitle => 'Duyệt đơn (bước quản lý)';

  @override
  String get teamApprovalsRejectTitle => 'Từ chối đơn';

  @override
  String get teamApprovalsApproved => 'Đã duyệt, đơn chuyển cho HR';

  @override
  String get teamApprovalsRejected => 'Đã từ chối đơn';

  @override
  String get teamApprovalsDisabled =>
      'Công ty đang duyệt theo quyền, không có bước quản lý trực tiếp.';

  @override
  String get teamApprovalsNoReports => 'Bạn chưa là quản lý trực tiếp của ai.';

  @override
  String teamApprovalsEmpty(int count) {
    return 'Không có đơn nào chờ bạn ($count người dưới quyền).';
  }

  @override
  String teamApprovalsMinutes(int minutes) {
    return '$minutes phút';
  }

  @override
  String get approvalModeTitle => 'Người duyệt đơn';

  @override
  String get approvalModeLabel => 'Đơn nghỉ, đơn sửa công, đổi ca do ai duyệt';

  @override
  String get approvalModePermission =>
      'Người có quyền duyệt (theo phạm vi phòng ban)';

  @override
  String get approvalModeManagerThenHr =>
      'Quản lý trực tiếp duyệt trước, rồi HR';

  @override
  String get approvalModeHelper =>
      'Khi bật, nhân viên có quản lý trực tiếp thì quản lý duyệt trước ở màn \"Duyệt cho nhóm\"; HR chỉ duyệt cuối được sau đó. Nhân viên chưa có quản lý vẫn duyệt như cũ.';

  @override
  String get directManager => 'Quản lý trực tiếp';

  @override
  String get directManagerNone => 'Không có';

  @override
  String get jobChangeHire => 'Tuyển mới';

  @override
  String get jobChangeTransfer => 'Chuyển phòng ban';

  @override
  String get jobChangePromotion => 'Đổi chức vụ';

  @override
  String get jobChangeSalary => 'Đổi bậc lương';

  @override
  String get jobChangeManager => 'Đổi quản lý';

  @override
  String get jobChangeOther => 'Khác';

  @override
  String get jobHistoryTitle => 'Quá trình công tác';

  @override
  String get jobHistoryAdd => 'Thêm mốc';

  @override
  String get jobHistoryDepartmentDeleted => 'đã xoá';

  @override
  String get empGradeEffectiveFrom => 'Áp dụng từ ngày';

  @override
  String get jobHistoryHint =>
      'Mỗi mốc là phòng ban, chức vụ, bậc lương và quản lý áp dụng từ ngày hiệu lực. Mốc ngày tương lai tự áp dụng khi tới ngày; bảng lương dùng mốc hiệu lực ở cuối kỳ.';

  @override
  String get jobHistoryDeleteConfirm => 'Xoá mốc chưa tới ngày này?';

  @override
  String get jobHistoryCurrent => 'Hiện tại';

  @override
  String get jobHistoryUpcoming => 'Sắp áp dụng';

  @override
  String jobHistoryBy(String name) {
    return 'Người ghi: $name';
  }

  @override
  String get jobHistoryChangeType => 'Loại thay đổi';

  @override
  String get auditActJobHistoryCreate => 'Ghi quá trình công tác';

  @override
  String get auditActJobHistoryDelete => 'Xoá mốc công tác';

  @override
  String get auditActManagerApprove => 'Quản lý trực tiếp duyệt';

  @override
  String get auditActManagerReject => 'Quản lý trực tiếp từ chối';

  @override
  String get contractsTitle => 'Hợp đồng lao động';

  @override
  String get contractNo => 'Số hợp đồng';

  @override
  String get contractType => 'Loại hợp đồng';

  @override
  String get contractTypeProbation => 'Thử việc';

  @override
  String get contractTypeFixedTerm => 'Xác định thời hạn';

  @override
  String get contractTypeIndefinite => 'Không xác định thời hạn';

  @override
  String get contractTypeSeasonal => 'Thời vụ';

  @override
  String get contractTypeService => 'Cộng tác / dịch vụ';

  @override
  String get contractStatusDraft => 'Nháp';

  @override
  String get contractStatusActive => 'Hiệu lực';

  @override
  String get contractStatusExpired => 'Hết hạn';

  @override
  String get contractStatusTerminated => 'Chấm dứt';

  @override
  String get contractNeedsRenewal => 'Cần gia hạn';

  @override
  String contractRenewalBanner(int count) {
    return '$count hợp đồng sắp hết hạn hoặc đã quá hạn mà chưa có hợp đồng nối tiếp — bấm để xem';
  }

  @override
  String get contractSignDate => 'Ngày ký';

  @override
  String get contractStartDate => 'Ngày hiệu lực';

  @override
  String get contractEndDate => 'Ngày kết thúc';

  @override
  String get contractBaseSalary => 'Lương cơ bản';

  @override
  String get contractInsuranceSalary => 'Lương đóng BH';

  @override
  String get contractInsuranceSalaryHint => 'Trống = lương + phụ cấp đóng BH';

  @override
  String get contractPositionTitle => 'Chức danh';

  @override
  String get contractCurrentSalary => 'Lương đang áp dụng';

  @override
  String get contractAllowances => 'Phụ cấp';

  @override
  String get contractAllowanceAdd => 'Thêm phụ cấp';

  @override
  String get contractAllowanceCode => 'Mã';

  @override
  String get contractAllowanceName => 'Tên phụ cấp';

  @override
  String get contractAllowanceAmount => 'Số tiền';

  @override
  String get contractAllowanceInsurable => 'Đóng BH';

  @override
  String get contractAllowanceTaxable => 'Chịu thuế';

  @override
  String get contractAllowanceNonTaxable => 'Không chịu thuế';

  @override
  String get contractAllowanceCodeHint =>
      'Mã gồm A–Z, 0–9, _ — dùng trong công thức lương là ALLOWANCE_<mã>';

  @override
  String get contractAppendices => 'Phụ lục';

  @override
  String get contractAppendixAdd => 'Thêm phụ lục';

  @override
  String get contractAppendixEdit => 'Sửa phụ lục';

  @override
  String get contractAppendixNo => 'Số phụ lục';

  @override
  String contractAppendixCount(int count) {
    return '$count phụ lục';
  }

  @override
  String get contractAppendixKeepHint =>
      'Ô để trống giữ nguyên giá trị trước đó. Lương mới áp dụng từ ngày hiệu lực; kỳ lương có ngày đổi được tính bình quân theo công chuẩn.';

  @override
  String get contractAppendixOverridesAllowances =>
      'Thay bộ phụ cấp từ ngày này';

  @override
  String contractEffectiveFrom(String date) {
    return 'từ $date';
  }

  @override
  String get contractAdd => 'Thêm hợp đồng';

  @override
  String get contractEdit => 'Sửa hợp đồng';

  @override
  String get contractActivate => 'Kích hoạt';

  @override
  String contractActivateConfirm(String no) {
    return 'Kích hoạt hợp đồng $no? Lương HĐ của nhân viên sẽ theo hợp đồng này.';
  }

  @override
  String get contractTerminate => 'Chấm dứt';

  @override
  String contractTerminateTitle(String no) {
    return 'Chấm dứt hợp đồng $no';
  }

  @override
  String get contractTerminationDate => 'Ngày chấm dứt (ngày làm việc cuối)';

  @override
  String contractDeleteConfirm(String no) {
    return 'Xoá hợp đồng $no? Kỳ lương chưa duyệt sẽ không còn tính theo hợp đồng này.';
  }

  @override
  String contractAppendixDeleteConfirm(String no) {
    return 'Xoá phụ lục $no?';
  }

  @override
  String contractDaysLeft(int days) {
    return 'Còn $days ngày';
  }

  @override
  String contractOverdue(int days) {
    return 'Quá hạn $days ngày';
  }

  @override
  String get contractNoEnd => 'Không thời hạn';

  @override
  String get contractEmpty => 'Chưa có hợp đồng nào';

  @override
  String get contractSearchHint => 'Tìm số HĐ, tên, mã NV, phòng ban';

  @override
  String get contractSaved => 'Đã lưu hợp đồng';

  @override
  String get contractRequiredFields => 'Điền đủ các ô có dấu *';

  @override
  String get dashboardRisksContractExpiring => 'Hợp đồng cần gia hạn';

  @override
  String get companyContractWarningDays => 'Báo trước hợp đồng hết hạn (ngày)';

  @override
  String get companyContractWarningDaysHelper =>
      'Hợp đồng còn ít ngày hơn số này hiện ở \"Cần gia hạn\" và Tổng quan; HR nhận thông báo khi còn đúng số ngày này, 7 ngày và ngày cuối.';

  @override
  String get permModuleContract => 'Hợp đồng lao động';

  @override
  String get permUiContractView =>
      'Mở màn Hợp đồng, thấy cảnh báo hợp đồng hết hạn ở Tổng quan';

  @override
  String get permUiContractEdit =>
      'Thêm / sửa / kích hoạt / chấm dứt hợp đồng, phụ lục, nhập Excel';

  @override
  String get permUiContractDelete => 'Xoá hợp đồng';

  @override
  String get permDescContractView =>
      'Xem hợp đồng lao động, phụ lục, phụ cấp (theo phạm vi phòng ban)';

  @override
  String get permDescContractEdit =>
      'Tạo / sửa hợp đồng và phụ lục; lương hợp đồng dùng cho bảng lương';

  @override
  String get permDescContractDelete => 'Xoá hợp đồng lao động';

  @override
  String get auditActContractCreate => 'Tạo hợp đồng';

  @override
  String get auditActContractUpdate => 'Sửa hợp đồng';

  @override
  String get auditActContractActivate => 'Kích hoạt hợp đồng';

  @override
  String get auditActContractTerminate => 'Chấm dứt hợp đồng';

  @override
  String get auditActContractDelete => 'Xoá hợp đồng';

  @override
  String get auditActContractAppendixCreate => 'Thêm phụ lục hợp đồng';

  @override
  String get auditActContractAppendixUpdate => 'Sửa phụ lục hợp đồng';

  @override
  String get auditActContractAppendixDelete => 'Xoá phụ lục hợp đồng';

  @override
  String get auditActContractImport => 'Nhập hợp đồng từ Excel';

  @override
  String get permUiEmployeeSensitiveView =>
      'Xem đủ CCCD, số tài khoản, MST, số sổ BHXH (không có thì hiện dạng ****1234)';

  @override
  String get permDescEmployeeSensitiveView =>
      'Xem dữ liệu nhạy cảm của nhân viên';

  @override
  String get taxInsuranceInfo => 'Thuế & bảo hiểm';

  @override
  String get empTaxCode => 'Mã số thuế cá nhân';

  @override
  String get empSocialInsuranceNo => 'Số sổ BHXH';

  @override
  String get empHealthInsurancePlace => 'Nơi đăng ký KCB ban đầu';

  @override
  String get empInsuranceJoinDate => 'Ngày tham gia bảo hiểm';

  @override
  String get sensitiveMaskedHint =>
      'Một số trường đang che vì bạn không có quyền xem dữ liệu nhạy cảm. Để nguyên thì giữ giá trị cũ, nhập số mới thì ghi đè.';

  @override
  String get dependentsTitle => 'Người phụ thuộc';

  @override
  String get dependentsHint =>
      'Giảm trừ gia cảnh tính theo tháng của kỳ lương. Người \"Chưa đăng ký\" không được giảm trừ.';

  @override
  String get dependentAdd => 'Thêm người phụ thuộc';

  @override
  String get dependentEdit => 'Sửa người phụ thuộc';

  @override
  String get dependentEmpty => 'Chưa có người phụ thuộc';

  @override
  String get dependentName => 'Họ tên người phụ thuộc';

  @override
  String get dependentRelationship => 'Quan hệ';

  @override
  String get dependentRelChild => 'Con';

  @override
  String get dependentRelSpouse => 'Vợ / chồng';

  @override
  String get dependentRelParent => 'Cha / mẹ';

  @override
  String get dependentRelOther => 'Khác';

  @override
  String get dependentTaxCode => 'MST người phụ thuộc';

  @override
  String get dependentIdentityNo => 'CCCD / số định danh';

  @override
  String get dependentFrom => 'Giảm trừ từ tháng';

  @override
  String get dependentTo => 'Đến tháng';

  @override
  String get dependentNoEnd => 'chưa kết thúc';

  @override
  String get dependentPeriod => 'Giảm trừ';

  @override
  String get dependentMonthHint =>
      'Chọn ngày bất kỳ trong tháng; hệ thống tính theo cả tháng. Để trống \"Đến tháng\" nếu chưa kết thúc.';

  @override
  String get dependentStatus => 'Trạng thái đăng ký';

  @override
  String get dependentStatusNotRegistered => 'Chưa đăng ký';

  @override
  String get dependentStatusPending => 'Đã nộp, chờ MST';

  @override
  String get dependentStatusRegistered => 'Đã đăng ký';

  @override
  String get dependentActiveNow => 'Đang giảm trừ';

  @override
  String get payslipEmployerInsurance => 'BH công ty đóng (BHXH / BHYT / BHTN)';

  @override
  String get employerInsuranceTitle => 'Tỷ lệ bảo hiểm công ty đóng';

  @override
  String get employerSocialPercent => 'BHXH (gồm TNLĐ-BNN)';

  @override
  String get employerHealthPercent => 'BHYT';

  @override
  String get employerUnemploymentPercent => 'BHTN';

  @override
  String get employerInsuranceHelper =>
      'Mặc định 17,5% / 3% / 1%. Tính trên lương đóng BH của phiếu lương, ra cột chi phí công ty ở báo cáo lương; không trừ vào lương nhân viên.';

  @override
  String get reportInsured => 'NV tham gia bảo hiểm';

  @override
  String get reportInsuredDesc =>
      'MST, số sổ BHXH, nơi KCB, ngày tham gia và lương đóng BH hiện hành';

  @override
  String get reportDependents => 'Người phụ thuộc';

  @override
  String get reportDependentsDesc =>
      'Người phụ thuộc giảm trừ gia cảnh, tháng bắt đầu / kết thúc, trạng thái đăng ký';

  @override
  String get auditActDependentCreate => 'Thêm người phụ thuộc';

  @override
  String get auditActDependentUpdate => 'Sửa người phụ thuộc';

  @override
  String get auditActDependentDelete => 'Xoá người phụ thuộc';

  @override
  String payslipDependents(int count) {
    return '$count người phụ thuộc';
  }

  @override
  String dependentDeleteConfirm(String name) {
    return 'Xoá người phụ thuộc $name? Kỳ lương tính lại sau đó sẽ không còn giảm trừ cho người này.';
  }

  @override
  String get docScreenTitle => 'Tài liệu nhân sự';

  @override
  String get docTitleDialog => 'Tài liệu';

  @override
  String get docMyTitle => 'Tài liệu của tôi';

  @override
  String get docStatusPending => 'Chờ duyệt';

  @override
  String get docStatusApproved => 'Đã duyệt';

  @override
  String get docStatusRejected => 'Bị từ chối';

  @override
  String get docExpired => 'Đã hết hạn';

  @override
  String docExpiresInDays(int days) {
    return 'Còn $days ngày';
  }

  @override
  String get docExpiresOn => 'Hết hạn';

  @override
  String get docIssuedOn => 'Ngày cấp';

  @override
  String get docContract => 'Hợp đồng';

  @override
  String get docNoContract => 'Không gắn hợp đồng';

  @override
  String get docReviewNote => 'Ghi chú duyệt';

  @override
  String get docDownload => 'Tải về';

  @override
  String docDownloaded(String name) {
    return 'Đã tải $name';
  }

  @override
  String get docUpload => 'Tải lên tài liệu';

  @override
  String get docSubmit => 'Gửi bổ sung';

  @override
  String get docSubmitted => 'Đã gửi, chờ nhân sự duyệt';

  @override
  String get docEdit => 'Sửa thông tin tài liệu';

  @override
  String get docType => 'Loại tài liệu';

  @override
  String get docTitle => 'Tiêu đề / số giấy tờ';

  @override
  String get docNoFile => 'Chưa chọn file';

  @override
  String get docChooseFile => 'Chọn file';

  @override
  String get docFileHint =>
      'PDF, ảnh (JPG, PNG, WEBP) hoặc Word, tối đa 10 MB. Trên điện thoại chỉ chọn được ảnh.';

  @override
  String get docSelfHint =>
      'Tài liệu bạn gửi cần nhân sự duyệt mới được tính là đã nộp. Bản đang chờ duyệt có thể rút lại.';

  @override
  String get docEmpty => 'Chưa có tài liệu';

  @override
  String docMissingRequired(String types) {
    return 'Còn thiếu: $types';
  }

  @override
  String docDeleteConfirm(String name) {
    return 'Xoá tài liệu $name? Có thể khôi phục từ cơ sở dữ liệu nếu cần.';
  }

  @override
  String get docTabExpiring => 'Sắp hết hạn';

  @override
  String get docTabMissing => 'Thiếu bắt buộc';

  @override
  String get docTabPending => 'Chờ duyệt';

  @override
  String get docTabTypes => 'Loại tài liệu';

  @override
  String get docExpiringHint =>
      'Bản mới nhất của mỗi loại sẽ hết hạn trong số ngày báo trước của công ty (cài đặt cùng hợp đồng) hoặc đã hết hạn.';

  @override
  String get docExpiringEmpty => 'Không có tài liệu sắp hết hạn';

  @override
  String get docMissingEmpty => 'Nhân viên đã đủ tài liệu bắt buộc';

  @override
  String get docPendingEmpty => 'Không có tài liệu chờ duyệt';

  @override
  String get docTypeEmpty => 'Chưa có loại tài liệu';

  @override
  String get docTypeAdd => 'Thêm loại tài liệu';

  @override
  String get docTypeEdit => 'Sửa loại tài liệu';

  @override
  String get docTypeCode => 'Mã';

  @override
  String get docTypeName => 'Tên loại';

  @override
  String get docTypeOrder => 'Thứ tự';

  @override
  String get docTypeRequired => 'Bắt buộc';

  @override
  String get docTypeRequiredHint =>
      'Nhân viên thiếu loại này sẽ nằm trong danh sách thiếu';

  @override
  String get docTypeHasExpiry => 'Có hạn dùng';

  @override
  String get docTypeHasExpiryHint =>
      'Bắt buộc nhập ngày hết hạn và cảnh báo khi sắp hết hạn';

  @override
  String docTypeDeleteConfirm(String name) {
    return 'Xoá loại tài liệu $name? Tài liệu đã tải lên vẫn giữ nguyên.';
  }

  @override
  String get dashboardRisksDocumentExpiring => 'Tài liệu sắp hết hạn';

  @override
  String get permUiEmployeeDocumentView =>
      'Xem tài liệu nhân sự, danh sách sắp hết hạn / thiếu';

  @override
  String get permUiEmployeeDocumentEdit =>
      'Tải lên, sửa, xoá, duyệt tài liệu; cấu hình loại tài liệu';

  @override
  String get permDescEmployeeDocumentView =>
      'Xem tài liệu nhân sự của nhân viên';

  @override
  String get permDescEmployeeDocumentEdit =>
      'Tải lên / sửa / xoá / duyệt tài liệu nhân sự, cấu hình loại tài liệu';

  @override
  String get auditActDocumentTypeCreate => 'Thêm loại tài liệu';

  @override
  String get auditActDocumentTypeUpdate => 'Sửa loại tài liệu';

  @override
  String get auditActDocumentTypeDelete => 'Xoá loại tài liệu';

  @override
  String get auditActDocumentUpload => 'Tải lên tài liệu';

  @override
  String get auditActDocumentUpdate => 'Sửa tài liệu';

  @override
  String get auditActDocumentDelete => 'Xoá tài liệu';

  @override
  String get auditActDocumentApprove => 'Duyệt tài liệu';

  @override
  String get auditActDocumentReject => 'Từ chối tài liệu';

  @override
  String get auditActDocumentView => 'Xem / tải tài liệu';

  @override
  String get appearanceTitle => 'Giao diện';

  @override
  String get appearanceHint =>
      'Chọn giao diện sáng, tối hoặc theo cài đặt của máy. Lưu trên máy này.';

  @override
  String get appearanceSystem => 'Theo máy';

  @override
  String get appearanceLight => 'Sáng';

  @override
  String get appearanceDark => 'Tối';

  @override
  String get excelColLeaveGrantDays => 'Số ngày phép';

  @override
  String get excelColLeaveGrantHours => 'Số giờ phép';

  @override
  String get permUiReportView => 'Hiển thị mục Báo cáo trên menu';

  @override
  String get permDescReportView =>
      'Xem và xuất báo cáo nhân sự (mỗi báo cáo còn cần quyền xem module tương ứng)';

  @override
  String get navGroupSelf => 'Của tôi';

  @override
  String get navGroupRequests => 'Đơn từ & phê duyệt';

  @override
  String get navGroupHr => 'Nhân sự';

  @override
  String get navGroupTime => 'Ca & chấm công';

  @override
  String get navGroupPayReports => 'Lương & báo cáo';

  @override
  String get navGroupSystem => 'Cài đặt & hệ thống';

  @override
  String get navImportExport => 'Import / Export';

  @override
  String get userResetPasswordTitle => 'Đặt lại mật khẩu';

  @override
  String userResetPasswordConfirm(String name) {
    return 'Cấp mật khẩu tạm mới cho $name? Mật khẩu hiện tại hết hiệu lực, các phiên đăng nhập bị đăng xuất.';
  }

  @override
  String get userResetPasswordDoneTitle => 'Mật khẩu tạm';

  @override
  String userResetPasswordDoneHint(String name) {
    return 'Gửi mật khẩu này cho $name. Mật khẩu chỉ hiện một lần; người dùng phải đổi khi đăng nhập.';
  }

  @override
  String get userInitialPasswordsButton => 'Xuất mật khẩu tạm';

  @override
  String get userInitialPasswordsTitle => 'Xuất mật khẩu tạm';

  @override
  String get userInitialPasswordsConfirm =>
      'Cấp mật khẩu tạm mới cho mọi tài khoản trong phạm vi của bạn còn chưa đổi mật khẩu lần đầu (vd. vừa nhập từ Excel) và tải về file Excel để phát cho nhân viên. Mật khẩu tạm cấp trước đó sẽ hết hiệu lực.';

  @override
  String get auditActUserResetPassword => 'Đặt lại mật khẩu tài khoản';

  @override
  String get auditActUserIssueInitialPasswords => 'Xuất mật khẩu tạm';

  @override
  String get auditActProfileEditApprove => 'Duyệt yêu cầu sửa hồ sơ';

  @override
  String get auditActProfileEditReject => 'Từ chối yêu cầu sửa hồ sơ';

  @override
  String get excelDownloadTemplate => 'Tải file mẫu';

  @override
  String get excelDownloadTemplateHint =>
      'File Excel trống đúng các cột cần nhập, kèm sheet Hướng dẫn và ví dụ cho từng cột';

  @override
  String get excelTemplateIntro =>
      'Lần đầu nhập dữ liệu? Tải file mẫu, điền theo sheet Hướng dẫn rồi chọn file ở dưới.';

  @override
  String get companyPlan => 'Trạng thái sử dụng';

  @override
  String get companyPlanActive => 'Đang sử dụng';

  @override
  String get companyPlanTrial => 'Dùng thử';

  @override
  String get companyTrialExpiresAt => 'Hết hạn dùng thử';

  @override
  String companyTrialUntil(String date) {
    return 'Dùng thử đến $date';
  }

  @override
  String companyTrialExpiredOn(String date) {
    return 'Hết hạn dùng thử $date';
  }

  @override
  String get editCompany => 'Sửa công ty';

  @override
  String get companyCodeRule =>
      '2–12 ký tự chữ hoa / số, bắt đầu bằng chữ. Là tiền tố mã nhân viên (VD: TH → TH00001), không đổi được sau khi tạo.';

  @override
  String get companyCodeInvalid =>
      'Mã công ty 2–12 ký tự chữ hoa / số, bắt đầu bằng chữ';

  @override
  String get companyCodeLocked =>
      'Mã công ty là tiền tố mã nhân viên nên không đổi được';

  @override
  String get emailDomain => 'Đuôi email';

  @override
  String get emailDomainExample => 'VD: th.com';

  @override
  String get emailDomainInvalid => 'Đuôi email không hợp lệ (VD: th.com)';

  @override
  String get emailDomainChangeRule =>
      'Mọi tài khoản trong công ty phải dùng đuôi này. Chỉ đổi được khi không còn tài khoản dùng đuôi cũ.';

  @override
  String emailDomainMismatch(String domain) {
    return 'Email phải có dạng tên@$domain (VD: an.nguyen@$domain)';
  }

  @override
  String emailDomainHint(String domain) {
    return 'VD: ten@$domain';
  }

  @override
  String get shiftRegMenu => 'Đăng ký lịch';

  @override
  String get shiftRegTab => 'Đăng ký lịch';

  @override
  String get shiftRegSettingEnabled => 'Cho nhân viên đăng ký lịch làm việc';

  @override
  String get shiftRegSettingHelper =>
      'Hiện menu \"Đăng ký lịch\" cho nhân viên.';

  @override
  String get shiftRegTabHelper =>
      'Mở đợt cho nhân viên tự đăng ký ngày làm và khung giờ; duyệt theo ngày để tạo phân ca.';

  @override
  String get shiftRegCreate => 'Tạo đợt đăng ký';

  @override
  String get shiftRegEdit => 'Sửa đợt đăng ký';

  @override
  String get shiftRegEmpty => 'Chưa có đợt đăng ký nào';

  @override
  String get shiftRegStatusDraft => 'Nháp';

  @override
  String get shiftRegStatusOpen => 'Đang mở';

  @override
  String get shiftRegStatusClosed => 'Đã đóng';

  @override
  String get shiftRegOpen => 'Mở đăng ký';

  @override
  String get shiftRegReopen => 'Mở lại';

  @override
  String get shiftRegClose => 'Đóng';

  @override
  String get shiftRegOpened => 'Đã mở đợt đăng ký';

  @override
  String get shiftRegClosed => 'Đã đóng đợt đăng ký';

  @override
  String get shiftRegDeleteTitle => 'Xoá đợt đăng ký';

  @override
  String shiftRegDeleteConfirm(String name) {
    return 'Xoá đợt \"$name\" và các đăng ký trong đợt?';
  }

  @override
  String get shiftRegDeleted => 'Đã xoá đợt';

  @override
  String shiftRegDeadline(String time) {
    return 'Hạn chót $time';
  }

  @override
  String get shiftRegNoDeadline => 'Không hạn chót';

  @override
  String get shiftRegDeadlineLabel => 'Hạn chót — tới giờ tự đóng';

  @override
  String shiftRegRegistered(int count, int total) {
    return '$count / $total người đã đăng ký';
  }

  @override
  String get shiftRegName => 'Tên đợt';

  @override
  String get shiftRegRange => 'Khoảng ngày';

  @override
  String get shiftRegPresetNextWeek => 'Tuần sau';

  @override
  String get shiftRegPresetNext2Weeks => '2 tuần tới';

  @override
  String get shiftRegPresetNextMonth => 'Tháng sau';

  @override
  String get shiftRegPresetCustom => 'Tự chọn';

  @override
  String get shiftRegLimits => 'Giới hạn (không bắt buộc)';

  @override
  String get shiftRegEarliest => 'Khung giờ từ (HH:mm)';

  @override
  String get shiftRegLatest => 'Khung giờ đến (HH:mm)';

  @override
  String get shiftRegMinHours => 'Mỗi khung ít nhất (giờ)';

  @override
  String get shiftRegMaxHours => 'Mỗi khung tối đa (giờ)';

  @override
  String get shiftRegMinDays => 'Mỗi người ít nhất (ngày)';

  @override
  String get shiftRegNeededPerDay => 'Cần mỗi ngày (người)';

  @override
  String get shiftRegFormHelper =>
      'Chỉ nhân viên thuộc phòng ban đã chọn (gồm phòng con) được đăng ký. Mở đợt sẽ gửi thông báo cho họ. Giới hạn giờ chỉ áp cho giờ tuỳ chỉnh.';

  @override
  String get shiftRegFormRequired =>
      'Nhập tên đợt, khoảng ngày và chọn phòng ban';

  @override
  String get shiftRegSaveDraft => 'Lưu nháp';

  @override
  String get shiftRegSaveOpen => 'Lưu và mở đăng ký';

  @override
  String get shiftRegBoardHelper =>
      'Bấm ô chờ duyệt để duyệt / đổi giờ / từ chối; bấm ngày để xem số người theo giờ.';

  @override
  String get shiftRegBoardEmpty => 'Chưa có nhân viên trong đợt';

  @override
  String shiftRegPeople(int count) {
    return '$count người';
  }

  @override
  String shiftRegPeopleNeed(int count, int need) {
    return '$count / cần $need';
  }

  @override
  String shiftRegApproveDay(int count) {
    return 'Duyệt ($count)';
  }

  @override
  String shiftRegApprovedCount(int count) {
    return 'Đã duyệt $count đăng ký → phân ca';
  }

  @override
  String shiftRegSkippedTitle(int count) {
    return '$count đăng ký chưa duyệt được:';
  }

  @override
  String get shiftRegRejectedOne => 'Đã từ chối đăng ký';

  @override
  String get shiftRegAnyPickTitle => 'Chọn ca cho người rảnh cả ngày';

  @override
  String get shiftRegSkipAny => 'Bỏ qua họ';

  @override
  String get shiftRegShift => 'Ca';

  @override
  String get shiftRegKeep => 'Theo đăng ký';

  @override
  String shiftRegRegisteredAs(String slot) {
    return 'Đã đăng ký: $slot';
  }

  @override
  String get shiftRegKindShift => 'Ca có sẵn';

  @override
  String get shiftRegKindCustom => 'Giờ tuỳ chỉnh';

  @override
  String get shiftRegKindAny => 'Rảnh cả ngày';

  @override
  String get shiftRegAnyShort => 'Rảnh cả ngày';

  @override
  String get shiftRegAnyTime => 'Rảnh cả ngày — xếp ca nào cũng được';

  @override
  String get shiftRegAnyHelper => 'Quản lý sẽ chọn ca cho bạn khi xếp lịch.';

  @override
  String shiftRegDaysOf(int days, int min) {
    return 'mới $days/$min ngày';
  }

  @override
  String shiftRegChartTitle(String day) {
    return '$day — số người theo giờ';
  }

  @override
  String get shiftRegChartHelper => 'Người rảnh cả ngày được tính vào mọi giờ.';

  @override
  String shiftRegChartNeedHelper(int need) {
    return 'Cột đỏ: giờ có ít hơn $need người. Người rảnh cả ngày được tính vào mọi giờ.';
  }

  @override
  String get shiftRegNoOpenRound =>
      'Hiện không có đợt đăng ký lịch nào dành cho bạn';

  @override
  String get shiftRegRound => 'Đợt đăng ký';

  @override
  String shiftRegWindow(String from, String to) {
    return 'Khung giờ $from–$to';
  }

  @override
  String get shiftRegClosedHint => 'Đợt đã đóng — chỉ xem được.';

  @override
  String get shiftRegNotWorking => 'Không làm';

  @override
  String get shiftRegAddSlot => 'Thêm khung 2';

  @override
  String shiftRegHours(String hours) {
    return '$hours giờ';
  }

  @override
  String shiftRegTotals(int days, String hours) {
    return '$days ngày · $hours giờ';
  }

  @override
  String shiftRegMinDaysHint(int days) {
    return 'Cần ít nhất $days ngày';
  }

  @override
  String get shiftRegSubmit => 'Gửi đăng ký';

  @override
  String get shiftRegUpdate => 'Cập nhật đăng ký';

  @override
  String get shiftRegSaved => 'Đã gửi đăng ký';

  @override
  String get shiftRegPickShift => 'Chọn ca';

  @override
  String get shiftRegTooManySlots => 'Tối đa 2 khung mỗi ngày';

  @override
  String get shiftRegAnyAlone => '\"Rảnh cả ngày\" không đi kèm khung khác';

  @override
  String get shiftRegOverlap => 'Các khung giờ bị chồng nhau';

  @override
  String get shiftRegInvalidTime => 'Giờ không hợp lệ';

  @override
  String get permUiShiftRegistrationSelf =>
      'Menu Đăng ký lịch (khi công ty bật)';

  @override
  String get permDescShiftRegistrationSelf =>
      'Tự đăng ký ngày làm và khung giờ trong đợt đang mở';

  @override
  String get permUiShiftRegistrationManage => 'Tab Đăng ký lịch ở Ca làm';

  @override
  String get permDescShiftRegistrationManage =>
      'Tạo / mở / đóng đợt đăng ký lịch, duyệt đăng ký thành phân ca';

  @override
  String get auditActShiftRegRoundCreate => 'Tạo đợt đăng ký lịch';

  @override
  String get auditActShiftRegRoundUpdate => 'Sửa đợt đăng ký lịch';

  @override
  String get auditActShiftRegRoundDelete => 'Xoá đợt đăng ký lịch';

  @override
  String get auditActShiftRegRoundOpen => 'Mở đợt đăng ký lịch';

  @override
  String get auditActShiftRegRoundClose => 'Đóng đợt đăng ký lịch';

  @override
  String get auditActShiftRegSubmit => 'Gửi đăng ký lịch';

  @override
  String get auditActShiftRegApprove => 'Duyệt đăng ký lịch → phân ca';

  @override
  String get auditActShiftRegReject => 'Từ chối đăng ký lịch';

  @override
  String get companyFeaturesTitle => 'Tính năng';

  @override
  String get companyFeaturesHelper =>
      'Tắt tính năng nào thì công ty không dùng được tính năng đó (menu, nút ẩn; API bị chặn; dữ liệu cũ giữ nguyên). Có hiệu lực ngay. Nhân viên, phòng ban, phân quyền, cài đặt, nhật ký luôn có.';

  @override
  String companyFeatureNeeds(String name) {
    return 'Cần $name';
  }

  @override
  String get auditActCompanyFeatures => 'Đổi tính năng công ty';

  @override
  String get featureGroupAttendance => 'Chấm công';

  @override
  String get featureGroupShift => 'Ca làm & lịch';

  @override
  String get featureGroupLeave => 'Nghỉ phép';

  @override
  String get featureGroupPayroll => 'Tính lương';

  @override
  String get featureGroupContract => 'Hợp đồng & tài liệu';

  @override
  String get featureGroupOrg => 'Tổ chức & hiệu suất';

  @override
  String get featureGroupFlow => 'Quy trình & phê duyệt';

  @override
  String get featureGroupUtility => 'AI & tiện ích';

  @override
  String get excelGroupCore => 'Nhân sự & hệ thống';

  @override
  String get excelGroupKpiFlow => 'KPI & quy trình';

  @override
  String get featureGroupReport => 'Báo cáo & dữ liệu';

  @override
  String get featureAttSheet => 'Bảng công & duyệt công';

  @override
  String get featureAttSelf => 'Tự check-in / check-out';

  @override
  String get featureAttGeofence => 'Kiểm tra vị trí GPS';

  @override
  String get featureAttDevice => 'Gắn thiết bị chấm công';

  @override
  String get featureAttNoshift => 'Chấm công khi không có ca';

  @override
  String get featureAttRequest => 'Yêu cầu chấm công & tăng ca';

  @override
  String get featureShiftBasic => 'Ca làm & phân ca';

  @override
  String get featureShiftAdvanced => 'Ca linh hoạt, ca gãy, ca qua đêm';

  @override
  String get featureShiftRotation => 'Xoay ca';

  @override
  String get featureShiftSwap => 'Đổi / nhường ca';

  @override
  String get featureShiftRegistration => 'Đăng ký lịch làm việc';

  @override
  String get featureShiftReminder => 'Nhắc ca & nhắc chấm công';

  @override
  String get featureCalWorkcal => 'Lịch làm việc theo phòng ban';

  @override
  String get featureCalHoliday => 'Ngày lễ';

  @override
  String get featureLeaveBasic => 'Đơn nghỉ phép & duyệt';

  @override
  String get featureLeaveBalance => 'Quỹ phép & sổ trừ / hoàn';

  @override
  String get featureLeaveAccrual => 'Cộng phép tự động';

  @override
  String get featurePayBasic => 'Bảng lương & phiếu lương';

  @override
  String get featurePayFormula => 'Biến & công thức lương tuỳ biến';

  @override
  String get featurePayBand =>
      'Tính lương theo khung giờ (khung giờ trong bậc lương theo giờ, đơn giá theo khung)';

  @override
  String get featurePayTaxIns => 'Thuế TNCN & bảo hiểm';

  @override
  String get featurePayDependent => 'Người phụ thuộc, MST, sổ BHXH';

  @override
  String get featurePayEmployerCost => 'Bảo hiểm công ty đóng & tổng chi phí';

  @override
  String get featureHrContract => 'Hợp đồng lao động & phụ lục';

  @override
  String get featureHrContractAlert => 'Cảnh báo hợp đồng sắp hết hạn';

  @override
  String get featureHrDocument => 'Tài liệu nhân sự';

  @override
  String get featureHrDocumentAlert => 'Cảnh báo tài liệu hết hạn / thiếu';

  @override
  String get featureHrOrgchart => 'Sơ đồ tổ chức & quản lý trực tiếp';

  @override
  String get featureHrJobhistory => 'Quá trình công tác';

  @override
  String get featureHrManagerApproval => 'Duyệt 2 cấp (quản lý → nhân sự)';

  @override
  String get featureRptOverview => 'Báo cáo nhân sự & chấm công';

  @override
  String get featureRptPayroll => 'Báo cáo lương';

  @override
  String get featureRptInsurance => 'Báo cáo bảo hiểm & người phụ thuộc';

  @override
  String get featureAiPack =>
      'Gói cho AI (xuất gói ngữ cảnh, nhập lại kết quả AI trả về)';

  @override
  String get featureDataExcel => 'Nhập / xuất Excel';

  @override
  String attendanceDayOffsetTooltip(String days) {
    return 'Lệch $days ngày so với ngày công';
  }

  @override
  String get freqMonthly => 'Hàng tháng';

  @override
  String get freqYearly => 'Hàng năm';

  @override
  String get scopeSystemLabel => 'Hệ thống';

  @override
  String get pasteMapsLink => 'Dán link Google Maps';

  @override
  String get mapsLinkTitle => 'Lấy tọa độ từ link Google Maps';

  @override
  String get mapsLinkHint =>
      'Dán link Google Maps (kể cả link rút gọn maps.app.goo.gl) hoặc tọa độ dạng 10.77, 106.70';

  @override
  String get mapsLinkField => 'Link hoặc tọa độ';

  @override
  String get mapsLinkApply => 'Lấy tọa độ';

  @override
  String get mapsLinkPaste => 'Dán từ bộ nhớ tạm';

  @override
  String get mapsLinkNotFound => 'Không tìm thấy tọa độ trong nội dung này';

  @override
  String get roleSystemLocked =>
      'Vai trò Admin mặc định được khoá — không sửa quyền, đổi tên hay xoá được';

  @override
  String get roleSystemBadge => 'Hệ thống';

  @override
  String get navCheckInShort => 'Chấm công';

  @override
  String get navRequestsShort => 'Yêu cầu';

  @override
  String get navProfileShort => 'Cá nhân';

  @override
  String get commonPositions => 'Chức vụ chung';

  @override
  String get commonPositionsHint =>
      'Chức vụ chung dùng được ở mọi phòng ban (vd. Quản lý, Nhân viên); chức vụ riêng của phòng ban quản lý ở đây.';

  @override
  String get commonPositionsNote => 'Chức vụ chung — không thuộc phòng ban nào';

  @override
  String get regionalSettings => 'Khu vực & tiền tệ';

  @override
  String get currencyLabel => 'Tiền tệ';

  @override
  String get currencyHint =>
      'Đơn vị hiển thị số tiền (lương, chi phí, báo cáo). Không tự quy đổi các số đã nhập.';

  @override
  String get timezoneLabel => 'Múi giờ';

  @override
  String get timezoneHint =>
      'Chấm công, ca làm và ngày công tính theo giờ địa phương của công ty. Đổi múi giờ khi đã có dữ liệu chỉ áp dụng cho các ngày từ lúc đổi trở đi.';

  @override
  String empContractSalaryIn(String currency) {
    return 'Lương hợp đồng ($currency)';
  }

  @override
  String get attendanceLocationTitle => 'Vị trí chấm công';

  @override
  String get notificationsInboxTab => 'Hộp thư';

  @override
  String get notificationsSettingsTab => 'Cài đặt';

  @override
  String get notificationsMarkAllRead => 'Đánh dấu đã đọc hết';

  @override
  String get notificationsClearAll => 'Xoá tất cả';

  @override
  String get notificationsClearConfirm =>
      'Xoá toàn bộ thông báo? Thao tác này áp dụng cho mọi thiết bị của bạn.';

  @override
  String get notificationsSharedHint =>
      'Hộp thư và cài đặt dùng chung cho mọi thiết bị đăng nhập tài khoản này — thông báo đẩy ở máy nào cũng xem lại được ở hộp thư. Thông báo đẩy gửi tới mọi máy bạn đã bật thông báo; đăng xuất ở máy nào thì máy đó ngừng nhận.';

  @override
  String get notificationsSharedHintShort =>
      'Hộp thư dùng chung cho mọi thiết bị đăng nhập tài khoản này.';

  @override
  String get notificationsPushOn =>
      'Đang nhận thông báo đẩy trên các thiết bị đã bật';

  @override
  String get notificationsNoDevice =>
      'Chưa có thiết bị nào nhận thông báo đẩy — bật nhắc ca hoặc check-in / check-out ở dưới rồi lưu trên điện thoại.';

  @override
  String get checkInAlertTitle => 'Nhân viên check-in';

  @override
  String get checkInAlertDesc => 'Báo mỗi lần nhân viên bạn quản lý check-in.';

  @override
  String get checkOutAlertTitle => 'Nhân viên check-out';

  @override
  String get checkOutAlertDesc =>
      'Báo mỗi lần nhân viên bạn quản lý check-out.';

  @override
  String get lateAlertTitle => 'Nhân viên đi trễ';

  @override
  String get lateAlertDesc =>
      'Báo khi nhân viên bạn quản lý check-in trễ so với ca.';

  @override
  String get earlyLeaveAlertTitle => 'Nhân viên về sớm';

  @override
  String get earlyLeaveAlertDesc =>
      'Báo khi nhân viên bạn quản lý check-out sớm hơn giờ kết thúc ca.';

  @override
  String get absentAlertTitle => 'Nhân viên vắng mặt';

  @override
  String get absentAlertDesc =>
      'Báo khi nhân viên bạn quản lý quá giờ vào ca mà vẫn chưa check-in.';

  @override
  String get absentMinutesLabel => 'Báo sau khi quá giờ vào ca (phút)';

  @override
  String get absentMinutesInvalid => 'Nhập số phút từ 5 đến 120';

  @override
  String get missedCheckoutAlertTitle => 'Nhân viên quên check-out';

  @override
  String get missedCheckoutAlertDesc =>
      'Báo khi nhân viên bạn quản lý đã check-in nhưng quá giờ kết thúc ca mà vẫn chưa check-out.';

  @override
  String get missedCheckoutMinutesLabel =>
      'Báo sau khi quá giờ kết thúc ca (phút)';

  @override
  String get notificationsNothingToSet =>
      'Tài khoản này không gắn với nhân viên nên không có nhắc ca hay nhắc check-in / check-out. Mục báo nhân viên đi trễ / về sớm / vắng mặt / quên check-out chỉ hiện khi bạn là quản lý trực tiếp của ít nhất một nhân viên (đặt ở Nhân viên → Quản lý trực tiếp). Hộp thư thông báo vẫn nhận bình thường.';

  @override
  String get noShiftMaxSessionHours =>
      'Giờ tối đa của một lượt chấm (không ca)';

  @override
  String get noShiftMaxSessionHint =>
      'Quá số giờ này kể từ lúc chấm vào mà chưa chấm ra thì không chấm ra được nữa — lượt đó coi như không có check-out. Để trống = 24 giờ.';

  @override
  String get noShiftMaxCountedHours => 'Giờ tối đa được tính công mỗi lượt';

  @override
  String get noShiftMaxCountedHint =>
      'Chấm ra muộn hơn vẫn chỉ tính tối đa số giờ này (vd. 8 giờ, ra sau 11 giờ vẫn tính 8). Để trống = không giới hạn.';

  @override
  String get noShiftLimitInvalid => 'Giờ tối đa phiên 1–48, giờ tính công 1–24';

  @override
  String get workLocationsTitle => 'Địa điểm làm việc';

  @override
  String get workLocationLabel => 'Địa điểm làm việc';

  @override
  String get workLocationNone => 'Không gắn địa điểm';

  @override
  String get workLocationCreate => 'Thêm địa điểm';

  @override
  String get workLocationBackfill => 'Gán lại lượt chấm cũ';

  @override
  String get workLocationBackfillTitle => 'Gán lại lượt chấm cũ';

  @override
  String get workLocationBackfillAction => 'Gán lại';

  @override
  String workLocationBackfillDone(int count) {
    return 'Đã gán địa điểm cho $count lượt chấm';
  }

  @override
  String get workLocationEdit => 'Sửa địa điểm';

  @override
  String get workLocationCode => 'Mã địa điểm *';

  @override
  String get workLocationCodeInvalid =>
      'Chỉ gồm chữ, số, _ . - (tối đa 20 ký tự)';

  @override
  String get workLocationName => 'Tên địa điểm *';

  @override
  String get workLocationNameRequired => 'Nhập tên địa điểm';

  @override
  String get workLocationType => 'Loại địa điểm';

  @override
  String get workLocationTypeOffice => 'Văn phòng / cửa hàng';

  @override
  String get workLocationTypeWarehouse => 'Kho';

  @override
  String get workLocationTypeSite => 'Công trình / địa điểm ngoài';

  @override
  String get workLocationTypeHome => 'Làm tại nhà';

  @override
  String get workLocationTypeOther => 'Khác';

  @override
  String get workLocationAddress => 'Địa chỉ';

  @override
  String get workLocationColor => 'Màu hiển thị';

  @override
  String get workLocationCoordinates => 'Vị trí trên bản đồ (tuỳ chọn)';

  @override
  String get workLocationCoordinatesHint =>
      'Có toạ độ: nhân viên chỉ chấm công vào / ra được trong bán kính này khi làm ca ở địa điểm (thay vị trí công ty / phòng ban cho ca đó). Để trống = không giới hạn vị trí.';

  @override
  String get workLocationNote => 'Ghi chú';

  @override
  String get workLocationActive => 'Đang dùng';

  @override
  String get workLocationActiveHint =>
      'Tắt = ngừng dùng: không chọn được khi xếp ca nhưng ca cũ vẫn giữ tên địa điểm.';

  @override
  String get workLocationInactive => 'Ngừng dùng';

  @override
  String get workLocationShowInactive => 'Hiện cả địa điểm ngừng dùng';

  @override
  String workLocationUsedIn(Object count) {
    return 'Đã dùng trong $count phân ca';
  }

  @override
  String get workLocationInUseHint =>
      'Đang dùng trong phân ca — hãy ngừng dùng thay vì xoá';

  @override
  String workLocationDeletePrompt(Object name) {
    return 'Xoá địa điểm \"$name\"?';
  }

  @override
  String get workLocationEmpty =>
      'Chưa có địa điểm nào. Thêm nhà, kho, cửa hàng, công trình… để xếp nhân viên đi làm.';

  @override
  String get workLocationTabHelper =>
      'Danh mục nơi làm việc (nhà, kho, cửa hàng, địa điểm A / B / C…). Chọn địa điểm khi xếp ca; có trong bảng công và báo cáo.';

  @override
  String get workLocationQuickFill => 'Địa điểm khi xếp nhanh';

  @override
  String get workLocationOnlyChange => 'Chỉ đổi địa điểm';

  @override
  String get workLocationBulkTitle => 'Gán địa điểm hàng loạt';

  @override
  String get workLocationBulkHint =>
      'Gán địa điểm cho các ca đã xếp của nhân viên được chọn trong khoảng ngày; ngày chưa có ca sẽ bỏ qua. Chọn \"Không gắn địa điểm\" để bỏ địa điểm.';

  @override
  String get workLocationBulkSkipDays => 'Bỏ qua các thứ';

  @override
  String get workLocationBulkSelectAll => 'Chọn tất cả';

  @override
  String get workLocationBulkUnselectAll => 'Bỏ chọn tất cả';

  @override
  String workLocationBulkSelected(Object count) {
    return 'Đã chọn $count nhân viên';
  }

  @override
  String get workLocationBulkApply => 'Áp dụng';

  @override
  String workLocationBulkDone(Object count) {
    return 'Đã cập nhật địa điểm cho $count ca';
  }

  @override
  String get workLocationsManageTitle => 'Quản lý địa điểm';

  @override
  String get workLocationsSettingEnabled => 'Hiện menu Địa điểm làm việc';

  @override
  String get shiftLocationSettingEnabled => 'Gắn địa điểm làm việc vào ca';

  @override
  String get shiftLocationSettingHelper =>
      'Chọn hoặc nhập địa điểm khi xếp ca.';

  @override
  String get featureWorkLocation => 'Quản lý địa điểm';

  @override
  String get featureShiftLocation => 'Gắn địa điểm vào ca';

  @override
  String get permUiWorkLocationView => 'Xem danh mục địa điểm làm việc';

  @override
  String get permUiWorkLocationManage => 'Tạo / sửa / xoá địa điểm';

  @override
  String get permUiWorkLocationAssign => 'Gán địa điểm khi xếp ca';

  @override
  String get permDescWorkLocationView =>
      'Xem danh mục địa điểm làm việc và báo cáo phân ca theo địa điểm (cần quyền xem ca làm)';

  @override
  String get permDescWorkLocationManage =>
      'Tạo, sửa, ngừng dùng và xoá địa điểm làm việc';

  @override
  String get permDescWorkLocationAssign =>
      'Gắn / đổi địa điểm làm việc cho ca khi xếp ca (cần thêm quyền quản lý ca làm)';

  @override
  String get excelModuleWorkLocation => 'Địa điểm làm việc';

  @override
  String get reportWorkLocations => 'Phân ca theo địa điểm';

  @override
  String get reportWorkLocationsDesc =>
      'Số nhân viên, số ca, giờ kế hoạch và giờ thực tế theo từng địa điểm; chi tiết từng ca';

  @override
  String get auditActWorkLocationCreate => 'Tạo địa điểm làm việc';

  @override
  String get auditActWorkLocationUpdate => 'Sửa địa điểm làm việc';

  @override
  String get auditActWorkLocationDelete => 'Xoá địa điểm làm việc';

  @override
  String get auditActWorkLocationBackfill =>
      'Gán lại địa điểm cho lượt chấm cũ';

  @override
  String get auditActShiftLocationSet => 'Gán địa điểm cho ca';

  @override
  String get auditActShiftLocationBulkSet => 'Gán địa điểm hàng loạt';

  @override
  String workLocationCheckInZone(Object name, Object radius) {
    return 'Vùng chấm công: $name · bán kính $radius m';
  }

  @override
  String outsideWorkLocationZone(Object name) {
    return 'Bạn đang ngoài vị trí làm việc của ca ($name). Hãy đến đúng nơi để chấm công.';
  }

  @override
  String get openInGoogleMaps => 'Mở Google Maps';

  @override
  String get openGoogleMapsFailed => 'Không mở được Google Maps';

  @override
  String get punchNoteLabel => 'Ghi chú (tuỳ chọn)';

  @override
  String get punchNoteHint =>
      'Ghi chú sẽ lưu cùng lần check-in / check-out này';

  @override
  String get auditActTimeBandCreate => 'Tạo khung giờ tính công';

  @override
  String get auditActTimeBandUpdate => 'Sửa khung giờ tính công';

  @override
  String get auditActTimeBandRates => 'Sửa đơn giá theo khung của bậc lương';

  @override
  String get payrollModeMonth => 'Theo tháng';

  @override
  String get payrollModeRange => 'Theo khoảng ngày';

  @override
  String get payrollRangeFrom => 'Từ ngày';

  @override
  String get payrollRangeTo => 'Đến ngày';

  @override
  String get payrollRangeInvalid =>
      'Ngày kết thúc phải sau hoặc bằng ngày bắt đầu';

  @override
  String get payrollRangeHelper =>
      'Tối đa 93 ngày. Công chuẩn tính theo lịch làm việc; không được chồng ngày với phiếu khác của cùng nhân viên.';

  @override
  String get auditActAttendanceRecalcBands => 'Tính lại giờ theo khung giờ';

  @override
  String get auditActAttendanceHourBackfill => 'Bù ô giờ cho công đã duyệt';

  @override
  String get showPunchLocationEnabled => 'Hiện vị trí lúc chấm cho quản lý';

  @override
  String get showPunchLocationHint =>
      'Hiện ghim 📍 ở ô giờ vào / ra của bảng công và chấm công theo ngày để quản lý xem điểm nhân viên đã chấm. Tắt thì máy chủ không trả toạ độ; nhân viên vẫn xem được vị trí của chính mình.';

  @override
  String get punchDetailRaw => 'Giờ chấm thực tế';

  @override
  String get punchDetailCounted => 'Giờ tính công';

  @override
  String get punchDetailManual => 'Giờ sửa tay';

  @override
  String get punchDetailManualNote => 'Ghi chú sửa tay';

  @override
  String get punchDetailApprovedBy => 'Duyệt bởi';

  @override
  String get moreActions => 'Thao tác khác';

  @override
  String get quickSetupTitle => 'Thiết lập nhanh';

  @override
  String get quickSetupIntro =>
      'Nhập dữ liệu ban đầu theo 5 bước. Nên làm theo thứ tự, bước nào cũng bỏ qua được.';

  @override
  String quickSetupStepOf(int n, int total) {
    return 'Bước $n trên $total';
  }

  @override
  String get quickSetupStepCompany => 'Thông tin công ty';

  @override
  String get quickSetupStepDepartments => 'Phòng ban';

  @override
  String get quickSetupStepPositions => 'Chức vụ';

  @override
  String get quickSetupStepPayShift => 'Bậc lương và ca làm';

  @override
  String get quickSetupStepEmployees => 'Nhân viên';

  @override
  String get quickSetupStepOptional => 'Tuỳ chọn';

  @override
  String get quickSetupModeGrid => 'Nhập bảng';

  @override
  String get quickSetupModeExcel => 'File Excel';

  @override
  String get quickSetupModeForm => 'Từng dòng';

  @override
  String get quickSetupGridHint =>
      'Gõ trực tiếp, hoặc dán nhiều dòng từ Excel vào ô đầu tiên của bảng.';

  @override
  String get quickSetupAddRows => 'Thêm 5 dòng';

  @override
  String get quickSetupClearRows => 'Xoá hết';

  @override
  String quickSetupRowCount(int count) {
    return '$count dòng';
  }

  @override
  String get quickSetupPreview => 'Xem trước';

  @override
  String get quickSetupSkip => 'Bỏ qua bước này';

  @override
  String get quickSetupBack => 'Quay lại';

  @override
  String get quickSetupNext => 'Tiếp tục';

  @override
  String get quickSetupFinish => 'Hoàn tất';

  @override
  String get quickSetupExcelHint =>
      'Tải file mẫu, điền xong chọn file lên để xem trước trước khi lưu.';

  @override
  String get quickSetupFormHint =>
      'Mở màn quản lý để thêm từng dòng bằng biểu mẫu.';

  @override
  String get quickSetupOpenScreen => 'Mở màn quản lý';

  @override
  String get quickSetupGrades => 'Bậc lương';

  @override
  String get quickSetupShifts => 'Ca làm';

  @override
  String quickSetupExisting(int count) {
    return 'Đã có $count dòng trong hệ thống. Nhập trùng mã sẽ cập nhật dòng đó, xem hoặc sửa ở màn quản lý.';
  }

  @override
  String quickSetupSaved(int count) {
    return 'Đã lưu $count dòng';
  }

  @override
  String get quickSetupAllDone => 'Đã xong cả 5 bước. Công ty sẵn sàng dùng.';

  @override
  String quickSetupCardTitle(int done, int total) {
    return 'Hoàn tất thiết lập: $done trên $total bước';
  }

  @override
  String get quickSetupCardBody =>
      'Làm xong là chấm công và tính lương được ngay.';

  @override
  String get quickSetupCardAction => 'Tiếp tục thiết lập';

  @override
  String get quickSetupCardHide => 'Ẩn';

  @override
  String get quickSetupPaste => 'Dán từ Excel';

  @override
  String get punchNoteEnabled => 'Cho nhân viên ghi chú lúc chấm công';

  @override
  String get attendanceNotesSearchHint => 'Tìm tên hoặc mã nhân viên';

  @override
  String get attendanceNotesEmpty =>
      'Không có ghi chú nào trong khoảng ngày này';

  @override
  String get attendanceNotesColKind => 'Loại';

  @override
  String get attendanceNotesColTime => 'Giờ';

  @override
  String get featureAttNoteHandle => 'Xử lý ghi chú chấm công';

  @override
  String get permUiAttendanceNoteHandle => 'Xử lý ghi chú chấm công';

  @override
  String get permDescAttendanceNoteHandle =>
      'Đánh dấu ghi chú chấm công là đã xử lý, kèm ghi chú xử lý';

  @override
  String get auditActAttNoteHandle => 'Xử lý ghi chú chấm công';

  @override
  String get auditActAttNoteUnhandle => 'Bỏ đánh dấu xử lý ghi chú';

  @override
  String get attendanceNotesColStatus => 'Trạng thái';

  @override
  String get attendanceNotesStatusAll => 'Tất cả';

  @override
  String get attendanceNotesStatusOpen => 'Chưa xử lý';

  @override
  String get attendanceNotesStatusDone => 'Đã xử lý';

  @override
  String get attendanceNotesMarkDone => 'Đánh dấu đã xử lý';

  @override
  String get attendanceNotesHandleNoteLabel => 'Ghi chú xử lý';

  @override
  String get attendanceNotesUndo => 'Bỏ đánh dấu';

  @override
  String attendanceNotesHandledBy(String name, String time) {
    return '$name · $time';
  }

  @override
  String get attendanceSheetTab => 'Bảng công';

  @override
  String get companyGroupWorkTime => 'Giờ làm & tính công';

  @override
  String get companyGroupPunchMode => 'Cách chấm công';

  @override
  String get companyGroupLocationDevice => 'Vị trí & thiết bị';

  @override
  String get companyGroupShiftSchedule => 'Ca & lịch làm việc';

  @override
  String get notifGroupMine => 'Của tôi';

  @override
  String get notifGroupManager => 'Quản lý';

  @override
  String get notifGroupHr => 'Nhân sự & quản trị';

  @override
  String notifGroupCount(int on, int total) {
    return '$on/$total bật';
  }

  @override
  String get notifCatRequestResultTitle => 'Kết quả duyệt đơn';

  @override
  String get notifCatRequestResultDesc =>
      'Đơn nghỉ, sửa công, đổi ca, sửa hồ sơ, tài liệu được duyệt hoặc từ chối';

  @override
  String get notifCatPayrollTitle => 'Phiếu lương';

  @override
  String get notifCatPayrollDesc => 'Phiếu lương được duyệt, lương đã chi trả';

  @override
  String get notifCatShiftChangedTitle => 'Ca làm bị thay đổi';

  @override
  String get notifCatShiftChangedDesc =>
      'Đồng nghiệp đổi ca với bạn và được duyệt';

  @override
  String get notifCatShiftRegistrationTitle => 'Đợt đăng ký lịch mở';

  @override
  String get notifCatShiftRegistrationDesc =>
      'Có đợt đăng ký lịch làm việc mới';

  @override
  String get notifCatTeamApprovalTitle => 'Đơn chờ tôi duyệt';

  @override
  String get notifCatTeamApprovalDesc =>
      'Nghỉ phép, sửa công, đổi ca của nhân viên bạn quản lý';

  @override
  String get notifCatContractExpiringTitle => 'Hợp đồng sắp hết hạn';

  @override
  String get notifCatContractExpiringDesc =>
      'Còn đúng số ngày báo trước, 7 ngày và 0 ngày';

  @override
  String get notifCatDocumentExpiringTitle => 'Tài liệu sắp hết hạn';

  @override
  String get notifCatDocumentExpiringDesc =>
      'Còn đúng số ngày báo trước, 7 ngày và 0 ngày';

  @override
  String get notifCatProfileEditTitle => 'Yêu cầu sửa hồ sơ mới';

  @override
  String get notifCatProfileEditDesc =>
      'Nhân viên gửi yêu cầu sửa thông tin hồ sơ';

  @override
  String get featureWorkflow => 'Quy trình tự tạo (mẫu đơn + chuỗi duyệt)';

  @override
  String get featureKpi =>
      'KPI tuỳ biến (bộ chỉ tiêu, mục tiêu, bản ghi, biến cho công thức lương)';

  @override
  String get featurePiece =>
      'Lương theo sản phẩm (sản phẩm, đơn giá, sản lượng, biến cho công thức lương)';

  @override
  String get pieceTitle => 'Sản lượng';

  @override
  String get pieceSettingEnabled => 'Bật lương theo sản phẩm cho công ty';

  @override
  String get pieceTabEntries => 'Sản lượng';

  @override
  String get pieceTabProducts => 'Sản phẩm & đơn giá';

  @override
  String get pieceAddEntry => 'Ghi sản lượng';

  @override
  String get pieceEditEntry => 'Sửa sản lượng';

  @override
  String get pieceDeleteEntryConfirm => 'Xoá bản ghi sản lượng này?';

  @override
  String get pieceNoEntries => 'Chưa có sản lượng nào';

  @override
  String get pieceSearchEmployee => 'Tìm nhân viên';

  @override
  String get pieceNoEmployees => 'Chưa có nhân viên nào ở bậc lương Sản phẩm';

  @override
  String get pieceProduct => 'Sản phẩm';

  @override
  String get pieceQuantity => 'Số lượng';

  @override
  String get pieceAmount => 'Thành tiền';

  @override
  String get pieceFillAll => 'Vui lòng nhập đủ thông tin bắt buộc';

  @override
  String get pieceRejectTitle => 'Từ chối sản lượng';

  @override
  String get pieceRejectReason => 'Lý do từ chối';

  @override
  String get pieceApproveAll => 'Duyệt tất cả chờ duyệt';

  @override
  String get pieceApproveAllConfirm =>
      'Duyệt mọi sản lượng đang chờ duyệt trong khoảng ngày đã chọn?';

  @override
  String pieceApproveAllDone(int approved, int skipped) {
    return 'Đã duyệt $approved bản ghi, bỏ qua $skipped';
  }

  @override
  String get pieceAddProduct => 'Thêm sản phẩm';

  @override
  String get pieceEditProduct => 'Sửa sản phẩm';

  @override
  String get pieceNoProducts => 'Chưa có sản phẩm nào';

  @override
  String get pieceDeleteProductConfirm => 'Xoá sản phẩm này?';

  @override
  String get pieceProductCode => 'Mã sản phẩm';

  @override
  String get pieceProductName => 'Tên sản phẩm';

  @override
  String get pieceProductUnit => 'Đơn vị tính';

  @override
  String get pieceProductActive => 'Đang sử dụng';

  @override
  String get pieceInactive => 'Ngừng dùng';

  @override
  String get piecePrices => 'Đơn giá';

  @override
  String get piecePrice => 'Đơn giá';

  @override
  String get pieceNoPrice => 'Chưa có đơn giá';

  @override
  String get pieceEffectiveFrom => 'Áp dụng từ';

  @override
  String get pieceAddPrice => 'Thêm mốc đơn giá';

  @override
  String get salaryGradePayType => 'Loại tính lương';

  @override
  String get payTypePiece => 'Sản phẩm';

  @override
  String get payPieceShort => 'Sản phẩm';

  @override
  String get pieceCoefficient => 'Hệ số đơn giá sản phẩm';

  @override
  String get pieceCoefficientInvalid => 'Hệ số phải lớn hơn 0 và không quá 10';

  @override
  String pieceGradeCoefficient(String coef) {
    return 'Hệ số $coef';
  }

  @override
  String get permModulePiece => 'Sản lượng';

  @override
  String get permUiPieceSelf => 'Menu Sản lượng của tôi';

  @override
  String get permDescPieceSelf => 'Ghi và xem sản lượng của chính mình';

  @override
  String get permUiPieceView => 'Xem sản lượng nhân viên';

  @override
  String get permDescPieceView =>
      'Xem sản lượng của nhân viên theo phạm vi phòng ban';

  @override
  String get permUiPieceEdit => 'Ghi hộ và duyệt sản lượng';

  @override
  String get permDescPieceEdit =>
      'Ghi hộ, sửa, duyệt và từ chối sản lượng của nhân viên trong phạm vi phòng ban';

  @override
  String get permUiPieceManage => 'Quản lý sản phẩm và đơn giá';

  @override
  String get permDescPieceManage =>
      'Quản lý sản phẩm, đơn giá và bật / tắt lương theo sản phẩm';

  @override
  String get notifCatPieceTitle => 'Sản lượng';

  @override
  String get notifCatPieceDesc =>
      'Khi sản lượng của bạn được duyệt hoặc bị từ chối';

  @override
  String get auditActPieceProductCreate => 'Thêm sản phẩm';

  @override
  String get auditActPieceProductUpdate => 'Sửa sản phẩm';

  @override
  String get auditActPieceProductDelete => 'Xoá sản phẩm';

  @override
  String get auditActPiecePriceCreate => 'Thêm mốc đơn giá sản phẩm';

  @override
  String get auditActPiecePriceDelete => 'Xoá mốc đơn giá sản phẩm';

  @override
  String get auditActPieceEntryCreate => 'Ghi sản lượng';

  @override
  String get auditActPieceEntryUpdate => 'Sửa sản lượng';

  @override
  String get auditActPieceEntryDelete => 'Xoá sản lượng';

  @override
  String get auditActPieceEntryApprove => 'Duyệt sản lượng';

  @override
  String get auditActPieceEntryReject => 'Từ chối sản lượng';

  @override
  String get kpiTitle => 'KPI';

  @override
  String get kpiTabEntries => 'Bản ghi & kết quả';

  @override
  String get kpiTabSets => 'Bộ KPI';

  @override
  String get kpiTabAssign => 'Áp dụng & mục tiêu';

  @override
  String get kpiSettingEnabled => 'Bật KPI cho công ty';

  @override
  String get kpiSelectSet => 'Bộ KPI';

  @override
  String get kpiPeriod => 'Kỳ';

  @override
  String kpiPeriodItem(int month, int year) {
    return 'Tháng $month / $year';
  }

  @override
  String get kpiAllEmployees => 'Tất cả nhân viên';

  @override
  String get kpiAddEntry => 'Thêm bản ghi';

  @override
  String get kpiEditEntry => 'Sửa bản ghi';

  @override
  String get kpiDeleteEntryConfirm => 'Xoá bản ghi KPI này?';

  @override
  String get kpiNoSets => 'Chưa có bộ KPI nào';

  @override
  String get kpiNoEntries => 'Chưa có bản ghi nào';

  @override
  String get kpiNoResults => 'Kỳ này chưa có nhân viên nào được gán KPI';

  @override
  String get kpiDate => 'Ngày';

  @override
  String get kpiEmployee => 'Nhân viên';

  @override
  String get kpiFiles => 'Tệp';

  @override
  String get kpiAddFile => 'Thêm tệp';

  @override
  String kpiGradeFactor(String grade, String factor) {
    return 'Loại $grade · hệ số $factor';
  }

  @override
  String kpiBelowScale(String factor) {
    return 'Chưa đạt · hệ số $factor';
  }

  @override
  String kpiIndicatorProgress(
      String label, String actual, String target, String percent) {
    return '$label $actual / $target ($percent%)';
  }

  @override
  String kpiIndicatorNoTarget(String label) {
    return '$label: chưa đặt mục tiêu';
  }

  @override
  String get kpiAddSet => 'Thêm bộ KPI';

  @override
  String kpiDeleteSetConfirm(String name) {
    return 'Xoá bộ KPI \"$name\"?';
  }

  @override
  String get kpiSetCode => 'Mã bộ KPI';

  @override
  String get kpiSetName => 'Tên bộ KPI';

  @override
  String get kpiPeriodType => 'Kỳ tính';

  @override
  String get kpiPeriodMonthly => 'Theo tháng';

  @override
  String get kpiPeriodQuarterly => 'Theo quý';

  @override
  String get kpiPeriodYearly => 'Theo năm';

  @override
  String get kpiCalcMonths => 'Tháng tính';

  @override
  String get kpiActive => 'Đang dùng';

  @override
  String get kpiInactive => 'Tạm ngưng';

  @override
  String get kpiSelfEntry => 'Cho nhân viên tự ghi cho mình';

  @override
  String get kpiSectionFields => 'Nội dung (các trường nhập)';

  @override
  String get kpiAddField => 'Thêm trường';

  @override
  String get kpiFieldLabel => 'Tên trường';

  @override
  String get kpiFieldCode => 'Mã biến';

  @override
  String get kpiFieldType => 'Loại';

  @override
  String get kpiFieldAgg => 'Cách gộp';

  @override
  String get kpiRequired => 'Bắt buộc';

  @override
  String get kpiOptionsLabel => 'Lựa chọn (mỗi dòng: tên=giá trị số)';

  @override
  String get kpiTypeNumber => 'Số';

  @override
  String get kpiTypeMoney => 'Tiền';

  @override
  String get kpiTypePercent => 'Phần trăm';

  @override
  String get kpiTypeText => 'Văn bản ngắn';

  @override
  String get kpiTypeTextarea => 'Văn bản dài';

  @override
  String get kpiTypeDate => 'Ngày';

  @override
  String get kpiTypeBool => 'Có / không';

  @override
  String get kpiTypeSelect => 'Chọn một';

  @override
  String get kpiTypeFile => 'Ảnh / tệp';

  @override
  String get kpiAggSum => 'Tổng';

  @override
  String get kpiAggAvg => 'Trung bình';

  @override
  String get kpiAggCount => 'Đếm';

  @override
  String get kpiAggMin => 'Nhỏ nhất';

  @override
  String get kpiAggMax => 'Lớn nhất';

  @override
  String get kpiAggLast => 'Mới nhất';

  @override
  String get kpiSectionIndicators => 'Mục tiêu (chỉ tiêu, trọng số tổng 100%)';

  @override
  String get kpiAddIndicator => 'Thêm chỉ tiêu';

  @override
  String get kpiIndicatorLabel => 'Tên chỉ tiêu';

  @override
  String get kpiIndicatorCode => 'Mã chỉ tiêu';

  @override
  String get kpiIndicatorField => 'Trường nguồn';

  @override
  String get kpiWeight => 'Trọng số (%)';

  @override
  String get kpiDirection => 'Chiều';

  @override
  String get kpiHigherBetter => 'Cao tốt';

  @override
  String get kpiLowerBetter => 'Thấp tốt';

  @override
  String get kpiCapPercent => 'Trần hoàn thành (%)';

  @override
  String get kpiSectionScale => 'Thang mức thưởng';

  @override
  String get kpiAddScaleStep => 'Thêm bậc';

  @override
  String get kpiScaleFrom => 'Từ điểm ≥ (%)';

  @override
  String get kpiScaleFactor => 'Hệ số';

  @override
  String get kpiScaleLabel => 'Xếp loại';

  @override
  String get kpiViewRoles => 'Vai trò được xem (trống = chỉ quản lý KPI)';

  @override
  String get kpiWriteRoles => 'Vai trò được ghi (trống = chỉ quản lý KPI)';

  @override
  String get kpiAssignEmployee => 'Gán nhân viên';

  @override
  String get kpiFromDate => 'Từ ngày';

  @override
  String get kpiToDate => 'Đến ngày';

  @override
  String get kpiColRange => 'Áp dụng từ – đến';

  @override
  String get kpiUntilNow => 'nay';

  @override
  String get kpiTargetNotSet => 'chưa đặt';

  @override
  String get kpiSetTargets => 'Đặt mục tiêu';

  @override
  String kpiTargetsOf(String name) {
    return 'Mục tiêu: $name';
  }

  @override
  String kpiUnassignConfirm(String name) {
    return 'Bỏ gán KPI của $name?';
  }

  @override
  String get kpiNoAssignments => 'Chưa gán nhân viên nào';

  @override
  String get permModuleKpi => 'KPI';

  @override
  String get permUiKpiSelf => 'Menu KPI của tôi';

  @override
  String get permDescKpiSelf => 'Xem KPI của chính mình';

  @override
  String get permUiKpiView => 'Xem KPI nhân viên';

  @override
  String get permDescKpiView =>
      'Xem KPI của nhân viên theo phạm vi phòng ban (và vai trò được xem của từng bộ)';

  @override
  String get permUiKpiManage => 'Quản lý KPI';

  @override
  String get permDescKpiManage =>
      'Dựng bộ KPI, gán KPI cho nhân viên, đặt mục tiêu, bật / tắt KPI';

  @override
  String get auditActKpiSetCreate => 'Tạo bộ KPI';

  @override
  String get auditActKpiSetUpdate => 'Sửa bộ KPI';

  @override
  String get auditActKpiSetDelete => 'Xoá bộ KPI';

  @override
  String get auditActKpiAssign => 'Gán KPI cho nhân viên';

  @override
  String get auditActKpiUnassign => 'Bỏ gán KPI';

  @override
  String get auditActKpiTargetSet => 'Đặt mục tiêu KPI';

  @override
  String get auditActKpiEntryCreate => 'Ghi bản ghi KPI';

  @override
  String get auditActKpiEntryUpdate => 'Sửa bản ghi KPI';

  @override
  String get auditActKpiEntryDelete => 'Xoá bản ghi KPI';

  @override
  String get auditActKpiFileView => 'Xem tệp KPI';

  @override
  String get wfTitle => 'Quy trình';

  @override
  String get wfTemplatesTitle => 'Mẫu đơn & quy trình';

  @override
  String get wfTabMine => 'Đơn của tôi';

  @override
  String get wfTabPending => 'Chờ tôi duyệt';

  @override
  String get wfSearchHint => 'Tìm theo tên đơn, người gửi';

  @override
  String get wfSettingEnabled =>
      'Bật quy trình tự tạo (mẫu đơn, duyệt nhiều bước)';

  @override
  String get wfFilterScope => 'Hiển thị';

  @override
  String get wfFilterStatus => 'Trạng thái';

  @override
  String get wfFilterTemplate => 'Mẫu đơn';

  @override
  String get wfFilterAll => 'Tất cả';

  @override
  String get wfTabAll => 'Tất cả đơn';

  @override
  String get wfCreate => 'Tạo đơn';

  @override
  String get wfPickTemplate => 'Chọn mẫu đơn';

  @override
  String get wfNoTemplates => 'Chưa có mẫu đơn nào đang dùng';

  @override
  String get wfEmptyMine => 'Bạn chưa gửi đơn nào';

  @override
  String get wfEmptyPending => 'Không có đơn nào chờ bạn duyệt';

  @override
  String get wfEmptyAll => 'Chưa có đơn nào';

  @override
  String get wfStatusPending => 'Chờ duyệt';

  @override
  String get wfStatusNeedsInfo => 'Cần bổ sung';

  @override
  String get wfStatusApproved => 'Đã duyệt';

  @override
  String get wfStatusRejected => 'Từ chối';

  @override
  String get wfStatusCancelled => 'Đã huỷ';

  @override
  String get wfSubmit => 'Gửi đơn';

  @override
  String get wfResubmit => 'Gửi lại';

  @override
  String get wfCancelRequest => 'Huỷ đơn';

  @override
  String get wfCancelConfirm => 'Huỷ đơn này?';

  @override
  String get wfApprove => 'Duyệt';

  @override
  String get wfReject => 'Từ chối';

  @override
  String get wfRequestInfo => 'Yêu cầu bổ sung';

  @override
  String get wfNoteLabel => 'Ghi chú';

  @override
  String get wfFiles => 'Tệp đính kèm';

  @override
  String get wfAddFile => 'Thêm tệp / ảnh';

  @override
  String get wfPath => 'Đường đi của đơn';

  @override
  String get wfHistory => 'Lịch sử';

  @override
  String wfStepOf(int current, int total, String name) {
    return 'Bước $current/$total: $name';
  }

  @override
  String get wfActionSubmit => 'Gửi đơn';

  @override
  String get wfActionApprove => 'Đã duyệt';

  @override
  String get wfActionReject => 'Từ chối';

  @override
  String get wfActionRequestInfo => 'Yêu cầu bổ sung';

  @override
  String get wfActionResubmit => 'Gửi lại';

  @override
  String get wfActionCancel => 'Huỷ đơn';

  @override
  String get wfYes => 'Có';

  @override
  String get wfNo => 'Không';

  @override
  String get wfAddTemplate => 'Thêm quy trình';

  @override
  String get wfTemplatesEmpty =>
      'Chưa có quy trình nào. Bấm \"Thêm quy trình\" để dựng mẫu đơn đầu tiên.';

  @override
  String wfDeleteTemplateConfirm(String name) {
    return 'Xoá quy trình \"$name\"? Các đơn đã gửi vẫn xem được.';
  }

  @override
  String get wfTplName => 'Tên quy trình';

  @override
  String get wfTplDescription => 'Mô tả';

  @override
  String get wfTplActive => 'Đang dùng';

  @override
  String get wfTplSubmitRoles => 'Vai trò được gửi (trống = tất cả)';

  @override
  String get wfTplViewRoles => 'Vai trò được xem (trống = tất cả)';

  @override
  String get wfTplInactive => 'Tạm ngưng';

  @override
  String get wfSectionFields => 'Biểu mẫu';

  @override
  String get wfSectionSteps => 'Chuỗi duyệt';

  @override
  String get wfAddField => 'Thêm ô';

  @override
  String get wfAddStep => 'Thêm bước duyệt';

  @override
  String get wfFieldLabel => 'Tên ô';

  @override
  String get wfFieldType => 'Loại ô';

  @override
  String get wfFieldRequired => 'Bắt buộc';

  @override
  String get wfFieldOptions => 'Các lựa chọn (mỗi dòng một lựa chọn)';

  @override
  String get wfTypeText => 'Chữ ngắn';

  @override
  String get wfTypeTextarea => 'Chữ dài';

  @override
  String get wfTypeNumber => 'Số';

  @override
  String get wfTypeMoney => 'Tiền';

  @override
  String get wfTypeDate => 'Ngày';

  @override
  String get wfTypeSelect => 'Chọn một';

  @override
  String get wfTypeBool => 'Có / không';

  @override
  String get wfTypeFile => 'Tệp / ảnh';

  @override
  String get wfTypeEmployee => 'Nhân viên';

  @override
  String get wfStepName => 'Tên bước';

  @override
  String get wfStepKind => 'Người duyệt';

  @override
  String get wfStepLevel => 'Cấp trên thứ';

  @override
  String get wfStepRole => 'Chọn vai trò';

  @override
  String get wfStepUser => 'Chọn người';

  @override
  String get wfKindDirectManager => 'Quản lý trực tiếp';

  @override
  String get wfKindManagerLevel => 'Cấp trên của quản lý';

  @override
  String get wfKindRole => 'Một vai trò';

  @override
  String get wfKindUser => 'Một người cụ thể';

  @override
  String get wfNameRequired => 'Vui lòng nhập tên quy trình';

  @override
  String get wfFieldNameRequired => 'Vui lòng nhập tên cho mọi ô';

  @override
  String wfFieldsCount(int count) {
    return '$count ô';
  }

  @override
  String wfStepsCount(int count) {
    return '$count bước duyệt';
  }

  @override
  String get notifCatWorkflowTitle => 'Đơn quy trình';

  @override
  String get notifCatWorkflowDesc =>
      'Có đơn chờ bạn duyệt, kết quả đơn bạn đã gửi';

  @override
  String get permUiWorkflowSubmit => 'Menu Quy trình (gửi đơn)';

  @override
  String get permUiWorkflowView => 'Xem mọi đơn quy trình';

  @override
  String get permDescWorkflowView =>
      'Xem mọi đơn quy trình của công ty, theo phạm vi phòng ban';

  @override
  String get permUiWorkflowManage => 'Dựng mẫu đơn và quy trình';

  @override
  String get permDescWorkflowSubmit =>
      'Gửi đơn theo quy trình tự tạo của công ty, xem đơn của mình';

  @override
  String get permDescWorkflowManage => 'Tạo / sửa quy trình và mẫu đơn';

  @override
  String get auditActWorkflowTemplateCreate => 'Tạo quy trình';

  @override
  String get auditActWorkflowTemplateUpdate => 'Sửa quy trình';

  @override
  String get auditActWorkflowTemplateDelete => 'Xoá quy trình';

  @override
  String get auditActWorkflowSubmit => 'Gửi đơn quy trình';

  @override
  String get auditActWorkflowResubmit => 'Gửi lại đơn quy trình';

  @override
  String get auditActWorkflowApprove => 'Duyệt đơn quy trình';

  @override
  String get auditActWorkflowReject => 'Từ chối đơn quy trình';

  @override
  String get auditActWorkflowRequestInfo => 'Yêu cầu bổ sung đơn quy trình';

  @override
  String get auditActWorkflowCancel => 'Huỷ đơn quy trình';

  @override
  String get auditActWorkflowFileView => 'Xem tệp đơn quy trình';

  @override
  String get wfSource => 'Nguồn lựa chọn';

  @override
  String get wfSourceCustom => 'Tự nhập danh sách';

  @override
  String get wfSourceDepartment => 'Phòng ban';

  @override
  String get wfSourcePosition => 'Chức vụ';

  @override
  String get wfSourceSalaryGrade => 'Bậc lương';

  @override
  String get wfSourceLeaveType => 'Loại phép';

  @override
  String get wfSourceWorkShift => 'Ca làm';

  @override
  String get wfSourceWorkLocation => 'Địa điểm làm việc';

  @override
  String get wfStatusActionFailed => 'Lỗi thực thi';

  @override
  String get wfActionDone => 'Đã thực thi';

  @override
  String get wfActionFailed => 'Thực thi lỗi';

  @override
  String get wfAddAction => 'Thêm hành động';

  @override
  String get wfActionKind => 'Hành động';

  @override
  String get wfActKindSalaryGrade => 'Đổi bậc lương';

  @override
  String get wfActKindPosition => 'Đổi chức vụ';

  @override
  String get wfActKindTransfer => 'Điều chuyển phòng ban';

  @override
  String get wfActEmployeeField => 'Nhân viên lấy từ ô';

  @override
  String get wfActValueField => 'Giá trị mới lấy từ ô';

  @override
  String get wfActDateField => 'Ngày hiệu lực lấy từ ô';

  @override
  String get wfRetryAction => 'Thực thi lại';

  @override
  String get auditActWorkflowActionDone => 'Thực thi hành động đơn quy trình';

  @override
  String get auditActWorkflowActionFailed => 'Hành động đơn quy trình lỗi';

  @override
  String get auditActWorkflowActionRetry =>
      'Thực thi lại hành động đơn quy trình';

  @override
  String get featureFacePunch => 'Chấm công bằng khuôn mặt';

  @override
  String get featureTimeclock => 'Máy chấm công';

  @override
  String get permModuleTimeclock => 'Máy chấm công';

  @override
  String get permUiTimeclockView => 'Xem máy chấm công và lượt quẹt';

  @override
  String get permDescTimeclockView =>
      'Xem danh sách máy chấm công và lượt quẹt của nhân viên trong phạm vi phòng ban được chọn';

  @override
  String get permUiTimeclockManage => 'Quản lý máy chấm công';

  @override
  String get permDescTimeclockManage =>
      'Thêm / sửa / tắt máy chấm công, gán mã chưa ánh xạ cho nhân viên, xử lý lại lượt quẹt (cần quyền xem cả công ty)';

  @override
  String get permModuleStorage => 'Quản lý dữ liệu';

  @override
  String get permUiStorageView => 'Xem file của công ty';

  @override
  String get permDescStorageView =>
      'Xem và tải các file trong mục File của công ty (Quản lý file)';

  @override
  String get permUiStorageUpload => 'Tải file lên';

  @override
  String get permDescStorageUpload =>
      'Tạo thư mục và tải file lên mục File của công ty';

  @override
  String get permUiStorageManage => 'Đổi tên và xoá file';

  @override
  String get permDescStorageManage =>
      'Đổi tên, xoá file và thư mục trong mục File của công ty';

  @override
  String get auditActTimeclockDeviceCreate => 'Thêm máy chấm công';

  @override
  String get auditActTimeclockDeviceUpdate => 'Sửa máy chấm công';

  @override
  String get auditActTimeclockDeviceDelete => 'Xoá máy chấm công';

  @override
  String get auditActTimeclockAssign => 'Gán mã máy chấm công cho nhân viên';

  @override
  String get auditActTimeclockReprocess => 'Xử lý lại lượt quẹt máy chấm công';

  @override
  String get timeclockTitle => 'Máy chấm công';

  @override
  String get timeclockTabPunches => 'Lượt quẹt';

  @override
  String get timeclockTabDevices => 'Máy';

  @override
  String get timeclockTabUnmapped => 'Mã chưa gán';

  @override
  String get timeclockStatusApplied => 'Đã ghi vào công';

  @override
  String get timeclockStatusDuplicate => 'Quẹt lặp';

  @override
  String get timeclockStatusUnmapped => 'Chưa gán mã';

  @override
  String get timeclockStatusRejected => 'Bị từ chối';

  @override
  String get timeclockDevice => 'Máy';

  @override
  String get timeclockReprocess => 'Xử lý lại';

  @override
  String get timeclockPunchesEmpty => 'Không có lượt quẹt nào trong khoảng này';

  @override
  String get timeclockDeviceAdd => 'Thêm máy';

  @override
  String get timeclockDeviceEdit => 'Sửa máy';

  @override
  String get timeclockSerial => 'Số serial';

  @override
  String get timeclockSerialInvalid =>
      'Số serial gồm chữ, số, dấu _ . - (4–40 ký tự)';

  @override
  String get timeclockDeviceName => 'Tên máy';

  @override
  String get timeclockAcceptFrom => 'Nhận lượt quẹt từ ngày';

  @override
  String get timeclockDeviceActive => 'Đang dùng';

  @override
  String get timeclockDeviceInactive => 'Đã tắt';

  @override
  String get timeclockDevicesEmpty => 'Chưa có máy chấm công nào';

  @override
  String get timeclockUnmappedEmpty => 'Không có mã nào chưa gán';

  @override
  String get timeclockAssign => 'Gán nhân viên';

  @override
  String get empTimeclockCode => 'Mã chấm công';

  @override
  String timeclockReprocessResult(int applied, int rejected) {
    return 'Đã ghi $applied lượt, $rejected lượt còn bị từ chối';
  }

  @override
  String timeclockDeviceDeletePrompt(String name) {
    return 'Xoá máy \"$name\"?';
  }

  @override
  String timeclockLastSeen(String time) {
    return 'Kết nối lần cuối: $time';
  }

  @override
  String timeclockAcceptFromValue(String date) {
    return 'Nhận lượt quẹt từ $date';
  }

  @override
  String timeclockAssignTitle(String code) {
    return 'Gán mã $code cho nhân viên';
  }

  @override
  String timeclockUnmappedInfo(int count, String time) {
    return '$count lượt · gần nhất $time';
  }

  @override
  String get timeclockModePush => 'Máy đẩy lên server';

  @override
  String get timeclockModePull => 'Server gọi vào máy';

  @override
  String get timeclockTemplate => 'Mẫu';

  @override
  String get timeclockTemplateCustom => 'Tuỳ chỉnh';

  @override
  String get timeclockTplZktecoAdms => 'ZKTeco (ADMS)';

  @override
  String get timeclockTplJsonFlat => 'JSON';

  @override
  String get timeclockTplCsvHeader => 'CSV';

  @override
  String get timeclockTplQueryParams => 'Tham số URL';

  @override
  String get timeclockTplHikvision => 'Hikvision (ISAPI)';

  @override
  String get timeclockTplZkbio => 'ZKBio Time';

  @override
  String get timeclockTplBiostar => 'Suprema BioStar 2';

  @override
  String get timeclockFieldScheme => 'Giao thức';

  @override
  String get timeclockTplZktecoTcp => 'ZKTeco (TCP 4370)';

  @override
  String get timeclockTplWebSocket => 'WebSocket (nhận tin liên tục)';

  @override
  String get timeclockTplSocket => 'TCP / UDP (gửi lệnh, đọc phản hồi)';

  @override
  String get timeclockVendorSocket => 'TCP / UDP';

  @override
  String get timeclockPullErrEmpty => 'Máy không trả dữ liệu';

  @override
  String get timeclockMapTextLayout => 'Kiểu văn bản';

  @override
  String get timeclockMapTextKeyValue => 'Cặp khoá=giá trị';

  @override
  String get timeclockMapTextFixed => 'Cột cố định (a-b)';

  @override
  String get timeclockPullTimeout => 'Hạn yêu cầu (giây)';

  @override
  String get timeclockPullRetries => 'Thử lại (lần)';

  @override
  String get timeclockFieldRequest => 'Lệnh gửi';

  @override
  String get timeclockFieldReadUntil => 'Ký tự kết thúc';

  @override
  String get timeclockFieldProtocol => 'Giao thức';

  @override
  String get timeclockSyncHistory => 'Lịch sử đồng bộ';

  @override
  String get timeclockSyncEmpty => 'Chưa có lần đồng bộ nào';

  @override
  String get timeclockSyncOk => 'Thành công';

  @override
  String get timeclockSyncFailed => 'Lỗi';

  @override
  String get timeclockSyncManual => 'Thủ công';

  @override
  String get timeclockSyncAuto => 'Tự động';

  @override
  String timeclockSyncReceived(int n) {
    return 'Nhận $n';
  }

  @override
  String timeclockSyncApplied(int n) {
    return 'Áp dụng $n';
  }

  @override
  String timeclockSyncExisting(int n) {
    return 'Đã có $n';
  }

  @override
  String timeclockSyncDuplicate(int n) {
    return 'Trùng $n';
  }

  @override
  String timeclockSyncUnmapped(int n) {
    return 'Chưa gán $n';
  }

  @override
  String timeclockSyncRejected(int n) {
    return 'Từ chối $n';
  }

  @override
  String timeclockSyncInvalid(int n) {
    return 'Không đọc được $n';
  }

  @override
  String get timeclockTplZkbioJwt => 'ZKBio Time (đăng nhập JWT)';

  @override
  String get timeclockTplMqtt => 'MQTT (đăng ký chủ đề trên broker)';

  @override
  String get timeclockFieldPort => 'Cổng';

  @override
  String get timeclockFieldCommKey => 'Mật khẩu kết nối của máy (nếu có)';

  @override
  String get timeclockFieldUrl => 'Địa chỉ (ws:// hoặc wss://)';

  @override
  String get timeclockFieldToken => 'Token (nếu có)';

  @override
  String get timeclockFieldBrokerUrl => 'Địa chỉ broker (tcp:// hoặc ssl://)';

  @override
  String get timeclockFieldTopic => 'Chủ đề';

  @override
  String get timeclockTestConnection => 'Thử kết nối';

  @override
  String get timeclockTestOk => 'Kết nối được';

  @override
  String timeclockTestOkRows(int count) {
    return 'Kết nối được, máy có $count bản ghi';
  }

  @override
  String get timeclockTestOkNoMessages =>
      'Kết nối được, chưa nhận được tin nào';

  @override
  String get timeclockTestOkBroker =>
      'Kết nối được broker (chưa chứng minh máy chấm công đang gửi)';

  @override
  String timeclockTestFailed(String detail) {
    return 'Không kết nối được: $detail';
  }

  @override
  String timeclockLastSyncOk(String time) {
    return 'Đồng bộ thành công lần cuối: $time';
  }

  @override
  String get timeclockFieldHostName => 'Địa chỉ máy (IP hoặc tên)';

  @override
  String get timeclockFieldHost => 'Địa chỉ máy (IP:cổng)';

  @override
  String get timeclockFieldUsername => 'Tên đăng nhập';

  @override
  String get timeclockFieldPassword => 'Mật khẩu';

  @override
  String get timeclockAdvanced => 'Cài đặt nâng cao';

  @override
  String get timeclockMappingTitle => 'Cách đọc dữ liệu';

  @override
  String get timeclockMapFormat => 'Định dạng dữ liệu';

  @override
  String get timeclockMapFormatQuery => 'Tham số URL / form';

  @override
  String get timeclockMapRecordsPath => 'Đường dẫn danh sách bản ghi';

  @override
  String get timeclockMapCodeField => 'Trường mã nhân viên';

  @override
  String get timeclockMapTimeField => 'Trường giờ';

  @override
  String get timeclockMapDateField => 'Trường ngày (nếu tách riêng)';

  @override
  String get timeclockMapDelimiter => 'Dấu ngăn cách';

  @override
  String get timeclockMapHasHeader => 'Có dòng tiêu đề';

  @override
  String get timeclockMapTimeFormat => 'Định dạng giờ';

  @override
  String get timeclockMapTimeFormatEpochS => 'Epoch (giây)';

  @override
  String get timeclockMapTimeFormatEpochMs => 'Epoch (mili giây)';

  @override
  String get timeclockMapTimeFormatPattern => 'Mẫu tuỳ chỉnh';

  @override
  String get timeclockMapTimePattern => 'Mẫu giờ';

  @override
  String get timeclockMapTimeZone => 'Múi giờ của dữ liệu';

  @override
  String get timeclockPullTitle => 'Cách gọi vào máy';

  @override
  String get timeclockPullUrl => 'Địa chỉ gọi (http hoặc https)';

  @override
  String get timeclockPullMethod => 'Phương thức';

  @override
  String get timeclockPullHeaders => 'Header';

  @override
  String get timeclockPullQueryParams => 'Tham số URL';

  @override
  String get keyValueName => 'Tên';

  @override
  String get keyValueLock => 'Bảo vệ giá trị (khoá)';

  @override
  String get keyValueUnlock => 'Đang được bảo vệ — bấm để mở khoá';

  @override
  String get keyValueValue => 'Giá trị';

  @override
  String get timeclockPullBody => 'Thân yêu cầu';

  @override
  String get timeclockPullAuth => 'Xác thực';

  @override
  String get timeclockPullAuthNone => 'Không';

  @override
  String get timeclockPullPassword => 'Mật khẩu / token';

  @override
  String get timeclockPullInterval => 'Chu kỳ gọi (giây)';

  @override
  String get timeclockPullWindow => 'Cửa sổ lấy (phút)';

  @override
  String get timeclockPullLoginUrl => 'Địa chỉ đăng nhập lấy token';

  @override
  String get timeclockPullLoginBody => 'Thân yêu cầu đăng nhập';

  @override
  String get timeclockPullTokenPath => 'Đường dẫn token trong phản hồi';

  @override
  String get timeclockPullTokenHeader => 'Hoặc tên header chứa token';

  @override
  String get timeclockPullPageSize => 'Số bản ghi mỗi trang';

  @override
  String get timeclockPullMaxPages => 'Số trang tối đa';

  @override
  String get timeclockTestTitle => 'Thử cấu hình';

  @override
  String get timeclockTestSample => 'Dữ liệu mẫu từ máy';

  @override
  String get timeclockTestRun => 'Thử';

  @override
  String timeclockTestResult(int valid, int total) {
    return 'Đọc được $valid/$total dòng';
  }

  @override
  String get timeclockDevStatusDisabled => 'Đã tắt';

  @override
  String get timeclockDevStatusNever => 'Chưa kết nối';

  @override
  String get timeclockDevStatusOnline => 'Đang hoạt động';

  @override
  String get timeclockDevStatusOffline => 'Mất kết nối';

  @override
  String get timeclockDevStatusError => 'Lỗi';

  @override
  String get timeclockVendorZk => 'ZKTeco';

  @override
  String get timeclockVendorGeneric => 'HTTP';

  @override
  String get timeclockVendorPull => 'Gọi vào';

  @override
  String get timeclockPollNow => 'Gọi ngay';

  @override
  String timeclockPollResult(int received, int applied) {
    return 'Nhận $received lượt, ghi vào công $applied';
  }

  @override
  String timeclockLastPoll(String time) {
    return 'Gọi lần cuối: $time';
  }

  @override
  String get timeclockRegenToken => 'Tạo lại mã';

  @override
  String get timeclockRegenPrompt =>
      'Mã cũ sẽ ngừng dùng được. Tạo lại mã mới?';

  @override
  String get timeclockTokenTitle => 'Địa chỉ nhận dữ liệu';

  @override
  String get timeclockCopy => 'Sao chép';

  @override
  String get timeclockCopied => 'Đã sao chép';

  @override
  String timeclockPullErrHttp(String code) {
    return 'Máy trả lỗi $code';
  }

  @override
  String get timeclockPullErrTimeout => 'Hết thời gian chờ';

  @override
  String get timeclockPullErrConnect => 'Không kết nối được tới máy';

  @override
  String get timeclockPullErrBlocked => 'Địa chỉ bị chặn';

  @override
  String get timeclockPullErrDns => 'Không tìm thấy tên máy';

  @override
  String get timeclockPullErrBody => 'Dữ liệu trả về không đọc được';

  @override
  String timeclockPullErrLogin(String detail) {
    return 'Đăng nhập lỗi: $detail';
  }

  @override
  String get timeclockPullErrTruncated =>
      'Lấy chưa hết (chạm giới hạn số trang)';

  @override
  String get timeclockPullErrSecret => 'Cần nhập lại mật khẩu';

  @override
  String timeclockPullErrOther(String code) {
    return 'Lỗi: $code';
  }

  @override
  String get timeclockPullErrAuth => 'Sai mật khẩu hoặc chưa được cấp quyền';

  @override
  String get timeclockPullErrClosed => 'Kết nối bị đóng';

  @override
  String get timeclockPullErrProtocol => 'Máy trả dữ liệu không đúng giao thức';

  @override
  String get timeclockPullErrDevice => 'Máy báo lỗi';

  @override
  String get timeclockPullErrTooLarge => 'Dữ liệu quá lớn';

  @override
  String get timeclockPullErrIngest => 'Ghi lượt quẹt không thành công';

  @override
  String get timeclockPullErrConfig => 'Cấu hình chưa hợp lệ';

  @override
  String get timeclockPullErrTls => 'Lỗi chứng chỉ bảo mật (TLS)';

  @override
  String get timeclockVendorZkTcp => 'ZKTeco (TCP 4370)';

  @override
  String get timeclockVendorWebSocket => 'WebSocket';

  @override
  String get timeclockVendorMqtt => 'MQTT';

  @override
  String get auditActTimeclockDeviceTest => 'Thử kết nối máy chấm công';

  @override
  String get timeclockPullLogin => 'Đăng nhập lấy token';

  @override
  String get timeclockPullPaging => 'Phân trang';

  @override
  String get kpiViewResults => 'Kết quả';

  @override
  String get kpiViewEntries => 'Bản ghi';

  @override
  String get kpiSearchEmployee => 'Tên / mã nhân viên';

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
    return 'Chưa có mục tiêu: $n';
  }

  @override
  String get kpiOpenEntries => 'Xem bản ghi';

  @override
  String get kpiRowNoTarget => 'chưa có mục tiêu';

  @override
  String kpiFilterEmployee(String name) {
    return 'Nhân viên: $name';
  }

  @override
  String kpiSelectAllShown(String n) {
    return 'Chọn tất cả ($n người)';
  }

  @override
  String kpiSelectedCount(String n) {
    return 'Đã chọn $n';
  }

  @override
  String kpiAssignSkippedTitle(String created, String skipped) {
    return 'Đã gán $created người, bỏ qua $skipped';
  }

  @override
  String get adminTabLogs => 'Nhật ký máy chủ';

  @override
  String get adminLogsNone => 'Máy chủ chưa ghi log ra file';

  @override
  String get adminLogsDownload => 'Tải về';

  @override
  String get adminLogsSearch => 'Tìm';

  @override
  String get adminLogsSearchHint => 'Mã request hoặc chữ cần tìm';

  @override
  String get adminTabStorage => 'Lưu trữ';

  @override
  String get adminStorageTotal => 'Tổng dung lượng';

  @override
  String get adminStorageFilesUnit => 'tệp';

  @override
  String get adminStorageScan => 'Quét lại kho';

  @override
  String get adminStorageScanning => 'Đang quét…';

  @override
  String get adminStorageLastScan => 'Quét lần cuối';

  @override
  String get adminStorageEmpty => 'Chưa có dữ liệu lưu trữ';

  @override
  String get storageCategoryDocument => 'Tài liệu';

  @override
  String get storageCategoryKpi => 'KPI';

  @override
  String get storageCategoryWorkflow => 'Quy trình';

  @override
  String get storageCategoryExcelHistory => 'Lịch sử Excel';

  @override
  String get storageCategoryUpload => 'Ảnh & tệp tải lên';

  @override
  String get storageCategoryAvatar => 'Ảnh đại diện';

  @override
  String get storageCategoryAttPhoto => 'Ảnh chấm công';

  @override
  String get storageCategoryOther => 'Khác';

  @override
  String get adminLogsEmpty => 'Không có bản ghi khớp';

  @override
  String get aiPackTitle => 'Tạo gói cho AI';

  @override
  String get aiPackMode => 'Mục đích';

  @override
  String get aiPackModeSetup => 'Dựng mới';

  @override
  String get aiPackModeAdjust => 'Điều chỉnh';

  @override
  String get aiPackNeed => 'Nhu cầu của bạn';

  @override
  String get aiPackIncludeMoney => 'Kèm mức lương và số tiền hiện có';

  @override
  String get aiPackRiskTitle => 'Lưu ý về rủi ro khi dùng AI';

  @override
  String get aiPackRiskBody =>
      'AI có thể bịa biến, mã hoặc số liệu và hiểu sai nghiệp vụ; công thức đúng cú pháp vẫn có thể tính sai lương.\nLuôn xem trước, kiểm tra bằng số thật, chọn đúng ngày hiệu lực và nhờ kế toán / nhân sự xem lại.\nGói chứa cấu hình và số tiền của công ty: khi đưa vào dịch vụ AI bên ngoài, dữ liệu đó rời khỏi BossKin — chỉ dùng dịch vụ bạn tin tưởng.\nNếu kèm dữ liệu cá nhân, thông tin thật của nhân viên cũng rời khỏi BossKin — chỉ tích khi thật sự cần.\nKết quả của AI không tự áp dụng, chỉ có hiệu lực khi bạn xác nhận.';

  @override
  String get aiPackConsent => 'Tôi đã hiểu và đồng ý';

  @override
  String get aiPackBuild => 'Tạo gói';

  @override
  String aiPackReady(String n) {
    return 'Đã tạo gói ($n ký tự)';
  }

  @override
  String get aiPackDownload => 'Tải gói (.md)';

  @override
  String get aiPackCopy => 'Sao chép';

  @override
  String get aiPackCopied => 'Đã sao chép gói';

  @override
  String get aiPackImportTitle => 'Nhập kết quả từ AI';

  @override
  String get aiPackPaste => 'Dán JSON AI trả về';

  @override
  String get aiPackPreview => 'Xem trước';

  @override
  String get aiPackEffectiveDate => 'Ngày hiệu lực công thức';

  @override
  String get aiPackAssumptions => 'Giả định của AI';

  @override
  String get aiPackReviewConsent =>
      'Tôi đã xem lại kết quả và chịu trách nhiệm khi nhập';

  @override
  String aiPackImported(String n) {
    return 'Đã nhập $n dòng';
  }

  @override
  String get aiPackAttachNote =>
      'Có file Excel cũ? Đính kèm cùng gói khi gửi cho AI để AI tự chuyển đổi.';

  @override
  String get aiPackIncludePersonal =>
      'Kèm dữ liệu cá nhân (nhân viên, phân ca, chấm công, lương, số dư phép)';

  @override
  String get excelModuleShiftRotation => 'Mẫu xoay ca';

  @override
  String get excelModuleDocumentType => 'Loại tài liệu';

  @override
  String get excelModuleDependent => 'Người phụ thuộc';

  @override
  String get excelModuleJobHistory => 'Quá trình công tác';

  @override
  String get excelModuleContract => 'Hợp đồng lao động';

  @override
  String get excelModuleContractAllowance => 'Phụ cấp hợp đồng';

  @override
  String get excelModuleHoliday => 'Ngày lễ';

  @override
  String get excelModulePieceProduct => 'Sản phẩm (lương SP)';

  @override
  String get excelModulePiecePrice => 'Đơn giá sản phẩm';

  @override
  String get excelModulePieceEntry => 'Sản lượng';

  @override
  String get excelModuleKpiSet => 'Bộ KPI';

  @override
  String get excelModuleKpiAssignment => 'Phân công KPI';

  @override
  String get excelModuleKpiTarget => 'Mục tiêu KPI';

  @override
  String get excelModuleWorkflowTemplate => 'Mẫu đơn quy trình';

  @override
  String get excelModuleRole => 'Vai trò';

  @override
  String get excelModuleUserRole => 'Vai trò của tài khoản';

  @override
  String get excelModuleKpiEntry => 'Bản ghi KPI';

  @override
  String get excelModuleShiftRound => 'Đợt đăng ký lịch';

  @override
  String get excelModuleTimeclockCode => 'Mã chấm công';

  @override
  String get excelModuleLeaveAccrual => 'Quy tắc cộng phép';

  @override
  String get excelModuleCompanySetting => 'Cài đặt công ty';

  @override
  String get excelModuleTimeclock => 'Máy chấm công';

  @override
  String get excelModuleWorkCalendar => 'Lịch làm việc';

  @override
  String get departmentUseCompany => 'Theo phòng cha / công ty';

  @override
  String get departmentAttendanceSettings =>
      'Đặt riêng chấm công cho phòng ban';

  @override
  String get appModulesTitle => 'Module';

  @override
  String get auditActCompanyAppModules => 'Đổi module công ty';

  @override
  String get attendance => 'Chấm công';

  @override
  String get checkInOut => 'Check-in / Check-out';

  @override
  String get close => 'Đóng';

  @override
  String adminStatsMonth(int month, int year) {
    return 'Tháng $month/$year';
  }

  @override
  String get shiftReminderTitle => 'Nhắc nhở ca làm';

  @override
  String get uiCheckResultChannelName => 'Kết quả check-in/out';

  @override
  String get uiNotifSessionExpired =>
      'Phiên đăng nhập hết hạn — vui lòng mở app';

  @override
  String get uiNotifCheckInSuccess => 'Check-in thành công!';

  @override
  String get uiNotifCheckOutSuccess => 'Check-out thành công!';

  @override
  String get uiNotifConnectionError =>
      'Lỗi kết nối — vui lòng kiểm tra trong app';

  @override
  String get uiNotifOpenAndCheckIn => 'Mở & Check-in';

  @override
  String get uiNotifOpenAndCheckOut => 'Mở & Check-out';

  @override
  String get uiNotifGpsRequiredCheckIn =>
      'Công ty yêu cầu GPS — nhấn để check-in ngay khi mở app';

  @override
  String get uiNotifGpsRequiredCheckOut =>
      'Công ty yêu cầu GPS — nhấn để check-out ngay khi mở app';

  @override
  String get uiNotifCheckInFailed => 'Không thể check-in';

  @override
  String get uiNotifCheckOutFailed => 'Không thể check-out';

  @override
  String get createCompanySampleData => 'Tạo dữ liệu mẫu';

  @override
  String get auditActDemoDataSeed => 'Thêm dữ liệu mẫu';

  @override
  String get auditActDemoDataClear => 'Xóa dữ liệu mẫu';

  @override
  String get adminTabBilling => 'Đề nghị thanh toán';

  @override
  String get billingViewRequests => 'Phiếu';

  @override
  String get billingViewPlans => 'Gói công ty';

  @override
  String get billingViewPrices => 'Bảng giá';

  @override
  String get billingSumOutstanding => 'Cần thu';

  @override
  String get billingSumOverdue => 'Quá hạn';

  @override
  String get billingSumPaid => 'Đã thu';

  @override
  String get billingSumDraft => 'Nháp';

  @override
  String billingCount(int n) {
    return '$n phiếu';
  }

  @override
  String get billingStatusDraft => 'Nháp';

  @override
  String get billingStatusSent => 'Đã gửi';

  @override
  String get billingStatusPaid => 'Đã thu';

  @override
  String get billingStatusCancelled => 'Đã huỷ';

  @override
  String get billingNew => 'Lập phiếu';

  @override
  String get billingSearchHint => 'Tìm theo khách, số phiếu…';

  @override
  String get billingEmpty => 'Chưa có phiếu nào';

  @override
  String billingPeriodLine(String from, String to) {
    return 'Kỳ $from – $to';
  }

  @override
  String billingDueOn(String date) {
    return 'Hạn $date';
  }

  @override
  String billingDueInDays(int n) {
    return 'còn $n ngày';
  }

  @override
  String billingOverdueDays(int n) {
    return 'quá $n ngày';
  }

  @override
  String get billingCustomer => 'Khách hàng';

  @override
  String get billingCompanyOutside => 'Khách ngoài BossKin';

  @override
  String get billingCompanyPick => 'Công ty trên BossKin';

  @override
  String get billingCustomerName => 'Tên khách hàng';

  @override
  String get billingTaxCode => 'Mã số thuế';

  @override
  String get billingAddress => 'Địa chỉ';

  @override
  String get billingIssueDate => 'Ngày lập';

  @override
  String get billingDueDate => 'Hạn thanh toán';

  @override
  String get billingPeriodFrom => 'Kỳ từ';

  @override
  String get billingPeriodTo => 'Kỳ đến';

  @override
  String get billingTaxPercent => 'Thuế GTGT';

  @override
  String get billingLines => 'Dịch vụ';

  @override
  String get billingAddLine => 'Thêm dòng';

  @override
  String get billingLineItem => 'Mục';

  @override
  String get billingLineCustom => 'Khác (nhập tay)';

  @override
  String get billingLineName => 'Nội dung';

  @override
  String get billingLineSeats => 'Số người';

  @override
  String get billingLineUnitPrice => 'Đơn giá';

  @override
  String get billingLineMonths => 'Số tháng';

  @override
  String get billingLineAmount => 'Thành tiền';

  @override
  String get billingSubtotal => 'Tiền dịch vụ (trước thuế)';

  @override
  String billingTax(int p) {
    return 'Thuế GTGT $p%';
  }

  @override
  String get billingTotal => 'Tổng thanh toán';

  @override
  String get billingInWords => 'Bằng chữ';

  @override
  String get billingNote => 'Ghi chú';

  @override
  String get billingEinvoice => 'Số hoá đơn điện tử';

  @override
  String get billingSend => 'Gửi';

  @override
  String get billingPay => 'Ghi nhận thu';

  @override
  String get billingCancelRequest => 'Huỷ phiếu';

  @override
  String get billingPrint => 'In';

  @override
  String get downloadPdf => 'Tải PDF';

  @override
  String get billingEditRequest => 'Sửa phiếu';

  @override
  String get billingDeleteRequest => 'Xoá nháp';

  @override
  String get billingConfirmSend =>
      'Gửi phiếu và cấp số? Gửi rồi không sửa được nữa.';

  @override
  String get billingConfirmDelete => 'Xoá phiếu nháp này?';

  @override
  String get billingConfirmCancel => 'Huỷ phiếu này?';

  @override
  String get billingCancelReason => 'Lý do huỷ';

  @override
  String get billingPaidAt => 'Ngày thu';

  @override
  String get billingPaidAmount => 'Số tiền thu';

  @override
  String get billingPayMethod => 'Hình thức';

  @override
  String get billingMethodTransfer => 'Chuyển khoản';

  @override
  String get billingMethodCash => 'Tiền mặt';

  @override
  String get billingMethodEwallet => 'Ví điện tử';

  @override
  String get billingMethodOther => 'Khác';

  @override
  String get billingPayNote => 'Ghi chú thanh toán';

  @override
  String billingPaidOn(String date) {
    return 'Đã thu ngày $date';
  }

  @override
  String get billingSavedNote => 'Đã lưu';

  @override
  String billingPlanSeats(int n) {
    return '$n người';
  }

  @override
  String billingPlanMonthly(String amount) {
    return '$amount / tháng';
  }

  @override
  String get billingPlanNone => 'Chưa khai gói';

  @override
  String get billingPlanEdit => 'Khai báo gói';

  @override
  String billingPlanTrialUntil(String date) {
    return 'Dùng thử đến $date';
  }

  @override
  String get billingPlanActive => 'Đang sử dụng';

  @override
  String billingPlanEndsIn(int n) {
    return 'Còn $n ngày';
  }

  @override
  String billingPlanEnded(int n) {
    return 'Quá kỳ $n ngày';
  }

  @override
  String get billingPlanSeatsField => 'Số người';

  @override
  String get billingPlanItems => 'Dịch vụ trong gói';

  @override
  String get billingPlanMonths => 'Số tháng';

  @override
  String get billingPlanSearchHint => 'Tìm theo tên hoặc mã công ty…';

  @override
  String get billingPriceAdd => 'Thêm mục giá';

  @override
  String get billingPriceEdit => 'Sửa mục giá';

  @override
  String get billingPriceCode => 'Mã';

  @override
  String get billingPriceName => 'Tên mục';

  @override
  String get billingPriceUnit => 'Đơn giá (đ / người / tháng)';

  @override
  String get billingPriceActive => 'Đang dùng';

  @override
  String get billingPriceEmpty => 'Chưa có mục giá';

  @override
  String get billingPriceInactive => 'Ngừng dùng';

  @override
  String get companyActiveUntil => 'Sử dụng đến';

  @override
  String get billingColNumber => 'Số phiếu';

  @override
  String get billingColPeriod => 'Kỳ sử dụng';

  @override
  String get adminNavCustomers => 'Khách hàng';

  @override
  String get adminNavSystem => 'Hệ thống';

  @override
  String get rememberLoginTitle => 'Ghi nhớ đăng nhập';

  @override
  String get rememberLoginDesc =>
      'Không phải nhập lại mật khẩu khi lâu không mở ứng dụng.';

  @override
  String get rememberLoginOff => 'Tắt';

  @override
  String get rememberLoginDays30 => '30 ngày';

  @override
  String get rememberLoginDays90 => '90 ngày';

  @override
  String get rememberLoginForever => 'Vĩnh viễn';

  @override
  String get rememberLoginConfirmDesc =>
      'Nhập mật khẩu hiện tại để đổi mức ghi nhớ đăng nhập.';

  @override
  String get companyLoginTitle => 'Đăng nhập';

  @override
  String get companyRememberLoginSwitch =>
      'Cho phép tài khoản chọn ghi nhớ đăng nhập lâu';

  @override
  String get auditActRememberLoginSet => 'Đổi ghi nhớ đăng nhập';

  @override
  String get auditActCompanyLoginPolicy => 'Đổi chính sách đăng nhập';

  @override
  String get featureFileStorage =>
      'Quản lý lưu trữ (dung lượng tệp của công ty)';

  @override
  String get featurePdfExport => 'Tải PDF (phiếu lương, hợp đồng, bảng công)';

  @override
  String get featureRememberLogin =>
      'Ghi nhớ đăng nhập lâu (tài khoản tự chọn 30 / 90 ngày / vĩnh viễn)';

  @override
  String get punchDetailSavedLocation => 'Địa điểm đã lưu';

  @override
  String get currentLocationLocating => 'Đang xác định vị trí…';

  @override
  String get currentLocationUnavailable => 'Không xác định được vị trí';

  @override
  String get faceCardTitle => 'Khuôn mặt chấm công';

  @override
  String get faceStatusNotEnrolled => 'Chưa đăng ký';

  @override
  String faceStatusEnrolled(String date) {
    return 'Đã đăng ký · $date';
  }

  @override
  String get faceEnrollCard => 'Đăng ký khuôn mặt';

  @override
  String get faceEnrollAction => 'Đăng ký';

  @override
  String get faceReenroll => 'Đăng ký lại';

  @override
  String get faceDelete => 'Xoá mẫu';

  @override
  String get faceDeleteTitle => 'Xoá mẫu khuôn mặt';

  @override
  String get faceDeleteConfirm =>
      'Xoá mẫu khuôn mặt đã đăng ký? Bạn cần đăng ký lại nếu công ty bắt buộc dùng khuôn mặt.';

  @override
  String get faceDeleteSuccess => 'Đã xoá mẫu khuôn mặt';

  @override
  String get faceEnrollSuccess => 'Đã đăng ký khuôn mặt';

  @override
  String get faceEnrollTitle => 'Đăng ký khuôn mặt';

  @override
  String get facePunchTitle => 'Nhận diện khuôn mặt';

  @override
  String get faceLoading => 'Đang tải…';

  @override
  String get faceLookStraight => 'Nhìn thẳng vào camera';

  @override
  String get faceDetected => 'Đã nhận diện khuôn mặt';

  @override
  String get faceCameraError => 'Không mở được camera';

  @override
  String get faceModelError => 'Không tải được mô hình nhận diện';

  @override
  String get faceConsent =>
      'Tôi đồng ý cho BossKin lưu mẫu khuôn mặt của tôi (dữ liệu sinh trắc học) để chấm công.';

  @override
  String get faceNotSupported =>
      'Chấm công bằng khuôn mặt chỉ dùng được trên trình duyệt web';

  @override
  String get faceRequiredTitle => 'Cần đăng ký khuôn mặt';

  @override
  String get faceRequiredEnrollFirst =>
      'Công ty yêu cầu đăng ký khuôn mặt trước khi chấm công. Đăng ký ngay?';

  @override
  String get faceResultLabel => 'Khuôn mặt';

  @override
  String get faceResultMatch => 'Khớp';

  @override
  String get faceResultMismatch => 'Không khớp';

  @override
  String get faceResultNoTemplate => 'Chưa đăng ký';

  @override
  String get faceSettingsTitle => 'Khuôn mặt';

  @override
  String get faceSettingEnabled => 'Chấm công bằng khuôn mặt';

  @override
  String get faceSettingRequired => 'Bắt buộc dùng khuôn mặt khi chấm công';

  @override
  String get faceSettingThreshold => 'Ngưỡng khớp';

  @override
  String get faceSettingStrict => 'Chặt';

  @override
  String get faceSettingLoose => 'Lỏng';

  @override
  String get faceSettingOnMismatch => 'Khi khuôn mặt không khớp';

  @override
  String get faceOnMismatchFlag => 'Cho chấm công và gắn cờ';

  @override
  String get faceOnMismatchBlock => 'Chặn chấm công';

  @override
  String get faceCapture => 'Chụp';

  @override
  String get faceSettingPhoto => 'Lưu ảnh lúc chấm công bằng khuôn mặt';

  @override
  String get faceSettingPhotoDays => 'Số ngày giữ ảnh chấm công';

  @override
  String get punchPhotoError => 'Không tải được ảnh chấm công';

  @override
  String get punchPhotoView => 'Xem ảnh chấm công';

  @override
  String get punchDetailIp => 'IP mạng';

  @override
  String get punchDetailIpInside => 'trong mạng';

  @override
  String get punchDetailIpOutside => 'ngoài mạng';

  @override
  String get ipCheckEnabled => 'Kiểm tra IP mạng khi chấm công';

  @override
  String get allowedIpsLabel => 'IP mạng được phép (mỗi dòng một mục)';

  @override
  String get ipAddCurrent => 'Thêm IP hiện tại';

  @override
  String get featureAttIp => 'Kiểm tra IP mạng';

  @override
  String get ipCheckEnforced => 'Chặn chấm công khi sai IP';

  @override
  String get auditActGradeBandsSave => 'Sửa khung giờ của bậc lương';

  @override
  String get gradeBandSwitch => 'Tính lương theo khung giờ';

  @override
  String get gradeBandCode => 'Mã khung';

  @override
  String get gradeBandFrom => 'Từ giờ';

  @override
  String get gradeBandTo => 'Đến giờ';

  @override
  String get baseOtRate => 'Đơn giá OT cơ bản';

  @override
  String get gradeBandOtRate => 'Đơn giá OT';

  @override
  String get gradeBandRate => 'Đơn giá / giờ';

  @override
  String get gradeBandAdd => 'Thêm khung';

  @override
  String get excelModuleGradeBand => 'Khung giờ tính lương của bậc';

  @override
  String get adminTabMcpKeys => 'Khoá MCP';

  @override
  String get mcpIntro =>
      'Khoá để Claude (hoặc công cụ MCP khác) thao tác thay quản trị viên. Mỗi khoá chỉ làm được trong các công ty và các quyền đã chọn.';

  @override
  String get mcpAdd => 'Tạo khoá';

  @override
  String get mcpName => 'Tên khoá';

  @override
  String get mcpCompanies => 'Công ty được phép';

  @override
  String get mcpPermissions => 'Quyền được phép';

  @override
  String get mcpExpiry => 'Hạn dùng';

  @override
  String get mcpNoExpiry => 'Không hết hạn';

  @override
  String mcpExpiryDays(int n) {
    return '$n ngày';
  }

  @override
  String mcpExpiresOn(String date) {
    return 'Hết hạn $date';
  }

  @override
  String mcpLastUsed(String date) {
    return 'Dùng gần nhất $date';
  }

  @override
  String get mcpNeverUsed => 'Chưa dùng';

  @override
  String mcpCompaniesCount(int n) {
    return '$n công ty';
  }

  @override
  String mcpPermissionsCount(int n) {
    return '$n quyền';
  }

  @override
  String get mcpSelectAll => 'Chọn tất cả';

  @override
  String get mcpClearAll => 'Bỏ chọn';

  @override
  String get mcpViewOnly => 'Chỉ quyền xem';

  @override
  String get mcpCreate => 'Tạo khoá';

  @override
  String get mcpKeyTitle => 'Khoá MCP mới';

  @override
  String get mcpKeyDesc =>
      'Chép khoá này ngay, khoá chỉ hiện một lần và không xem lại được.';

  @override
  String get mcpCopyKey => 'Chép khoá';

  @override
  String get mcpServerUrl => 'Địa chỉ máy chủ MCP';

  @override
  String mcpDeleteConfirm(String name) {
    return 'Xoá khoá $name? Công cụ đang dùng khoá này sẽ mất quyền ngay.';
  }

  @override
  String get mcpEmpty => 'Chưa có khoá MCP nào';

  @override
  String get navGroupData => 'Dữ liệu';

  @override
  String get ctTitle => 'Bảng dữ liệu';

  @override
  String get ctAdd => 'Thêm bảng';

  @override
  String get ctEmpty => 'Chưa có bảng nào';

  @override
  String ctColumnsCount(int n) {
    return '$n cột';
  }

  @override
  String get ctShowInMenu => 'Hiện ở menu';

  @override
  String ctDeleteConfirm(String name) {
    return 'Xoá bảng \"$name\"? Các dòng dữ liệu sẽ không còn truy cập được.';
  }

  @override
  String get ctDialogAdd => 'Thêm bảng';

  @override
  String get ctDialogEdit => 'Sửa bảng';

  @override
  String get ctName => 'Tên bảng';

  @override
  String get ctCode => 'Mã bảng';

  @override
  String ctColumnsTitle(int n) {
    return 'Cột · $n';
  }

  @override
  String get ctAddColumn => 'Thêm cột';

  @override
  String get ctColName => 'Tên cột';

  @override
  String get ctColType => 'Kiểu';

  @override
  String get ctRequired => 'Bắt buộc';

  @override
  String get ctOptions => 'Các lựa chọn (mỗi dòng một lựa chọn)';

  @override
  String get ctDecimals => 'Số lẻ';

  @override
  String get ctMoveUp => 'Lên';

  @override
  String get ctMoveDown => 'Xuống';

  @override
  String get ctTypeText => 'Chữ';

  @override
  String get ctTypeTextarea => 'Đoạn văn';

  @override
  String get ctTypeNumber => 'Số';

  @override
  String get ctTypeMoney => 'Tiền';

  @override
  String get ctTypeDate => 'Ngày';

  @override
  String get ctTypeTime => 'Giờ';

  @override
  String get ctTypeBool => 'Đúng / sai';

  @override
  String get ctTypeSelect => 'Chọn';

  @override
  String get ctTypeEmployee => 'Nhân viên';

  @override
  String get ctTypeDepartment => 'Phòng ban';

  @override
  String get ctSelfEntry => 'Nhân viên tự nhập';

  @override
  String get ctSelfNone => 'Không';

  @override
  String get ctSelfView => 'Chỉ xem dòng của mình';

  @override
  String get ctSelfEnter => 'Xem và nhập dòng của mình';

  @override
  String get ctViewRoles =>
      'Vai trò được vào bảng (trống = mọi vai trò có quyền)';

  @override
  String get ctEditRoles =>
      'Vai trò được nhập dòng (trống = mọi vai trò có quyền)';

  @override
  String get ctAddLabel => 'Tên nút thêm';

  @override
  String get ctFilter => 'Bộ lọc';

  @override
  String get ctColumns => 'Cột hiển thị';

  @override
  String get ctMoreActions => 'Thao tác khác';

  @override
  String get ctYes => 'Có';

  @override
  String get ctNo => 'Không';

  @override
  String get ctChoiceSearchHint => 'Gõ để tìm';

  @override
  String get companyCustomTableLimit => 'Số bảng dữ liệu tối đa';

  @override
  String get companyCustomTableLimitInvalid => 'Nhập số từ 0 đến 200';

  @override
  String get ctColDescription => 'Mô tả';

  @override
  String get ctColGroup => 'Nhóm tiêu đề';

  @override
  String get ctAddRow => 'Thêm dòng';

  @override
  String ctEditRowTitle(String name) {
    return 'Sửa dòng · $name';
  }

  @override
  String get ctNoRows => 'Chưa có dòng nào';

  @override
  String get ctDateFrom => 'Từ ngày';

  @override
  String get ctDateTo => 'Đến ngày';

  @override
  String get ctEmployeeField => 'Nhân viên';

  @override
  String get ctAllEmployees => 'Tất cả nhân viên';

  @override
  String get ctSearchHint => 'Nhập từ khoá';

  @override
  String get ctEmployeeSearchHint => 'Gõ tên hoặc mã nhân viên';

  @override
  String get ctNoMatch => 'Không có kết quả';

  @override
  String ctLoadMore(int shown, int total) {
    return 'Tải thêm · đã hiện $shown / $total';
  }

  @override
  String get ctDeleteRowConfirm => 'Xoá dòng này?';

  @override
  String ctRowsShown(int from, int to, int total) {
    return '$from–$to / $total';
  }

  @override
  String get featureCustomTable =>
      'Bảng dữ liệu tuỳ biến (công ty tự tạo bảng, cột, nhập và xem dữ liệu)';

  @override
  String get permModuleCustomTable => 'Bảng dữ liệu';

  @override
  String get permUiCustomTableView => 'Xem bảng dữ liệu';

  @override
  String get permDescCustomTableView =>
      'Xem dữ liệu các bảng tuỳ biến (theo phạm vi phòng ban)';

  @override
  String get permUiCustomTableEdit => 'Nhập bảng dữ liệu';

  @override
  String get permDescCustomTableEdit => 'Thêm, sửa, xoá dòng của bảng tuỳ biến';

  @override
  String get permUiCustomTableSelf => 'Nhập dữ liệu của tôi';

  @override
  String get permDescCustomTableSelf =>
      'Nhập / xem dòng của chính mình ở bảng tuỳ biến cho phép';

  @override
  String get permUiCustomTableManage => 'Quản lý bảng dữ liệu';

  @override
  String get permDescCustomTableManage =>
      'Tạo và sửa bảng tuỳ biến (cột, menu, quyền theo bảng)';

  @override
  String get ctClear => 'Bỏ chọn';

  @override
  String get markPresent => 'Đánh dấu có mặt';

  @override
  String get manualPresentEnabled =>
      'Cho phép đánh dấu có mặt (không cần ca, giờ vào / ra)';

  @override
  String get gpsMaxAccuracyMeters => 'Sai số GPS tối đa khi chấm công (mét)';
}
