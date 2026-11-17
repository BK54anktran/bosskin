import 'package:intl/intl.dart';
import '../localization/language_service.dart';
import 'company_currency_utils.dart' show currencyDecimals;

String foldSearchText(String input) {
  const withDiacritics =
      'àáạảãâầấậẩẫăằắặẳẵèéẹẻẽêềếệểễìíịỉĩòóọỏõôồốộổỗơờớợởỡùúụủũưừứựửữỳýỵỷỹđÀÁẠẢÃÂẦẤẬẨẪĂẰẮẶẲẴÈÉẸẺẼÊỀẾỆỂỄÌÍỊỈĨÒÓỌỎÕÔỒỐỘỔỖƠỜỚỢỞỠÙÚỤỦŨƯỪỨỰỬỮỲÝỴỶỸĐ';
  const ascii =
      'aaaaaaaaaaaaaaaaaeeeeeeeeeeeiiiiiooooooooooooooooouuuuuuuuuuuyyyyydAAAAAAAAAAAAAAAAAEEEEEEEEEEEIIIIIOOOOOOOOOOOOOOOOOUUUUUUUUUUUYYYYYD';

  var out = input;
  for (var i = 0; i < withDiacritics.length; i++) {
    out = out.replaceAll(withDiacritics[i], ascii[i]);
  }
  return out.toLowerCase().trim();
}

/// Số ngày công gọn: 22 → "22", 23.5 → "23.5" (công chuẩn có thể lẻ nửa ngày).
String formatDays(num v) {
  if (v == v.roundToDouble()) return v.toInt().toString();
  return v.toStringAsFixed(2).replaceFirst(RegExp(r'0+$'), '').replaceFirst(RegExp(r'\.$'), '');
}

/// Số trong khối thông tin đầu phiếu lương: phân cách nghìn theo ngôn ngữ, tối đa 2 số lẻ (10.0 → "10", 7.5 → "7,5").
String formatDisplayNumber(num v) => NumberFormat('#,##0.##', moneyLocale()).format(v);

/// Ngôn ngữ định dạng số tiền theo ngôn ngữ app: vi → 12.000.000, en → 12,000,000 (luôn giữ ký hiệu đồng).
String moneyLocale() => LanguageService.instance.isEnglish ? 'en_US' : 'vi_VN';

/// V32: không truyền [pattern] → theo số chữ số thập phân của tiền tệ công ty (VND `#,###`, USD `#,##0.00`).
NumberFormat moneyNumberFormat([String? pattern]) =>
    NumberFormat(pattern ?? (currencyDecimals() == 0 ? '#,###' : '#,##0.00'), moneyLocale());

NumberFormat get _moneyFmt => moneyNumberFormat();

/// Số tiền có phân cách nghìn: 12000000 → "12.000.000"; null → "—".
String formatMoney(num? v) => v == null ? '—' : _moneyFmt.format(v);

/// Dung lượng tệp dễ đọc: 512 B, 12,3 KB, 4,5 MB, 1,2 GB (dấu thập phân theo ngôn ngữ).
String formatFileSize(num bytes) {
  const units = ['B', 'KB', 'MB', 'GB', 'TB'];
  double v = bytes.toDouble();
  var i = 0;
  while (v >= 1024 && i < units.length - 1) {
    v /= 1024;
    i++;
  }
  final text = i == 0 ? v.toStringAsFixed(0) : NumberFormat('#,##0.#', moneyLocale()).format(v);
  return '$text ${units[i]}';
}
