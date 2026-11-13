import 'package:bosskin/l10n/app_localizations.dart';
import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/company_currency_utils.dart';
import 'package:bosskin_core/core/utils/text_utils.dart';
import 'package:flutter/material.dart';
import 'package:intl/intl.dart';

const billingStatuses = ['DRAFT', 'SENT', 'PAID', 'CANCELLED'];
const billingTaxPercents = [0, 5, 8, 10];
const billingMethods = ['TRANSFER', 'CASH', 'EWALLET', 'OTHER'];

String billingStatusLabel(String st, AppLocalizations s) => switch (st) {
      'DRAFT' => s.billingStatusDraft,
      'SENT' => s.billingStatusSent,
      'PAID' => s.billingStatusPaid,
      _ => s.billingStatusCancelled,
    };

Color billingStatusColor(String st) => switch (st) {
      'DRAFT' => AppTheme.textSecondary,
      'SENT' => AppTheme.primary,
      'PAID' => AppTheme.secondary,
      _ => AppTheme.error,
    };

String billingMethodLabel(String? m, AppLocalizations s) => switch (m) {
      'TRANSFER' => s.billingMethodTransfer,
      'CASH' => s.billingMethodCash,
      'EWALLET' => s.billingMethodEwallet,
      'OTHER' => s.billingMethodOther,
      _ => m ?? '',
    };

/// Số tiền kèm hậu tố đồng (phiếu luôn tính bằng đồng).
String billingMoney(num? v) => '${formatMoney(v)} ${currencySuffix()}';

DateTime? billingParseDate(String? iso) => iso == null ? null : DateTime.tryParse(iso);

String billingIsoDate(DateTime d) => DateFormat('yyyy-MM-dd').format(d);

String billingDate(String? iso) {
  final d = billingParseDate(iso);
  return d == null ? '' : DateFormat('dd/MM/yyyy').format(d);
}

/// "Còn N ngày" / "Quá N ngày" theo số ngày tới hạn (âm = quá hạn).
String billingDaysText(int days, AppLocalizations s) =>
    days >= 0 ? s.billingDueInDays(days) : s.billingOverdueDays(-days);

int billingInt(String text) => int.tryParse(text.replaceAll(RegExp(r'[^0-9]'), '')) ?? 0;
