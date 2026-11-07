import '../models/setup_progress.dart';
import 'universal_excel_repository.dart' show ExcelColumnMeta;
import 'package:bosskin_core/data/services/api_service.dart';

class SetupRepository {
  final _api = ApiService.instance;

  Future<SetupProgress> getProgress() async {
    final res = await _api.dio.get<Map<String, dynamic>>('/setup/progress');
    return SetupProgress.fromJson(res.data ?? const <String, dynamic>{});
  }

  /// Cột + nhãn của các bảng nhập (khoá module Excel → cột), không phụ thuộc quyền xuất từng loại.
  Future<Map<String, List<ExcelColumnMeta>>> getColumns() async {
    final res = await _api.dio.get<Map<String, dynamic>>('/setup/columns');
    return (res.data ?? const <String, dynamic>{}).map((type, cols) => MapEntry(
        type, (cols as List<dynamic>).map((c) => ExcelColumnMeta.fromJson(c as Map<String, dynamic>)).toList()));
  }
}
