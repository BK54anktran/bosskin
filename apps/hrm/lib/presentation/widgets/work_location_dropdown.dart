import 'package:flutter/material.dart';

import '../../core/utils/work_location_utils.dart';
import '../../data/models/work_location.dart';
import 'package:bosskin/l10n/app_localizations.dart';
import 'package:bosskin_core/presentation/widgets/app_dropdown.dart';

/// Chọn địa điểm làm việc (V35). [allowNone] thêm lựa chọn "Không gắn địa điểm" (giá trị null).
/// [onCreate] khác null → thêm mục "Thêm địa điểm" cuối danh sách: gọi [onCreate] (hộp tạo địa điểm), địa điểm vừa tạo
/// được chọn luôn và báo qua [onCreated] để nơi giữ danh sách tải lại.
class WorkLocationDropdown extends StatefulWidget {
  final List<WorkLocation> locations;

  /// Địa điểm hiện có ngoài danh mục (vd. địa điểm nhập trực tiếp của phân ca đang sửa) — vẫn hiện để chọn / giữ.
  final List<WorkLocation> extra;
  final int? value;
  final ValueChanged<int?> onChanged;
  final String? label;
  final bool allowNone;
  final Future<WorkLocation?> Function()? onCreate;
  final ValueChanged<WorkLocation>? onCreated;

  const WorkLocationDropdown({
    super.key,
    required this.locations,
    this.extra = const [],
    required this.value,
    required this.onChanged,
    this.label,
    this.allowNone = true,
    this.onCreate,
    this.onCreated,
  });

  @override
  State<WorkLocationDropdown> createState() => _WorkLocationDropdownState();
}

class _WorkLocationDropdownState extends State<WorkLocationDropdown> {
  /// Giá trị riêng của mục "Thêm địa điểm" (id thật luôn dương).
  static const _createValue = -1;

  /// Địa điểm vừa tạo tại đây — hiện ngay dù danh sách của nơi gọi (vd. hộp thoại đang mở) chưa tải lại.
  final List<WorkLocation> _created = [];

  /// Tăng mỗi lần chọn mục "Thêm địa điểm": ô chọn tự giữ giá trị vừa bấm, nên phải dựng lại để về lại lựa chọn cũ khi huỷ.
  int _resetSeq = 0;

  List<WorkLocation> get _all => [
        ...widget.locations,
        for (final c in widget.extra)
          if (!widget.locations.any((l) => l.id == c.id)) c,
        for (final c in _created)
          if (!widget.locations.any((l) => l.id == c.id) && !widget.extra.any((l) => l.id == c.id)) c,
      ];

  Future<void> _onPick(int? v) async {
    if (v != _createValue) {
      widget.onChanged(v);
      return;
    }
    setState(() => _resetSeq++);
    final created = await widget.onCreate?.call();
    if (created == null || !mounted) return;
    setState(() => _created.add(created));
    widget.onChanged(created.id);
    widget.onCreated?.call(created);
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final all = _all;
    // Giá trị không còn trong danh sách (địa điểm đã ngừng dùng) → coi như chưa chọn, tránh lỗi dropdown
    final selected = all.any((l) => l.id == widget.value) ? widget.value : null;
    return AppDropdown<int?>(
      // Khoá theo lựa chọn: chọn mục "Thêm địa điểm" rồi tạo xong thì ô phải hiện địa điểm mới, không giữ mục "Thêm"
      key: ValueKey('${selected}_${all.length}_$_resetSeq'),
      value: selected,
      label: widget.label ?? s.workLocationLabel,
      onChanged: _onPick,
      items: [
        if (widget.allowNone) DropdownMenuItem<int?>(value: null, child: Text(s.workLocationNone)),
        for (final l in all)
          DropdownMenuItem<int?>(
            value: l.id,
            child: Row(children: [
              Icon(Icons.circle, size: 10, color: workLocationColor(l.color)),
              const SizedBox(width: 8),
              Expanded(child: Text(l.label, overflow: TextOverflow.ellipsis)),
            ]),
          ),
        if (widget.onCreate != null)
          DropdownMenuItem<int?>(
            value: _createValue,
            child: Row(children: [
              Icon(Icons.add_circle_outline, size: 16, color: Theme.of(context).colorScheme.primary),
              const SizedBox(width: 8),
              Expanded(child: Text(s.workLocationCreate, overflow: TextOverflow.ellipsis)),
            ]),
          ),
      ],
    );
  }
}
