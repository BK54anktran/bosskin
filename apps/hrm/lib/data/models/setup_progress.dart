/// Một bước của Thiết lập nhanh: key = company | departments | positions | payShift | employees.
class SetupStep {
  final String key;
  final bool done;
  final int count;

  const SetupStep({required this.key, required this.done, required this.count});

  factory SetupStep.fromJson(Map<String, dynamic> j) => SetupStep(
        key: j['key'] as String,
        done: j['done'] as bool? ?? false,
        count: (j['count'] as num?)?.toInt() ?? 0,
      );
}

/// Tiến độ thiết lập — tính ở máy chủ từ dữ liệu thật của công ty.
class SetupProgress {
  final List<SetupStep> steps;
  final int done;
  final int total;

  /// Số dòng đã có theo loại dữ liệu (department | position | salary_grade | shift | employee).
  final Map<String, int> counts;

  const SetupProgress({required this.steps, required this.done, required this.total, this.counts = const {}});

  bool get complete => done >= total;

  bool isDone(String key) => steps.any((e) => e.key == key && e.done);

  factory SetupProgress.fromJson(Map<String, dynamic> j) => SetupProgress(
        steps: (j['steps'] as List<dynamic>? ?? [])
            .map((e) => SetupStep.fromJson(e as Map<String, dynamic>))
            .toList(),
        done: (j['done'] as num?)?.toInt() ?? 0,
        total: (j['total'] as num?)?.toInt() ?? 0,
        counts: (j['counts'] as Map<String, dynamic>? ?? const <String, dynamic>{})
            .map((k, v) => MapEntry(k, (v as num).toInt())),
      );
}
