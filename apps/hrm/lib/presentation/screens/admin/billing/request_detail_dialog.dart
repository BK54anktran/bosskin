import 'package:bosskin/data/repositories/billing_repository.dart';
import 'package:bosskin/data/repositories/document_repository.dart';
import 'package:bosskin/l10n/app_localizations.dart';
import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import 'package:bosskin_core/core/utils/file_saver_utils.dart';
import 'package:bosskin_core/core/utils/html_viewer_utils.dart';
import 'package:bosskin_core/core/utils/text_utils.dart' show formatMoney;
import 'package:bosskin_core/presentation/widgets/app_dropdown.dart';
import 'package:bosskin_core/presentation/widgets/date_field.dart';
import 'package:bosskin_core/presentation/widgets/status_badge.dart';
import 'package:flutter/material.dart';

import 'billing_utils.dart';
import 'request_form_dialog.dart';

/// Chi tiết một phiếu + các thao tác theo trạng thái (sửa, gửi, ghi nhận thu, huỷ, xoá nháp, in).
class RequestDetailDialog extends StatefulWidget {
  final BillingRepository repo;
  final int id;
  final List<Map<String, dynamic>> items;
  final List<Map<String, dynamic>> plans;
  const RequestDetailDialog(
      {super.key,
      required this.repo,
      required this.id,
      required this.items,
      required this.plans});

  @override
  State<RequestDetailDialog> createState() => _RequestDetailDialogState();
}

class _RequestDetailDialogState extends State<RequestDetailDialog> {
  Map<String, dynamic>? _r;
  String? _error;
  bool _busy = false;
  final _note = TextEditingController();
  final _einvoice = TextEditingController();

  @override
  void initState() {
    super.initState();
    _load();
  }

  @override
  void dispose() {
    _note.dispose();
    _einvoice.dispose();
    super.dispose();
  }

  Future<void> _load() async {
    try {
      final r = await widget.repo.getRequest(widget.id);
      if (!mounted) return;
      setState(() {
        _r = r;
        _note.text = r['note'] as String? ?? '';
        _einvoice.text = r['einvoiceNo'] as String? ?? '';
      });
    } catch (e) {
      if (mounted) setState(() => _error = serverMsg(e));
    }
  }

