import 'package:flutter/foundation.dart';

import 'package:bosskin_core/data/repositories/company_setting_repository.dart';
import 'package:bosskin_core/data/services/auth_service.dart';

/// Tính năng công ty bật / tắt mà menu cần biết (đăng ký lịch làm việc — V23, địa điểm làm việc — V35).
/// Đọc từ cài đặt công ty; lỗi mạng → coi như tắt, không chặn giao diện.
class CompanyFeatureService extends ChangeNotifier {
  CompanyFeatureService._();
  static final CompanyFeatureService instance = CompanyFeatureService._();

  final _repo = CompanySettingRepository();
  bool _shiftRegistration = false;
  bool _shiftLocation = false;
  bool _workLocations = false;
  bool _punchNote = true;
  bool _workflow = true;
  bool _kpi = false;
  bool _piece = false;
  bool _ot = false;
  bool _manualPresent = false;

  bool get shiftRegistration => _shiftRegistration;

  /// Công ty bật quản lý địa điểm làm việc ở Cài đặt (và tính năng SHIFT_LOCATION còn bật) — hiện menu + danh mục địa điểm.
  bool get workLocations => _workLocations;

  /// Công ty còn bật "gắn địa điểm vào ca" (cần cả quản lý địa điểm): chọn địa điểm khi xếp ca, hiện ở bảng công, báo cáo.
  bool get shiftLocation => _shiftLocation;


  /// V50: công ty cho nhân viên ghi chú lúc chấm công (mặc định bật; lỗi mạng giữ như cũ).
  bool get punchNote => _punchNote;

  /// V55: công ty bật quy trình tự tạo (mặc định bật; tính năng WORKFLOW còn bật).
  bool get workflow => _workflow;

  /// V65: công ty bật KPI (công tắc + tính năng KPI; mặc định tắt).
  bool get kpi => _kpi;

  /// Công ty bật tăng ca (Cài đặt → Chấm công) — hộp Bậc lương hiện ô đơn giá OT của khung giờ.
  bool get otEnabled => _ot;

  /// V120: công ty bật nút "Đánh dấu có mặt" ở Chấm công.
  bool get manualPresent => _manualPresent;

  /// V68: công ty bật lương theo sản phẩm (công tắc + tính năng PIECE; mặc định tắt) — Bậc lương có loại "theo sản phẩm".
  bool get piece => _piece;

  Future<void> refresh() async {
    final user = AuthService.instance.currentUser;
    bool enabled = false;
    bool locationEnabled = false;
    bool locationsEnabled = false;
    bool noteEnabled = _punchNote;
    bool workflowEnabled = _workflow;
    bool kpiEnabled = false;
    bool pieceEnabled = false;
    bool otEnabled = false;
    bool manualPresentEnabled = false;
    if (user != null && !user.isSystemAdmin) {
      try {
        final data = await _repo.get();
        // V26: cài đặt bật nhưng tính năng đăng ký lịch của công ty tắt → coi như tắt
        enabled = (data['shiftRegistration'] as Map?)?['enabled'] == true && user.hasFeature('SHIFT_REGISTRATION');
        locationsEnabled = (data['workLocations'] as Map?)?['enabled'] == true && user.hasFeature('WORK_LOCATION');
        locationEnabled = (data['shiftLocation'] as Map?)?['enabled'] == true && user.hasFeature('SHIFT_LOCATION');
        noteEnabled = (data['attendance'] as Map?)?['punchNoteEnabled'] != false;
        workflowEnabled = (data['workflow'] as Map?)?['enabled'] != false && user.hasFeature('WORKFLOW');
        kpiEnabled = (data['kpi'] as Map?)?['enabled'] == true && user.hasFeature('KPI');
        pieceEnabled = (data['piece'] as Map?)?['enabled'] == true && user.hasFeature('PIECE');
        otEnabled = (data['attendance'] as Map?)?['otEnabled'] == true;
        manualPresentEnabled = (data['attendance'] as Map?)?['manualPresentEnabled'] == true;
      } catch (_) {}
    }
    if (enabled != _shiftRegistration || locationEnabled != _shiftLocation || locationsEnabled != _workLocations || noteEnabled != _punchNote
        || workflowEnabled != _workflow || kpiEnabled != _kpi || pieceEnabled != _piece || otEnabled != _ot || manualPresentEnabled != _manualPresent) {
      _shiftRegistration = enabled;
      _shiftLocation = locationEnabled;
      _workLocations = locationsEnabled;
      _punchNote = noteEnabled;
      _workflow = workflowEnabled;
      _kpi = kpiEnabled;
      _piece = pieceEnabled;
      _ot = otEnabled;
      _manualPresent = manualPresentEnabled;
      notifyListeners();
    }
  }
}
