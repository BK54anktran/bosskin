import 'package:bosskin_core/l10n/app_localizations.dart';
import 'package:intl/intl.dart';

import '../../data/models/kpi.dart';
import 'package:bosskin_core/core/utils/company_currency_utils.dart';
import 'package:bosskin_core/core/utils/text_utils.dart';

String kpiTypeLabel(AppLocalizations s, String type) => switch (type) {
      'NUMBER' => s.kpiTypeNumber,
      'MONEY' => s.kpiTypeMoney,
      'PERCENT' => s.kpiTypePercent,
      'TEXT' => s.kpiTypeText,
      'TEXTAREA' => s.kpiTypeTextarea,
      'DATE' => s.kpiTypeDate,
      'BOOL' => s.kpiTypeBool,
      'SELECT' => s.kpiTypeSelect,
      'FILE' => s.kpiTypeFile,
      _ => type,
    };

String kpiAggLabel(AppLocalizations s, String agg) => switch (agg) {
      'SUM' => s.kpiAggSum,
      'AVG' => s.kpiAggAvg,
      'COUNT' => s.kpiAggCount,
      'MIN' => s.kpiAggMin,
      'MAX' => s.kpiAggMax,
      'LAST' => s.kpiAggLast,
      _ => agg,
    };

String kpiPeriodLabel(AppLocalizations s, String type) => switch (type) {
      'MONTHLY' => s.kpiPeriodMonthly,
      'QUARTERLY' => s.kpiPeriodQuarterly,
      'YEARLY' => s.kpiPeriodYearly,
      _ => type,
    };

/// Số hiển thị: bỏ phần thập phân thừa, ngăn cách nghìn theo ngôn ngữ.
String kpiNum(num? v) => v == null ? '—' : moneyNumberFormat('#,##0.##').format(v);

/// Mã biến gợi ý từ tên (bỏ dấu, chữ in hoa, chữ số, gạch dưới; bắt đầu bằng chữ; tối đa 20 ký tự).
String kpiCodeFrom(String label) {
  var code = foldSearchText(label).toUpperCase().replaceAll(RegExp(r'[^A-Z0-9]+'), '_').replaceAll(RegExp(r'^_+|_+$'), '');
  if (code.isNotEmpty && !RegExp(r'^[A-Z]').hasMatch(code)) code = 'F$code';
  return code.length > 20 ? code.substring(0, 20) : code;
}

/// Giá trị một ô của bản ghi, dạng chữ (tệp xử lý riêng).
String kpiValueText(AppLocalizations s, KpiField f, dynamic v) {
  if (v == null || (v is String && v.isEmpty)) return '—';
  switch (f.type) {
    case 'MONEY':
      final n = num.tryParse(v.toString());
      return n == null ? v.toString() : '${formatMoney(n)} ${currencySuffix()}'.trim();
    case 'NUMBER':
    case 'PERCENT':
      final n = num.tryParse(v.toString());
      return n == null ? v.toString() : '${kpiNum(n)}${f.type == 'PERCENT' ? '%' : ''}';
    case 'BOOL':
      return v == true || v.toString() == 'true' ? s.wfYes : s.wfNo;
    case 'DATE':
      final d = DateTime.tryParse(v.toString());
      return d == null ? v.toString() : DateFormat('dd/MM/yyyy').format(d);
    default:
      return v.toString();
  }
}
