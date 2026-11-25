import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/l10n/core_localizations.dart';
import 'package:flutter/material.dart';

import '../../../data/wh_api.dart';
import '../../../l10n/warehouse_localizations.dart';
import '../../widgets/wh_ui.dart';

/// Dán nhiều dòng từ bảng tính (mã, số lượng, đơn giá): xem trước báo mã không thấy / trùng nghĩa rồi mới thêm vào phiếu. Trả true khi đã thêm.
class VoucherPasteDialog extends StatefulWidget {
  final int docId;
  final bool withCost;
  const VoucherPasteDialog({super.key, required this.docId, required this.withCost});

  @override
  State<VoucherPasteDialog> createState() => _VoucherPasteDialogState();
}

class _VoucherPasteDialogState extends State<VoucherPasteDialog> {
  final _text = TextEditingController();
  List<Map<String, dynamic>> _input = [], _rows = [];
  final Map<int, int> _chosen = {}; // chỉ số dòng → id hàng đã chọn (dòng trùng nghĩa)
  bool _busy = false;

  List<Map<String, dynamic>> _parse() {
    final out = <Map<String, dynamic>>[];
    for (final raw in _text.text.split('\n')) {
      final line = raw.trim();
      if (line.isEmpty) continue;
      final parts = line.split(RegExp(r'[\t;,]')).map((e) => e.trim()).toList();
      num? n(int i) => i < parts.length && parts[i].isNotEmpty ? num.tryParse(parts[i].replaceAll(' ', '').replaceAll(',', '.')) : null;
      out.add({'code': parts[0], 'quantity': parts.length > 1 ? n(1) : null, if (widget.withCost && parts.length > 2) 'unitCost': n(2)});
    }
    return out;
  }

  Future<void> _preview() async {
    setState(() => _busy = true);
    try {
      _input = _parse();
      final r = Map<String, dynamic>.from(await WhApi.post('/documents/${widget.docId}/lines/paste-preview', body: {'rows': _input}) as Map);
      if (mounted) setState(() { _rows = r.maps('rows'); _chosen.clear(); _busy = false; });
    } catch (e) {
      if (mounted) { setState(() => _busy = false); whError(context, e); }
    }
  }

  List<Map<String, dynamic>> get _apply {
    final out = <Map<String, dynamic>>[];
    for (final r in _rows) {
      final i = r.integer('index')!;
      final id = r.text('status') == 'OK' ? r.integer('itemId') : _chosen[i];
      if (id != null) out.add({'itemId': id, 'quantity': _input[i]['quantity'], 'unitCost': _input[i]['unitCost']});
    }
    return out;
  }

  Future<void> _applyNow() async {
    setState(() => _busy = true);
    try {
      await WhApi.post('/documents/${widget.docId}/lines/paste-apply', body: {'rows': _apply});
      if (mounted) Navigator.pop(context, true);
    } catch (e) {
      if (mounted) { setState(() => _busy = false); whError(context, e); }
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = WarehouseLocalizations.of(context);
    final core = CoreLocalizations.of(context);
    final ok = _rows.where((r) => r.text('status') == 'OK').length;
    final nf = _rows.where((r) => r.text('status') == 'NOT_FOUND').length;
    final amb = _rows.where((r) => r.text('status') == 'AMBIGUOUS').length;
    return WhDialog(
      title: s.whPasteTitle,
      actions: [
        TextButton(onPressed: _busy ? null : () => Navigator.pop(context), child: Text(core.cancel)),
        OutlinedButton(onPressed: _busy ? null : _preview, child: Text(s.whPastePreview)),
        FilledButton(onPressed: _busy || _apply.isEmpty ? null : _applyNow, child: Text(s.whPasteApply(_apply.length))),
      ],
      child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
        const SizedBox(height: 8),
        TextField(controller: _text, minLines: 4, maxLines: 8, decoration: InputDecoration(hintText: s.whPasteHint, alignLabelWithHint: true)),
        if (_rows.isNotEmpty) ...[
          whGap,
          Wrap(spacing: 8, runSpacing: 8, children: [WhChip(s.whPasteOk(ok), AppTheme.success), if (nf > 0) WhChip(s.whPasteNotFound(nf), AppTheme.error), if (amb > 0) WhChip(s.whPasteAmbiguous(amb), AppTheme.warning)]),
          const SizedBox(height: 12),
          ConstrainedBox(
            constraints: const BoxConstraints(maxHeight: 260),
            child: Container(
              decoration: BoxDecoration(border: Border.all(color: AppTheme.border), borderRadius: BorderRadius.circular(8)),
              child: ListView(shrinkWrap: true, children: [
                for (final r in _rows)
                  Padding(padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 8), child: Row(children: [
                    SizedBox(width: 120, child: Text(r.text('code'), style: const TextStyle(fontWeight: FontWeight.w600), overflow: TextOverflow.ellipsis)),
                    Expanded(child: r.text('status') == 'AMBIGUOUS'
                        ? DropdownButton<int>(
                            isExpanded: true, value: _chosen[r.integer('index')], hint: Text(s.whPasteStatusAmbiguous),
                            items: [for (final c in r.maps('candidates')) DropdownMenuItem(value: c.integer('id'), child: Text('${c.text('code')} · ${c.text('name')}', overflow: TextOverflow.ellipsis))],
                            onChanged: (v) => setState(() => _chosen[r.integer('index')!] = v!))
                        : Text(r.text('itemName'), overflow: TextOverflow.ellipsis)),
                    switch (r.text('status')) {
                      'OK' => WhChip(s.whPasteStatusOk, AppTheme.success),
                      'NOT_FOUND' => WhChip(s.whPasteStatusNotFound, AppTheme.error),
                      'AMBIGUOUS' => const SizedBox.shrink(),
                      _ => WhChip(s.whPasteStatusInvalid, AppTheme.error),
                    },
                  ])),
              ]),
            ),
          ),
        ],
      ]),
    );
  }
}
