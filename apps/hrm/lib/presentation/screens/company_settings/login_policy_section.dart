import 'package:flutter/material.dart';

import 'package:bosskin/l10n/app_localizations.dart';
import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import 'package:bosskin_core/data/services/api_service.dart';
import 'package:bosskin_core/presentation/widgets/collapsible_card.dart';

/// Chính sách đăng nhập của công ty (V80): có cho tài khoản chọn "ghi nhớ đăng nhập lâu" hay không.
/// Công tắc có hiệu lực ngay (không đi qua nút Lưu của màn).
class LoginPolicySection extends StatefulWidget {
  const LoginPolicySection({super.key});

  @override
  State<LoginPolicySection> createState() => _LoginPolicySectionState();
}

class _LoginPolicySectionState extends State<LoginPolicySection> {
  bool? _enabled;
  bool _busy = false;

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    try {
      final r = await ApiService.instance.dio.get('/company/login-policy');
      if (mounted) setState(() => _enabled = (r.data as Map)['rememberLoginEnabled'] == true);
    } catch (_) {}
  }

  Future<void> _set(bool v) async {
    setState(() => _busy = true);
    try {
      await ApiService.instance.dio.put('/company/login-policy', data: {'rememberLoginEnabled': v});
      if (mounted) setState(() => _enabled = v);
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
    if (_enabled == null) return const SizedBox.shrink();
    final s = AppLocalizations.of(context);
    return CollapsibleCard(
      title: s.companyLoginTitle,
      children: [
        SwitchListTile(
          contentPadding: EdgeInsets.zero,
          title: Text(s.companyRememberLoginSwitch),
          value: _enabled!,
          onChanged: _busy ? null : _set,
        ),
      ],
    );
  }
}
