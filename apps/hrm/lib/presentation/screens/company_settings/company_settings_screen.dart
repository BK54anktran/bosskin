import 'login_policy_section.dart';
import '../../widgets/allowed_ips_field.dart';
import 'package:flutter/material.dart';
import 'time_band_section.dart';

import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import 'package:bosskin/data/services/company_feature_service.dart';
import '../../../data/services/team_approval_service.dart';
import 'package:bosskin_core/data/repositories/company_setting_repository.dart';
import 'package:bosskin/l10n/app_localizations.dart';
import 'package:bosskin_core/presentation/widgets/app_dropdown.dart';
import 'package:bosskin_core/presentation/widgets/collapsible_card.dart';
import '../../widgets/location_picker_field.dart';
import 'package:bosskin_core/data/services/auth_service.dart';
import 'package:bosskin_core/core/utils/company_currency_utils.dart';
import 'package:bosskin_core/presentation/widgets/demo_data_panel.dart';
import 'work_calendar_tab.dart';
import 'package:bosskin_core/presentation/widgets/form_column.dart';

/// Cài đặt công ty: tab "Chung" (quyền COMPANY_SETTING_VIEW) và "Lịch làm việc" (CALENDAR_VIEW, bước J).
/// Múi giờ thường dùng (IANA); múi giờ đang lưu mà không có trong danh sách vẫn hiện.
const _timezoneChoices = [
  'Asia/Ho_Chi_Minh', 'Asia/Bangkok', 'Asia/Phnom_Penh', 'Asia/Vientiane', 'Asia/Singapore', 'Asia/Kuala_Lumpur',
  'Asia/Jakarta', 'Asia/Manila', 'Asia/Shanghai', 'Asia/Hong_Kong', 'Asia/Tokyo', 'Asia/Seoul', 'Asia/Kolkata',
  'Asia/Dubai', 'Australia/Sydney', 'Europe/London', 'Europe/Paris', 'Europe/Berlin', 'America/New_York',
  'America/Chicago', 'America/Los_Angeles', 'UTC',
];

class CompanySettingsScreen extends StatelessWidget {
  const CompanySettingsScreen({super.key});

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final u = AuthService.instance.currentUser;
    final sys = u?.isSystemAdmin ?? false;
    final canGeneral = sys || (u?.can('COMPANY_SETTING_VIEW') ?? false);
    // V26: tab Lịch làm việc gồm cả lịch tuần và ngày lễ → cần cả hai tính năng (thiếu một thì tab sẽ gọi API bị chặn)
    final canCalendar = sys ||
        ((u?.can('CALENDAR_VIEW') ?? false) && (u?.hasFeature('CAL_WORKCAL') ?? true) && (u?.hasFeature('CAL_HOLIDAY') ?? true));
    final tabs = <(String, Widget)>[
      if (canGeneral) (s.companySettingsGeneralTab, const CompanySettingsGeneralTab()),
      if (canCalendar) (s.workCalendarTab, const WorkCalendarTab()),
    ];
    if (tabs.isEmpty) return const SizedBox.shrink();
    if (tabs.length == 1) return tabs.first.$2;
    return DefaultTabController(
      length: tabs.length,
      child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
        TabBar(
          isScrollable: true,
          tabAlignment: TabAlignment.start,
          labelStyle: const TextStyle(fontWeight: FontWeight.w600, fontSize: 13),
          tabs: [for (final t in tabs) Tab(text: t.$1)],
        ),
        Expanded(child: TabBarView(children: [for (final t in tabs) t.$2])),
      ]),
    );
  }
}

class CompanySettingsGeneralTab extends StatefulWidget {
  const CompanySettingsGeneralTab({super.key});

  @override
  State<CompanySettingsGeneralTab> createState() => _CompanySettingsGeneralTabState();
}

class _CompanySettingsGeneralTabState extends State<CompanySettingsGeneralTab> {
  final _repo = CompanySettingRepository();
  bool _loading = true;
  bool _saving = false;
  String? _error;

  bool _dayNightMode = false;
  bool _otEnabled = true;
  TimeOfDay _dayStart = const TimeOfDay(hour: 6, minute: 0);
  TimeOfDay _dayEnd = const TimeOfDay(hour: 22, minute: 0);
  final _hoursPerDayCtrl = TextEditingController(text: '8');
  final _standardWorkDaysCtrl = TextEditingController(text: '22');
  final _cutoffDayCtrl = TextEditingController(text: '1');
  /// Bước L: báo trước hợp đồng hết hạn (ngày)
  /// V26: tính năng công ty đang bật (ẩn mục cài đặt của tính năng tắt).
  bool get _canManageTimeBand =>
      _has('TIME_BAND') && (AuthService.instance.currentUser?.can('TIME_BAND_MANAGE') ?? false);

  bool get _canManageKpi => _has('KPI') && (AuthService.instance.currentUser?.can('KPI_MANAGE') ?? false);

  bool get _canManagePiece => _has('PIECE') && (AuthService.instance.currentUser?.can('PIECE_MANAGE') ?? false);

  bool _has(String feature) => AuthService.instance.currentUser?.hasFeature(feature) ?? true;

  final _contractWarningCtrl = TextEditingController(text: '30');
  int _minWageRegion = 1;
  String _currencyCode = 'VND';
  String _timezone = 'Asia/Ho_Chi_Minh';
  /// Bước M: tỷ lệ BH công ty đóng (%)
  final _employerSocialCtrl = TextEditingController(text: '17.5');
  final _employerHealthCtrl = TextEditingController(text: '3');
  final _employerUnemploymentCtrl = TextEditingController(text: '1');
  bool _standardDaysFromCalendar = false;
  /// Bước K: PERMISSION (mặc định) | MANAGER_THEN_HR
  String _approvalMode = 'PERMISSION';
  bool _shiftRegistrationEnabled = false;
  bool _workflowEnabled = true;
  bool _kpiEnabled = false;
  bool _pieceEnabled = false;
  bool _workLocationsEnabled = false;
  bool _shiftLocationEnabled = false;
  /// V38: khung giờ tính công — bật (đang chỉnh) / đã lưu trên máy chủ (mới quản lý được khung).
  bool _timeBandEnabled = false;
  bool _timeBandSaved = false;

