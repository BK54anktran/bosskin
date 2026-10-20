import 'package:flutter/foundation.dart';

import '../repositories/company_setting_repository.dart';
import 'auth_service.dart';

/// Tính năng công ty bật / tắt mà menu cần biết (đăng ký lịch làm việc — V23, địa điểm làm việc — V35).
/// Đọc từ cài đặt công ty; lỗi mạng → coi như tắt, không chặn giao diện.
class CompanyFeatureService extends ChangeNotifier {
  CompanyFeatureService._();
  static final CompanyFeatureService instance = CompanyFeatureService._();

  final _repo = CompanySettingRepository();
  bool _shiftRegistration = false;
  bool _shiftLocation = false;

  bool get shiftRegistration => _shiftRegistration;

  /// Công ty bật địa điểm làm việc ở Cài đặt (và tính năng SHIFT_LOCATION còn bật).
  bool get shiftLocation => _shiftLocation;

  Future<void> refresh() async {
    final user = AuthService.instance.currentUser;
    bool enabled = false;
    bool locationEnabled = false;
    if (user != null && !user.isSystemAdmin) {
      try {
        final data = await _repo.get();
        // V26: cài đặt bật nhưng tính năng đăng ký lịch của công ty tắt → coi như tắt
        enabled = (data['shiftRegistration'] as Map?)?['enabled'] == true && user.hasFeature('SHIFT_REGISTRATION');
        locationEnabled = (data['shiftLocation'] as Map?)?['enabled'] == true && user.hasFeature('SHIFT_LOCATION');
      } catch (_) {}
    }
    if (enabled != _shiftRegistration || locationEnabled != _shiftLocation) {
      _shiftRegistration = enabled;
      _shiftLocation = locationEnabled;
      notifyListeners();
    }
  }
}
