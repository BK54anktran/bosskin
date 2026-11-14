import 'package:bosskin/data/repositories/billing_repository.dart';
import 'package:bosskin/l10n/app_localizations.dart';
import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import 'package:bosskin_core/presentation/widgets/app_dropdown.dart';
import 'package:bosskin_core/presentation/widgets/date_field.dart';
import 'package:bosskin_core/presentation/widgets/empty_state.dart';
import 'package:bosskin_core/presentation/widgets/search_text_field.dart';
import 'package:bosskin_core/presentation/widgets/status_badge.dart';
import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

import 'billing_table.dart';
import 'billing_utils.dart';
import 'request_detail_dialog.dart';

/// Gói của từng công ty: số người, kỳ, dịch vụ; khai báo gói và lập phiếu từ gói.
class PlansView extends StatefulWidget {
  final BillingRepository repo;
  final List<Map<String, dynamic>> plans;
  final List<Map<String, dynamic>> items;
  final Future<void> Function() onChanged;
  const PlansView({super.key, required this.repo, required this.plans, required this.items, required this.onChanged});

  @override
  State<PlansView> createState() => _PlansViewState();
}

class _PlansViewState extends State<PlansView> {
  final _searchCtrl = TextEditingController();

  @override
  void dispose() {
    _searchCtrl.dispose();
    super.dispose();
  }

  Future<void> _edit(Map<String, dynamic> plan) async {
    final ok = await showDialog<bool>(context: context, builder: (_) => _PlanDialog(repo: widget.repo, plan: plan, items: widget.items));
    if (ok == true) await widget.onChanged();
  }

  Future<void> _createRequest(Map<String, dynamic> plan) async {
    final created = await showDialog<Map<String, dynamic>>(context: context, builder: (_) => _FromPlanDialog(repo: widget.repo, plan: plan));
    if (created == null || !mounted) return;
    await widget.onChanged();
    if (!mounted) return;
    await showDialog<void>(
        context: context, builder: (_) => RequestDetailDialog(repo: widget.repo, id: (created['id'] as num).toInt(), items: widget.items, plans: widget.plans));
    if (mounted) await widget.onChanged();
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final q = _searchCtrl.text.trim().toLowerCase();
    final rows = widget.plans.where((p) => q.isEmpty || '${p['companyName']} ${p['companyCode']}'.toLowerCase().contains(q)).toList();
    return Column(children: [
      Padding(
        padding: const EdgeInsets.fromLTRB(24, 16, 24, 12),
        child: Align(
          alignment: Alignment.centerLeft,
          child: SizedBox(
            width: 320,
            child: SearchTextField(controller: _searchCtrl, hint: s.billingPlanSearchHint, onChanged: (_) => setState(() {}), onClear: () => setState(() {})),
          ),
        ),
      ),
      Expanded(
        child: rows.isEmpty
            ? EmptyState(icon: Icons.business_outlined, message: s.billingPlanNone)
            : LayoutBuilder(builder: (context, box) {
                const gap = 12.0;
                final cols = box.maxWidth >= 1300 ? 3 : box.maxWidth >= billingWideBreakpoint ? 2 : 1;
                final w = (box.maxWidth - 48 - gap * (cols - 1)) / cols;
                return SingleChildScrollView(
                  padding: const EdgeInsets.fromLTRB(24, 0, 24, 24),
                  child: Wrap(spacing: gap, runSpacing: gap, children: [
                    for (final r in rows)
                      SizedBox(width: w, child: _PlanCard(plan: r, onEdit: () => _edit(r), onCreate: () => _createRequest(r))),
                  ]),
                );
              }),
      ),
    ]);
  }
}