  bool _locationCheckEnabled = false;
  bool _ipCheckEnabled = false;
  bool _ipCheckEnforced = false;
  final _allowedIpsCtrl = TextEditingController();
  bool _deviceBindingEnabled = false;
  bool _checkInWithoutShift = false;
  bool _showPunchLocation = true;
  bool _punchNoteEnabled = true;
  bool _facePunchEnabled = false;
  bool _faceRequired = false;
  bool _punchPhotoEnabled = false;
  final _punchPhotoDaysCtrl = TextEditingController(text: '90');
  double _faceThreshold = 0.5;
  String _faceOnMismatch = 'FLAG';
  final _noShiftSessionCtrl = TextEditingController();
  final _noShiftCountedCtrl = TextEditingController();
  static String _hoursText(Object? v) {
    if (v is! num) return '';
    return v == v.roundToDouble() ? v.toInt().toString() : v.toString();
  }

  double? _checkInLat;
  double? _checkInLng;
  int _checkInRadius = 100;

  final _checkInBeforeCtrl  = TextEditingController(text: '00:30');
  final _checkInAfterCtrl   = TextEditingController(text: '00:30');
  final _checkOutBeforeCtrl = TextEditingController(text: '00:30');
  final _checkOutAfterCtrl  = TextEditingController(text: '00:30');
  final _checkInToleranceCtrl = TextEditingController();
  final _checkOutToleranceCtrl = TextEditingController();
  int? _roundCheckInMinutes;
  int? _roundCheckOutMinutes;
  int? _roundWorkMinutes;

  @override
  void initState() {
    super.initState();
    _load();
  }

  @override
  void dispose() {
    _hoursPerDayCtrl.dispose();
    _standardWorkDaysCtrl.dispose();
    _cutoffDayCtrl.dispose();
    _contractWarningCtrl.dispose();
    _employerSocialCtrl.dispose();
    _employerHealthCtrl.dispose();
    _employerUnemploymentCtrl.dispose();
    _checkInBeforeCtrl.dispose();
    _checkInAfterCtrl.dispose();
    _allowedIpsCtrl.dispose();
    _checkOutBeforeCtrl.dispose();
    _checkOutAfterCtrl.dispose();
    _checkInToleranceCtrl.dispose();
    _checkOutToleranceCtrl.dispose();
    super.dispose();
  }

  static String _percentText(dynamic v, String fallback) {
    final n = (v as num?)?.toDouble();
    if (n == null) return fallback;
    return n == n.roundToDouble() ? n.toInt().toString() : n.toString();
  }

  static double? _percentValue(TextEditingController c) =>
      double.tryParse(c.text.trim().replaceAll(',', '.'));

