part of 'check_in_out_screen.dart';

class _HistorySection extends StatelessWidget {
  final bool loading;
  final List<Attendance> records;

  const _HistorySection({
    required this.loading,
    required this.records,
  });

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final localeTag = Localizations.localeOf(context).toLanguageTag();
    final timeFmt = DateFormat('HH:mm');
    final dateFmt = DateFormat('EEE, dd/MM', localeTag);

    return Container(
      padding: const EdgeInsets.all(16),
      decoration: BoxDecoration(
        color: AppTheme.background,
        borderRadius: BorderRadius.circular(8),
        border: Border.all(color: AppTheme.border),
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(
            s.historyTitle,
            style: const TextStyle(fontWeight: FontWeight.w700, fontSize: 15),
          ),
          const SizedBox(height: 12),
          if (loading)
            const Center(
              child: Padding(
                padding: EdgeInsets.symmetric(vertical: 12),
                child: CircularProgressIndicator(),
              ),
            )
          else if (records.isEmpty)
            Padding(
              padding: const EdgeInsets.symmetric(vertical: 8),
              child: Text(
                s.noHistoryThisMonth,
                style: TextStyle(color: AppTheme.textSecondary),
              ),
            )
          else
            ListView.separated(
              shrinkWrap: true,
              physics: const NeverScrollableScrollPhysics(),
              itemCount: records.length,
              separatorBuilder: (_, __) => const Divider(height: 16),
              itemBuilder: (_, i) {
                final a = records[i];
                return Row(
                  children: [
                    Container(
                      width: 44,
                      height: 44,
                      decoration: BoxDecoration(
                        color: AppTheme.primary.withValues(alpha: 0.08),
                        borderRadius: BorderRadius.circular(8),
                      ),
                      child: const Icon(
                        Icons.event_note_outlined,
                        color: AppTheme.primary,
                        size: 20,
                      ),
                    ),
                    const SizedBox(width: 12),
                    Expanded(
                      child: Column(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        children: [
                          Text(
                            dateFmt.format(a.date),
                            style: const TextStyle(fontWeight: FontWeight.w600),
                          ),
                          const SizedBox(height: 4),
                          Text(
                            '${s.checkIn}: ${a.checkIn != null ? timeFmt.format(a.checkIn!) : ''}  |  ${s.checkOut}: ${a.checkOut != null ? timeFmt.format(a.checkOut!) : ''}',
                            style: TextStyle(
                              fontSize: 12,
                              color: AppTheme.textSecondary,
                            ),
                          ),
                          if (a.hasLocation)
                            Wrap(
                              children: [
                                if (a.checkInLatitude != null && a.checkInLongitude != null)
                                  AttendanceLocationChip(
                                    label: (a.checkInSavedLocation ?? '').isEmpty ? s.checkIn : '${s.checkIn} · ${a.checkInSavedLocation}',
                                    latitude: a.checkInLatitude!,
                                    longitude: a.checkInLongitude!,
                                  ),
                                if (a.checkOutLatitude != null && a.checkOutLongitude != null)
                                  AttendanceLocationChip(
                                    label: (a.checkOutSavedLocation ?? '').isEmpty ? s.checkOut : '${s.checkOut} · ${a.checkOutSavedLocation}',
                                    latitude: a.checkOutLatitude!,
                                    longitude: a.checkOutLongitude!,
                                    color: AppTheme.warning,
                                  ),
                              ],
                            ),
                          if ((a.checkInNote ?? '').isNotEmpty)
                            _PunchNoteLine(label: s.checkIn, note: a.checkInNote!),
                          if ((a.checkOutNote ?? '').isNotEmpty)
                            _PunchNoteLine(label: s.checkOut, note: a.checkOutNote!),
                        ],
                      ),
                    ),
                    const SizedBox(width: 8),
                    Text(
                      a.approved ? attendanceStatusLabel(s, a.status) : s.pending,
                      style: TextStyle(
                          fontSize: 11,
                          color: a.approved ? AppTheme.primary : AppTheme.warning),
                    ),
                  ],
                );
              },
            ),
        ],
      ),
    );
  }
}

