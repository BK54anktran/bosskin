import 'package:bosskin/core/utils/permission_labels.dart';
import 'package:bosskin/l10n/app_localizations.dart';
import 'package:dio/dio.dart';
import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:intl/intl.dart';

import 'package:bosskin_core/core/config/server_config.dart';
import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import 'package:bosskin_core/presentation/widgets/app_dropdown.dart';
import 'package:bosskin_core/presentation/widgets/empty_state.dart';
import 'package:bosskin_core/presentation/widgets/form_column.dart';
import 'package:bosskin_core/presentation/widgets/search_text_field.dart';
import 'package:bosskin_core/presentation/widgets/spaced_card.dart';
import 'package:bosskin_core/presentation/widgets/status_badge.dart';

/// Tab "Khoá MCP" ở trang system admin: tạo khoá cho Claude / công cụ MCP, chọn công ty + quyền được phép, sửa, bật / tắt, xoá.
class McpKeysTab extends StatefulWidget {
  final Dio dio;
  const McpKeysTab({super.key, required this.dio});

  @override
  State<McpKeysTab> createState() => _McpKeysTabState();
}

class _McpKeysTabState extends State<McpKeysTab> {
  List<Map<String, dynamic>> _rows = [];
  Map<int, String> _companyNames = {};
  bool _loading = true;
  String? _error;

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    setState(() { _loading = true; _error = null; });
    try {
      final r = await widget.dio.get('/mcp-keys');
      final c = await widget.dio.get('/companies');
      setState(() {
        _rows = (r.data as List).cast<Map<String, dynamic>>();
        _companyNames = {for (final x in (c.data as List)) (x['id'] as num).toInt(): x['name'] as String? ?? ''};
      });
    } catch (e) {
      if (mounted) setState(() => _error = serverMsg(e));
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  void _snack(String msg) => ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(msg)));

  String _date(Object? iso) {
    final d = iso == null ? null : DateTime.tryParse(iso.toString());
    return d == null ? '' : DateFormat('dd/MM/yyyy HH:mm').format(d);
  }

  Future<void> _showKey(String name, String key) => showDialog<void>(
        context: context,
        barrierDismissible: false,
        builder: (ctx) {
          final s = AppLocalizations.of(ctx);
          final mono = Theme.of(ctx).textTheme.bodyLarge?.copyWith(fontFamily: 'monospace', fontWeight: FontWeight.w600);
          Widget box(String v) => Container(
                width: double.infinity,
                padding: const EdgeInsets.all(12),
                decoration: BoxDecoration(color: AppTheme.surface, borderRadius: BorderRadius.circular(8), border: Border.all(color: AppTheme.border)),
                child: SelectableText(v, style: mono),
              );
          return AlertDialog(
            title: Text(s.mcpKeyTitle),
            content: SizedBox(
              width: 520,
              child: SingleChildScrollView(
                child: FormColumn(crossAxisAlignment: CrossAxisAlignment.start, children: [
                  Text(s.mcpKeyDesc, style: Theme.of(ctx).textTheme.bodyMedium),
                  box(key),
                  Text(s.mcpServerUrl, style: Theme.of(ctx).textTheme.bodySmall?.copyWith(color: AppTheme.textSecondary)),
                  box('${ServerConfig.host}/mcp'),
                ]),
              ),
            ),
            actions: [
              TextButton(onPressed: () => Clipboard.setData(ClipboardData(text: key)), child: Text(s.mcpCopyKey)),
              FilledButton(onPressed: () => Navigator.pop(ctx), child: Text(s.twoFactorSavedContinue)),
            ],
          );
        },
      );

  Future<void> _add() => _openForm(null);

  Future<void> _openForm(Map<String, dynamic>? existing) async {
    List<Map<String, dynamic>> perms;
    try {
      perms = ((await widget.dio.get('/mcp-keys/permissions')).data as List).cast<Map<String, dynamic>>();
    } catch (e) {
      _snack(serverMsg(e));
      return;
    }
    if (!mounted) return;
    final res = await showDialog<Map<String, dynamic>>(
      context: context,
      builder: (_) => _CreateDialog(
        companies: _companyNames,
        permissions: perms,
        existing: existing,
        expiryLabel: existing?['expiresAt'] == null ? null : AppLocalizations.of(context).mcpExpiresOn(_date(existing!['expiresAt'])),
      ),
    );
    if (res == null) return;
    try {
      if (existing != null) {
        await widget.dio.put('/mcp-keys/${existing['id']}', data: res);
        await _load();
        return;
      }
      final r = await widget.dio.post('/mcp-keys', data: res);
      final data = r.data as Map<String, dynamic>;
      await _load();
      if (mounted) await _showKey(data['name'] as String, data['key'] as String);
    } catch (e) {
      if (mounted) _snack(serverMsg(e));
    }
  }

  Future<void> _toggle(Map<String, dynamic> k) async {
    try {
      await widget.dio.patch('/mcp-keys/${k['id']}/enabled', data: {'enabled': k['enabled'] != true});
      _load();
    } catch (e) {
      if (mounted) _snack(serverMsg(e));
    }
  }

  Future<void> _delete(Map<String, dynamic> k) async {
    final s = AppLocalizations.of(context);
    final ok = await showDialog<bool>(
      context: context,
      builder: (ctx) => AlertDialog(
        content: Text(s.mcpDeleteConfirm(k['name'] as String)),
        actions: [
          TextButton(onPressed: () => Navigator.pop(ctx, false), child: Text(s.cancel)),
          FilledButton(onPressed: () => Navigator.pop(ctx, true), child: Text(s.confirm)),
        ],
      ),
    );
    if (ok != true) return;
    try {
      await widget.dio.delete('/mcp-keys/${k['id']}');
      _load();
    } catch (e) {
      if (mounted) _snack(serverMsg(e));
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    if (_loading) return const Center(child: CircularProgressIndicator());
    if (_error != null) return EmptyState(icon: Icons.error_outline, message: _error!, actionLabel: s.retry, onAction: _load);
    return ListView(padding: const EdgeInsets.all(24), children: [
      Wrap(spacing: 12, runSpacing: 12, crossAxisAlignment: WrapCrossAlignment.center, children: [
        ConstrainedBox(
          constraints: const BoxConstraints(maxWidth: 640),
          child: Text(s.mcpIntro, style: TextStyle(color: AppTheme.textSecondary, fontSize: 13)),
        ),
        MouseRegion(
          cursor: SystemMouseCursors.click,
          child: FilledButton.icon(onPressed: _add, icon: const Icon(Icons.key_outlined, size: 18), label: Text(s.mcpAdd)),
        ),
      ]),
      const SizedBox(height: CardSpacing.gap),
      if (_rows.isEmpty) EmptyState(icon: Icons.key_off_outlined, message: s.mcpEmpty),
      for (final k in _rows)
        SpacedCard(
          child: ListTile(
            onTap: () => _openForm(k),
            leading: CircleAvatar(
              backgroundColor: AppTheme.primary.withValues(alpha: 0.1),
              child: const Icon(Icons.key_outlined, color: AppTheme.primary),
            ),
            title: Text(k['name'] as String? ?? '', overflow: TextOverflow.ellipsis),
            subtitle: Text([
              '${k['keyPrefix']}…',
              s.mcpCompaniesCount((k['companyIds'] as List).length),
              s.mcpPermissionsCount((k['permissions'] as List).length),
              k['expiresAt'] == null ? s.mcpNoExpiry : s.mcpExpiresOn(_date(k['expiresAt'])),
              k['lastUsedAt'] == null ? s.mcpNeverUsed : s.mcpLastUsed(_date(k['lastUsedAt'])),
            ].join(' · ')),
            trailing: Wrap(spacing: 8, crossAxisAlignment: WrapCrossAlignment.center, children: [
              StatusBadge(label: k['enabled'] == true ? s.employeeStatusActive : s.stopped,
                  color: k['enabled'] == true ? AppTheme.secondary : AppTheme.error),
              PopupMenuButton<String>(
                onSelected: (v) => v == 'toggle' ? _toggle(k) : _delete(k),
                itemBuilder: (_) => [
                  PopupMenuItem(value: 'toggle', child: Text(k['enabled'] == true ? s.deactivate : s.activate)),
                  PopupMenuItem(value: 'delete', child: Text(s.delete)),
                ],
              ),
            ]),
          ),
        ),
    ]);
  }
}

