import 'dart:html' as html;
import 'dart:typed_data';

/// Mở trang HTML (đã tải bằng token) ở tab mới để người dùng In / Lưu PDF. Không thu hồi URL ngay vì tab mới còn đang đọc.
Future<void> openHtmlInNewTab(Uint8List bytes, String filename) async {
  final blob = html.Blob([bytes], 'text/html;charset=utf-8');
  final url = html.Url.createObjectUrlFromBlob(blob);
  html.window.open(url, '_blank');
}