class _PunchNoteLine extends StatelessWidget {
  final String label;
  final String note;
  const _PunchNoteLine({required this.label, required this.note});

  @override
  Widget build(BuildContext context) => Padding(
        padding: const EdgeInsets.only(top: 2),
        child: Text('$label: $note',
            style: TextStyle(fontSize: 12, fontStyle: FontStyle.italic, color: AppTheme.textSecondary)),
      );
}

double _haversineMeters(double lat1, double lon1, double lat2, double lon2) {
  const r = 6371000.0;
  final dLat = (lat2 - lat1) * math.pi / 180;
  final dLon = (lon2 - lon1) * math.pi / 180;
  final a = math.pow(math.sin(dLat / 2), 2) +
      math.cos(lat1 * math.pi / 180) *
          math.cos(lat2 * math.pi / 180) *
          math.pow(math.sin(dLon / 2), 2);
  return r * 2 * math.atan2(math.sqrt(a), math.sqrt(1 - a));
}

class _LocationMapPanel extends StatefulWidget {
  final Position? position;
  final bool locating;
  final List<AllowedLocation>? allowedLocations;
  final SelfWorkLocation? workLocation;

  const _LocationMapPanel({
    required this.position,
    required this.locating,
    this.allowedLocations,
    this.workLocation,
  });

  @override
  State<_LocationMapPanel> createState() => _LocationMapPanelState();
}

class _LocationMapPanelState extends State<_LocationMapPanel> {
  final _mapCtrl = MapController();

  bool get _isFree => widget.allowedLocations == null;

  bool get _isInside {
    if (_isFree || widget.position == null) return true;
    return widget.allowedLocations!.any((loc) =>
        _haversineMeters(widget.position!.latitude, widget.position!.longitude,
            loc.latitude, loc.longitude) <=
        loc.radiusMeters);
  }

  @override
  void didUpdateWidget(_LocationMapPanel old) {
    super.didUpdateWidget(old);
    // Khi có vị trí + circles, tự fit để thấy tất cả
    if (widget.position != null && !_isFree) {
      WidgetsBinding.instance.addPostFrameCallback((_) => _fitBounds());
    }
  }

