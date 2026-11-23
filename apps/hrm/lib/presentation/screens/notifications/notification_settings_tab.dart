import 'package:bosskin/data/services/hrm_notification_settings.dart';
import 'package:flutter/foundation.dart' show kIsWeb;
import 'package:flutter/material.dart';
import 'package:flutter/services.dart' show FilteringTextInputFormatter;
import 'package:bosskin/l10n/app_localizations.dart';

import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import 'package:bosskin_core/data/services/notification_service.dart';
import 'package:bosskin_core/data/services/profile_service.dart';
import 'package:bosskin_core/presentation/widgets/collapsible_card.dart';

/// Cài đặt thông báo của tài khoản (lưu ở máy chủ, dùng chung mọi thiết bị): nhắc ca, nhắc check-in / check-out,
/// và — với quản lý trực tiếp — báo nhân viên đi trễ / về sớm / vắng mặt.
class NotificationSettingsTab extends StatefulWidget {
  const NotificationSettingsTab({super.key});

  @override
  State<NotificationSettingsTab> createState() => _NotificationSettingsTabState();
}

class _NotificationSettingsTabState extends State<NotificationSettingsTab> {
  static const _reminderOptions = [15, 30, 60, 90, 120];
  static const _checkInOutOptions = [5, 10, 15, 30];

  bool _loading = true;
  String? _error;
  bool _saving = false;
  bool _registering = false;
  bool _hasToken = false; // thiết bị này đã có mã nhận thông báo (đã cấp quyền)
  bool _thisRegistered = false; // máy chủ đang giữ mã của thiết bị này

  int _devices = 0;
  Map<String, bool> _cats = {};
  Map<String, bool> _avail = {};
  bool _shiftEnabled = false;
  int _shiftMinutes = 30;
  bool _checkInOutEnabled = false;
  int _checkInOutMinutes = 5;
  bool _lateAlert = false;
  bool _earlyLeaveAlert = false;
  bool _checkInAlert = false;
  bool _checkOutAlert = false;
  bool _absentAlert = false;
  final _absentMinutesCtrl = TextEditingController(text: '15');
  bool _missedCheckoutAlert = false;
  final _missedCheckoutMinutesCtrl = TextEditingController(text: '15');

  /// Mục chỉ hiện khi đủ quyền và tính năng / cài đặt công ty đang bật (máy chủ quyết định).
  bool _av(String key) => _avail[key] == true;
  bool _on(String key) => _cats[key] ?? true;

  @override
  void initState() {
    super.initState();
    _load();
  }

  @override
  void dispose() {
    _absentMinutesCtrl.dispose();
    _missedCheckoutMinutesCtrl.dispose();
    super.dispose();
  }

  /// Số phút báo vắng hợp lệ (5–120) hoặc null.
  int? get _absentMinutes => _parseAlertMinutes(_absentMinutesCtrl);

  /// Số phút báo quên check-out hợp lệ (5–120) hoặc null.
  int? get _missedCheckoutMinutes => _parseAlertMinutes(_missedCheckoutMinutesCtrl);

  static int? _parseAlertMinutes(TextEditingController ctrl) {
    final v = int.tryParse(ctrl.text.trim());
    return v != null && v >= 5 && v <= 120 ? v : null;
  }