  Future<void> _load() async {
    setState(() {
      _loading = true;
      _error = null;
    });
    try {
      final data = await _repo.get();
      final attendance = Map<String, dynamic>.from(data['attendance'] as Map);
      final leaves = Map<String, dynamic>.from(data['leaves'] as Map);
      if (!mounted) return;
      setState(() {
        _dayNightMode = attendance['dayNightMode'] == true;
        _otEnabled = attendance['otEnabled'] == true;
        _dayStart = _parseTime(attendance['dayStartTime'] as String?) ?? const TimeOfDay(hour: 6, minute: 0);
        _dayEnd = _parseTime(attendance['dayEndTime'] as String?) ?? const TimeOfDay(hour: 22, minute: 0);
        _hoursPerDayCtrl.text = (leaves['hoursPerDay'] ?? 8).toString();
        final payroll = data['payroll'] as Map<String, dynamic>?;
        _standardWorkDaysCtrl.text = ((payroll?['standardWorkDays'] as num?)?.toInt() ?? 22).toString();
        _cutoffDayCtrl.text = ((payroll?['payrollCutoffDay'] as num?)?.toInt() ?? 1).toString();
        _minWageRegion = (payroll?['minWageRegion'] as num?)?.toInt() ?? 1;
        final regional = data['regional'] as Map?;
        _currencyCode = (regional?['currencyCode'] as String?) ?? 'VND';
        _timezone = (regional?['timezone'] as String?) ?? 'Asia/Ho_Chi_Minh';
        _standardDaysFromCalendar = payroll?['standardDaysFromCalendar'] == true;
        _employerSocialCtrl.text = _percentText(payroll?['employerSocialPercent'], '17.5');
        _employerHealthCtrl.text = _percentText(payroll?['employerHealthPercent'], '3');
        _employerUnemploymentCtrl.text = _percentText(payroll?['employerUnemploymentPercent'], '1');
        _approvalMode = ((data['approval'] as Map?)?['mode'] as String?) ?? 'PERMISSION';
        _shiftRegistrationEnabled = (data['shiftRegistration'] as Map?)?['enabled'] == true;
        _workflowEnabled = (data['workflow'] as Map?)?['enabled'] != false;
        _kpiEnabled = (data['kpi'] as Map?)?['enabled'] == true;
        _pieceEnabled = (data['piece'] as Map?)?['enabled'] == true;
        _workLocationsEnabled = (data['workLocations'] as Map?)?['enabled'] == true;
        _shiftLocationEnabled = (data['shiftLocation'] as Map?)?['enabled'] == true;
        _timeBandEnabled = (data['timeBand'] as Map?)?['enabled'] == true;
        _timeBandSaved = _timeBandEnabled;
        _contractWarningCtrl.text =
            (((data['contract'] as Map?)?['expiryWarningDays'] as num?)?.toInt() ?? 30).toString();
        _locationCheckEnabled = attendance['locationCheckEnabled'] == true;
        _ipCheckEnabled = attendance['ipCheckEnabled'] == true;
        _ipCheckEnforced = attendance['ipCheckEnforced'] == true;
        _allowedIpsCtrl.text = (attendance['allowedIps'] as String?) ?? '';
        _deviceBindingEnabled = attendance['deviceBindingEnabled'] == true;
        _checkInWithoutShift = attendance['checkInWithoutShift'] == true;
        _showPunchLocation = attendance['showPunchLocation'] != false;
        _punchNoteEnabled = attendance['punchNoteEnabled'] != false;
        _facePunchEnabled = attendance['facePunchEnabled'] == true;
        _faceRequired = attendance['faceRequired'] == true;
        _punchPhotoEnabled = attendance['punchPhotoEnabled'] == true;
        _punchPhotoDaysCtrl.text = ((attendance['punchPhotoDays'] as num?)?.toInt() ?? 90).toString();
        _faceThreshold = ((attendance['faceMatchThreshold'] as num?)?.toDouble() ?? 0.5).clamp(0.3, 0.8).toDouble();
        _faceOnMismatch = attendance['faceOnMismatch'] == 'BLOCK' ? 'BLOCK' : 'FLAG';
        _noShiftSessionCtrl.text = _hoursText(attendance['noShiftMaxSessionHours']);
        _noShiftCountedCtrl.text = _hoursText(attendance['noShiftMaxCountedHours']);
        _checkInLat = (attendance['checkInLatitude'] as num?)?.toDouble();
        _checkInLng = (attendance['checkInLongitude'] as num?)?.toDouble();
        _checkInRadius = (attendance['checkInRadiusMeters'] as num?)?.toInt() ?? 100;
        _checkInBeforeCtrl.text  = _minutesToHhmm((attendance['checkInBeforeMinutes']  as num?)?.toInt() ?? 30);
        _checkInAfterCtrl.text   = _minutesToHhmm((attendance['checkInAfterMinutes']   as num?)?.toInt() ?? 30);
        _checkOutBeforeCtrl.text = _minutesToHhmm((attendance['checkOutBeforeMinutes'] as num?)?.toInt() ?? 30);
        _checkOutAfterCtrl.text  = _minutesToHhmm((attendance['checkOutAfterMinutes']  as num?)?.toInt() ?? 30);
        _checkInToleranceCtrl.text = ((attendance['checkInToleranceMinutes'] as num?)?.toInt() ?? '').toString();
        _checkOutToleranceCtrl.text = ((attendance['checkOutToleranceMinutes'] as num?)?.toInt() ?? '').toString();
        _roundCheckInMinutes = (attendance['roundingCheckInMinutes'] as num?)?.toInt();
        _roundCheckOutMinutes = (attendance['roundingCheckOutMinutes'] as num?)?.toInt();
        _roundWorkMinutes = (attendance['roundingWorkMinutes'] as num?)?.toInt();
      });
    } catch (e) {
      if (!mounted) return;
      setState(() => _error = serverMsg(e));
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  // Chuyển số phút -> "HH:mm"
  String _minutesToHhmm(int minutes) {
    final h = (minutes ~/ 60).toString().padLeft(2, '0');
    final m = (minutes % 60).toString().padLeft(2, '0');
    return '$h:$m';
  }

  // Chuyển "HH:mm" -> số phút, null nếu không hợp lệ
  int? _hhmmToMinutes(String s) {
    final parts = s.trim().split(':');
    if (parts.length != 2) return null;
    final h = int.tryParse(parts[0]);
    final m = int.tryParse(parts[1]);
    if (h == null || m == null || h < 0 || m < 0 || m >= 60) return null;
    return h * 60 + m;
  }

  TimeOfDay? _parseTime(String? s) {
    if (s == null) return null;
    final parts = s.split(':');
    if (parts.length < 2) return null;
    final h = int.tryParse(parts[0]);
    final m = int.tryParse(parts[1]);
    if (h == null || m == null) return null;
    return TimeOfDay(hour: h, minute: m);
  }

  String _formatTime(TimeOfDay t) =>
      '${t.hour.toString().padLeft(2, '0')}:${t.minute.toString().padLeft(2, '0')}';

  Future<void> _pickTime(bool isStart) async {
    final picked = await showTimePicker(
      context: context,
      initialTime: isStart ? _dayStart : _dayEnd,
      builder: (context, child) => MediaQuery(
        data: MediaQuery.of(context).copyWith(alwaysUse24HourFormat: true),
        child: child!,
      ),
    );
    if (picked == null) return;
    setState(() {
      if (isStart) {
        _dayStart = picked;
      } else {
        _dayEnd = picked;
      }
    });
  }

  Future<void> _save() async {
    final s = AppLocalizations.of(context);
    final hours = double.tryParse(_hoursPerDayCtrl.text.trim());
    if (hours == null || hours <= 0) {
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(content: Text(s.leaveAmountGtZero), backgroundColor: AppTheme.error),
      );
      return;
    }
    final ciBefore  = _hhmmToMinutes(_checkInBeforeCtrl.text);
    final ciAfter   = _hhmmToMinutes(_checkInAfterCtrl.text);
    final coBefore  = _hhmmToMinutes(_checkOutBeforeCtrl.text);
    final coAfter   = _hhmmToMinutes(_checkOutAfterCtrl.text);
    if (ciBefore == null || ciAfter == null || coBefore == null || coAfter == null) {
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(content: Text(s.invalidTimeFormat), backgroundColor: AppTheme.error),
      );
      return;
    }
    final ciTolText = _checkInToleranceCtrl.text.trim();
    final coTolText = _checkOutToleranceCtrl.text.trim();
    final ciTol = ciTolText.isEmpty ? null : int.tryParse(ciTolText);
    final coTol = coTolText.isEmpty ? null : int.tryParse(coTolText);
    if ((ciTolText.isNotEmpty && (ciTol == null || ciTol < 0)) ||
        (coTolText.isNotEmpty && (coTol == null || coTol < 0))) {
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(content: Text(s.uiToleranceMustBeNonNegative), backgroundColor: AppTheme.error),
      );
      return;
    }