class _PlanCard extends StatelessWidget {
  final Map<String, dynamic> plan;
  final VoidCallback onEdit, onCreate;
  const _PlanCard({required this.plan, required this.onEdit, required this.onCreate});

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final configured = plan['configured'] == true;
    final trial = plan['companyPlan'] == 'TRIAL';
    final daysLeft = (plan['daysLeft'] as num?)?.toInt();
    final items = (plan['items'] as List).cast<Map<String, dynamic>>();
    final small = TextStyle(fontSize: 13, color: AppTheme.textSecondary);
    return Card(
      elevation: 0,
      shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(12), side: BorderSide(color: AppTheme.border)),
      child: Padding(
        padding: const EdgeInsets.all(16),
        child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
          Wrap(spacing: 8, runSpacing: 4, crossAxisAlignment: WrapCrossAlignment.center, children: [
            Text(plan['companyName'] as String? ?? '', style: TextStyle(fontWeight: FontWeight.w700, fontSize: 15, color: AppTheme.textPrimary)),
            Text(plan['companyCode'] as String? ?? '', style: small),
            StatusBadge(
              label: trial ? s.billingPlanTrialUntil(billingDate(plan['trialExpiresAt'] as String?)) : s.billingPlanActive,
              color: trial ? AppTheme.warning : AppTheme.secondary,
            ),
          ]),
          const SizedBox(height: 6),
          if (!configured)
            Text(s.billingPlanNone, style: small.copyWith(fontStyle: FontStyle.italic))
          else ...[
            Wrap(spacing: 16, runSpacing: 2, children: [
              Text(s.billingPlanSeats((plan['seats'] as num).toInt()), style: small),
              Text(s.billingPlanMonthly(billingMoney(plan['monthlyAmount'] as num?)), style: small),
              if (plan['periodFrom'] != null && plan['periodTo'] != null)
                Text(s.billingPeriodLine(billingDate(plan['periodFrom'] as String?), billingDate(plan['periodTo'] as String?)), style: small),
              if (daysLeft != null)
                Text(daysLeft >= 0 ? s.billingPlanEndsIn(daysLeft) : s.billingPlanEnded(-daysLeft),
                    style: small.copyWith(color: daysLeft < 0 ? AppTheme.error : daysLeft <= 7 ? AppTheme.warning : AppTheme.textSecondary, fontWeight: FontWeight.w600)),
            ]),
            const SizedBox(height: 4),
            Text(items.map((i) => i['name']).join(' · '), style: small),
          ],
          const SizedBox(height: 10),
          Wrap(spacing: 8, runSpacing: 8, children: [
            OutlinedButton(onPressed: onEdit, child: Text(s.billingPlanEdit)),
            if (configured) FilledButton.tonal(onPressed: onCreate, child: Text(s.billingNew)),
          ]),
        ]),
      ),
    );
  }
}

class _PlanDialog extends StatefulWidget {
  final BillingRepository repo;
  final Map<String, dynamic> plan;
  final List<Map<String, dynamic>> items;
  const _PlanDialog({required this.repo, required this.plan, required this.items});

  @override
  State<_PlanDialog> createState() => _PlanDialogState();
}

class _PlanDialogState extends State<_PlanDialog> {
  late final _seats = TextEditingController(text: widget.plan['configured'] == true ? '${widget.plan['seats']}' : '');
  late final _note = TextEditingController(text: widget.plan['note'] as String? ?? '');
  late DateTime? _from = billingParseDate(widget.plan['periodFrom'] as String?);
  late DateTime? _to = billingParseDate(widget.plan['periodTo'] as String?);
  late final Set<String> _codes = {for (final i in (widget.plan['items'] as List).cast<Map<String, dynamic>>()) i['code'] as String};
  bool _saving = false;

  @override
  void dispose() {
    _seats.dispose();
    _note.dispose();
    super.dispose();
  }

