import 'package:flutter/material.dart';

/// Thẻ gập: bấm tiêu đề mới mở nội dung; các thẻ độc lập nhau (mở nhiều thẻ cùng lúc được).
/// `maintainState` giữ nguyên nội dung (ô nhập, công tắc) khi thẻ đang đóng.
class CollapsibleCard extends StatelessWidget {
  final String title;
  final List<Widget> children;
  final bool initiallyExpanded;
  final String? subtitle;

  const CollapsibleCard({super.key, required this.title, required this.children, this.initiallyExpanded = false, this.subtitle});

  @override
  Widget build(BuildContext context) {
    return Card(
      clipBehavior: Clip.antiAlias,
      child: Theme(
        data: Theme.of(context).copyWith(dividerColor: Colors.transparent),
        child: ExpansionTile(
          initiallyExpanded: initiallyExpanded,
          maintainState: true,
          tilePadding: const EdgeInsets.symmetric(horizontal: 16),
          childrenPadding: const EdgeInsets.fromLTRB(16, 0, 16, 16),
          expandedAlignment: Alignment.centerLeft,
          expandedCrossAxisAlignment: CrossAxisAlignment.start,
          title: Text(title, style: const TextStyle(fontWeight: FontWeight.w700)),
          subtitle: subtitle == null ? null : Text(subtitle!, style: const TextStyle(fontSize: 12)),
          children: children,
        ),
      ),
    );
  }
}
