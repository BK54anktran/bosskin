import 'package:flutter/material.dart';
import 'package:bosskin/l10n/app_localizations.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import '../../data/repositories/attendance_repository.dart';

/// Ô nhập danh sách IP mạng được phép (mỗi dòng một mục) + nút thêm IP của máy đang dùng.
class AllowedIpsField extends StatelessWidget {
  final TextEditingController controller;
  /// Hiện nút thêm IP của máy đang dùng (chỉ hợp lý ở cài đặt công ty / phòng ban).
  final bool showCurrent;
  const AllowedIpsField({super.key, required this.controller, this.showCurrent = true});

  Future<void> _addCurrent(BuildContext context) async {
    try {
      final ip = await AttendanceRepository().getMyIp();
      if (ip == null || ip.isEmpty) return;
      final lines = controller.text
          .split(RegExp(r'[\s,;]+'))
          .where((e) => e.isNotEmpty)
          .toList();
      if (!lines.contains(ip)) lines.add(ip);
      controller.text = lines.join('\n');
    } catch (e) {
      if (context.mounted) {
        ScaffoldMessenger.of(context)
            .showSnackBar(SnackBar(content: Text(serverMsg(e))));
      }
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context)!;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        TextFormField(
          controller: controller,
          minLines: 2,
          maxLines: 5,
          decoration: InputDecoration(labelText: s.allowedIpsLabel),
        ),
        if (showCurrent)
        Align(
          alignment: Alignment.centerLeft,
          child: TextButton.icon(
            onPressed: () => _addCurrent(context),
            icon: const Icon(Icons.my_location, size: 18),
            label: Text(s.ipAddCurrent),
          ),
        ),
      ],
    );
  }
}