  void _fitBounds() {
    if (widget.position == null || _isFree) return;
    final pts = <LatLng>[
      LatLng(widget.position!.latitude, widget.position!.longitude),
      ...widget.allowedLocations!.map((l) => LatLng(l.latitude, l.longitude)),
    ];
    double minLat = pts.map((p) => p.latitude).reduce(math.min);
    double maxLat = pts.map((p) => p.latitude).reduce(math.max);
    double minLng = pts.map((p) => p.longitude).reduce(math.min);
    double maxLng = pts.map((p) => p.longitude).reduce(math.max);
    // thêm padding dựa trên radius lớn nhất
    final maxRadius = widget.allowedLocations!
        .map((l) => l.radiusMeters)
        .reduce(math.max);
    final pad = maxRadius / 111320.0 * 1.5; // ~1.5x radius thành độ
    _mapCtrl.fitCamera(
      CameraFit.bounds(
        bounds: LatLngBounds(
          LatLng(minLat - pad, minLng - pad),
          LatLng(maxLat + pad, maxLng + pad),
        ),
        padding: const EdgeInsets.all(20),
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final inside = _isInside;

    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        // V35: ca gắn địa điểm có toạ độ → nói rõ vòng tròn là vùng chấm công của địa điểm đó
        if (widget.workLocation?.geofenced == true)
          Container(
            margin: const EdgeInsets.only(bottom: 8),
            padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 8),
            decoration: BoxDecoration(
              color: Colors.green.withValues(alpha: 0.1),
              borderRadius: BorderRadius.circular(8),
              border: Border.all(color: Colors.green.withValues(alpha: 0.3)),
            ),
            child: Row(children: [
              const Icon(Icons.place_outlined, size: 16, color: Colors.green),
              const SizedBox(width: 8),
              Expanded(
                child: Text(
                  s.workLocationCheckInZone(widget.workLocation!.name, widget.workLocation!.radiusMeters),
                  style: const TextStyle(fontSize: 12, color: Colors.green),
                ),
              ),
            ]),
          ),
        ClipRRect(
          borderRadius: BorderRadius.circular(12),
          child: SizedBox(
            height: 200,
            child: widget.locating
                ? Container(
                    color: AppTheme.surface,
                    child: const Center(child: CircularProgressIndicator()),
                  )
                : widget.position == null
                    ? Container(
                        color: AppTheme.surface,
                        child: Center(
                          child: Column(
                            mainAxisSize: MainAxisSize.min,
                            children: [
                              Icon(Icons.location_off_outlined,
                                  size: 32, color: AppTheme.textSecondary),
                              const SizedBox(height: 8),
                              Text(s.locationUnavailable,
                                  style: TextStyle(
                                      color: AppTheme.textSecondary, fontSize: 13)),
                            ],
                          ),
                        ),
                      )
                    : FlutterMap(
                        mapController: _mapCtrl,
                        options: MapOptions(
                          initialCenter: LatLng(widget.position!.latitude, widget.position!.longitude),
                          initialZoom: 16,
                        ),
                        children: [
                          appTileLayer(),
                          appMapAttribution(alignment: Alignment.bottomLeft),
                          if (!_isFree)
                            CircleLayer(
                              circles: widget.allowedLocations!.map((loc) {
                                final dist = _haversineMeters(
                                    widget.position!.latitude, widget.position!.longitude,
                                    loc.latitude, loc.longitude);
                                final inThis = dist <= loc.radiusMeters;
                                return CircleMarker(
                                  point: LatLng(loc.latitude, loc.longitude),
                                  radius: loc.radiusMeters.toDouble(),
                                  useRadiusInMeter: true,
                                  color: inThis
                                      ? Colors.green.withValues(alpha: 0.15)
                                      : Colors.red.withValues(alpha: 0.15),
                                  borderColor: inThis ? Colors.green : Colors.red,
                                  borderStrokeWidth: 2,
                                );
                              }).toList(),
                            ),
                          MarkerLayer(
                            markers: [
                              Marker(
                                point: LatLng(widget.position!.latitude, widget.position!.longitude),
                                width: 40,
                                height: 40,
                                child: const Icon(Icons.location_pin,
                                    color: AppTheme.error, size: 40),
                              ),
                            ],
                          ),
                          // Nút fit bounds
                          if (!_isFree)
                            Align(
                              alignment: Alignment.bottomRight,
                              child: Padding(
                                padding: const EdgeInsets.all(8),
                                child: FloatingActionButton.small(
                                  heroTag: 'fitBounds',
                                  onPressed: _fitBounds,
                                  backgroundColor: AppTheme.background,
                                  foregroundColor: AppTheme.primary,
                                  child: const Icon(Icons.fit_screen, size: 18),
                                ),
                              ),
                            ),
                        ],
                      ),
          ),
        ),
        // Banner thông báo ngoài phạm vi
        if (!_isFree && widget.position != null && !inside)
          Container(
            margin: const EdgeInsets.only(top: 8),
            padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 8),
            decoration: BoxDecoration(
              color: AppTheme.error.withValues(alpha: 0.1),
              borderRadius: BorderRadius.circular(8),
              border: Border.all(color: AppTheme.error.withValues(alpha: 0.3)),
            ),
            child: Row(
              children: [
                const Icon(Icons.warning_amber_rounded,
                    size: 16, color: AppTheme.error),
                const SizedBox(width: 8),
                Expanded(
                  child: Text(
                      widget.workLocation?.geofenced == true
                          ? s.outsideWorkLocationZone(widget.workLocation!.name)
                          : s.outsideAllowedZone,
                      style: const TextStyle(
                          fontSize: 12, color: AppTheme.error)),
                ),
              ],
            ),
          ),
      ],
    );
  }
}
