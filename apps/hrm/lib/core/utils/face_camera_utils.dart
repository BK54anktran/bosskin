import 'package:flutter/widgets.dart';

import 'face_camera_utils_stub.dart'
    if (dart.library.html) 'face_camera_utils_web.dart'
    if (dart.library.io) 'face_camera_utils_io.dart' as impl;

/// Phiên bản mô hình nhận diện (khớp `FACE_MODEL_VERSION` của máy chủ và `face/face_bridge.js`).
const faceModelVersion = 'faceapi-128-v1';

/// Một lần nhận diện: vector 128 chiều + tỉ lệ bề rộng khuôn mặt / khung hình (xa / gần).
class FaceFrame {
  final List<double> embedding;
  final double size;
  const FaceFrame(this.embedding, this.size);
}

/// Lỗi mở camera / nạp mô hình (người dùng từ chối quyền, không có camera, mạng lỗi…).
class FaceCameraException implements Exception {
  final String reason;
  const FaceCameraException(this.reason);
  @override
  String toString() => 'FaceCameraException($reason)';
}

/// Điều khiển camera nhận diện khuôn mặt. Chỉ có ở bản web (cách A: vector tính ngay trên trình duyệt);
/// nền tảng khác `faceCameraSupported()` = false.
abstract class FaceCameraController {
  /// Nạp mô hình + mở camera. Ném [FaceCameraException] khi lỗi.
  Future<void> start();

  /// Nhận diện một khung hình; null = chưa thấy khuôn mặt.
  Future<FaceFrame?> detect();

  /// Chụp khung hình hiện tại thành JPEG nhỏ (base64, không có tiền tố data URL); null khi chưa có hình.
  String? snapshot();

  /// Khung xem trước camera (đã gắn sẵn video).
  Widget view();

  /// Tắt camera, giải phóng.
  void dispose();
}

bool faceCameraSupported() => impl.faceCameraSupported();

FaceCameraController createFaceCameraController() => impl.createFaceCameraController();