  Future<void> _run(Future<Object?> Function() action) async {
    setState(() => _busy = true);
    try {
      await action();
      await _load();
    } catch (e) {
      if (mounted)
        ScaffoldMessenger.of(context)
            .showSnackBar(SnackBar(content: Text(serverMsg(e))));
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  Future<bool> _confirm(String text) async {
    final s = AppLocalizations.of(context);
    final ok = await showDialog<bool>(
      context: context,
      builder: (ctx) => AlertDialog(
        content: Text(text),
        actions: [
          TextButton(
              onPressed: () => Navigator.pop(ctx, false),
              child: Text(s.cancel)),
          FilledButton(
              onPressed: () => Navigator.pop(ctx, true),
              child: Text(s.confirm)),
        ],
      ),
    );
    return ok == true;
  }

  Future<void> _edit() async {
    final saved = await showDialog<Map<String, dynamic>>(
        context: context,
        builder: (_) => RequestFormDialog(
            repo: widget.repo,
            items: widget.items,
            plans: widget.plans,
            existing: _r));
    if (saved != null) await _load();
  }

  Future<void> _send() async {
    if (await _confirm(AppLocalizations.of(context).billingConfirmSend))
      _run(() => widget.repo.send(widget.id));
  }

  Future<void> _delete() async {
    if (!await _confirm(AppLocalizations.of(context).billingConfirmDelete))
      return;
    setState(() => _busy = true);
    try {
      await widget.repo.deleteRequest(widget.id);
      if (mounted) Navigator.pop(context);
    } catch (e) {
      if (mounted) {
        setState(() => _busy = false);
        ScaffoldMessenger.of(context)
            .showSnackBar(SnackBar(content: Text(serverMsg(e))));
      }
    }
  }

  Future<void> _pay() async {
    final body = await showDialog<Map<String, dynamic>>(
        context: context,
        builder: (_) => _PayDialog(total: (_r!['total'] as num).toInt()));
    if (body != null) _run(() => widget.repo.pay(widget.id, body));
  }

  Future<void> _cancel() async {
    final s = AppLocalizations.of(context);
    final reason = TextEditingController();
    final ok = await showDialog<bool>(
      context: context,
      builder: (ctx) => AlertDialog(
        title: Text(s.billingConfirmCancel),
        content: TextField(
            controller: reason,
            maxLength: 200,
            decoration: InputDecoration(
                labelText: s.billingCancelReason, isDense: true)),
        actions: [
          TextButton(
              onPressed: () => Navigator.pop(ctx, false),
              child: Text(s.cancel)),
          FilledButton(
              onPressed: () => Navigator.pop(ctx, true),
              child: Text(s.confirm)),
        ],
      ),
    );
    final text = reason.text.trim();
    reason.dispose();
    if (ok == true) _run(() => widget.repo.cancel(widget.id, text));
  }

  Future<void> _print() async {
    try {
      final bytes = await widget.repo.printHtml(widget.id);
      await openHtmlInNewTab(
          bytes, 'de-nghi-thanh-toan-${_r?['number'] ?? widget.id}.html');
    } catch (e) {
      if (mounted)
        ScaffoldMessenger.of(context)
            .showSnackBar(SnackBar(content: Text(serverMsg(e))));
    }
  }

  Future<void> _downloadPdf() async {
    try {
      final link = await widget.repo.pdfLink(widget.id);
      final bytes = await DocumentRepository().fetchLink(link);
      await saveFileToDevice(bytes, link.fileName);
    } catch (e) {
      if (mounted)
        ScaffoldMessenger.of(context)
            .showSnackBar(SnackBar(content: Text(serverMsg(e))));
    }
  }

  Future<void> _saveNote() => _run(() => widget.repo.patchNote(widget.id,
      {'note': _note.text.trim(), 'einvoiceNo': _einvoice.text.trim()}));

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final r = _r;
    if (r == null) {
      return AlertDialog(
        content: SizedBox(
            width: 120,
            height: 80,
            child: Center(
                child: _error != null
                    ? Text(_error!)
                    : const CircularProgressIndicator())),
        actions: [
          TextButton(
              onPressed: () => Navigator.pop(context), child: Text(s.close))
        ],
      );
    }
    final st = r['status'] as String? ?? 'DRAFT';
    final number = r['number'] as String?;
    final lines = (r['lines'] as List).cast<Map<String, dynamic>>();
    final label = TextStyle(fontSize: 13, color: AppTheme.textSecondary);
    final value = TextStyle(fontSize: 14, color: AppTheme.textPrimary);
    final from = r['periodFrom'] as String?, to = r['periodTo'] as String?;
    final isDraft = st == 'DRAFT';
    return AlertDialog(
      title: Wrap(
          spacing: 8,
          runSpacing: 4,
          crossAxisAlignment: WrapCrossAlignment.center,
          children: [
            if (number != null) Text(number),
            StatusBadge(
                label: billingStatusLabel(st, s),
                color: billingStatusColor(st),
                fontSize: 12),
            if (r['overdue'] == true)
              StatusBadge(
                  label: s.billingSumOverdue,
                  color: AppTheme.error,
                  fontSize: 12),
          ]),
      content: SizedBox(
        width: 620,
        child: SingleChildScrollView(
          child:
              Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
            Text(r['customerName'] as String? ?? '',
                style:
                    value.copyWith(fontWeight: FontWeight.w700, fontSize: 16)),
            if ((r['customerTaxCode'] as String?)?.isNotEmpty == true)
              Text('${s.billingTaxCode}: ${r['customerTaxCode']}',
                  style: label),
            if ((r['customerAddress'] as String?)?.isNotEmpty == true)
              Text('${s.billingAddress}: ${r['customerAddress']}',
                  style: label),
            const SizedBox(height: 6),
            Wrap(spacing: 16, runSpacing: 2, children: [
              Text(
                  '${s.billingIssueDate}: ${billingDate(r['issueDate'] as String?)}',
                  style: label),
              if (r['dueDate'] != null)
                Text(
                    '${s.billingDueDate}: ${billingDate(r['dueDate'] as String?)}',
                    style: label.copyWith(
                        color: r['overdue'] == true
                            ? AppTheme.error
                            : AppTheme.textSecondary)),
              if (from != null && to != null)
                Text(s.billingPeriodLine(billingDate(from), billingDate(to)),
                    style: label),
            ]),
            const SizedBox(height: 14),
            for (final l in lines)
              Container(
                padding: const EdgeInsets.symmetric(vertical: 8),
                decoration: BoxDecoration(
                    border: Border(bottom: BorderSide(color: AppTheme.border))),
                child: Row(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Expanded(
                        child: Column(
                            crossAxisAlignment: CrossAxisAlignment.start,
                            children: [
                              Text(l['name'] as String? ?? '', style: value),
                              Text(
                                  '${l['seats']} \u00D7 ${formatMoney(l['unitPrice'] as num?)} \u00D7 ${l['months']}',
                                  style: label),
                            ]),
                      ),
                      Text(billingMoney(l['amount'] as num?),
                          style: value.copyWith(fontWeight: FontWeight.w600)),
                    ]),
              ),
            const SizedBox(height: 10),
            _sumRow(
                s.billingSubtotal, billingMoney(r['subtotal'] as num?), value),
            _sumRow(s.billingTax((r['taxPercent'] as num?)?.toInt() ?? 0),
                billingMoney(r['taxAmount'] as num?), value),
            _sumRow(s.billingTotal, billingMoney(r['total'] as num?),
                value.copyWith(fontWeight: FontWeight.w700, fontSize: 16)),
            const SizedBox(height: 6),
            Text('${s.billingInWords}: ${r['totalInWords'] ?? ''}',
                style: label),
            if (st == 'PAID') ...[
              const SizedBox(height: 10),
              Text(
                  '${s.billingPaidOn(billingDate(r['paidAt'] as String?))}${(r['paymentMethod'] as String?) != null ? ' · ${billingMethodLabel(r['paymentMethod'] as String?, s)}' : ''}',
                  style: value.copyWith(
                      color: AppTheme.secondary, fontWeight: FontWeight.w600)),
              if ((r['paymentNote'] as String?)?.isNotEmpty == true)
                Text(r['paymentNote'] as String, style: label),
            ],
            if (isDraft && (r['note'] as String?)?.isNotEmpty == true) ...[
              const SizedBox(height: 10),
              Text('${s.billingNote}: ${r['note']}', style: label),
            ],
            if (!isDraft) ...[
              const SizedBox(height: 14),
              TextField(
                  controller: _einvoice,
                  maxLength: 40,
                  decoration: InputDecoration(
                      labelText: s.billingEinvoice,
                      isDense: true,
                      counterText: '')),
              const SizedBox(height: 10),
              TextField(
                  controller: _note,
                  maxLength: 500,
                  maxLines: 2,
                  decoration: InputDecoration(
                      labelText: s.billingNote,
                      isDense: true,
                      counterText: '')),
              Align(
                  alignment: Alignment.centerRight,
                  child: TextButton(
                      onPressed: _busy ? null : _saveNote,
                      child: Text(s.save))),
            ],
          ]),
        ),
      ),
      actions: [
        Wrap(
            alignment: WrapAlignment.end,
            spacing: 8,
            runSpacing: 4,
            children: [
              if (isDraft)
                TextButton(
                    onPressed: _busy ? null : _delete,
                    style:
                        TextButton.styleFrom(foregroundColor: AppTheme.error),
                    child: Text(s.billingDeleteRequest)),
              if (st == 'SENT')
                TextButton(
                    onPressed: _busy ? null : _cancel,
                    style:
                        TextButton.styleFrom(foregroundColor: AppTheme.error),
                    child: Text(s.billingCancelRequest)),
              if (MediaQuery.of(context).size.width >= 600)
                TextButton(
                    onPressed: () => Navigator.pop(context),
                    child: Text(s.close)),
              OutlinedButton(onPressed: _print, child: Text(s.billingPrint)),
              OutlinedButton(
                  onPressed: _downloadPdf, child: Text(s.billingDownloadPdf)),
              if (isDraft)
                OutlinedButton(
                    onPressed: _busy ? null : _edit,
                    child: Text(s.billingEditRequest)),
              if (isDraft)
                FilledButton(
                    onPressed: _busy ? null : _send,
                    child: Text(s.billingSend)),
              if (st == 'SENT')
                FilledButton(
                    onPressed: _busy ? null : _pay, child: Text(s.billingPay)),
            ]),
      ],
    );
  }

  Widget _sumRow(String l, String v, TextStyle style) => Padding(
        padding: const EdgeInsets.symmetric(vertical: 2),
        child: Row(
            mainAxisAlignment: MainAxisAlignment.spaceBetween,
            children: [Text(l, style: style), Text(v, style: style)]),
      );
}

