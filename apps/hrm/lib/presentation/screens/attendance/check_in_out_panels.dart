part of 'check_in_out_screen.dart';

/// Ngày + đồng hồ giờ hiện tại theo múi giờ công ty (cập nhật mỗi giây, không theo giờ máy).
class _TodayCard extends StatefulWidget {
  final String locationNote;
  final bool located;
  const _TodayCard({required this.locationNote, required this.located});

  @override
  State<_TodayCard> createState() => _TodayCardState();
}

class _TodayCardState extends State<_TodayCard> {
  Timer? _ticker;

  @override
  void initState() {
    super.initState();
    _ticker = Timer.periodic(const Duration(seconds: 1), (_) {
      if (mounted) setState(() {});
    });
  }

  @override
  void dispose() {
    _ticker?.cancel();
    super.dispose();
  }

  String _zoneLabel() {
    final user = AuthService.instance.currentUser;
    final off = user?.companyUtcOffsetMinutes ?? DateTime.now().timeZoneOffset.inMinutes;
    final sign = off < 0 ? '-' : '+';
    final a = off.abs();
    final utc = 'UTC$sign${(a ~/ 60).toString().padLeft(2, '0')}:${(a % 60).toString().padLeft(2, '0')}';
    final id = user?.companyTimezone;
    return id == null || id.isEmpty ? utc : '$utc · $id';
  }

  @override
  Widget build(BuildContext context) {
    final localeTag = Localizations.localeOf(context).toLanguageTag();
    final now = companyNow();
    return Container(
      padding: const EdgeInsets.all(16),
      decoration: BoxDecoration(
        color: AppTheme.primary.withValues(alpha: 0.06),
        borderRadius: BorderRadius.circular(8),
        border: Border.all(color: AppTheme.primary.withValues(alpha: 0.15)),
      ),
      child: Row(
        children: [
          const Icon(Icons.calendar_today_outlined,
              color: AppTheme.primary, size: 18),
          const SizedBox(width: 10),
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(
                  DateFormat('EEEE, dd/MM/yyyy', localeTag).format(now),
                  style: const TextStyle(
                    fontWeight: FontWeight.w600,
                    color: AppTheme.primary,
                  ),
                ),
                const SizedBox(height: 2),
                Row(
                  children: [
                    Icon(Icons.my_location, size: 12, color: widget.located ? AppTheme.primary : AppTheme.textSecondary),
                    const SizedBox(width: 4),
                    Expanded(
                      child: Text(
                        widget.locationNote,
                        maxLines: 1,
                        overflow: TextOverflow.ellipsis,
                        style: TextStyle(fontSize: 11, color: AppTheme.textSecondary),
                      ),
                    ),
                  ],
                ),
              ],
            ),
          ),
          const SizedBox(width: 10),
          Column(
            crossAxisAlignment: CrossAxisAlignment.end,
            children: [
              Text(
                DateFormat('HH:mm:ss').format(now),
                style: const TextStyle(
                  fontWeight: FontWeight.w700,
                  fontSize: 18,
                  color: AppTheme.primary,
                  fontFeatures: [FontFeature.tabularFigures()],
                ),
              ),
              Text(
                _zoneLabel(),
                style: TextStyle(fontSize: 11, color: AppTheme.textSecondary),
              ),
            ],
          ),
        ],
      ),
    );
  }
}

class _InfoPanel extends StatelessWidget {
  final String title;
  final String subtitle;
  final IconData icon;
  const _InfoPanel({
    required this.title,
    required this.subtitle,
    required this.icon,
  });

  @override
  Widget build(BuildContext context) => Container(
        padding: const EdgeInsets.all(14),
        decoration: BoxDecoration(
          color: AppTheme.background,
          borderRadius: BorderRadius.circular(8),
          border: Border.all(color: AppTheme.border),
        ),
        child: Row(
          children: [
            Icon(icon, size: 20, color: AppTheme.primary),
            const SizedBox(width: 10),
            Expanded(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(title,
                      style: const TextStyle(fontWeight: FontWeight.w700)),
                  Text(
                    subtitle,
                    style: TextStyle(
                      fontSize: 12,
                      color: AppTheme.textSecondary,
                    ),
                  ),
                ],
              ),
            ),
          ],
        ),
      );
}

