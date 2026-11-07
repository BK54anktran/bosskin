import 'dart:typed_data';
import 'package:file_picker/file_picker.dart';

/// Android / iOS / desktop: hộp chọn file của hệ thống (không cần xin quyền truy cập bộ nhớ).
Future<({Uint8List bytes, String filename})?> pickExcelFile() async {
  final res = await FilePicker.platform.pickFiles(
    type: FileType.custom,
    allowedExtensions: const ['xlsx', 'json'],
    withData: true,
  );
  final f = res?.files.single;
  final bytes = f?.bytes;
  if (f == null || bytes == null) return null;
  return (bytes: bytes, filename: f.name);
}
