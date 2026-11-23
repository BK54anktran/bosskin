import 'package:flutter/material.dart';
import 'package:bosskin_core/presentation/widgets/permission_guard.dart';
import 'package:bosskin_core/data/services/auth_service.dart';
import 'package:bosskin/data/services/company_feature_service.dart';
import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin/l10n/app_localizations.dart';
import '../../widgets/actions_menu_button.dart';
import 'attendance_shared.dart';
import 'tabs/attendance_timesheet_tab.dart';
import 'tabs/attendance_day_tab.dart';
import 'tabs/attendance_notes_tab.dart';
import 'widgets/attendance_view_mode_button.dart';
import 'widgets/bulk_approve_dialog.dart';
import 'widgets/period_lock_dialog.dart';
export 'tabs/attendance_day_tab.dart' show AttendanceDayTabKey;

// ── Screen ────────────────────────────────────────────────────────────────────

class AttendanceScreen extends StatefulWidget {
  /// Mở từ thông báo chấm công: ngày công, nhân viên và vào ("in") / ra ("out") cần mở thẳng chi tiết (xem [AttendanceDayTab]).
  final DateTime? initialDate;
  final int? focusEmployeeId;
  final bool? focusIsIn;
  const AttendanceScreen({super.key, this.initialDate, this.focusEmployeeId, this.focusIsIn});

  @override
  State<AttendanceScreen> createState() => _AttendanceScreenState();
}

