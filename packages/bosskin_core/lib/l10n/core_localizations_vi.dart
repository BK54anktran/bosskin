// ignore: unused_import
import 'package:intl/intl.dart' as intl;
import 'core_localizations.dart';

// ignore_for_file: type=lint

/// The translations for Vietnamese (`vi`).
class CoreLocalizationsVi extends CoreLocalizations {
  CoreLocalizationsVi([String locale = 'vi']) : super(locale);

  @override
  String get appName => 'BossKin';

  @override
  String get dashboard => 'Tổng quan';

  @override
  String get roles => 'Phân quyền';

  @override
  String get attendance => 'Chấm công';

  @override
  String get checkInOut => 'Check-in / Check-out';

  @override
  String get logout => 'Đăng xuất';

  @override
  String get save => 'Lưu';

  @override
  String get cancel => 'Hủy';

  @override
  String get confirm => 'Xác nhận';

  @override
  String get close => 'Đóng';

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
  String adminStatsMonth(int month, int year) {
    return 'Tháng $month/$year';
  }

  @override
  String get shiftReminderTitle => 'Nhắc nhở ca làm';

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
}
