import 'package:flutter/material.dart';
import 'package:flutter_map/flutter_map.dart';
import 'package:latlong2/latlong.dart';
import 'package:bosskin/l10n/app_localizations.dart';

import 'package:bosskin_core/core/map/app_tile_layer.dart';
import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/maps_link_utils.dart';
import 'package:url_launcher/url_launcher.dart';

/// Chip nhỏ "📍 Check-in" / "📍 Check-out" ở lịch sử chấm công: bấm mở hộp bản đồ nhỏ đúng điểm chấm.
class AttendanceLocationChip extends StatelessWidget {
  final String label;
  final double latitude;
  final double longitude;
  final Color color;

  const AttendanceLocationChip({
    super.key,
    required this.label,
    required this.latitude,
    required this.longitude,
    this.color = AppTheme.primary,
  });

  @override
  Widget build(BuildContext context) => MouseRegion(
        cursor: SystemMouseCursors.click,
        child: InkWell(
          borderRadius: BorderRadius.circular(10),
          onTap: () => showAttendanceLocation(context, label, latitude, longitude, color),
          child: Padding(
            padding: const EdgeInsets.symmetric(horizontal: 6, vertical: 2),
            child: Row(
              mainAxisSize: MainAxisSize.min,
              children: [
                Icon(Icons.place_outlined, size: 13, color: color),
                const SizedBox(width: 2),
                Text(label, style: TextStyle(fontSize: 11, color: AppTheme.textSecondary)),
              ],
            ),
          ),
        ),
      );
}

Future<void> showAttendanceLocation(
        BuildContext context, String label, double lat, double lng, Color color) =>
    showPunchDetail(context, label: label, lat: lat, lng: lng, color: color);

/// Popup chi tiết một lượt chấm: ghi chú nhân viên nhập (nếu có) + bản đồ nhỏ đúng điểm chấm (nếu có toạ độ)
/// kèm nút mở Google Maps. Dùng ở lịch sử chấm công cá nhân và ô giờ vào / ra của quản lý.
Future<void> showPunchDetail(
  BuildContext context, {
  required String label,
  String? note,
  double? lat,
  double? lng,
  Color color = AppTheme.primary,
  List<(String, String)> lines = const [],
  Future<String> Function()? photo,
}) {
  final s = AppLocalizations.of(context);
  final text = (note ?? '').trim();
  final hasLocation = lat != null && lng != null;
  final point = hasLocation ? LatLng(lat!, lng!) : null;
  return showDialog<void>(
    context: context,
    builder: (ctx) => AlertDialog(
      title: Text(label, style: const TextStyle(fontSize: 16)),
      content: SizedBox(
        width: 320,
        child: SingleChildScrollView(
          child: Column(
            mainAxisSize: MainAxisSize.min,
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              for (final (k, v) in lines)
                Padding(
                  padding: const EdgeInsets.only(bottom: 6),
                  child: Row(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      SizedBox(
                        width: 116,
                        child: Text(k, style: TextStyle(fontSize: 12, color: AppTheme.textSecondary)),
                      ),
                      Expanded(
                        child: Row(children: [
                          Flexible(child: Text(v, style: const TextStyle(fontSize: 13, fontWeight: FontWeight.w500))),
                          // Mũi tên nhỏ ngay cạnh kết quả khuôn mặt: bấm để mở ảnh chụp lúc chấm (V91)
                          if (photo != null && k == s.faceResultLabel) _PunchPhotoButton(urlLoader: photo),
                        ]),
                      ),
                    ],
                  ),
                ),
              if (lines.isNotEmpty && (text.isNotEmpty || hasLocation)) const SizedBox(height: 8),
              if (text.isNotEmpty) ...[
                Row(children: [
                  Icon(Icons.sticky_note_2_outlined, size: 16, color: AppTheme.warning),
                  const SizedBox(width: 6),
                  Text(s.note, style: const TextStyle(fontWeight: FontWeight.w600, fontSize: 13)),
                ]),
                const SizedBox(height: 4),
                SelectableText(text, style: const TextStyle(fontSize: 14)),
                if (hasLocation) const SizedBox(height: 14),
              ],
              if (hasLocation) ...[
                Row(children: [
                  Icon(Icons.place_outlined, size: 16, color: color),
                  const SizedBox(width: 6),
                  Text(s.attendanceLocationTitle,
                      style: const TextStyle(fontWeight: FontWeight.w600, fontSize: 13)),
                ]),
                const SizedBox(height: 8),
                SizedBox(
                  height: 200,
                  child: ClipRRect(
                    borderRadius: BorderRadius.circular(8),
                    child: FlutterMap(
                      options: MapOptions(initialCenter: point!, initialZoom: 17),
                      children: [
                        appTileLayer(),
                        appMapAttribution(),
                        MarkerLayer(markers: [
                          Marker(
                            point: point,
                            width: 36,
                            height: 36,
                            child: Icon(Icons.location_on, color: color, size: 36),
                          ),
                        ]),
                      ],
                    ),
                  ),
                ),
                const SizedBox(height: 8),
                Row(
                  children: [
                    Expanded(
                      child: Text('${lat!.toStringAsFixed(5)}, ${lng!.toStringAsFixed(5)}',
                          style: TextStyle(fontSize: 12, color: AppTheme.textSecondary)),
                    ),
                    Tooltip(
                      message: s.openInGoogleMaps,
                      child: MouseRegion(
                        cursor: SystemMouseCursors.click,
                        child: InkWell(
                          borderRadius: BorderRadius.circular(12),
                          onTap: () => openGoogleMaps(latitude: lat, longitude: lng),
                          child: Padding(
                            padding: const EdgeInsets.all(4),
                            child: Icon(Icons.open_in_new, size: 18, color: AppTheme.primary),
                          ),
                        ),
                      ),
                    ),
                  ],
                ),
              ],
            ],
          ),
        ),
      ),
      actions: [TextButton(onPressed: () => Navigator.pop(ctx), child: Text(s.close))],
    ),
  );
}

/// Nút mũi tên nhỏ cạnh kết quả khuôn mặt trong popup chi tiết (V91): bấm mới xin đường dẫn ký rồi mở ảnh ở thẻ mới của trình duyệt.
class _PunchPhotoButton extends StatefulWidget {
  final Future<String> Function() urlLoader;
  const _PunchPhotoButton({required this.urlLoader});

  @override
  State<_PunchPhotoButton> createState() => _PunchPhotoButtonState();
}

class _PunchPhotoButtonState extends State<_PunchPhotoButton> {
  bool _busy = false;

  Future<void> _open() async {
    final s = AppLocalizations.of(context);
    final messenger = ScaffoldMessenger.of(context);
    setState(() => _busy = true);
    try {
      final url = await widget.urlLoader();
      await launchUrl(Uri.parse(url), mode: LaunchMode.externalApplication);
    } catch (_) {
      messenger.showSnackBar(SnackBar(content: Text(s.punchPhotoError), backgroundColor: AppTheme.error));
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    return Tooltip(
      message: s.punchPhotoView,
      child: MouseRegion(
        cursor: SystemMouseCursors.click,
        child: InkWell(
          borderRadius: BorderRadius.circular(12),
          onTap: _busy ? null : _open,
          child: Padding(
            padding: const EdgeInsets.all(4),
            child: _busy
                ? const SizedBox(width: 14, height: 14, child: CircularProgressIndicator(strokeWidth: 2))
                : const Icon(Icons.open_in_new, size: 15, color: AppTheme.primary),
          ),
        ),
      ),
    );
  }
}
