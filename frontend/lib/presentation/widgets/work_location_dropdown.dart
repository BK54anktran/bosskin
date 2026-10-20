import 'package:flutter/material.dart';

import '../../core/utils/work_location_utils.dart';
import '../../data/models/work_location.dart';
import '../../l10n/app_localizations.dart';
import 'app_dropdown.dart';

/// Chọn địa điểm làm việc (V35). [allowNone] thêm lựa chọn "Không gắn địa điểm" (giá trị null).
class WorkLocationDropdown extends StatelessWidget {
  final List<WorkLocation> locations;
  final int? value;
  final ValueChanged<int?> onChanged;
  final String? label;
  final bool allowNone;

  const WorkLocationDropdown({
    super.key,
    required this.locations,
    required this.value,
    required this.onChanged,
    this.label,
    this.allowNone = true,
  });

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    // Giá trị không còn trong danh sách (địa điểm đã ngừng dùng) → coi như chưa chọn, tránh lỗi dropdown
    final selected = locations.any((l) => l.id == value) ? value : null;
    return AppDropdown<int?>(
      value: selected,
      label: label ?? s.workLocationLabel,
      onChanged: onChanged,
      items: [
        if (allowNone) DropdownMenuItem<int?>(value: null, child: Text(s.workLocationNone)),
        for (final l in locations)
          DropdownMenuItem<int?>(
            value: l.id,
            child: Row(children: [
              Icon(Icons.circle, size: 10, color: workLocationColor(l.color)),
              const SizedBox(width: 8),
              Expanded(child: Text(l.label, overflow: TextOverflow.ellipsis)),
            ]),
          ),
      ],
    );
  }
}