class _PayDialog extends StatefulWidget {
  final int total;
  const _PayDialog({required this.total});

  @override
  State<_PayDialog> createState() => _PayDialogState();
}

class _PayDialogState extends State<_PayDialog> {
  DateTime _paidAt = DateTime.now();
  String _method = 'TRANSFER';
  final _note = TextEditingController();

  @override
  void dispose() {
    _note.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    return AlertDialog(
      title: Text(s.billingPay),
      content: SizedBox(
        width: 420,
        child: Column(
            mainAxisSize: MainAxisSize.min,
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Text('${s.billingPaidAmount}: ${billingMoney(widget.total)}',
                  style: TextStyle(
                      fontWeight: FontWeight.w700,
                      color: AppTheme.textPrimary)),
              const SizedBox(height: 14),
              DateField(
                  label: s.billingPaidAt,
                  value: _paidAt,
                  lastDate: DateTime.now(),
                  onChanged: (d) => setState(() => _paidAt = d ?? _paidAt)),
              const SizedBox(height: 12),
              AppDropdown<String>(
                value: _method,
                label: s.billingPayMethod,
                items: [
                  for (final m in billingMethods)
                    DropdownMenuItem(
                        value: m, child: Text(billingMethodLabel(m, s)))
                ],
                onChanged: (v) => setState(() => _method = v ?? _method),
              ),
              const SizedBox(height: 12),
              TextField(
                  controller: _note,
                  maxLength: 300,
                  decoration: InputDecoration(
                      labelText: s.billingPayNote,
                      isDense: true,
                      counterText: '')),
            ]),
      ),
      actions: [
        TextButton(
            onPressed: () => Navigator.pop(context), child: Text(s.cancel)),
        FilledButton(
          onPressed: () => Navigator.pop(context, {
            'paidAt': billingIsoDate(_paidAt),
            'paidAmount': widget.total,
            'paymentMethod': _method,
            if (_note.text.trim().isNotEmpty) 'paymentNote': _note.text.trim(),
          }),
          child: Text(s.confirm),
        ),
      ],
    );
  }
}
