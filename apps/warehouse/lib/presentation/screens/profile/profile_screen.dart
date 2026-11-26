import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/theme/theme_controller.dart';
import 'package:bosskin_core/data/services/api_service.dart';
import 'package:bosskin_core/data/services/auth_service.dart';
import 'package:bosskin_core/data/services/profile_service.dart';
import 'package:bosskin_core/l10n/core_localizations.dart';
import 'package:bosskin_core/presentation/widgets/form_column.dart';
import 'package:bosskin_core/presentation/widgets/spaced_card.dart';
import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:qr_flutter/qr_flutter.dart';

import '../../../l10n/warehouse_localizations.dart';
import '../../widgets/wh_shell.dart';
import '../../widgets/wh_ui.dart';

/// Thông tin cá nhân: tài khoản, đổi mật khẩu, xác thực 2 lớp, giao diện.
class ProfileScreen extends StatelessWidget {
  const ProfileScreen({super.key});

  @override
  Widget build(BuildContext context) {
    final s = WarehouseLocalizations.of(context);
    return WhShell(
      title: s.whNavProfile,
      selected: WhNav.profile,
      body: ListView(
        padding: const EdgeInsets.all(16),
        children: const [
          _AccountCard(),
          _PasswordCard(),
          _TwoFactorCard(),
          _AppearanceCard(),
        ],
      ),
    );
  }
}

class _AccountCard extends StatelessWidget {
  const _AccountCard();

  @override
  Widget build(BuildContext context) {
    final s = WarehouseLocalizations.of(context);
    final user = AuthService.instance.currentUser;
    final name = (user?.fullName?.trim().isNotEmpty ?? false) ? user!.fullName! : (user?.email ?? '');
    return SpacedCard(
      child: Padding(
        padding: const EdgeInsets.all(16),
        child: Row(children: [
          CircleAvatar(radius: 26, backgroundColor: AppTheme.accent, child: Text(name.isEmpty ? '?' : name.characters.first.toUpperCase(), style: const TextStyle(color: Colors.white, fontSize: 22, fontWeight: FontWeight.w600))),
          const SizedBox(width: 16),
          Expanded(
            child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
              Text(name, style: const TextStyle(fontSize: 16, fontWeight: FontWeight.w600)),
              const SizedBox(height: 4),
              if (name != user?.email) Text(user?.email ?? '', style: TextStyle(fontSize: 13, color: AppTheme.textSecondary)),
              if ((user?.companyName ?? '').isNotEmpty) Text('${s.whProfileCompany}: ${user!.companyName}', style: TextStyle(fontSize: 13, color: AppTheme.textSecondary)),
            ]),
          ),
        ]),
      ),
    );
  }
}

class _PasswordCard extends StatefulWidget {
  const _PasswordCard();

  @override
  State<_PasswordCard> createState() => _PasswordCardState();
}

class _PasswordCardState extends State<_PasswordCard> {
  final _cur = TextEditingController();
  final _new = TextEditingController();
  final _confirm = TextEditingController();
  bool _saving = false;

  @override
  void dispose() {
    _cur.dispose();
    _new.dispose();
    _confirm.dispose();
    super.dispose();
  }

