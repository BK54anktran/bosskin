import 'package:flutter/material.dart';

import 'package:bosskin_core/core/theme/app_theme.dart';

/// Vòng tròn tiến độ kèm số % ở giữa; vòng đầy khi ≥ 100%, màu theo [color].
class PercentRing extends StatelessWidget {
  final num percent;
  final Color color;
  final double size;
  final String? text;

  const PercentRing({super.key, required this.percent, required this.color, this.size = 46, this.text});

  @override
  Widget build(BuildContext context) {
    return SizedBox(
      width: size,
      height: size,
      child: Stack(alignment: Alignment.center, children: [
        SizedBox.expand(
          child: CircularProgressIndicator(
            value: (percent / 100).clamp(0, 1).toDouble(),
            strokeWidth: 5,
            color: color,
            backgroundColor: AppTheme.border,
          ),
        ),
        Padding(
          padding: const EdgeInsets.all(6),
          child: FittedBox(child: Text(text ?? '${percent.round()}%', style: TextStyle(fontSize: 12, fontWeight: FontWeight.w700, color: AppTheme.textPrimary))),
        ),
      ]),
    );
  }
}
