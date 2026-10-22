import '../models/setup_progress.dart';
import '../services/api_service.dart';

class SetupRepository {
  final _api = ApiService.instance;

  Future<SetupProgress> getProgress() async {
    final res = await _api.dio.get<Map<String, dynamic>>('/setup/progress');
    return SetupProgress.fromJson(res.data ?? const <String, dynamic>{});
  }
}