class _ShiftPanel extends StatelessWidget {
  final SelfShiftInfo shift;
  final DateTime? date;
  const _ShiftPanel({required this.shift, this.date});

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final today = companyNow();
    final isYesterday = date != null &&
        date!.year == today.subtract(const Duration(days: 1)).year &&
        date!.month == today.subtract(const Duration(days: 1)).month &&
        date!.day == today.subtract(const Duration(days: 1)).day;
    final dateLabel = isYesterday
        ? '${s.todayShift} (${date!.day}/${date!.month})'
        : s.todayShift;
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
          Text(dateLabel,
              style: const TextStyle(fontWeight: FontWeight.w700)),
          const SizedBox(height: 10),
          Text(
            shift.name,
            style: const TextStyle(fontSize: 16, fontWeight: FontWeight.w700),
          ),
          const SizedBox(height: 6),
          Text('${shift.startTime} - ${shift.endTime}'),
          if (shift.workLocationName != null) ...[
            const SizedBox(height: 8),
            OpenMapsLink(
              latitude: shift.workLocationLatitude,
              longitude: shift.workLocationLongitude,
              address: shift.workLocationAddress,
              child: Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
              const Icon(Icons.place_outlined, size: 16, color: AppTheme.primary),
              const SizedBox(width: 6),
              Expanded(
                child: Text.rich(TextSpan(children: [
                  TextSpan(
                      text: '${s.workLocationLabel}: ',
                      style: TextStyle(color: AppTheme.textSecondary, fontSize: 13)),
                  TextSpan(
                      text: shift.workLocationName!,
                      style: const TextStyle(fontWeight: FontWeight.w600, fontSize: 13)),
                  if ((shift.workLocationAddress ?? '').isNotEmpty)
                    TextSpan(
                        text: ' · ${shift.workLocationAddress}',
                        style: TextStyle(color: AppTheme.textSecondary, fontSize: 12)),
                ])),
              ),
              if (shift.workLocationLatitude != null || (shift.workLocationAddress ?? '').isNotEmpty)
                const Padding(
                  padding: EdgeInsets.only(left: 4),
                  child: Icon(Icons.open_in_new, size: 14, color: AppTheme.primary),
                ),
            ]),
            ),
          ],
          const SizedBox(height: 8),
          Text(
            '${s.checkInTime}: ${shift.checkInFrom} - ${shift.checkInTo} | ${s.checkOutTime}: ${shift.checkOutFrom} - ${shift.checkOutTo}',
            style: TextStyle(fontSize: 12, color: AppTheme.textSecondary),
          ),
        ],
      ),
    );
  }
}

class _MessagePanel extends StatelessWidget {
  final String message;
  const _MessagePanel({required this.message});

  @override
  Widget build(BuildContext context) => Container(
        padding: const EdgeInsets.all(12),
        decoration: BoxDecoration(
          color: AppTheme.warning.withValues(alpha: 0.08),
          borderRadius: BorderRadius.circular(8),
          border: Border.all(color: AppTheme.warning.withValues(alpha: 0.25)),
        ),
        child:
            Text(message, style: TextStyle(color: AppTheme.textPrimary)),
      );
}

class _StatusPanel extends StatelessWidget {
  final String checkIn;
  final String checkOut;
  final String hours;
  const _StatusPanel({
    required this.checkIn,
    required this.checkOut,
    required this.hours,
  });

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    return Row(
      children: [
        _InfoTile(
          label: s.checkInTime,
          value: checkIn,
          icon: Icons.login,
          color: Colors.green,
        ),
        const SizedBox(width: 12),
        _InfoTile(
          label: s.checkOutTime,
          value: checkOut,
          icon: Icons.logout,
          color: Colors.orange,
        ),
        if (hours.isNotEmpty) ...[
          const SizedBox(width: 12),
          _InfoTile(
            label: s.workedHours,
            value: hours,
            icon: Icons.timer_outlined,
            color: AppTheme.primary,
          ),
        ],
      ],
    );
  }
}

class _InfoTile extends StatelessWidget {
  final String label;
  final String value;
  final IconData icon;
  final Color color;
  const _InfoTile({
    required this.label,
    required this.value,
    required this.icon,
    required this.color,
  });

  @override
  Widget build(BuildContext context) => Expanded(
        child: Container(
          padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 8),
          decoration: BoxDecoration(
            color: color.withValues(alpha: 0.06),
            borderRadius: BorderRadius.circular(8),
            border: Border.all(color: color.withValues(alpha: 0.2)),
          ),
          child: Column(
            children: [
              Icon(icon, size: 16, color: color),
              const SizedBox(height: 4),
              Text(
                value,
                style: TextStyle(
                  fontWeight: FontWeight.w700,
                  fontSize: 14,
                  color: color,
                ),
              ),
              Text(
                label,
                style: TextStyle(
                    fontSize: 11, color: AppTheme.textSecondary),
              ),
            ],
          ),
        ),
      );
}

class _ButtonSpinner extends StatelessWidget {
  const _ButtonSpinner();

  @override
  Widget build(BuildContext context) => const SizedBox(
        width: 16,
        height: 16,
        child: CircularProgressIndicator(strokeWidth: 2, color: Colors.white),
      );
}
