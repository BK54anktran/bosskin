/// Một trang dữ liệu từ server: `{content,page,size,totalElements,totalPages,last}`.
class WhPage<T> {
  final List<T> content;
  final int page;
  final int size;
  final int totalElements;
  final int totalPages;
  final bool last;

  const WhPage({required this.content, required this.page, required this.size, required this.totalElements, required this.totalPages, required this.last});

  factory WhPage.fromJson(dynamic json, T Function(Map<String, dynamic>) parse) {
    final m = json as Map<String, dynamic>;
    return WhPage<T>(
      content: ((m['content'] as List?) ?? const []).map((e) => parse(e as Map<String, dynamic>)).toList(),
      page: (m['page'] as num?)?.toInt() ?? 0,
      size: (m['size'] as num?)?.toInt() ?? 0,
      totalElements: (m['totalElements'] as num?)?.toInt() ?? 0,
      totalPages: (m['totalPages'] as num?)?.toInt() ?? 0,
      last: m['last'] as bool? ?? true,
    );
  }

  static WhPage<T> empty<T>() => WhPage<T>(content: const [], page: 0, size: 0, totalElements: 0, totalPages: 0, last: true);
}

/// Số nhận từ JSON (num hoặc chuỗi) → double; null giữ null.
double? whNum(dynamic v) => v == null ? null : (v is num ? v.toDouble() : double.tryParse('$v'));