  Future<void> _load() async {
    setState(() {
      _loading = true;
      _error = null;
    });
    try {
      final token = await NotificationService.instance.deviceToken(); // null: chưa có mã thiết bị (chưa cấp quyền / chưa có Firebase)
      final n = await ProfileService.instance.getNotificationSettings(fcmToken: token);
      if (!mounted) return;
      setState(() {
        _devices = n.deviceCount;
        _hasToken = token != null;
        _thisRegistered = n.thisDeviceRegistered == true;
        _cats = Map.of(n.categories);
        _avail = n.available;
        _shiftEnabled = n.shiftReminderMinutes != null;
        _shiftMinutes = n.shiftReminderMinutes ?? 30;
        _checkInOutEnabled = n.checkInOutNotifMinutes != null;
        _checkInOutMinutes = n.checkInOutNotifMinutes ?? 5;
        _lateAlert = n.lateAlert;
        _earlyLeaveAlert = n.earlyLeaveAlert;
        _checkInAlert = n.checkInAlert;
        _checkOutAlert = n.checkOutAlert;
        _absentAlert = n.absentAlert;
        _absentMinutesCtrl.text = '${n.absentMinutes}';
        _missedCheckoutAlert = n.missedCheckoutAlert;
        _missedCheckoutMinutesCtrl.text = '${n.missedCheckoutMinutes}';
      });
    } catch (e) {
      if (mounted) setState(() => _error = serverMsg(e));
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  bool get _wantsPush => (_av('SHIFT_REMINDER') && _shiftEnabled) || (_av('CHECK_IN_OUT') && _checkInOutEnabled) || _cats.entries.any((e) => e.value && _av(e.key)) || _checkInOutEnabled || _lateAlert || _earlyLeaveAlert || _checkInAlert || _checkOutAlert || _absentAlert || _missedCheckoutAlert;

  void _snack(String msg, {bool success = false}) {
    ScaffoldMessenger.of(context).showSnackBar(SnackBar(
      content: Text(msg),
      backgroundColor: success ? AppTheme.secondary : AppTheme.error,
    ));
  }

  /// Gắn thiết bị này vào tài khoản (nếu có bật gì) và lưu cài đặt.
  Future<void> _save() async {
    final s = AppLocalizations.of(context);
    if (_av('MANAGER_ATTENDANCE') && ((_absentAlert && _absentMinutes == null) || (_missedCheckoutAlert && _missedCheckoutMinutes == null))) {
      _snack(s.absentMinutesInvalid);
      return;
    }
    setState(() => _saving = true);
    try {
      final shift = _shiftEnabled ? _shiftMinutes : null;
      final inOut = _checkInOutEnabled ? _checkInOutMinutes : null;
      if (!_wantsPush) {
        await saveHrmNotificationSettings(
          shiftReminderMinutes: null,
          checkInOutNotifMinutes: null,
          lateAlert: false,
          earlyLeaveAlert: false,
          checkInAlert: false,
          checkOutAlert: false,
          absentAlert: false,
          absentMinutes: _absentMinutes,
          missedCheckoutAlert: false,
          missedCheckoutMinutes: _missedCheckoutMinutes,
          categories: _cats,
        );
      } else {
        // Bản web: trình duyệt chỉ cho xin quyền thông báo ngay sau một lần bấm nút
        if (kIsWeb &&
            NotificationService.instance.available &&
            !await NotificationService.instance.ensurePermission()) {
          if (mounted) _snack(s.notificationPermissionDeniedWeb);
          return;
        }
        await registerHrmNotificationToken(
          shiftReminderMinutes: shift,
          checkInOutNotifMinutes: inOut,
          lateAlert: _lateAlert,
          earlyLeaveAlert: _earlyLeaveAlert,
          checkInAlert: _checkInAlert,
          checkOutAlert: _checkOutAlert,
          absentAlert: _absentAlert,
          absentMinutes: _absentMinutes,
          missedCheckoutAlert: _missedCheckoutAlert,
          missedCheckoutMinutes: _missedCheckoutMinutes,
          categories: _cats,
        );
      }
      await _load();
      if (mounted) _snack(s.notificationSaveSuccess, success: true);
    } catch (e) {
      if (mounted) _snack('${s.errorPrefix}: ${serverMsg(e)}');
    } finally {
      if (mounted) setState(() => _saving = false);
    }
  }

  /// Đăng ký thiết bị này nhận thông báo đẩy (xin quyền, lấy mã thiết bị, gắn vào tài khoản cùng cài đặt đang chọn). Một tài khoản đăng ký được nhiều thiết bị.
  Future<void> _registerDevice() async {
    final s = AppLocalizations.of(context);
    setState(() => _registering = true);
    try {
      if (!await NotificationService.instance.ensurePermission()) {
        if (mounted) _snack(kIsWeb ? s.notificationPermissionDeniedWeb : s.notificationTestPermissionDenied);
        return;
      }
      if (await NotificationService.instance.deviceToken() == null) {
        if (mounted) _snack(s.notificationTestNoDevice);
        return;
      }
      await registerHrmNotificationToken(
        shiftReminderMinutes: _shiftEnabled ? _shiftMinutes : null,
        checkInOutNotifMinutes: _checkInOutEnabled ? _checkInOutMinutes : null,
        lateAlert: _lateAlert,
        earlyLeaveAlert: _earlyLeaveAlert,
        checkInAlert: _checkInAlert,
        checkOutAlert: _checkOutAlert,
        absentAlert: _absentAlert,
        absentMinutes: _absentMinutes,
        missedCheckoutAlert: _missedCheckoutAlert,
        missedCheckoutMinutes: _missedCheckoutMinutes,
        categories: _cats,
      );
      await _load();
      if (mounted) _snack(s.notificationRegisterDone, success: true);
    } catch (e) {
      if (mounted) _snack('${s.errorPrefix}: ${serverMsg(e)}');
    } finally {
      if (mounted) setState(() => _registering = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    if (_loading) return const Center(child: CircularProgressIndicator());
    if (_error != null) {
      return Center(
        child: Column(mainAxisSize: MainAxisSize.min, children: [
          Text(_error!, style: TextStyle(color: AppTheme.error)),
          const SizedBox(height: 8),
          OutlinedButton(onPressed: _load, child: Text(s.retry)),
        ]),
      );
    }
    // Không có mục nào đủ điều kiện hiện (tài khoản không gắn nhân viên, không quản lý, không có quyền) → nói rõ thay vì hiện thẻ trống
    if (!_avail.values.any((v) => v)) {
      return Padding(
        padding: const EdgeInsets.all(24),
        child: Align(
          alignment: Alignment.topCenter,
          child: ConstrainedBox(
            constraints: const BoxConstraints(maxWidth: 560),
            child: Text(s.notificationsNothingToSet, style: TextStyle(color: AppTheme.textSecondary, height: 1.5)),
          ),
        ),
      );
    }
    final busy = _saving || _registering;
    final cat = <String, (String, String)>{
      'REQUEST_RESULT': (s.notifCatRequestResultTitle, s.notifCatRequestResultDesc),
      'PAYROLL': (s.notifCatPayrollTitle, s.notifCatPayrollDesc),
      'SHIFT_CHANGED': (s.notifCatShiftChangedTitle, s.notifCatShiftChangedDesc),
      'SHIFT_REGISTRATION': (s.notifCatShiftRegistrationTitle, s.notifCatShiftRegistrationDesc),
      'TEAM_APPROVAL': (s.notifCatTeamApprovalTitle, s.notifCatTeamApprovalDesc),
      'CONTRACT_EXPIRING': (s.notifCatContractExpiringTitle, s.notifCatContractExpiringDesc),
      'DOCUMENT_EXPIRING': (s.notifCatDocumentExpiringTitle, s.notifCatDocumentExpiringDesc),
      'PROFILE_EDIT': (s.notifCatProfileEditTitle, s.notifCatProfileEditDesc),
      'WORKFLOW': (s.notifCatWorkflowTitle, s.notifCatWorkflowDesc),
      'PIECE': (s.notifCatPieceTitle, s.notifCatPieceDesc),
    };
    Widget catRow(String key) => _NotifRow(
          title: cat[key]!.$1,
          subtitle: cat[key]!.$2,
          value: _on(key),
          onChanged: busy ? null : (v) => setState(() => _cats[key] = v),
        );
    Widget gap() => const SizedBox(height: 12);
    List<Widget> rows(List<Widget> items) {
      final out = <Widget>[];
      for (final w in items) {
        if (out.isNotEmpty) out.add(gap());
        out.add(w);
      }
      return out;
    }

    final mine = <Widget>[
      if (_av('SHIFT_REMINDER'))
        Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
          _NotifRow(
            title: s.shiftReminderTitle,
            subtitle: s.shiftReminderDesc,
            value: _shiftEnabled,
            onChanged: busy ? null : (v) => setState(() => _shiftEnabled = v),
          ),
          if (_shiftEnabled) ...[
            gap(),
            _MinutesDropdown(
              label: s.shiftReminderMinutesLabel,
              value: _shiftMinutes,
              options: _reminderOptions,
              onChanged: busy ? null : (v) => setState(() => _shiftMinutes = v),
            ),
          ],
        ]),
      if (_av('CHECK_IN_OUT'))
        Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
          _NotifRow(
            title: s.checkInOutNotifTitle,
            subtitle: s.checkInOutNotifDesc,
            value: _checkInOutEnabled,
            onChanged: busy ? null : (v) => setState(() => _checkInOutEnabled = v),
          ),
          if (_checkInOutEnabled) ...[
            gap(),
            _MinutesDropdown(
              label: s.checkInOutNotifMinutesLabel,
              value: _checkInOutMinutes,
              options: _checkInOutOptions,
              onChanged: busy ? null : (v) => setState(() => _checkInOutMinutes = v),
            ),
          ],
        ]),
      for (final k in ['REQUEST_RESULT', 'PAYROLL', 'SHIFT_CHANGED', 'SHIFT_REGISTRATION', 'WORKFLOW', 'PIECE'])
        if (_av(k)) catRow(k),
    ];
    final manager = <Widget>[
      if (_av('TEAM_APPROVAL')) catRow('TEAM_APPROVAL'),
      if (_av('MANAGER_ATTENDANCE')) ...[
        _NotifRow(
          title: s.lateAlertTitle,
          subtitle: s.lateAlertDesc,
          value: _lateAlert,
          onChanged: busy ? null : (v) => setState(() => _lateAlert = v),
        ),
        _NotifRow(
          title: s.earlyLeaveAlertTitle,
          subtitle: s.earlyLeaveAlertDesc,
          value: _earlyLeaveAlert,
          onChanged: busy ? null : (v) => setState(() => _earlyLeaveAlert = v),
        ),
        _NotifRow(
          title: s.checkInAlertTitle,
          subtitle: s.checkInAlertDesc,
          value: _checkInAlert,
          onChanged: busy ? null : (v) => setState(() => _checkInAlert = v),
        ),
        _NotifRow(
          title: s.checkOutAlertTitle,
          subtitle: s.checkOutAlertDesc,
          value: _checkOutAlert,
          onChanged: busy ? null : (v) => setState(() => _checkOutAlert = v),
        ),
        Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
          _NotifRow(
            title: s.absentAlertTitle,
            subtitle: s.absentAlertDesc,
            value: _absentAlert,
            onChanged: busy ? null : (v) => setState(() => _absentAlert = v),
          ),
          if (_absentAlert) ...[
            gap(),
            _MinutesField(
              controller: _absentMinutesCtrl,
              label: s.absentMinutesLabel,
              invalidText: s.absentMinutesInvalid,
              valid: _absentMinutes != null,
              enabled: !busy,
              onChanged: () => setState(() {}),
            ),
          ],
        ]),
        Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
          _NotifRow(
            title: s.missedCheckoutAlertTitle,
            subtitle: s.missedCheckoutAlertDesc,
            value: _missedCheckoutAlert,
            onChanged: busy ? null : (v) => setState(() => _missedCheckoutAlert = v),
          ),
          if (_missedCheckoutAlert) ...[
            gap(),
            _MinutesField(
              controller: _missedCheckoutMinutesCtrl,
              label: s.missedCheckoutMinutesLabel,
              invalidText: s.absentMinutesInvalid,
              valid: _missedCheckoutMinutes != null,
              enabled: !busy,
              onChanged: () => setState(() {}),
            ),
          ],
        ]),
      ],
    ];
    final hr = <Widget>[
      for (final k in ['CONTRACT_EXPIRING', 'DOCUMENT_EXPIRING', 'PROFILE_EDIT'])
        if (_av(k)) catRow(k),
    ];
    // Số mục đang bật / tổng số mục của nhóm (hiện ở dòng phụ của tiêu đề nhóm)
    String count(List<bool> flags) => s.notifGroupCount(flags.where((f) => f).length, flags.length);
    final mineFlags = [
      if (_av('SHIFT_REMINDER')) _shiftEnabled,
      if (_av('CHECK_IN_OUT')) _checkInOutEnabled,
      for (final k in ['REQUEST_RESULT', 'PAYROLL', 'SHIFT_CHANGED', 'SHIFT_REGISTRATION', 'WORKFLOW', 'PIECE']) if (_av(k)) _on(k),
    ];
    final managerFlags = [
      if (_av('TEAM_APPROVAL')) _on('TEAM_APPROVAL'),
      if (_av('MANAGER_ATTENDANCE')) ...[_lateAlert, _earlyLeaveAlert, _checkInAlert, _checkOutAlert, _absentAlert, _missedCheckoutAlert],
    ];
    final hrFlags = [
      for (final k in ['CONTRACT_EXPIRING', 'DOCUMENT_EXPIRING', 'PROFILE_EDIT']) if (_av(k)) _on(k),
    ];
    return ListView(
      padding: const EdgeInsets.all(20),
      children: [
        Center(
          child: ConstrainedBox(
            constraints: const BoxConstraints(maxWidth: 640),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(s.notificationsSharedHint, style: TextStyle(fontSize: 12, color: AppTheme.textSecondary)),
                const SizedBox(height: 4),
                if (NotificationService.instance.available)
                  Text(
                    _thisRegistered
                        ? s.notificationThisRegistered
                        : _hasToken ? s.notificationThisNotRegistered : s.notificationThisNoPermission,
                    style: TextStyle(fontSize: 12, color: _thisRegistered ? AppTheme.secondary : AppTheme.warning),
                  )
                else
                  Text(
                    _devices > 0 ? s.notificationsPushOn : s.notificationsNoDevice,
                    style: TextStyle(fontSize: 12, color: _devices > 0 ? AppTheme.secondary : AppTheme.warning),
                  ),
                const SizedBox(height: 12),
                if (mine.isNotEmpty)
                  CollapsibleCard(title: s.notifGroupMine, subtitle: count(mineFlags), initiallyExpanded: true, children: rows(mine)),
                if (manager.isNotEmpty)
                  CollapsibleCard(title: s.notifGroupManager, subtitle: count(managerFlags), children: rows(manager)),
                if (hr.isNotEmpty)
                  CollapsibleCard(title: s.notifGroupHr, subtitle: count(hrFlags), children: rows(hr)),
                if (NotificationService.instance.available) ...[
                  const SizedBox(height: 12),
                  Text(s.notificationRegisterHint, style: TextStyle(fontSize: 12, color: AppTheme.textSecondary)),
                ],
                const SizedBox(height: 12),
                Align(
                  alignment: Alignment.centerRight,
                  child: Wrap(
                    spacing: 12,
                    runSpacing: 8,
                    alignment: WrapAlignment.end,
                    children: [
                      if (NotificationService.instance.available)
                        OutlinedButton.icon(
                          onPressed: busy || _thisRegistered ? null : _registerDevice,
                          icon: _registering
                              ? const SizedBox(width: 16, height: 16, child: CircularProgressIndicator(strokeWidth: 2))
                              : Icon(_thisRegistered ? Icons.check_circle_outline : Icons.phone_android_outlined, size: 18),
                          label: Text(_thisRegistered ? s.notificationRegisteredButton : s.notificationRegisterButton),
                        ),
                      FilledButton.icon(
                        onPressed: busy ? null : _save,
                        icon: _saving
                            ? const SizedBox(
                                width: 16,
                                height: 16,
                                child: CircularProgressIndicator(strokeWidth: 2, color: Colors.white))
                            : const Icon(Icons.notifications_outlined, size: 18),
                        label: Text(s.save),
                      ),
                    ],
                  ),
                ),
              ],
            ),
          ),
        ),
      ],
    );
  }
}

