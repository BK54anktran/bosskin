import 'package:flutter/material.dart';

import 'package:bosskin_core/core/utils/maps_link_utils.dart';
import 'package:bosskin_core/l10n/app_localizations.dart';

/// Bọc [child] thành vùng bấm được → mở Google Maps tại toạ độ (hoặc tìm theo địa chỉ khi chưa có toạ độ).
/// Không có toạ độ lẫn địa chỉ thì trả nguyên [child], không bấm được.
class OpenMapsLink extends StatelessWidget {
  final double? latitude;
  final double? longitude;
  final String? address;
  final Widget child;

  /// Chú thích khi rê chuột / giữ; mặc định "Mở Google Maps".
  final String? tooltip;

  const OpenMapsLink({
    super.key,
    this.latitude,
    this.longitude,
    this.address,
    required this.child,
    this.tooltip,
  });

  bool get _hasTarget =>
      (latitude != null && longitude != null) || (address ?? '').trim().isNotEmpty;

  @override
  Widget build(BuildContext context) {
    if (!_hasTarget) return child;
    final s = AppLocalizations.of(context);
    return Tooltip(
      message: tooltip ?? s.openInGoogleMaps,
      child: MouseRegion(
        cursor: SystemMouseCursors.click,
        child: InkWell(
          borderRadius: BorderRadius.circular(6),
          onTap: () async {
            final messenger = ScaffoldMessenger.of(context);
            final ok = await openGoogleMaps(latitude: latitude, longitude: longitude, address: address);
            if (!ok) messenger.showSnackBar(SnackBar(content: Text(s.openGoogleMapsFailed)));
          },
          child: child,
        ),
      ),
    );
  }
}
