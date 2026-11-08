import 'dart:async';

import 'package:flutter/material.dart';

import '../../core/theme/app_theme.dart';
import '../../core/utils/error_utils.dart';
import '../../data/repositories/demo_data_repository.dart';
import '../../l10n/core_localizations.dart';

/// Trạng thái dữ liệu mẫu của một công ty + nút Thêm / Xóa (có hộp xác nhận). Dùng ở Cài đặt công ty và ở thẻ công ty của quản trị hệ thống.
class DemoDataPanel extends StatefulWidget {
  const DemoDataPanel({super.key, this.repository});

  final DemoDataRepository? repository;

  @override
  State<DemoDataPanel> createState() => _DemoDataPanelState();
}

class _DemoDataPanelState extends State<DemoDataPanel> {
  late final DemoDataRepository _repo = widget.repository ?? DemoDataRepository();
  DemoDataStatus? _status;
  bool _busy = false;
  Timer? _poll;

  @override
  void initState() {
    super.initState();
    _load();
  }

  @override
  void dispose() {
    _poll?.cancel();
    super.dispose();
  }

  Future<void> _load() async {
    try {
      final st = await _repo.status();
      if (!mounted) return;
      setState(() => _status = st);
      _poll?.cancel();
      if (st.running) _poll = Timer(const Duration(seconds: 3), _load);
    } catch (_) {
      if (mounted) setState(() => _status ??= const DemoDataStatus(present: false, status: 'NONE'));
    }
  }

  void _toast(String msg, {bool error = false}) {
    ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(msg), backgroundColor: error ? AppTheme.error : null));
  }

  Future<void> _add() async {
    setState(() => _busy = true);
    try {
      await _repo.add();
      await _load();
    } catch (e) {
      _toast(serverMsg(e), error: true);
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  Future<void> _clear() async {
    final s = CoreLocalizations.of(context);
    setState(() => _busy = true);
    try {
      final plan = await _repo.clearPreview();
      if (!mounted) return;
      final ok = await showDialog<bool>(
        context: context,
        builder: (ctx) => AlertDialog(
          title: Text(s.demoDataClearTitle),
          content: Column(mainAxisSize: MainAxisSize.min, crossAxisAlignment: CrossAxisAlignment.start, children: [
            Text(s.demoDataClearBody(plan.rows)),
            if (plan.kept > 0) ...[
              const SizedBox(height: 8),
              Text(s.demoDataClearKept(plan.kept), style: TextStyle(color: AppTheme.textSecondary)),
            ],
          ]),
          actions: [
            TextButton(onPressed: () => Navigator.pop(ctx, false), child: Text(s.cancel)),
            ElevatedButton(
              onPressed: () => Navigator.pop(ctx, true),
              style: ElevatedButton.styleFrom(backgroundColor: AppTheme.error, foregroundColor: Colors.white),
              child: Text(s.demoDataClearConfirm),
            ),
          ],
        ),
      );
      if (ok != true) return;
      await _repo.clear();
      if (mounted) _toast(s.demoDataCleared);
      await _load();
    } catch (e) {
      _toast(serverMsg(e), error: true);
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = CoreLocalizations.of(context);
    final st = _status;
    if (st == null) {
      return const Padding(padding: EdgeInsets.all(8), child: SizedBox(width: 20, height: 20, child: CircularProgressIndicator(strokeWidth: 2)));
    }
    final label = st.running ? s.demoDataRunning : st.failed && !st.present ? s.demoDataFailed : st.present ? s.demoDataPresent : s.demoDataNone;
    return Wrap(
      crossAxisAlignment: WrapCrossAlignment.center,
      spacing: 12,
      runSpacing: 8,
      children: [
        if (st.running) const SizedBox(width: 16, height: 16, child: CircularProgressIndicator(strokeWidth: 2)),
        Text(label, style: TextStyle(color: AppTheme.textPrimary)),
        if (!st.running)
          MouseRegion(
            cursor: SystemMouseCursors.click,
            child: st.present
                ? OutlinedButton(
                    onPressed: _busy ? null : _clear,
                    style: OutlinedButton.styleFrom(foregroundColor: AppTheme.error, side: BorderSide(color: AppTheme.error.withValues(alpha: 0.5))),
                    child: Text(s.demoDataClear),
                  )
                : ElevatedButton(onPressed: _busy ? null : _add, child: Text(s.demoDataAdd)),
          ),
      ],
    );
  }
}