/// Hộp thoại tạo khoá: tên, hạn dùng, chọn công ty, chọn quyền (nhóm theo module).
class _CreateDialog extends StatefulWidget {
  final Map<int, String> companies;
  final List<Map<String, dynamic>> permissions;
  /// Khoá đang sửa (null = tạo mới) và nhãn hạn dùng hiện tại để giữ nguyên.
  final Map<String, dynamic>? existing;
  final String? expiryLabel;
  const _CreateDialog({required this.companies, required this.permissions, this.existing, this.expiryLabel});

  @override
  State<_CreateDialog> createState() => _CreateDialogState();
}

class _CreateDialogState extends State<_CreateDialog> {
  final _nameCtrl = TextEditingController();
  final _companySearchCtrl = TextEditingController();
  final _companyIds = <int>{};
  final _codes = <String>{};
  int? _days;
  String _companyQuery = '';

  /// Giá trị "giữ nguyên hạn hiện tại" trong ô Hạn dùng khi sửa khoá đang có hạn.
  static const _keepExpiry = -1;

  @override
  void initState() {
    super.initState();
    final k = widget.existing;
    if (k == null) return;
    _nameCtrl.text = k['name'] as String? ?? '';
    _companyIds.addAll((k['companyIds'] as List).map((e) => (e as num).toInt()).where(widget.companies.containsKey));
    _codes.addAll((k['permissions'] as List).cast<String>());
    if (k['expiresAt'] != null) _days = _keepExpiry;
  }

