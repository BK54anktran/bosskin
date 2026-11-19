import 'package:flutter/material.dart';

import 'package:bosskin/l10n/app_localizations.dart';
import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import 'package:bosskin_core/data/services/api_service.dart';
import 'package:bosskin_core/l10n/core_localizations.dart';
import 'package:bosskin_core/presentation/widgets/spaced_card.dart';

/// Số ngày "vĩnh viễn" khớp `RememberLoginService.FOREVER_DAYS` ở backend.
const rememberForeverDays = 36500;

/// Ghi nhớ đăng nhập lâu (V80): chỉ hiện khi công ty bật; đổi mức phải nhập lại mật khẩu hiện tại.
class RememberLoginCard extends StatefulWidget {
  const RememberLoginCard({super.key});

  @override
  State<RememberLoginCard> createState() => _RememberLoginCardState();
}

class _RememberLoginCardState extends State<RememberLoginCard> {
  bool _available = false;
  int _days = 0; // 0 = tắt
  bool _busy = false;

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    try {
      final r = await ApiService.instance.dio.get('/profile/remember-login');
      final m = Map<String, dynamic>.from(r.data as Map);
      if (mounted) {
        setState(() {
          _available = m['available'] == true;
          _days = (m['days'] as num?)?.toInt() ?? 0;
        });
      }
    } catch (_) {
      // Không chặn màn Hồ sơ khi không lấy được trạng thái
    }
  }

  Future<String?> _askPassword() {
    final s = AppLocalizations.of(context);
    final core = CoreLocalizations.of(context);
    final ctrl = TextEditingController();
    String? error;
    return showDialog<String>(
      context: context,
      builder: (ctx) => StatefulBuilder(
        builder: (ctx, setD) => AlertDialog(
          title: Text(s.rememberLoginTitle),
          content: SizedBox(
            width: 360,
            child: Column(mainAxisSize: MainAxisSize.min, crossAxisAlignment: CrossAxisAlignment.start, children: [
              Text(s.rememberLoginConfirmDesc, style: const TextStyle(fontSize: 13)),
              const SizedBox(height: 12),
              TextField(
                controller: ctrl,
                autofocus: true,
                obscureText: true,
                decoration: InputDecoration(labelText: core.currentPassword, border: const OutlineInputBorder()),
                onSubmitted: (_) => Navigator.pop(ctx, ctrl.text),
              ),
              if (error != null) ...[
                const SizedBox(height: 8),
                Text(error!, style: const TextStyle(color: AppTheme.error)),
              ],
            ]),
          ),
          actions: [
            TextButton(onPressed: () => Navigator.pop(ctx), child: Text(core.cancel)),
            FilledButton(
              onPressed: () {
                if (ctrl.text.isEmpty) {
                  setD(() => error = core.currentPassword);
                  return;
                }
                Navigator.pop(ctx, ctrl.text);
              },
              child: Text(core.confirm),
            ),
          ],
        ),
      ),
    );
  }

  Future<void> _change(int days) async {
    if (days == _days || _busy) return;
    final password = await _askPassword();
    if (password == null || !mounted) return;
    setState(() => _busy = true);
    try {
      await ApiService.instance.dio.put('/profile/remember-login', data: {'days': days, 'password': password});
      if (mounted) setState(() => _days = days);
    } catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(serverMsg(e)), backgroundColor: AppTheme.error));
      }
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    if (!_available) return const SizedBox.shrink();
    final s = AppLocalizations.of(context);
    return SpacedCard(
      child: Padding(
        padding: const EdgeInsets.all(20),
        child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
          Row(children: [
            Icon(Icons.history_toggle_off, size: 20, color: _days > 0 ? AppTheme.secondary : AppTheme.textSecondary),
            const SizedBox(width: 8),
            Expanded(
              child: Text(s.rememberLoginTitle,
                  style: TextStyle(fontSize: 15, fontWeight: FontWeight.w600, color: AppTheme.textPrimary)),
            ),
          ]),
          const SizedBox(height: 6),
          Text(s.rememberLoginDesc, style: TextStyle(fontSize: 12, color: AppTheme.textSecondary)),
          const SizedBox(height: 12),
          SizedBox(
            width: double.infinity,
            child: SegmentedButton<int>(
              showSelectedIcon: false,
              style: SegmentedButton.styleFrom(
                padding: const EdgeInsets.symmetric(horizontal: 4),
                textStyle: const TextStyle(fontSize: 13),
              ),
              segments: [
                ButtonSegment(value: 0, label: Text(s.rememberLoginOff)),
                ButtonSegment(value: 30, label: Text(s.rememberLoginDays30)),
                ButtonSegment(value: 90, label: Text(s.rememberLoginDays90)),
                ButtonSegment(value: rememberForeverDays, label: Text(s.rememberLoginForever)),
              ],
              selected: {_days},
              onSelectionChanged: _busy ? null : (v) => _change(v.first),
            ),
          ),
        ]),
      ),
    );
  }
}
