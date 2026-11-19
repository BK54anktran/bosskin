import 'package:bosskin_core/core/config/server_config.dart';
import 'package:bosskin_core/data/services/api_service.dart';

/// Trạng thái khuôn mặt chấm công của chính mình (V89). Không bao giờ có vector.
class FaceStatus {
  /// Công ty đang bật chấm công bằng khuôn mặt.
  final bool enabled;
  final bool enrolled;

  /// Công ty bắt buộc dùng khuôn mặt khi chấm công.
  final bool required;

  /// Công ty lưu ảnh chụp lúc chấm công: app gửi kèm ảnh khi chấm.
  final bool photoEnabled;
  final DateTime? enrolledAt;

  const FaceStatus({required this.enabled, required this.enrolled, required this.required, this.photoEnabled = false, this.enrolledAt});

  factory FaceStatus.fromJson(Map<String, dynamic> j) => FaceStatus(
        enabled: j['enabled'] == true,
        enrolled: j['enrolled'] == true,
        required: j['required'] == true,
        photoEnabled: j['photoEnabled'] == true,
        enrolledAt: j['enrolledAt'] == null ? null : DateTime.tryParse(j['enrolledAt'] as String),
      );
}

class FaceRepository {
  final _api = ApiService.instance;

  Future<FaceStatus> getMine() =>
      _api.get('/face/me', (d) => FaceStatus.fromJson(d as Map<String, dynamic>));

  Future<FaceStatus> enroll(List<double> embedding, String modelVersion) => _api.put(
        '/face/me',
        (d) => FaceStatus.fromJson(d as Map<String, dynamic>),
        {'embedding': embedding, 'modelVersion': modelVersion, 'consent': true},
      );

  Future<void> deleteMine() => _api.delete('/face/me');

  /// Đường dẫn ký (hết hạn sau ~5 phút) tới ảnh chụp lúc chấm vào / ra của một dòng công (cần quyền FACE_MANAGE).
  Future<String> photoUrl(int attendanceId, {required bool isIn}) async {
    final link = await _api.get('/face/photos/$attendanceId', (d) => (d as Map<String, dynamic>)['url'] as String,
        queryParams: {'type': isIn ? 'in' : 'out'});
    return link.startsWith('/') ? '${ServerConfig.host}$link' : link;
  }
}
