import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

import 'package:bosskin_core/core/config/server_config.dart';
import 'package:bosskin_core/l10n/app_localizations.dart';

/// Địa chỉ nhận dữ liệu của máy loại chung (V60), kèm mã bí mật: chỉ hiện đúng một lần (khi tạo máy / tạo lại mã).
class TimeclockTokenDialog extends StatelessWidget {
  final String token;
  const TimeclockTokenDialog({required this.token, super.key});

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final url = '${ServerConfig.baseUrl}/public/timeclock/push/$token';
    return Dialog(
      shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(16)),
      child: ConstrainedBox(
        constraints: const BoxConstraints(maxWidth: 480),
        child: Padding(
          padding: const EdgeInsets.all(24),
          child: Column(mainAxisSize: MainAxisSize.min, crossAxisAlignment: CrossAxisAlignment.start, children: [
            Text(s.timeclockTokenTitle, style: const TextStyle(fontSize: 16, fontWeight: FontWeight.w700)),
            const SizedBox(height: 16),
            Container(
              width: double.infinity,
              padding: const EdgeInsets.all(12),
              decoration: BoxDecoration(border: Border.all(color: Theme.of(context).dividerColor), borderRadius: BorderRadius.circular(8)),
              child: SelectableText(url, style: const TextStyle(fontSize: 13, fontFamily: 'monospace')),
            ),
            const SizedBox(height: 16),
            Row(mainAxisAlignment: MainAxisAlignment.end, children: [
              TextButton(onPressed: () => Navigator.pop(context), child: Text(s.close)),
              const SizedBox(width: 8),
              FilledButton.icon(
                onPressed: () async {
                  await Clipboard.setData(ClipboardData(text: url));
                  if (context.mounted) {
                    ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(s.timeclockCopied)));
                  }
                },
                icon: const Icon(Icons.copy, size: 16),
                label: Text(s.timeclockCopy),
              ),
            ]),
          ]),
        ),
      ),
    );
  }
}
