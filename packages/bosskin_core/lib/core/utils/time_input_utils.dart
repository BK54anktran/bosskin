/// Chuẩn hoá giờ gõ nhanh về "HH:mm" (cùng quy tắc `TimeText.normalize` của backend):
/// `7` → 07:00, `17` → 17:00, `705` → 07:05, `750` → 07:50, `1730` → 17:30, `7h`, `7:5`, `17h30`, `7.30` → 07:00, 07:05, 17:30, 07:30.
/// Không nhận ra (giờ > 23, phút > 59, chữ lạ) thì trả nguyên văn để nơi kiểm tra báo lỗi.
String normalizeTimeInput(String input) {
  final t = input.trim();
  if (t.isEmpty) return input;
  String? h, m;
  var match = RegExp(r'^(\d{1,2})\s*[hH]?$').firstMatch(t);
  if (match != null) {
    h = match.group(1);
    m = '0';
  } else if ((match = RegExp(r'^(\d{3,4})$').firstMatch(t)) != null) {
    final d = match!.group(1)!;
    h = d.substring(0, d.length - 2);
    m = d.substring(d.length - 2);
  } else if ((match = RegExp(r'^(\d{1,2})\s*[:hH.]\s*(\d{1,2})(?:\s*[:.]\s*\d{1,2})?$').firstMatch(t)) != null) {
    h = match!.group(1);
    m = match.group(2);
  }
  if (h == null || m == null) return input;
  final hh = int.parse(h), mm = int.parse(m);
  if (hh > 23 || mm > 59) return input;
  return '${hh.toString().padLeft(2, '0')}:${mm.toString().padLeft(2, '0')}';
}
