import 'package:bosskin_core/data/services/api_service.dart';
import 'universal_excel_repository.dart';

class AiPackSectionInfo {
  final String key;
  final String title;
  final List<String> importTypes;

  const AiPackSectionInfo({required this.key, required this.title, required this.importTypes});

  factory AiPackSectionInfo.fromJson(Map<String, dynamic> j) => AiPackSectionInfo(
        key: j['key'] as String,
        title: j['title'] as String,
        importTypes: ((j['importTypes'] as List?) ?? const []).map((e) => e as String).toList(),
      );
}

class AiPackBuild {
  final String markdown;
  final String fileName;
  final String fingerprint;

  const AiPackBuild({required this.markdown, required this.fileName, required this.fingerprint});
}

class AiPackPreview {
  final Map<String, List<UniversalImportDiff>> diffs;
  final String fingerprint;
  final List<String> assumptions;
  final bool hasFormula;

  const AiPackPreview({
    required this.diffs,
    required this.fingerprint,
    required this.assumptions,
    required this.hasFormula,
  });
}

class AiPackRepository {
  final _api = ApiService.instance;

  Future<List<AiPackSectionInfo>> sections() async {
    final res = await _api.dio.get<List<dynamic>>('/ai-pack/sections');
    return (res.data ?? []).map((e) => AiPackSectionInfo.fromJson(e as Map<String, dynamic>)).toList();
  }

  Future<AiPackBuild> build({
    required String mode,
    required List<String> scope,
    required String need,
    required bool includeMoney,
    required bool includePersonal,
  }) async {
    final res = await _api.dio.post<Map<String, dynamic>>('/ai-pack/build', data: {
      'mode': mode,
      'scope': scope,
      'need': need,
      'includeMoney': includeMoney,
      'includePersonal': includePersonal,
    });
    final d = res.data!;
    return AiPackBuild(
      markdown: d['markdown'] as String,
      fileName: d['fileName'] as String,
      fingerprint: d['fingerprint'] as String,
    );
  }

  Future<AiPackPreview> preview(String json, String? formulaEffectiveDate) async {
    final res = await _api.dio.post<Map<String, dynamic>>('/ai-pack/preview',
        data: {'json': json, 'formulaEffectiveDate': formulaEffectiveDate});
    final d = res.data!;
    final diffs = <String, List<UniversalImportDiff>>{};
    (d['diffs'] as Map<String, dynamic>? ?? {}).forEach((type, list) {
      diffs[type] = (list as List).map((e) => UniversalImportDiff.fromJson(e as Map<String, dynamic>)).toList();
    });
    return AiPackPreview(
      diffs: diffs,
      fingerprint: d['fingerprint'] as String? ?? '',
      assumptions: ((d['assumptions'] as List?) ?? const []).map((e) => e as String).toList(),
      hasFormula: d['hasFormula'] as bool? ?? false,
    );
  }

  /// Trả số dòng nhập thành công.
  Future<int> apply(String json, String? formulaEffectiveDate) async {
    final res = await _api.dio.post<Map<String, dynamic>>('/ai-pack/apply',
        data: {'json': json, 'formulaEffectiveDate': formulaEffectiveDate});
    return (res.data?['ok'] as num?)?.toInt() ?? 0;
  }
}