/// Ô nhập số phút của các mục báo cho quản lý (5–120).
class _MinutesField extends StatelessWidget {
  final TextEditingController controller;
  final String label;
  final String invalidText;
  final bool valid;
  final bool enabled;
  final VoidCallback onChanged;

  const _MinutesField({
    required this.controller,
    required this.label,
    required this.invalidText,
    required this.valid,
    required this.enabled,
    required this.onChanged,
  });

  @override
  Widget build(BuildContext context) {
    return TextFormField(
      controller: controller,
      enabled: enabled,
      keyboardType: TextInputType.number,
      inputFormatters: [FilteringTextInputFormatter.digitsOnly],
      autovalidateMode: AutovalidateMode.always,
      validator: (_) => valid ? null : invalidText,
      onChanged: (_) => onChanged(),
      decoration: InputDecoration(
        labelText: label,
        labelStyle: TextStyle(fontSize: 13, color: AppTheme.textSecondary),
      ),
    );
  }
}

class _MinutesDropdown extends StatelessWidget {
  final String label;
  final int value;
  final List<int> options;
  final ValueChanged<int>? onChanged;

  const _MinutesDropdown({required this.label, required this.value, required this.options, required this.onChanged});

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    return DropdownButtonFormField<int>(
      initialValue: value,
      decoration: InputDecoration(labelText: label, labelStyle: TextStyle(fontSize: 13, color: AppTheme.textSecondary)),
      items: options.map((m) => DropdownMenuItem(value: m, child: Text(s.minutesBefore(m)))).toList(),
      onChanged: onChanged == null ? null : (v) { if (v != null) onChanged!(v); },
      borderRadius: BorderRadius.circular(12),
    );
  }
}

class _NotifRow extends StatelessWidget {
  final String title;
  final String subtitle;
  final bool value;
  final ValueChanged<bool>? onChanged;

  const _NotifRow({required this.title, required this.subtitle, required this.value, required this.onChanged});

  @override
  Widget build(BuildContext context) {
    return Row(
      children: [
        Expanded(
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Text(title, style: const TextStyle(fontSize: 13, fontWeight: FontWeight.w500)),
              Text(subtitle, style: TextStyle(fontSize: 12, color: AppTheme.textSecondary)),
            ],
          ),
        ),
        Switch(value: value, onChanged: onChanged),
      ],
    );
  }
}
