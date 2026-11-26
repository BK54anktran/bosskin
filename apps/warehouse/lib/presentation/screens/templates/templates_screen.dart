import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/dialog_utils.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import 'package:bosskin_core/l10n/core_localizations.dart';
import 'package:bosskin_core/presentation/widgets/search_text_field.dart';
import 'package:flutter/material.dart';
import 'package:go_router/go_router.dart';

import '../../../core/wh_permissions.dart';
import '../../../core/wh_routes.dart';
import '../../../data/wh_api.dart';
import '../../../l10n/warehouse_localizations.dart';
import '../../widgets/wh_labels.dart';
import '../../widgets/wh_shell.dart';
import '../../widgets/wh_ui.dart';

/// Danh sách mẫu phiếu: lọc theo loại phiếu, thêm mẫu (rồi mở màn sửa).
class TemplatesScreen extends StatefulWidget {
  const TemplatesScreen({super.key});

  @override
  State<TemplatesScreen> createState() => _TemplatesScreenState();
}

class _TemplatesScreenState extends State<TemplatesScreen> {
  final _search = TextEditingController();
  List<Map<String, dynamic>> _rows = [];
  String? _docType;
  bool _loading = true;
  String? _error;

  @override
  void initState() {
    super.initState();
    _load();
  }

  @override
  void dispose() {
    _search.dispose();
    super.dispose();
  }

  Future<void> _load() async {
    setState(() { _loading = true; _error = null; });
    try {
      final l = await WhApi.get('/voucher-templates', query: {'docType': _docType, 'keyword': _search.text.trim()}) as List;
      if (mounted) setState(() { _rows = [for (final e in l) Map<String, dynamic>.from(e as Map)]; _loading = false; });
    } catch (e) {
      if (mounted) setState(() { _error = serverMsg(e); _loading = false; });
    }
  }

  Future<void> _add() async {
    final id = await showInstantDialog<int>(context, (_) => const _NewTemplateDialog());
    if (id != null && mounted) context.go(WhRoutes.template(id));
  }

  @override
  Widget build(BuildContext context) {
    final s = WarehouseLocalizations.of(context);
    return WhShell(
      title: s.whNavTemplates,
      selected: WhNav.templates,
      body: Column(children: [
        WhToolbar(children: [
          if (WhPerm.canManage) FilledButton.icon(onPressed: _add, icon: const Icon(Icons.add, size: 18), label: Text(s.whTemplateAdd)),
          SizedBox(
            width: 200,
            child: DropdownButtonFormField<String?>(
              // ignore: deprecated_member_use
              value: _docType, isExpanded: true,
              items: [DropdownMenuItem(value: null, child: Text(s.whTemplateDocType)), for (final t in const ['RECEIPT', 'ISSUE', 'TRANSFER', 'COUNT']) DropdownMenuItem(value: t, child: Text(whDocTypeLabel(s, t)))],
              onChanged: (v) { _docType = v; _load(); },
            ),
          ),
          SizedBox(width: 240, child: SearchTextField(controller: _search, onChanged: (_) => _load(), onClear: () { _search.clear(); _load(); })),
        ]),
        Expanded(
          child: WhList<Map<String, dynamic>>(
            rows: _rows, loading: _loading, error: _error, emptyMessage: s.whTemplatesEmpty, onRetry: _load, onTap: (r) => context.go(WhRoutes.template(r.integer('id')!)),
            columns: [
              WhCol(s.whColCode, (r) => Text(r.text('code'), style: const TextStyle(fontWeight: FontWeight.w600)), flex: 1.2),
              WhCol(s.whTemplateName, (r) => Text(r.text('name'), overflow: TextOverflow.ellipsis), flex: 2.4),
              WhCol(s.whTemplateDocType, (r) => WhChip(whDocTypeLabel(s, r.text('docType')), AppTheme.primary), flex: 1.2),
              WhCol(s.whTemplateItems, (r) => Text(s.whTemplateItemCount(r.integer('itemCount') ?? 0)), flex: 1),
              WhCol(s.whTemplateFields, (r) => Text(s.whTemplateFieldCount(r.maps('fields').length)), flex: 1),
              WhCol('', (r) => r.flag('active') ? const SizedBox.shrink() : WhChip(s.whInactiveLabel, AppTheme.textMuted), flex: .9),
            ],
            card: (ctx, r) => Row(children: [
              Expanded(child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                Text(r.text('name'), style: const TextStyle(fontWeight: FontWeight.w600)),
                Text('${r.text('code')} · ${s.whTemplateItemCount(r.integer('itemCount') ?? 0)} · ${s.whTemplateFieldCount(r.maps('fields').length)}', style: TextStyle(fontSize: 12, color: AppTheme.textSecondary)),
              ])),
              WhChip(whDocTypeLabel(s, r.text('docType')), AppTheme.primary),
              if (!r.flag('active')) Padding(padding: const EdgeInsets.only(left: 6), child: WhChip(s.whInactiveLabel, AppTheme.textMuted)),
            ]),
          ),
        ),
      ]),
    );
  }
}

class _NewTemplateDialog extends StatefulWidget {
  const _NewTemplateDialog();

  @override
  State<_NewTemplateDialog> createState() => _NewTemplateDialogState();
}

class _NewTemplateDialogState extends State<_NewTemplateDialog> {
  final _code = TextEditingController();
  final _name = TextEditingController();
  String _type = 'COUNT';
  bool _saving = false;

  Future<void> _save() async {
    final s = WarehouseLocalizations.of(context);
    if (_code.text.trim().isEmpty || _name.text.trim().isEmpty) { whToast(context, s.whTemplateCodeNameRequired); return; }
    setState(() => _saving = true);
    try {
      final r = Map<String, dynamic>.from(await WhApi.post('/voucher-templates', body: {'code': _code.text.trim().toUpperCase(), 'name': _name.text.trim(), 'docType': _type, 'active': true, 'fields': []}) as Map);
      if (mounted) Navigator.pop(context, r.integer('id'));
    } catch (e) {
      if (mounted) { setState(() => _saving = false); whError(context, e); }
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = WarehouseLocalizations.of(context);
    final core = CoreLocalizations.of(context);
    return WhDialog(
      title: s.whTemplateNewTitle, width: 440,
      actions: [TextButton(onPressed: _saving ? null : () => Navigator.pop(context), child: Text(core.cancel)), FilledButton(onPressed: _saving ? null : _save, child: Text(core.save))],
      child: Column(mainAxisSize: MainAxisSize.min, children: [
        const SizedBox(height: 8),
        TextField(controller: _code, autofocus: true, textCapitalization: TextCapitalization.characters, decoration: InputDecoration(labelText: s.whColCode)),
        whGap,
        TextField(controller: _name, decoration: InputDecoration(labelText: s.whTemplateName), onSubmitted: (_) => _save()),
        whGap,
        DropdownButtonFormField<String>(
          // ignore: deprecated_member_use
          value: _type, isExpanded: true, decoration: InputDecoration(labelText: s.whTemplateDocType),
          items: [for (final t in const ['RECEIPT', 'ISSUE', 'TRANSFER', 'COUNT']) DropdownMenuItem(value: t, child: Text(whDocTypeLabel(s, t)))],
          onChanged: (v) => setState(() => _type = v ?? 'COUNT'),
        ),
      ]),
    );
  }
}