  Future<void> _save() async {
    final s = WarehouseLocalizations.of(context);
    final core = CoreLocalizations.of(context);
    if (_cur.text.isEmpty || _new.text.isEmpty || _confirm.text.isEmpty) { whToast(context, core.fillAllPasswordFields); return; }
    if (_new.text != _confirm.text) { whToast(context, core.passwordMismatch); return; }
    setState(() => _saving = true);
    try {
      await ProfileService.instance.changePassword(currentPassword: _cur.text, newPassword: _new.text, confirmPassword: _confirm.text);
      _cur.clear(); _new.clear(); _confirm.clear();
      if (mounted) whToast(context, s.whPasswordChanged);
    } catch (e) {
      if (mounted) whError(context, e);
    } finally {
      if (mounted) setState(() => _saving = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final core = CoreLocalizations.of(context);
    return SpacedCard(
      child: Padding(
        padding: const EdgeInsets.all(16),
        child: FormColumn(children: [
          Text(core.changePassword, style: const TextStyle(fontSize: 16, fontWeight: FontWeight.w600)),
          TextField(controller: _cur, obscureText: true, decoration: InputDecoration(labelText: core.currentPassword)),
          TextField(controller: _new, obscureText: true, decoration: InputDecoration(labelText: core.newPassword)),
          TextField(controller: _confirm, obscureText: true, decoration: InputDecoration(labelText: core.confirmPassword)),
          Align(alignment: Alignment.centerRight, child: FilledButton(onPressed: _saving ? null : _save, child: Text(core.save))),
        ]),
      ),
    );
  }
}

class _TwoFactorCard extends StatefulWidget {
  const _TwoFactorCard();

  @override
  State<_TwoFactorCard> createState() => _TwoFactorCardState();
}

class _TwoFactorCardState extends State<_TwoFactorCard> {
  Map<String, dynamic>? _status;
  bool _busy = false;

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    try {
      final r = await ApiService.instance.dio.get('/profile/2fa');
      if (mounted) setState(() => _status = Map<String, dynamic>.from(r.data as Map));
    } catch (_) {
      // không chặn màn hình khi không lấy được trạng thái
    }
  }

  Future<void> _enable() async {
    setState(() => _busy = true);
    try {
      final r = await ApiService.instance.dio.post('/profile/2fa/setup');
      final setup = Map<String, dynamic>.from(r.data as Map);
      if (!mounted) return;
      final codes = await showDialog<List<String>>(context: context, barrierDismissible: false, builder: (_) => _EnableDialog(setup: setup));
      if (codes != null && mounted) {
        await showDialog<void>(context: context, barrierDismissible: false, builder: (_) => _RecoveryDialog(codes: codes));
      }
      await _load();
    } catch (e) {
      if (mounted) whError(context, e);
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  Future<void> _disable() async {
    final ok = await showDialog<bool>(context: context, builder: (_) => const _DisableDialog());
    if (ok == true) {
      await _load();
      if (mounted) whToast(context, WarehouseLocalizations.of(context).whSaved);
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = WarehouseLocalizations.of(context);
    final core = CoreLocalizations.of(context);
    final st = _status;
    final on = st?['enabled'] == true;
    final required = st?['required'] == true;
    return SpacedCard(
      child: Padding(
        padding: const EdgeInsets.all(16),
        child: Row(children: [
          Expanded(
            child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
              Text(core.twoFactorTitle, style: const TextStyle(fontSize: 16, fontWeight: FontWeight.w600)),
              const SizedBox(height: 4),
              Text(st == null ? '' : (on ? s.whTwoFactorOn : s.whTwoFactorOff), style: TextStyle(fontSize: 13, color: on ? AppTheme.accent : AppTheme.textSecondary)),
            ]),
          ),
          if (st != null && !on) FilledButton(onPressed: _busy ? null : _enable, child: Text(core.twoFactorEnableButton)),
          if (st != null && on && !required) OutlinedButton(onPressed: _busy ? null : _disable, child: Text(s.whTwoFactorDisable)),
        ]),
      ),
    );
  }
}

class _EnableDialog extends StatefulWidget {
  final Map<String, dynamic> setup;
  const _EnableDialog({required this.setup});

  @override
  State<_EnableDialog> createState() => _EnableDialogState();
}

class _EnableDialogState extends State<_EnableDialog> {
  final _code = TextEditingController();
  bool _busy = false;

  @override
  void dispose() {
    _code.dispose();
    super.dispose();
  }

  Future<void> _submit() async {
    setState(() => _busy = true);
    try {
      final r = await ApiService.instance.dio.post('/profile/2fa/enable', data: {'code': _code.text.trim()});
      final codes = ((r.data as Map)['recoveryCodes'] as List).map((e) => '$e').toList();
      if (mounted) Navigator.pop(context, codes);
    } catch (e) {
      if (mounted) { setState(() => _busy = false); whError(context, e); }
    }
  }

  @override
  Widget build(BuildContext context) {
    final core = CoreLocalizations.of(context);
    return AlertDialog(
      title: Text(core.twoFactorTitle),
      content: SizedBox(
        width: 360,
        child: SingleChildScrollView(
          child: FormColumn(children: [
            Text(core.twoFactorSetupDesc),
            Center(child: Container(color: Colors.white, padding: const EdgeInsets.all(8), child: QrImageView(data: '${widget.setup['otpauthUri']}', size: 180))),
            Text('${core.twoFactorManualKey}\n${widget.setup['secret']}', style: const TextStyle(fontSize: 12)),
            TextField(controller: _code, keyboardType: TextInputType.number, maxLength: 6, decoration: InputDecoration(labelText: core.twoFactorCodeLabel, counterText: '')),
          ]),
        ),
      ),
      actions: [
        TextButton(onPressed: _busy ? null : () => Navigator.pop(context), child: Text(core.cancel)),
        FilledButton(onPressed: _busy ? null : _submit, child: Text(core.twoFactorVerifyButton)),
      ],
    );
  }
}

class _RecoveryDialog extends StatelessWidget {
  final List<String> codes;
  const _RecoveryDialog({required this.codes});

  @override
  Widget build(BuildContext context) {
    final core = CoreLocalizations.of(context);
    return AlertDialog(
      title: Text(core.twoFactorRecoveryTitle),
      content: SizedBox(
        width: 360,
        child: FormColumn(children: [
          Text(core.twoFactorRecoveryDesc),
          SelectableText(codes.join('\n'), style: const TextStyle(fontFamily: 'monospace', fontSize: 14)),
        ]),
      ),
      actions: [
        TextButton(onPressed: () => Clipboard.setData(ClipboardData(text: codes.join('\n'))), child: Text(core.twoFactorCopyCodes)),
        FilledButton(onPressed: () => Navigator.pop(context), child: Text(core.twoFactorSavedContinue)),
      ],
    );
  }
}

class _DisableDialog extends StatefulWidget {
  const _DisableDialog();

  @override
  State<_DisableDialog> createState() => _DisableDialogState();
}

class _DisableDialogState extends State<_DisableDialog> {
  final _pw = TextEditingController();
  final _code = TextEditingController();
  bool _busy = false;

  @override
  void dispose() {
    _pw.dispose();
    _code.dispose();
    super.dispose();
  }

  Future<void> _submit() async {
    setState(() => _busy = true);
    try {
      await ApiService.instance.dio.post('/profile/2fa/disable', data: {'password': _pw.text, 'code': _code.text.trim()});
      if (mounted) Navigator.pop(context, true);
    } catch (e) {
      if (mounted) { setState(() => _busy = false); whError(context, e); }
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = WarehouseLocalizations.of(context);
    final core = CoreLocalizations.of(context);
    return AlertDialog(
      title: Text(s.whTwoFactorDisable),
      content: SizedBox(
        width: 340,
        child: FormColumn(children: [
          TextField(controller: _pw, obscureText: true, decoration: InputDecoration(labelText: core.passwordLabel)),
          TextField(controller: _code, decoration: InputDecoration(labelText: core.twoFactorCodeLabel)),
        ]),
      ),
      actions: [
        TextButton(onPressed: _busy ? null : () => Navigator.pop(context), child: Text(core.cancel)),
        FilledButton(onPressed: _busy ? null : _submit, child: Text(s.whTwoFactorDisable)),
      ],
    );
  }
}

class _AppearanceCard extends StatelessWidget {
  const _AppearanceCard();

  @override
  Widget build(BuildContext context) {
    final s = WarehouseLocalizations.of(context);
    return SpacedCard(
      child: Padding(
        padding: const EdgeInsets.all(16),
        child: ListenableBuilder(
          listenable: ThemeController.instance,
          builder: (_, __) => FormColumn(children: [
            Text(s.whAppearanceTitle, style: const TextStyle(fontSize: 16, fontWeight: FontWeight.w600)),
            SegmentedButton<ThemeMode>(
              showSelectedIcon: false,
              segments: [
                ButtonSegment(value: ThemeMode.system, label: Text(s.whAppearanceSystem)),
                ButtonSegment(value: ThemeMode.light, label: Text(s.whAppearanceLight)),
                ButtonSegment(value: ThemeMode.dark, label: Text(s.whAppearanceDark)),
              ],
              selected: {ThemeController.instance.mode},
              onSelectionChanged: (v) => ThemeController.instance.setMode(v.first),
            ),
          ]),
        ),
      ),
    );
  }
}