    setState(() => _saving = true);
    try {
      await _repo.update({
        'attendance': {
          'dayNightMode': _dayNightMode,
          'otEnabled': _otEnabled,
          'dayStartTime': _formatTime(_dayStart),
          'dayEndTime': _formatTime(_dayEnd),
          'locationCheckEnabled': _locationCheckEnabled,
          'ipCheckEnabled': _ipCheckEnabled,
          'ipCheckEnforced': _ipCheckEnforced,
          'allowedIps': _allowedIpsCtrl.text.trim(),
          'deviceBindingEnabled': _deviceBindingEnabled,
          'checkInWithoutShift': _checkInWithoutShift,
          'showPunchLocation': _showPunchLocation,
          'punchNoteEnabled': _punchNoteEnabled,
          'facePunchEnabled': _facePunchEnabled,
          'faceRequired': _faceRequired,
          'punchPhotoEnabled': _punchPhotoEnabled,
          if (int.tryParse(_punchPhotoDaysCtrl.text.trim()) != null) 'punchPhotoDays': int.parse(_punchPhotoDaysCtrl.text.trim()),
          'faceMatchThreshold': double.parse(_faceThreshold.toStringAsFixed(2)),
          'faceOnMismatch': _faceOnMismatch,
          'noShiftLimitsSet': true,
          'noShiftMaxSessionHours': double.tryParse(_noShiftSessionCtrl.text.trim().replaceAll(',', '.')),
          'noShiftMaxCountedHours': double.tryParse(_noShiftCountedCtrl.text.trim().replaceAll(',', '.')),
          'checkInLatitude': _checkInLat,
          'checkInLongitude': _checkInLng,
          'checkInRadiusMeters': _checkInRadius,
          'checkInBeforeMinutes': ciBefore,
          'checkInAfterMinutes': ciAfter,
          'checkOutBeforeMinutes': coBefore,
          'checkOutAfterMinutes': coAfter,
          if (ciTol != null) 'checkInToleranceMinutes': ciTol,
          if (coTol != null) 'checkOutToleranceMinutes': coTol,
          // Gửi cả khi null ("Không áp dụng") kèm cờ để máy chủ ghi đè thay vì giữ giá trị cũ
          'roundingSet': true,
          'roundingCheckInMinutes': _roundCheckInMinutes,
          'roundingCheckOutMinutes': _roundCheckOutMinutes,
          'roundingWorkMinutes': _roundWorkMinutes,
        },
        'leaves': {
          'hoursPerDay': hours,
        },
        'payroll': {
          'standardWorkDays': int.tryParse(_standardWorkDaysCtrl.text.trim()) ?? 22,
          'payrollCutoffDay': int.tryParse(_cutoffDayCtrl.text.trim()) ?? 1,
          'minWageRegion': _minWageRegion,
          'standardDaysFromCalendar': _standardDaysFromCalendar,
          'employerSocialPercent': _percentValue(_employerSocialCtrl),
          'employerHealthPercent': _percentValue(_employerHealthCtrl),
          'employerUnemploymentPercent': _percentValue(_employerUnemploymentCtrl),
        },
        'regional': {'currencyCode': _currencyCode, 'timezone': _timezone},
        'approval': {'mode': _approvalMode},
        'contract': {'expiryWarningDays': int.tryParse(_contractWarningCtrl.text.trim()) ?? 30},
        'shiftRegistration': {'enabled': _shiftRegistrationEnabled},
        if (_has('WORKFLOW')) 'workflow': {'enabled': _workflowEnabled},
        'workLocations': {'enabled': _workLocationsEnabled},
        'shiftLocation': {'enabled': _shiftLocationEnabled},
        if (_canManageTimeBand) 'timeBand': {'enabled': _timeBandEnabled},
        if (_canManageKpi) 'kpi': {'enabled': _kpiEnabled},
        if (_canManagePiece) 'piece': {'enabled': _pieceEnabled},
      });
      if (!mounted) return;
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(content: Text(s.saveSuccess), backgroundColor: AppTheme.secondary),
      );
      TeamApprovalService.instance.refresh();
      CompanyFeatureService.instance.refresh();
      // Tiền tệ / múi giờ mới nằm trong phiên đăng nhập → lấy lại ngay
      AuthService.instance.syncPermissions(force: true);
    } catch (e) {
      if (!mounted) return;
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(content: Text(serverMsg(e)), backgroundColor: AppTheme.error),
      );
    } finally {
      if (mounted) setState(() => _saving = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);

    if (_loading) {
      return const Center(child: CircularProgressIndicator());
    }

    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        Expanded(
          child: RefreshIndicator(
            onRefresh: _load,
            child: ListView(
              padding: const EdgeInsets.all(20),
              children: [
                Center(
                  child: ConstrainedBox(
                    constraints: const BoxConstraints(maxWidth: 900),
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.stretch,
                      children: [
                        if (_error != null)
                          Text(_error!, style: const TextStyle(color: AppTheme.error)),
                  CollapsibleCard(
                    title: s.regionalSettings,
                    children: [
                          const SizedBox(height: 12),
                          AppDropdown<String>(
                            value: _timezone,
                            label: s.timezoneLabel,
                            items: [
                              for (final z in {..._timezoneChoices, _timezone})
                                DropdownMenuItem(value: z, child: Text(z)),
                            ],
                            onChanged: (v) => setState(() => _timezone = v ?? _timezone),
                          ),
                          const SizedBox(height: 4),
                          Text(s.timezoneHint, style: TextStyle(fontSize: 12, color: AppTheme.textSecondary)),
                          const SizedBox(height: 12),
                          AppDropdown<String>(
                            value: _currencyCode,
                            label: s.currencyLabel,
                            items: [
                              for (final c in companyCurrencies)
                                DropdownMenuItem(value: c.code, child: Text('${c.code} (${c.symbol})')),
                            ],
                            onChanged: (v) => setState(() => _currencyCode = v ?? _currencyCode),
                          ),
                          const SizedBox(height: 4),
                          Text(s.currencyHint, style: TextStyle(fontSize: 12, color: AppTheme.textSecondary)),
                    ],
                  ),
                  if (_has('ATT_SHEET'))
                  CollapsibleCard(
                    title: s.companyGroupWorkTime,
                    children: [
                          SwitchListTile(
                            contentPadding: EdgeInsets.zero,
                            value: _dayNightMode,
                            onChanged: (v) => setState(() => _dayNightMode = v),
                            title: Text(s.companySettingDayNightMode),
                          ),
                          if (_dayNightMode) ...[
                            const SizedBox(height: 4),
                            Row(
                              children: [
                                Expanded(
                                  child: _TimePickerTile(
                                    label: s.companySettingDayFrom,
                                    time: _dayStart,
                                    onTap: () => _pickTime(true),
                                  ),
                                ),
                                const SizedBox(width: 12),
                                Expanded(
                                  child: _TimePickerTile(
                                    label: s.companySettingDayTo,
                                    time: _dayEnd,
                                    onTap: () => _pickTime(false),
                                  ),
                                ),
                              ],
                            ),
                            Padding(
                              padding: const EdgeInsets.only(top: 6, bottom: 2),
                              child: Text(
                                s.companySettingNightSummary(_formatTime(_dayEnd), _formatTime(_dayStart)),
                                style: const TextStyle(fontSize: 12, color: Color(0xFF607D8B)),
                              ),
                            ),
                            const SizedBox(height: 4),
                          ],
                          SwitchListTile(
                            contentPadding: EdgeInsets.zero,
                            value: _otEnabled,
                            onChanged: (v) => setState(() => _otEnabled = v),
                            title: Text(s.companySettingOtMode),
                          ),
                          if (_canManageTimeBand) ...[
                          SwitchListTile(
                            contentPadding: EdgeInsets.zero,
                            value: _timeBandEnabled,
                            onChanged: (v) => setState(() => _timeBandEnabled = v),
                            title: Text(s.timeBandSettingEnabled),
                          ),
                          Text(s.timeBandSettingHelper,
                              style: TextStyle(fontSize: 12, color: AppTheme.textSecondary)),
                          if (_timeBandEnabled) ...[
                            const SizedBox(height: 12),
                            if (_timeBandSaved) const TimeBandSection() else Text(s.timeBandSaveFirst,
                                style: const TextStyle(fontSize: 12, color: AppTheme.warning)),
                          ],
                          ],
                    ],
                  ),
                  if (_has('ATT_SELF'))
                  CollapsibleCard(
                    title: s.companyGroupPunchMode,
                    children: [
                          SwitchListTile(
                            contentPadding: EdgeInsets.zero,
                            value: _punchNoteEnabled,
                            onChanged: (v) => setState(() => _punchNoteEnabled = v),
                            title: Text(s.punchNoteEnabled),
                          ),
                          if (_has('ATT_NOSHIFT'))
                          SwitchListTile(
                            contentPadding: EdgeInsets.zero,
                            value: _checkInWithoutShift,
                            onChanged: (v) => setState(() => _checkInWithoutShift = v),
                            title: Text(s.checkInWithoutShiftEnabled),
                            subtitle: Text(s.checkInWithoutShiftHint, style: const TextStyle(fontSize: 12)),
                          ),
                          if (_has('ATT_NOSHIFT') && _checkInWithoutShift) ...[
                            const SizedBox(height: 4),
                            Wrap(spacing: 12, runSpacing: 12, children: [
                              SizedBox(
                                width: 260,
                                child: TextField(
                                  controller: _noShiftSessionCtrl,
                                  keyboardType: const TextInputType.numberWithOptions(decimal: true),
                                  decoration: InputDecoration(
                                    labelText: s.noShiftMaxSessionHours,
                                    helperText: s.noShiftMaxSessionHint,
                                    helperMaxLines: 4,
                                    hintText: '24',
                                  ),
                                ),
                              ),
                              SizedBox(
                                width: 260,
                                child: TextField(
                                  controller: _noShiftCountedCtrl,
                                  keyboardType: const TextInputType.numberWithOptions(decimal: true),
                                  decoration: InputDecoration(
                                    labelText: s.noShiftMaxCountedHours,
                                    helperText: s.noShiftMaxCountedHint,
                                    helperMaxLines: 4,
                                  ),
                                ),
                              ),
                            ]),
                          ],
                    ],
                  ),
                  if (_has('FACE_PUNCH'))
                  CollapsibleCard(
                    title: s.faceSettingsTitle,
                    children: [
                      SwitchListTile(
                        contentPadding: EdgeInsets.zero,
                        value: _facePunchEnabled,
                        onChanged: (v) => setState(() => _facePunchEnabled = v),
                        title: Text(s.faceSettingEnabled),
                      ),
                      if (_facePunchEnabled) ...[
                        SwitchListTile(
                          contentPadding: EdgeInsets.zero,
                          value: _faceRequired,
                          onChanged: (v) => setState(() => _faceRequired = v),
                          title: Text(s.faceSettingRequired),
                        ),
                        SwitchListTile(
                          contentPadding: EdgeInsets.zero,
                          value: _punchPhotoEnabled,
                          onChanged: (v) => setState(() => _punchPhotoEnabled = v),
                          title: Text(s.faceSettingPhoto),
                        ),
                        FormColumn(children: [
                          if (_punchPhotoEnabled)
                            TextField(
                              controller: _punchPhotoDaysCtrl,
                              keyboardType: TextInputType.number,
                              decoration: InputDecoration(labelText: s.faceSettingPhotoDays),
                            ),
                          Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
                            Row(children: [
                              Text(s.faceSettingThreshold, style: TextStyle(color: AppTheme.textSecondary, fontSize: 13)),
                              const Spacer(),
                              Text(_faceThreshold.toStringAsFixed(2),
                                  style: TextStyle(fontWeight: FontWeight.w700, color: AppTheme.textPrimary)),
                            ]),
                            Slider(
                              value: _faceThreshold,
                              min: 0.3,
                              max: 0.8,
                              divisions: 50,
                              onChanged: (v) => setState(() => _faceThreshold = v),
                            ),
                            Row(children: [
                              Text(s.faceSettingStrict, style: TextStyle(color: AppTheme.textSecondary, fontSize: 12)),
                              const Spacer(),
                              Text(s.faceSettingLoose, style: TextStyle(color: AppTheme.textSecondary, fontSize: 12)),
                            ]),
                          ]),
                          AppDropdown<String>(
                            value: _faceOnMismatch,
                            label: s.faceSettingOnMismatch,
                            items: [
                              DropdownMenuItem(value: 'FLAG', child: Text(s.faceOnMismatchFlag)),
                              DropdownMenuItem(value: 'BLOCK', child: Text(s.faceOnMismatchBlock)),
                            ],
                            onChanged: (v) => setState(() => _faceOnMismatch = v ?? 'FLAG'),
                          ),
                        ]),
                      ],
                    ],
                  ),
                  if (_has('ATT_SELF'))
                  CollapsibleCard(
                    title: s.companyGroupLocationDevice,
                    children: [
                          if (_has('ATT_GEOFENCE'))
                          SwitchListTile(
                            contentPadding: EdgeInsets.zero,
                            value: _locationCheckEnabled,
                            onChanged: (v) => setState(() => _locationCheckEnabled = v),
                            title: Text(s.locationCheckEnabled),
                          ),
                          if (_has('ATT_IP'))
                          SwitchListTile(
                            contentPadding: EdgeInsets.zero,
                            value: _ipCheckEnabled,
                            onChanged: (v) => setState(() => _ipCheckEnabled = v),
                            title: Text(s.ipCheckEnabled),
                          ),
                          if (_ipCheckEnabled && _has('ATT_IP')) ...[
                            const SizedBox(height: FormSpacing.field),
                            AllowedIpsField(controller: _allowedIpsCtrl),
                            SwitchListTile(
                              contentPadding: EdgeInsets.zero,
                              value: _ipCheckEnforced,
                              onChanged: (v) => setState(() => _ipCheckEnforced = v),
                              title: Text(s.ipCheckEnforced),
                            ),
                            const SizedBox(height: FormSpacing.field),
                          ],
                          if (_has('ATT_DEVICE'))
                          SwitchListTile(
                            contentPadding: EdgeInsets.zero,
                            value: _deviceBindingEnabled,
                            onChanged: (v) => setState(() => _deviceBindingEnabled = v),
                            title: Text(s.deviceBindingEnabled),
                            subtitle: Text(s.deviceBindingHint, style: const TextStyle(fontSize: 12)),
                          ),
                          SwitchListTile(
                            contentPadding: EdgeInsets.zero,
                            value: _showPunchLocation,
                            onChanged: (v) => setState(() => _showPunchLocation = v),
                            title: Text(s.showPunchLocationEnabled),
                            subtitle: Text(s.showPunchLocationHint, style: const TextStyle(fontSize: 12)),
                          ),
                          if (_locationCheckEnabled && _has('ATT_GEOFENCE')) ...[
                            const SizedBox(height: 8),
                            LocationPickerField(
                              latitude: _checkInLat,
                              longitude: _checkInLng,
                              radiusMeters: _checkInRadius,
                              onChanged: (lat, lng, r) => setState(() {
                                _checkInLat = lat;
                                _checkInLng = lng;
                                _checkInRadius = r;
                              }),
                            ),
                          ],
                    ],
                  ),
                  if (_has('ATT_SHEET'))
                  CollapsibleCard(
                    title: s.companySettingAttendanceWindowTitle,
                    children: [
                          const SizedBox(height: 12),
                          Row(
                            children: [
                              Expanded(
                                child: TextFormField(
                                  controller: _checkInBeforeCtrl,
                                  decoration: InputDecoration(labelText: s.companySettingCheckInBefore),
                                ),
                              ),
                              const SizedBox(width: 12),
                              Expanded(
                                child: TextFormField(
                                  controller: _checkInAfterCtrl,
                                  decoration: InputDecoration(labelText: s.companySettingCheckInAfter),
                                ),
                              ),
                            ],
                          ),
                          const SizedBox(height: 12),
                          Row(
                            children: [
                              Expanded(
                                child: TextFormField(
                                  controller: _checkOutBeforeCtrl,
                                  decoration: InputDecoration(labelText: s.companySettingCheckOutBefore),
                                ),
                              ),
                              const SizedBox(width: 12),
                              Expanded(
                                child: TextFormField(
                                  controller: _checkOutAfterCtrl,
                                  decoration: InputDecoration(labelText: s.companySettingCheckOutAfter),
                                ),
                              ),
                            ],
                          ),
                          const SizedBox(height: 12),
                          Row(
                            children: [
                              Expanded(
                                child: TextFormField(
                                  controller: _checkInToleranceCtrl,
                                  keyboardType: TextInputType.number,
                                  decoration: InputDecoration(labelText: s.uiCheckInToleranceMinutes),
                                ),
                              ),
                              const SizedBox(width: 12),
                              Expanded(
                                child: TextFormField(
                                  controller: _checkOutToleranceCtrl,
                                  keyboardType: TextInputType.number,
                                  decoration: InputDecoration(labelText: s.uiCheckOutToleranceMinutes),
                                ),
                              ),
                            ],
                          ),
                          const SizedBox(height: 12),
                          Row(
                            children: [
                              Expanded(
                                child: DropdownButtonFormField<int?>(
                                  initialValue: _roundCheckInMinutes,
                                  isExpanded: true,
                                  decoration: InputDecoration(labelText: s.uiRoundCheckIn),
                                  items: const [null, 1, 5, 15, 30, 60]
                                      .map((v) => DropdownMenuItem<int?>(
                                            value: v,
                                            child: Text(v == null ? s.uiNotApplied : s.uiMinutesValue('$v')),
                                          ))
                                      .toList(),
                                  onChanged: (v) => setState(() => _roundCheckInMinutes = v),
                                ),
                              ),
                              const SizedBox(width: 12),
                              Expanded(
                                child: DropdownButtonFormField<int?>(
                                  initialValue: _roundCheckOutMinutes,
                                  isExpanded: true,
                                  decoration: InputDecoration(labelText: s.uiRoundCheckOut),
                                  items: const [null, 1, 5, 15, 30, 60]
                                      .map((v) => DropdownMenuItem<int?>(
                                            value: v,
                                            child: Text(v == null ? s.uiNotApplied : s.uiMinutesValue('$v')),
                                          ))
                                      .toList(),
                                  onChanged: (v) => setState(() => _roundCheckOutMinutes = v),
                                ),
                              ),
                            ],
                          ),
                          const SizedBox(height: 12),
                          DropdownButtonFormField<int?>(
                            initialValue: _roundWorkMinutes,
                            isExpanded: true,
                            decoration: InputDecoration(labelText: s.uiRoundWorkHours),
                            items: const [null, 1, 5, 15, 30, 60]
                                .map((v) => DropdownMenuItem<int?>(
                                      value: v,
                                      child: Text(v == null ? s.uiNotApplied : s.uiMinutesValue('$v')),
                                    ))
                                .toList(),
                            onChanged: (v) => setState(() => _roundWorkMinutes = v),
                          ),
                    ],
                  ),
                  if (_has('SHIFT_REGISTRATION') || _has('SHIFT_LOCATION'))
                  CollapsibleCard(
                    title: s.companyGroupShiftSchedule,
                    children: [
                          if (_has('SHIFT_REGISTRATION')) ...[
                          SwitchListTile(
                            contentPadding: EdgeInsets.zero,
                            value: _shiftRegistrationEnabled,
                            onChanged: (v) => setState(() => _shiftRegistrationEnabled = v),
                            title: Text(s.shiftRegSettingEnabled),
                          ),
                          Text(s.shiftRegSettingHelper,
                              style: TextStyle(fontSize: 12, color: AppTheme.textSecondary)),
                          ],
                          if (_has('SHIFT_LOCATION')) ...[
                          SwitchListTile(
                            contentPadding: EdgeInsets.zero,
                            value: _shiftLocationEnabled,
                            onChanged: (v) => setState(() => _shiftLocationEnabled = v),
                            title: Text(s.shiftLocationSettingEnabled),
                          ),
                          Text(s.shiftLocationSettingHelper,
                              style: TextStyle(fontSize: 12, color: AppTheme.textSecondary)),
                          ],
                    ],
                  ),
                  if (_has('WORK_LOCATION'))
                  CollapsibleCard(
                    title: s.workLocationsManageTitle,
                    children: [
                          SwitchListTile(
                            contentPadding: EdgeInsets.zero,
                            value: _workLocationsEnabled,
                            onChanged: (v) => setState(() => _workLocationsEnabled = v),
                            title: Text(s.workLocationsSettingEnabled),
                          ),
                    ],
                  ),
                  if (_has('LEAVE_BASIC'))
                  CollapsibleCard(
                    title: s.companySettingLeaveTitle,
                    children: [
                          const SizedBox(height: FormSpacing.field),
                          TextFormField(
                            controller: _hoursPerDayCtrl,
                            keyboardType: const TextInputType.numberWithOptions(decimal: true),
                            decoration: InputDecoration(labelText: s.leaveHoursPerDay),
                          ),
                    ],
                  ),
                  if (_has('PAY_BASIC'))
                  CollapsibleCard(
                    title: s.payrollSettings,
                    children: [
                          SwitchListTile(
                            contentPadding: EdgeInsets.zero,
                            value: _standardDaysFromCalendar,
                            onChanged: (v) => setState(() => _standardDaysFromCalendar = v),
                            title: Text(s.standardDaysFromCalendar),
                            subtitle: Text(s.standardDaysFromCalendarHint, style: const TextStyle(fontSize: 12)),
                          ),
                          if (!_standardDaysFromCalendar) ...[
                            const SizedBox(height: FormSpacing.field),
                            TextFormField(
                              controller: _standardWorkDaysCtrl,
                              keyboardType: TextInputType.number,
                              decoration: InputDecoration(
                                labelText: s.standardWorkDaysLabel,
                                suffixText: s.daysSuffix,
                              ),
                            ),
                          ],
                          const SizedBox(height: 12),
                          TextFormField(
                            controller: _cutoffDayCtrl,
                            keyboardType: TextInputType.number,
                            decoration: InputDecoration(
                              labelText: s.payrollCutoffDayLabel,
                              suffixText: s.daysSuffix,
                              helperText: s.uiPayrollCutoffDayHelper,
                            ),
                          ),
                          if (_has('PAY_TAX_INS')) ...[
                          const SizedBox(height: 12),
                          AppDropdown<int>(
                            value: _minWageRegion,
                            label: s.minWageRegionLabel,
                            items: [
                              for (var r = 1; r <= 4; r++)
                                DropdownMenuItem(value: r, child: Text(s.minWageRegionOption(r))),
                            ],
                            onChanged: (v) => setState(() => _minWageRegion = v ?? 1),
                          ),
                          const SizedBox(height: 4),
                          Text(s.minWageRegionHelper,
                              style: TextStyle(fontSize: 12, color: AppTheme.textSecondary)),
                          ],
                          if (_has('PAY_EMPLOYER_COST')) ...[
                          const SizedBox(height: 16),
                          Text(s.employerInsuranceTitle, style: const TextStyle(fontWeight: FontWeight.w600)),
                          const SizedBox(height: 8),
                          Row(children: [
                            for (final (ctrl, label) in [
                              (_employerSocialCtrl, s.employerSocialPercent),
                              (_employerHealthCtrl, s.employerHealthPercent),
                              (_employerUnemploymentCtrl, s.employerUnemploymentPercent),
                            ]) ...[
                              Expanded(
                                child: TextFormField(
                                  controller: ctrl,
                                  keyboardType: const TextInputType.numberWithOptions(decimal: true),
                                  decoration: InputDecoration(labelText: label, suffixText: '%'),
                                ),
                              ),
                              const SizedBox(width: 8),
                            ],
                          ]),
                          const SizedBox(height: 4),
                          Text(s.employerInsuranceHelper,
                              style: TextStyle(fontSize: 12, color: AppTheme.textSecondary)),
                          ],
                    ],
                  ),
                  if (_canManagePiece)
                  CollapsibleCard(
                    title: s.pieceTitle,
                    children: [
                      SwitchListTile(
                        contentPadding: EdgeInsets.zero,
                        value: _pieceEnabled,
                        onChanged: (v) => setState(() => _pieceEnabled = v),
                        title: Text(s.pieceSettingEnabled),
                      ),
                    ],
                  ),
                  if (_has('HR_MANAGER_APPROVAL') || _has('HR_CONTRACT_ALERT'))
                  CollapsibleCard(
                    title: s.approvalModeTitle,
                    children: [
                          if (_has('HR_MANAGER_APPROVAL')) ...[
                          const SizedBox(height: FormSpacing.field),
                          AppDropdown<String>(
                            value: _approvalMode,
                            label: s.approvalModeLabel,
                            items: [
                              DropdownMenuItem(value: 'PERMISSION', child: Text(s.approvalModePermission)),
                              DropdownMenuItem(value: 'MANAGER_THEN_HR', child: Text(s.approvalModeManagerThenHr)),
                            ],
                            onChanged: (v) => setState(() => _approvalMode = v ?? 'PERMISSION'),
                          ),
                          const SizedBox(height: 4),
                          Text(s.approvalModeHelper,
                              style: TextStyle(fontSize: 12, color: AppTheme.textSecondary)),
                          ],
                          if (_has('HR_CONTRACT_ALERT')) ...[
                          const SizedBox(height: 12),
                          TextField(
                            controller: _contractWarningCtrl,
                            keyboardType: TextInputType.number,
                            decoration: InputDecoration(
                              labelText: s.companyContractWarningDays,
                              helperText: s.companyContractWarningDaysHelper,
                            ),
                          ),
                          ],
                    ],
                  ),
                  if (_has('WORKFLOW'))
                  CollapsibleCard(
                    title: s.wfTitle,
                    children: [
                      SwitchListTile(
                        contentPadding: EdgeInsets.zero,
                        value: _workflowEnabled,
                        onChanged: (v) => setState(() => _workflowEnabled = v),
                        title: Text(s.wfSettingEnabled),
                      ),
                    ],
                  ),
                  if (_canManageKpi)
                  CollapsibleCard(
                    title: s.kpiTitle,
                    children: [
                      SwitchListTile(
                        contentPadding: EdgeInsets.zero,
                        value: _kpiEnabled,
                        onChanged: (v) => setState(() => _kpiEnabled = v),
                        title: Text(s.kpiSettingEnabled),
                      ),
                    ],
                  ),
                  if (AuthService.instance.currentUser?.can('COMPANY_SETTING_MANAGE') ?? false)
                    const LoginPolicySection(),
                  if (AuthService.instance.currentUser?.can('COMPANY_SETTING_MANAGE') ?? false)
                    CollapsibleCard(
                      title: s.demoDataTitle,
                      children: const [DemoDataPanel()],
                    ),
                      ],
                    ),
                  ),
                ),
              ],
            ),
          ),
        ),
        // Nút Lưu cố định ở đáy: lưu mọi thay đổi ở các mục, kể cả mục đang đóng
        Container(
          decoration: BoxDecoration(
            color: AppTheme.background,
            border: Border(top: BorderSide(color: AppTheme.border)),
          ),
          padding: const EdgeInsets.fromLTRB(16, 10, 16, 10),
          alignment: Alignment.centerRight,
          child: FilledButton.icon(
            onPressed: _saving ? null : _save,
            icon: const Icon(Icons.save_outlined),
            label: Text(s.save),
          ),
        ),
      ],
    );
  }
}

class _TimePickerTile extends StatelessWidget {
  final String label;
  final TimeOfDay time;
  final VoidCallback onTap;

  const _TimePickerTile({required this.label, required this.time, required this.onTap});

  @override
  Widget build(BuildContext context) {
    final hh = time.hour.toString().padLeft(2, '0');
    final mm = time.minute.toString().padLeft(2, '0');
    return InkWell(
      onTap: onTap,
      borderRadius: BorderRadius.circular(8),
      child: Container(
        padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 10),
        decoration: BoxDecoration(
          border: Border.all(color: const Color(0xFFBDBDBD)),
          borderRadius: BorderRadius.circular(8),
        ),
        child: Row(
          children: [
            const Icon(Icons.access_time, size: 18, color: Color(0xFF607D8B)),
            const SizedBox(width: 8),
            Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(label, style: const TextStyle(fontSize: 11, color: Color(0xFF607D8B))),
                Text('$hh:$mm', style: const TextStyle(fontSize: 15, fontWeight: FontWeight.w600)),
              ],
            ),
          ],
        ),
      ),
    );
  }
}
