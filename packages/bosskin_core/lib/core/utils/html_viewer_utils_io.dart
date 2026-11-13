import 'dart:typed_data';

import 'file_saver_utils_io.dart';

/// Di động: lưu / chia sẻ tệp HTML (bản web mở tab mới).
Future<void> openHtmlInNewTab(Uint8List bytes, String filename) => saveFileToDevice(bytes, filename);
