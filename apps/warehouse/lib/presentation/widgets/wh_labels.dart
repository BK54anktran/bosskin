import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:flutter/material.dart';

import '../../l10n/warehouse_localizations.dart';
import 'wh_ui.dart';

/// Nhãn và màu dùng chung: loại phiếu, trạng thái phiếu, tình trạng tồn, cảnh báo mức dùng.
String whDocTypeLabel(WarehouseLocalizations s, String? t) => switch (t) {
      'RECEIPT' => s.whDocReceipt, 'ISSUE' => s.whDocIssue, 'TRANSFER' => s.whDocTransfer, 'COUNT' => s.whDocCount, _ => t ?? ''};

String whDocTypeShort(WarehouseLocalizations s, String? t) => switch (t) {
      'RECEIPT' => s.whDocShortReceipt, 'ISSUE' => s.whDocShortIssue, 'TRANSFER' => s.whDocShortTransfer, 'COUNT' => s.whDocShortCount, _ => t ?? ''};

Widget whStatusChip(WarehouseLocalizations s, String? status) => switch (status) {
      'POSTED' => WhChip(s.whStatusPosted, AppTheme.success),
      'CANCELLED' => WhChip(s.whStatusCancelled, AppTheme.error),
      _ => WhChip(s.whStatusDraft, AppTheme.textSecondary),
    };

Widget whStockStatusChip(WarehouseLocalizations s, String? status) => switch (status) {
      'NEGATIVE' => WhChip(s.whStatusNegative, AppTheme.error),
      'BELOW_MIN' => WhChip(s.whStatusBelowMin, AppTheme.warning),
      _ => WhChip(s.whStatusOk, AppTheme.success),
    };

/// Nút chọn ngày (hiện ngày đã chọn, bấm mở lịch).
class WhDateButton extends StatelessWidget {
  final String label;
  final DateTime? value;
  final ValueChanged<DateTime> onChanged;
  final DateTime? lastDate;
  const WhDateButton({super.key, required this.label, required this.value, required this.onChanged, this.lastDate});

  @override
  Widget build(BuildContext context) => OutlinedButton.icon(
        onPressed: () async {
          final d = await showDatePicker(context: context, initialDate: value ?? DateTime.now(), firstDate: DateTime(2000), lastDate: lastDate ?? DateTime(2100));
          if (d != null) onChanged(d);
        },
        icon: const Icon(Icons.calendar_today_outlined, size: 16),
        label: Text('$label: ${value == null ? '—' : whDate(whIsoDate(value!))}'),
      );
}