  @override
  void dispose() {
    _nameCtrl.dispose();
    _companySearchCtrl.dispose();
    super.dispose();
  }

  Map<String, List<Map<String, dynamic>>> get _byModule {
    final m = <String, List<Map<String, dynamic>>>{};
    for (final p in widget.permissions) {
      m.putIfAbsent(p['module'] as String, () => []).add(p);
    }
    return m;
  }

  bool get _valid => _nameCtrl.text.trim().isNotEmpty && _companyIds.isNotEmpty && _codes.isNotEmpty;

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final small = Theme.of(context).textTheme.bodySmall;
    final companies = widget.companies.entries
        .where((e) => _companyQuery.isEmpty || e.value.toLowerCase().contains(_companyQuery))
        .toList();
    final allCodes = widget.permissions.map((p) => p['code'] as String).toSet();
    final viewCodes = allCodes.where((c) => c.endsWith('_VIEW')).toSet();

    Widget sectionHeader(String title, String count, List<Widget> actions) => Row(children: [
          Expanded(child: Text('$title · $count', style: Theme.of(context).textTheme.titleSmall)),
          ...actions,
        ]);

    return AlertDialog(
      title: Text(widget.existing == null ? s.mcpAdd : s.edit),
      content: SizedBox(
        width: 560,
        child: SingleChildScrollView(
          child: FormColumn(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
            TextField(
              controller: _nameCtrl,
              autofocus: true,
              decoration: InputDecoration(labelText: s.mcpName, border: const OutlineInputBorder()),
              onChanged: (_) => setState(() {}),
            ),
            AppDropdown<int?>(
              value: _days,
              label: s.mcpExpiry,
              items: [
                if (_days == _keepExpiry) DropdownMenuItem(value: _keepExpiry, child: Text(widget.expiryLabel ?? '')),
                DropdownMenuItem(value: null, child: Text(s.mcpNoExpiry)),
                for (final d in const [30, 90, 365]) DropdownMenuItem(value: d, child: Text(s.mcpExpiryDays(d))),
              ],
              onChanged: (v) => setState(() => _days = v),
            ),
            sectionHeader(s.mcpCompanies, '${_companyIds.length}/${widget.companies.length}', [
              TextButton(
                onPressed: () => setState(() => _companyIds.addAll(widget.companies.keys)),
                child: Text(s.mcpSelectAll),
              ),
              TextButton(onPressed: () => setState(_companyIds.clear), child: Text(s.mcpClearAll)),
            ]),
            if (widget.companies.length > 6)
              SearchTextField(
                controller: _companySearchCtrl,
                hint: s.search,
                onChanged: (v) => setState(() => _companyQuery = v.trim().toLowerCase()),
              ),
            Container(
              constraints: const BoxConstraints(maxHeight: 200),
              decoration: BoxDecoration(border: Border.all(color: AppTheme.border), borderRadius: BorderRadius.circular(8)),
              child: ListView(shrinkWrap: true, children: [
                for (final e in companies)
                  CheckboxListTile(
                    dense: true,
                    value: _companyIds.contains(e.key),
                    title: Text(e.value, overflow: TextOverflow.ellipsis),
                    onChanged: (v) => setState(() => v == true ? _companyIds.add(e.key) : _companyIds.remove(e.key)),
                  ),
              ]),
            ),
            sectionHeader(s.mcpPermissions, '${_codes.length}/${allCodes.length}', [
              TextButton(onPressed: () => setState(() => _codes..clear()..addAll(viewCodes)), child: Text(s.mcpViewOnly)),
              TextButton(onPressed: () => setState(() => _codes.addAll(allCodes)), child: Text(s.mcpSelectAll)),
              TextButton(onPressed: () => setState(_codes.clear), child: Text(s.mcpClearAll)),
            ]),
            Container(
              constraints: const BoxConstraints(maxHeight: 320),
              decoration: BoxDecoration(border: Border.all(color: AppTheme.border), borderRadius: BorderRadius.circular(8)),
              child: ListView(shrinkWrap: true, children: [
                for (final m in _byModule.entries)
                  ExpansionTile(
                    dense: true,
                    title: Text(permissionModuleLabel(s, m.key)),
                    subtitle: Text('${m.value.where((p) => _codes.contains(p['code'])).length}/${m.value.length}', style: small),
                    children: [
                      for (final p in m.value)
                        CheckboxListTile(
                          dense: true,
                          value: _codes.contains(p['code']),
                          title: Text(permissionDescription(s, p['code'] as String, p['description'] as String? ?? ''),
                              style: Theme.of(context).textTheme.bodyMedium),
                          subtitle: Text(p['code'] as String, style: small),
                          onChanged: (v) => setState(() => v == true ? _codes.add(p['code'] as String) : _codes.remove(p['code'])),
                        ),
                    ],
                  ),
              ]),
            ),
          ]),
        ),
      ),
      actions: [
        TextButton(onPressed: () => Navigator.pop(context), child: Text(s.cancel)),
        FilledButton(
          onPressed: _valid
              ? () => Navigator.pop(context, {
                    'name': _nameCtrl.text.trim(),
                    'companyIds': _companyIds.toList(),
                    'permissions': _codes.toList()..sort(),
                    if (_days == _keepExpiry) 'expiresAt': widget.existing!['expiresAt']
                    else if (_days != null) 'expiresAt': DateTime.now().add(Duration(days: _days!)).toIso8601String().split('.').first,
                  })
              : null,
          child: Text(widget.existing == null ? s.mcpCreate : s.save),
        ),
      ],
    );
  }
}
