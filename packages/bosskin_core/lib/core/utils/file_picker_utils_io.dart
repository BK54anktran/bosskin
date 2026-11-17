import 'dart:typed_data';
import 'package:file_picker/file_picker.dart';
import 'package:image_picker/image_picker.dart';

Future<({Uint8List bytes, String filename})?> pickImageFile() async {
  final picked = await ImagePicker().pickImage(
    source: ImageSource.gallery,
    maxWidth: 1024,
    maxHeight: 1024,
    imageQuality: 85,
  );
  if (picked == null) return null;
  final bytes = await picked.readAsBytes();
  final filename = picked.name.isNotEmpty ? picked.name : 'avatar.jpg';
  return (bytes: bytes, filename: filename);
}

/// Bước N — chọn file tài liệu nhân sự (PDF / ảnh / Word) bằng hộp chọn file của hệ thống.
Future<({Uint8List bytes, String filename})?> pickDocumentFile() async {
  final res = await FilePicker.platform.pickFiles(
    type: FileType.custom,
    allowedExtensions: const ['pdf', 'jpg', 'jpeg', 'png', 'webp', 'doc', 'docx'],
    withData: true,
  );
  final f = res?.files.single;
  final bytes = f?.bytes;
  if (f == null || bytes == null) return null;
  return (bytes: bytes, filename: f.name);
}

/// Chọn file để tải lên kho lưu trữ: PDF, ảnh, Word, Excel.
Future<({Uint8List bytes, String filename})?> pickOfficeFile() async {
  final res = await FilePicker.platform.pickFiles(
    type: FileType.custom,
    allowedExtensions: const ['pdf', 'jpg', 'jpeg', 'png', 'webp', 'doc', 'docx', 'xls', 'xlsx'],
    withData: true,
  );
  final f = res?.files.single;
  final bytes = f?.bytes;
  if (f == null || bytes == null) return null;
  return (bytes: bytes, filename: f.name);
}