class _AttendanceScreenState extends State<AttendanceScreen>
    with SingleTickerProviderStateMixin {
  late final TabController _tab;
  final _dayKey    = AttendanceDayTabKey();
  final _monthKey  = AttendanceTimesheetTabKey();
  final _weekKey   = AttendanceTimesheetTabKey();
  final _customKey = AttendanceTimesheetTabKey();

  /// Cách xem hiện tại (ô xổ xuống thay cho bốn tab cũ); chỉ dựng tab khi lần đầu chọn tới để khỏi tải dữ liệu thừa.
  AttView _view = AttView.day;
  final Set<AttView> _visited = {AttView.day};

  AttendanceTimesheetTabKey? get _activeTimesheetKey => switch (_view) {
    AttView.week => _weekKey, AttView.month => _monthKey, AttView.custom => _customKey, AttView.day => null,
  };

  bool _exporting = false;
  bool _importing = false;

  /// V50: tab "Ghi chú" chỉ có khi công ty bật ghi chú lúc chấm công; tắt thì không có thanh tab, chỉ còn bảng công.
  bool get _hasNotesTab => CompanyFeatureService.instance.punchNote;
  int get _tabCount => _hasNotesTab ? 2 : 1;
  bool get _onNotesTab => _hasNotesTab && _tab.index == 1;

  @override
  void initState() {
    super.initState();
    _tab = TabController(length: _tabCount, vsync: this);
    _tab.addListener(() => setState(() {}));
    CompanyFeatureService.instance.addListener(_onFeatureChanged);
  }

  void _onFeatureChanged() {
    if (!mounted || _tab.length == _tabCount) return;
    final old = _tab;
    setState(() {
      _tab = TabController(length: _tabCount, vsync: this, initialIndex: old.index.clamp(0, _tabCount - 1));
      _tab.addListener(() => setState(() {}));
    });
    old.dispose();
  }

  @override
  void dispose() {
    CompanyFeatureService.instance.removeListener(_onFeatureChanged);
    _tab.dispose();
    super.dispose();
  }

  Widget _viewTab(AttView v, Widget mode, Widget? trailing) => switch (v) {
        AttView.day => AttendanceDayTab(key: _dayKey, modeSelector: mode, trailing: trailing,
            initialDate: widget.initialDate, focusEmployeeId: widget.focusEmployeeId, focusIsIn: widget.focusIsIn),
        AttView.week => AttendanceTimesheetTab(key: _weekKey, initialMode: AttViewRangeMode.week, modeSelector: mode, trailing: trailing),
        AttView.month => AttendanceTimesheetTab(key: _monthKey, initialMode: AttViewRangeMode.payroll, modeSelector: mode, trailing: trailing),
        AttView.custom => AttendanceTimesheetTab(key: _customKey, initialMode: AttViewRangeMode.custom, modeSelector: mode, trailing: trailing),
      };

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final isSysAdmin = AuthService.instance.currentUser?.isSystemAdmin ?? false;
    final canView   = isSysAdmin || (AuthService.instance.currentUser?.can('ATTENDANCE_VIEW')   ?? false);
    final canManage = isSysAdmin || (AuthService.instance.currentUser?.can('ATTENDANCE_MANAGE') ?? false);
    final canApprove = canView &&
        (isSysAdmin || (AuthService.instance.currentUser?.can('ATTENDANCE_APPROVE') ?? false));
    final canLockPeriod = canView &&
        (isSysAdmin || (AuthService.instance.currentUser?.can('ATTENDANCE_PERIOD_LOCK') ?? false));

    final mode = AttendanceViewModeButton(
      value: _view,
      onChanged: (v) => setState(() { _view = v; _visited.add(v); }),
    );
    return LayoutBuilder(builder: (context, outer) {
      final narrow = outer.maxWidth < 760;
              final tabBar = _hasNotesTab
                  ? TabBar(
                      controller: _tab,
                      isScrollable: true,
                      tabAlignment: TabAlignment.start,
                      dividerColor: Colors.transparent,
                      tabs: [Tab(text: s.attendanceSheetTab), Tab(text: s.note)],
                      onTap: (_) => setState(() {}),
                    )
                  : const SizedBox(height: 8);
              Future<void> onBulkApprove() async {
                final changed = await showBulkApproveDialog(context);
                if (changed == true) {
                  if (_view == AttView.day) {
                    await _dayKey.reload();
                  } else {
                    await _activeTimesheetKey?.reload();
                  }
                }
              }
              Future<void> onExport() async {
                setState(() => _exporting = true);
                if (_view == AttView.day) {
                  await _dayKey.exportExcel();
                } else {
                  await _activeTimesheetKey?.exportExcel();
                }
                if (mounted) setState(() => _exporting = false);
              }
              Future<void> onExportPdf() async {
                await _activeTimesheetKey?.exportPdf();
              }
              Future<void> onImport() async {
                setState(() => _importing = true);
                if (_view == AttView.day) {
                  await _dayKey.importExcel();
                } else {
                  await _activeTimesheetKey?.importExcel();
                }
                if (mounted) setState(() => _importing = false);
              }
              final actions = Row(mainAxisSize: MainAxisSize.min, children: [
                    if (canApprove) ...[
                      OutlinedButton.icon(
                        onPressed: onBulkApprove,
                        icon: const Icon(Icons.done_all, size: 16),
                        label: Text(s.bulkApproveMonthButton),
                      ),
                      const SizedBox(width: 8),
                    ],
                    if (canLockPeriod) ...[
                      OutlinedButton.icon(
                        onPressed: () => showPeriodLockDialog(context),
                        icon: const Icon(Icons.lock_clock_outlined, size: 16),
                        label: Text(s.periodLockButton),
                      ),
                      const SizedBox(width: 8),
                    ],
                    PermissionGuard(
                      permission: 'ATTENDANCE_VIEW',
                      child: OutlinedButton.icon(
                        onPressed: _exporting ? null : onExport,
                        icon: _exporting
                            ? const SizedBox(width: 14, height: 14, child: CircularProgressIndicator(strokeWidth: 2))
                            : const Icon(Icons.upload_outlined, size: 16),
                        label: Text(s.exportExcel),
                      ),
                    ),
                    if (_view != AttView.day && (AuthService.instance.currentUser?.hasFeature('PDF_EXPORT') ?? true))
                      PermissionGuard(
                        permission: 'ATTENDANCE_VIEW',
                        child: Padding(
                          padding: const EdgeInsets.only(left: 8),
                          child: OutlinedButton.icon(
                            onPressed: onExportPdf,
                            icon: const Icon(Icons.picture_as_pdf_outlined, size: 16),
                            label: Text(s.downloadPdf),
                          ),
                        ),
                      ),
                    if (canManage) ...[
                      const SizedBox(width: 8),
                      OutlinedButton.icon(
                        onPressed: _importing ? null : onImport,
                        icon: _importing
                            ? const SizedBox(width: 14, height: 14, child: CircularProgressIndicator(strokeWidth: 2))
                            : const Icon(Icons.download_outlined, size: 16),
                        label: Text(s.importExcel),
                      ),
                    ],
                  ]);
      final hasActions = (canView || canManage) && !_onNotesTab;
      final phoneMenu = ActionsMenuButton(items: [
        if (canApprove)
          ActionMenuItem(icon: Icons.done_all, label: s.bulkApproveMonthButton, onTap: onBulkApprove),
        if (canLockPeriod)
          ActionMenuItem(icon: Icons.lock_clock_outlined, label: s.periodLockButton,
              onTap: () => showPeriodLockDialog(context)),
        ActionMenuItem(icon: Icons.upload_outlined, label: s.exportExcel, onTap: onExport, loading: _exporting),
        if (_view != AttView.day && (AuthService.instance.currentUser?.hasFeature('PDF_EXPORT') ?? true))
          ActionMenuItem(icon: Icons.picture_as_pdf_outlined, label: s.downloadPdf, onTap: onExportPdf),
        if (canManage)
          ActionMenuItem(icon: Icons.download_outlined, label: s.importExcel, onTap: onImport, loading: _importing),
      ]);
      // Điện thoại + không có tab Ghi chú: không còn thanh tab, nút "⋯" vào hàng bộ lọc cho khỏi thừa một dải trống
      final menuInFilters = narrow && !_hasNotesTab;
      return Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          if (!menuInFilters)
            Container(
              color: AppTheme.background,
              child: Padding(
                padding: const EdgeInsets.only(top: 8, right: 12),
                child: narrow
                    // Điện thoại: các thao tác gom vào một nút "⋯" cạnh hàng tab (nút to không còn chiếm chỗ / bị cắt)
                    ? Row(crossAxisAlignment: CrossAxisAlignment.center, children: [
                        Expanded(child: tabBar),
                        if (hasActions) phoneMenu,
                      ])
                    : Row(crossAxisAlignment: CrossAxisAlignment.end, children: [
                        Flexible(child: tabBar),
                        if (hasActions) ...[
                          const SizedBox(width: 8),
                          Padding(padding: const EdgeInsets.only(bottom: 4), child: actions),
                        ],
                      ]),
              ),
            ),
          Expanded(
            child: TabBarView(
              controller: _tab,
              physics: const NeverScrollableScrollPhysics(),
              children: [
                IndexedStack(index: _view.index, children: [
                  for (final v in AttView.values)
                    _visited.contains(v)
                        ? _viewTab(v, mode, menuInFilters && hasActions ? phoneMenu : null)
                        : const SizedBox.shrink(),
                ]),
                if (_hasNotesTab) const AttendanceNotesTab(),
              ],
            ),
          ),
        ],
      );
    });
  }
}
