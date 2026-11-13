import 'package:bosskin/data/repositories/billing_repository.dart';
import 'package:bosskin/l10n/app_localizations.dart';
import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import 'package:bosskin_core/presentation/widgets/empty_state.dart';
import 'package:bosskin_core/presentation/widgets/status_badge.dart';
import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

import 'billing_utils.dart';

/// Bảng giá theo chức năng (đồng / người / tháng). Mục giá không xoá, chỉ tắt.
class PricesView extends StatelessWidget {
  final BillingRepository repo;
  final List<Map<String, dynamic>> items;
  final Future<void> Function() onChanged;
  const PricesView({super.key, required this.repo, required this.items, required this.onChanged});

  Future<void> _edit(BuildContext context, Map<String, dynamic>? item) async {
    final ok = await showDialog<bool>(context: context, builder: (_) => _PriceDialog(repo: repo, item: item));
    if (ok == true) await onChanged();
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    return Column(children: [
      Padding(
        padding: const EdgeInsets.fromLTRB(24, 16, 24, 8),
        child: Align(
          alignment: Alignment.centerLeft,
          child: FilledButton.icon(onPressed: () => _edit(context, null), icon: const Icon(Icons.add, size: 18), label: Text(s.billingPriceAdd)),
        ),
      ),
      Expanded(
        child: items.isEmpty
            ? EmptyState(icon: Icons.sell_outlined, message: s.billingPriceEmpty)
            : ListView.separated(
                padding: const EdgeInsets.fromLTRB(24, 8, 24, 24),
                itemCount: items.length,
                separatorBuilder: (_, __) => const SizedBox(height: 10),
                itemBuilder: (_, i) {
                  final it = items[i];
                  final active = it['active'] == true;
                  return Card(
                    elevation: 0,
                    shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(12), side: BorderSide(color: AppTheme.border)),
                    child: InkWell(
                      borderRadius: BorderRadius.circular(12),
                      onTap: () => _edit(context, it),
                      child: Padding(
                        padding: const EdgeInsets.all(16),
                        child: Row(children: [
                          Expanded(
                            child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                              Wrap(spacing: 8, runSpacing: 4, crossAxisAlignment: WrapCrossAlignment.center, children: [
                                Text(it['name'] as String? ?? '', style: TextStyle(fontWeight: FontWeight.w700, fontSize: 15, color: active ? AppTheme.textPrimary : AppTheme.textMuted)),
                                if (!active) StatusBadge(label: s.billingPriceInactive, color: AppTheme.textSecondary),
                              ]),
                              Text(it['code'] as String? ?? '', style: TextStyle(fontSize: 13, color: AppTheme.textSecondary)),
                            ]),
                          ),
                          Text(billingMoney(it['unitPrice'] as num?), style: TextStyle(fontWeight: FontWeight.w700, color: AppTheme.textPrimary)),
                        ]),
                      ),
                    ),
                  );
                },
              ),
      ),
    ]);
  }
}

class _PriceDialog extends StatefulWidget {
  final BillingRepository repo;
  final Map<String, dynamic>? item;
  const _PriceDialog({required this.repo, required this.item});

  @override
  State<_PriceDialog> createState() => _PriceDialogState();
}

class _PriceDialogState extends State<_PriceDialog> {
  late final _code = TextEditingController(text: widget.item?['code'] as String? ?? '');
  late final _name = TextEditingController(text: widget.item?['name'] as String? ?? '');
  late final _price = TextEditingController(text: '${widget.item?['unitPrice'] ?? ''}');
  late bool _active = widget.item?['active'] as bool? ?? true;
  bool _saving = false;

  @override
  void dispose() {
    _code.dispose();
    _name.dispose();
    _price.dispose();
    super.dispose();
  }

  Future<void> _save() async {
    setState(() => _saving = true);
    try {
      final body = {'name': _name.text.trim(), 'unitPrice': billingInt(_price.text), 'active': _active};
      if (widget.item == null) {
        await widget.repo.createItem({...body, 'code': _code.text.trim().toUpperCase()});
      } else {
        await widget.repo.updateItem((widget.item!['id'] as num).toInt(), body);
      }
      if (mounted) Navigator.pop(context, true);
    } catch (e) {
      if (mounted) ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(serverMsg(e))));
    } finally {
      if (mounted) setState(() => _saving = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    return AlertDialog(
      title: Text(widget.item == null ? s.billingPriceAdd : s.billingPriceEdit),
      content: SizedBox(
        width: 420,
        child: Column(mainAxisSize: MainAxisSize.min, children: [
          TextField(controller: _code, enabled: widget.item == null, maxLength: 30, textCapitalization: TextCapitalization.characters, decoration: InputDecoration(labelText: s.billingPriceCode, isDense: true, counterText: '')),
          const SizedBox(height: 12),
          TextField(controller: _name, maxLength: 150, decoration: InputDecoration(labelText: s.billingPriceName, isDense: true, counterText: '')),
          const SizedBox(height: 12),
          TextField(controller: _price, keyboardType: TextInputType.number, inputFormatters: [FilteringTextInputFormatter.digitsOnly], decoration: InputDecoration(labelText: s.billingPriceUnit, isDense: true)),
          const SizedBox(height: 8),
          SwitchListTile(contentPadding: EdgeInsets.zero, value: _active, onChanged: (v) => setState(() => _active = v), title: Text(s.billingPriceActive)),
        ]),
      ),
      actions: [
        TextButton(onPressed: _saving ? null : () => Navigator.pop(context), child: Text(s.cancel)),
        FilledButton(onPressed: _saving ? null : _save, child: Text(s.save)),
      ],
    );
  }
}