  Future<void> _save() async {
    setState(() => _saving = true);
    try {
      await widget.repo.putSubscription((widget.plan['companyId'] as num).toInt(), {
        'seats': billingInt(_seats.text),
        if (_from != null) 'periodFrom': billingIsoDate(_from!),
        if (_to != null) 'periodTo': billingIsoDate(_to!),
        'itemCodes': _codes.toList(),
        'note': _note.text.trim(),
      });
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
    final active = widget.items.where((i) => i['active'] == true || _codes.contains(i['code'])).toList();
    return AlertDialog(
      title: Text('${s.billingPlanEdit} · ${widget.plan['companyName']}'),
      content: SizedBox(
        width: 480,
        child: SingleChildScrollView(
          child: Column(mainAxisSize: MainAxisSize.min, crossAxisAlignment: CrossAxisAlignment.start, children: [
            TextField(
              controller: _seats,
              keyboardType: TextInputType.number,
              inputFormatters: [FilteringTextInputFormatter.digitsOnly],
              decoration: InputDecoration(labelText: s.billingPlanSeatsField, isDense: true),
            ),
            const SizedBox(height: 12),
            Row(children: [
              Expanded(child: DateField(label: s.billingPeriodFrom, value: _from, onChanged: (d) => setState(() => _from = d), clearable: true)),
              const SizedBox(width: 12),
              Expanded(child: DateField(label: s.billingPeriodTo, value: _to, onChanged: (d) => setState(() => _to = d), clearable: true)),
            ]),
            const SizedBox(height: 14),
            Text(s.billingPlanItems, style: TextStyle(fontWeight: FontWeight.w700, color: AppTheme.textPrimary)),
            for (final i in active)
              CheckboxListTile(
                dense: true,
                contentPadding: EdgeInsets.zero,
                controlAffinity: ListTileControlAffinity.leading,
                value: _codes.contains(i['code']),
                onChanged: (v) => setState(() => v == true ? _codes.add(i['code'] as String) : _codes.remove(i['code'])),
                title: Text(i['name'] as String? ?? ''),
                subtitle: Text(billingMoney(i['unitPrice'] as num?)),
              ),
            const SizedBox(height: 8),
            TextField(controller: _note, maxLength: 500, decoration: InputDecoration(labelText: s.billingNote, isDense: true, counterText: '')),
          ]),
        ),
      ),
      actions: [
        TextButton(onPressed: _saving ? null : () => Navigator.pop(context), child: Text(s.cancel)),
        FilledButton(onPressed: _saving ? null : _save, child: Text(s.save)),
      ],
    );
  }
}

/// Lập phiếu nháp từ gói: chọn số tháng, ngày bắt đầu kỳ và thuế suất.
class _FromPlanDialog extends StatefulWidget {
  final BillingRepository repo;
  final Map<String, dynamic> plan;
  const _FromPlanDialog({required this.repo, required this.plan});

  @override
  State<_FromPlanDialog> createState() => _FromPlanDialogState();
}

class _FromPlanDialogState extends State<_FromPlanDialog> {
  final _months = TextEditingController(text: '1');
  late DateTime? _from = billingParseDate(widget.plan['periodTo'] as String?);
  int _tax = 10;
  bool _saving = false;

  @override
  void dispose() {
    _months.dispose();
    super.dispose();
  }

  Future<void> _create() async {
    setState(() => _saving = true);
    try {
      final r = await widget.repo.fromSubscription((widget.plan['companyId'] as num).toInt(), {
        'months': billingInt(_months.text),
        if (_from != null) 'periodFrom': billingIsoDate(_from!),
        'taxPercent': _tax,
      });
      if (mounted) Navigator.pop(context, r);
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
      title: Text('${s.billingNew} · ${widget.plan['companyName']}'),
      content: SizedBox(
        width: 420,
        child: Column(mainAxisSize: MainAxisSize.min, children: [
          TextField(
            controller: _months,
            keyboardType: TextInputType.number,
            inputFormatters: [FilteringTextInputFormatter.digitsOnly],
            decoration: InputDecoration(labelText: s.billingPlanMonths, isDense: true),
          ),
          const SizedBox(height: 12),
          DateField(label: s.billingPeriodFrom, value: _from, onChanged: (d) => setState(() => _from = d), clearable: true),
          const SizedBox(height: 12),
          AppDropdown<int>(
            value: _tax,
            label: s.billingTaxPercent,
            items: [for (final p in billingTaxPercents) DropdownMenuItem(value: p, child: Text('$p%'))],
            onChanged: (v) => setState(() => _tax = v ?? _tax),
          ),
        ]),
      ),
      actions: [
        TextButton(onPressed: _saving ? null : () => Navigator.pop(context), child: Text(s.cancel)),
        FilledButton(onPressed: _saving ? null : _create, child: Text(s.billingNew)),
      ],
    );
  }
}
