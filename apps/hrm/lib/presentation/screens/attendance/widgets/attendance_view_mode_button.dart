import 'package:flutter/material.dart';
import 'package:bosskin_core/l10n/app_localizations.dart';

import '../../../widgets/view_range_dropdown.dart';

/// Cách xem ở màn Chấm công: một ô xổ xuống thay cho bốn tab (cùng một chức năng, chỉ khác khoảng thời gian).
enum AttView { day, week, month, custom }

String attViewLabel(AppLocalizations s, AttView v) => switch (v) {
      AttView.day => s.byDay,
      AttView.week => s.viewRangeWeek,
      AttView.month => s.byMonth,
      AttView.custom => s.viewRangeCustom,
    };

class AttendanceViewModeButton extends StatelessWidget {
  final AttView value;
  final ValueChanged<AttView> onChanged;

  const AttendanceViewModeButton({super.key, required this.value, required this.onChanged});

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    return ViewRangeDropdown<AttView>(
      value: value,
      minWidth: 120,
      options: [for (final v in AttView.values) (v, attViewLabel(s, v))],
      onChanged: onChanged,
    );
  }
}
