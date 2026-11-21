import 'package:bosskin/data/services/shift_notification_service.dart';
import 'package:bosskin/data/services/company_feature_service.dart';
import 'dart:async';
import 'dart:math' as math;

import 'package:flutter/material.dart';
import 'package:flutter_map/flutter_map.dart';
import 'package:geolocator/geolocator.dart';
import 'package:intl/intl.dart';
import 'package:latlong2/latlong.dart';

import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/map/app_tile_layer.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import '../../../core/utils/attendance_message_utils.dart';
import '../../../data/models/attendance.dart';
import '../../../data/repositories/attendance_repository.dart';
import '../../../data/repositories/face_repository.dart';
import '../../../core/utils/face_camera_utils.dart';
import '../../widgets/face_capture_dialog.dart';
import 'package:bosskin_core/data/services/auth_service.dart';
import '../../../core/utils/status_label_utils.dart';
import 'package:bosskin/l10n/app_localizations.dart';
import 'package:bosskin_core/core/utils/company_currency_utils.dart';
import '../../widgets/attendance_location_chip.dart';
import '../../widgets/open_maps_link.dart';
import 'package:bosskin_core/presentation/widgets/resizable_text_field.dart';

part 'check_in_out_panels.dart';
part 'check_in_out_history_map.dart';

class CheckInOutScreen extends StatefulWidget {
  const CheckInOutScreen({super.key});

  @override
  State<CheckInOutScreen> createState() => _CheckInOutScreenState();
}

class _CheckInOutScreenState extends State<CheckInOutScreen> {
  final _repo = AttendanceRepository();
  final _faceRepo = FaceRepository();

  SelfTodayAttendance? _data;
  List<Attendance> _history = [];
  bool _loading = true;
  bool _loadingHistory = false;
  bool _acting = false;
  String? _error;
  final _noteCtrl = TextEditingController();

  Position? _position;
  String? _placeName; // địa điểm đã lưu mà vị trí hiện tại nằm trong bán kính
  bool _locating = false;
  String? _autoAction; // set khi mở từ notification → tự submit sau khi GPS load

  @override
  void dispose() {
    _noteCtrl.dispose();
    super.dispose();
  }

  @override
  void initState() {
    super.initState();
    _autoAction = consumePendingShiftAutoAction();
    _load();
    _loadLocation();
  }

  /// Đọc vị trí mới (có xin quyền). Trả null nếu tắt định vị / bị từ chối / quá thời gian.
  Future<Position?> _readPosition() async {
    try {
      if (!await Geolocator.isLocationServiceEnabled()) return null;
      LocationPermission perm = await Geolocator.checkPermission();
      if (perm == LocationPermission.denied) {
        perm = await Geolocator.requestPermission();
      }
      if (perm == LocationPermission.denied || perm == LocationPermission.deniedForever) {
        return null;
      }
      return await Geolocator.getCurrentPosition(
        locationSettings: const LocationSettings(
          accuracy: LocationAccuracy.high,
          timeLimit: Duration(seconds: 30),
        ),
      );
    } catch (_) {
      return null;
    }
  }

  /// Vị trí dùng khi bấm check-in/out: luôn đọc lại ngay lúc bấm (vị trí lúc mở màn hình
  /// có thể đã cũ). Không đọc được thì chỉ dùng lại vị trí cũ nếu chưa quá 1 phút.
  Future<Position?> _positionAtTap() async {
    setState(() => _locating = true);
    final fresh = await _readPosition();
    if (!mounted) return fresh;
    setState(() {
      if (fresh != null) _position = fresh;
      _locating = false;
    });
    if (fresh != null) _resolvePlace();
    if (fresh != null) return fresh;
    final cached = _position;
    if (cached != null && DateTime.now().difference(cached.timestamp).inSeconds <= 60) return cached;
    return null;
  }

  /// Ghi chú vị trí hiện tại dưới ngày: tên địa điểm đã lưu nếu đang đứng trong bán kính, không thì toạ độ.
  String _locationNote(AppLocalizations s) {
    final pos = _position;
    if (pos == null) return _locating ? s.currentLocationLocating : s.currentLocationUnavailable;
    if ((_placeName ?? '').isNotEmpty) return _placeName!;
    return '${pos.latitude.toStringAsFixed(5)}, ${pos.longitude.toStringAsFixed(5)}';
  }

  /// Hỏi máy chủ vị trí hiện tại đang ở địa điểm đã lưu nào (cùng cách chọn gần nhất với lúc chấm công).
  Future<void> _resolvePlace() async {
    final pos = _position;
    if (pos == null) return;
    try {
      final name = await _repo.getSelfPlaceName(pos.latitude, pos.longitude);
      if (mounted && _position == pos) setState(() => _placeName = name);
    } catch (_) {
      if (mounted) setState(() => _placeName = null);
    }
  }

  Future<void> _loadLocation() async {
    setState(() => _locating = true);
    final pos = await _readPosition();
    if (mounted) setState(() { _position = pos ?? _position; _locating = false; });
    if (pos != null) _resolvePlace();
    // Mở từ notification → tự submit (dù GPS thành công hay thất bại)
    if (mounted && _autoAction != null) {
      final action = _autoAction!;
      _autoAction = null;
      if (action == 'action_check_in') {
        await _doCheckIn();
      } else if (action == 'action_check_out') {
        await _doCheckOut();
      }
    }
  }

  Future<void> _load() async {
    setState(() {
      _loading = true;
      _error = null;
    });
    try {
      final data = await _repo.getSelfToday();
      if (mounted) {
        setState(() {
          _data = data;
          _loading = false;
          _loadingHistory = true;
        });
      }
      unawaited(_loadHistory());
    } catch (e) {
      if (mounted) {
        setState(() {
          _error = serverMsg(e);
          _loading = false;
          _loadingHistory = false;
        });
      }
    }
  }

  Future<void> _loadHistory() async {
    final now = companyNow();
    try {
      final history = (await _repo.getSelfHistory(
        year: now.year,
        month: now.month,
      ))
          .where((a) => a.checkIn != null || a.checkOut != null)
          .toList()
        ..sort((a, b) => b.date.compareTo(a.date));
      if (!mounted) return;
      setState(() {
        _history = history;
        _loadingHistory = false;
      });
    } catch (_) {
      if (!mounted) return;
      setState(() {
        _history = [];
        _loadingHistory = false;
      });
    }
  }

  /// V89: bước nhận diện khuôn mặt trước khi chấm công. `abort` = dừng chấm công (hủy / chưa đủ điều kiện);
  /// `emb` null = không có bước này (công ty không bật, hoặc chưa đăng ký mà không bắt buộc).
  Future<({bool abort, List<double>? emb, String? photo})> _faceStep() async {
    const none = (abort: false, emb: null, photo: null);
    const stop = (abort: true, emb: null, photo: null);
    final u = AuthService.instance.currentUser;
    if (u == null || !u.hasFeature('FACE_PUNCH') || !u.can('FACE_SELF')) return none;
    final s = AppLocalizations.of(context);
    FaceStatus st;
    try {
      st = await _faceRepo.getMine();
    } catch (_) {
      return none; // không lấy được trạng thái: để máy chủ quyết định
    }
    if (!mounted) return stop;
    if (!st.enabled || (!st.enrolled && !st.required)) return none;
    if (!faceCameraSupported()) {
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(content: Text(s.faceNotSupported), backgroundColor: AppTheme.error),
      );
      return stop;
    }
    if (!st.enrolled) {
      final go = await showDialog<bool>(
        context: context,
        builder: (ctx) => AlertDialog(
          title: Text(s.faceRequiredTitle),
          content: Text(s.faceRequiredEnrollFirst),
          actions: [
            TextButton(onPressed: () => Navigator.pop(ctx, false), child: Text(s.cancel)),
            FilledButton(onPressed: () => Navigator.pop(ctx, true), child: Text(s.faceEnrollAction)),
          ],
        ),
      );
      if (go != true || !mounted) return stop;
      final cap = await showFaceCaptureDialog(context, mode: FaceCaptureMode.enroll, wantPhoto: st.photoEnabled);
      if (cap == null || !mounted) return stop;
      try {
        await _faceRepo.enroll(cap.embedding, faceModelVersion);
      } catch (e) {
        if (mounted) {
          ScaffoldMessenger.of(context).showSnackBar(
            SnackBar(content: Text(serverMsg(e)), backgroundColor: AppTheme.error),
          );
        }
        return stop;
      }
      return (abort: false, emb: cap.embedding, photo: cap.photo); // vừa đăng ký xong: dùng luôn khuôn mặt đó cho lượt chấm này
    }
    final cap = await showFaceCaptureDialog(context, mode: FaceCaptureMode.punch, wantPhoto: st.photoEnabled);
    return cap == null ? stop : (abort: false, emb: cap.embedding, photo: cap.photo);
  }

  Future<void> _doCheckIn() async {
    final s = AppLocalizations.of(context);
    final face = await _faceStep();
    if (face.abort || !mounted) return;
    await _runAction(
      () async {
        final pos = await _positionAtTap();
        return _repo.selfCheckIn(
            lat: pos?.latitude, lng: pos?.longitude,
            isMocked: pos?.isMocked, accuracy: pos?.accuracy,
            note: _noteCtrl.text,
            faceEmbedding: face.emb, faceModelVersion: face.emb == null ? null : faceModelVersion, facePhoto: face.photo);
      },
      s.checkInSuccess,
    );
  }

  Future<void> _doCheckOut() async {
    final s = AppLocalizations.of(context);
    final face = await _faceStep();
    if (face.abort || !mounted) return;
    await _runAction(
      () async {
        final pos = await _positionAtTap();
        return _repo.selfCheckOut(
            lat: pos?.latitude, lng: pos?.longitude,
            isMocked: pos?.isMocked, accuracy: pos?.accuracy,
            note: _noteCtrl.text,
            faceEmbedding: face.emb, faceModelVersion: face.emb == null ? null : faceModelVersion, facePhoto: face.photo);
      },
      s.checkOutSuccess,
    );
  }

  Future<void> _runAction(
    Future<SelfTodayAttendance> Function() action,
    String message,
  ) async {
    setState(() => _acting = true);
    try {
      final data = await action();
      if (!mounted) return;
      _noteCtrl.clear();
      setState(() {
        _data = data;
        _acting = false;
      });
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(content: Text(message), backgroundColor: Colors.green),
      );
      // Lịch sử hiện ngay lượt vừa chấm, không phải bấm tải lại
      unawaited(_loadHistory());
    } catch (e) {
      if (!mounted) return;
      setState(() => _acting = false);
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(content: Text(serverMsg(e)), backgroundColor: AppTheme.error),
      );
      _load();
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    if (AuthService.instance.isImpersonating) {
      return Center(
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            const Icon(Icons.admin_panel_settings_outlined, size: 64, color: AppTheme.primary),
            const SizedBox(height: 16),
            Text(s.impersonatingCompanyNotice,
                style: TextStyle(color: AppTheme.textSecondary),
                textAlign: TextAlign.center),
          ],
        ),
      );
    }
    if (_loading) return const Center(child: CircularProgressIndicator());
    if (_error != null) {
      return Center(
        child: Column(mainAxisSize: MainAxisSize.min, children: [
          Text(_error!, style: const TextStyle(color: AppTheme.error)),
          const SizedBox(height: 12),
          OutlinedButton(onPressed: _load, child: Text(s.retry)),
        ]),
      );
    }

    final data = _data;

    // Kiểm tra vị trí có trong phạm vi cho phép không
    final allowedLocs = data?.allowedLocations;
    final isFreeZone = allowedLocs == null;
    final isInsideZone = isFreeZone ||
        _position == null ||
        allowedLocs.any((loc) =>
            _haversineMeters(_position!.latitude, _position!.longitude,
                loc.latitude, loc.longitude) <=
            loc.radiusMeters);

    final att = data?.attendance;
    final timeFmt = DateFormat('HH:mm');
    final hasShifts = data?.shifts.isNotEmpty ?? false;

    return RefreshIndicator(
      onRefresh: _load,
      child: ListView(
        padding: const EdgeInsets.all(20),
        children: [
          Center(
            child: ConstrainedBox(
              constraints: const BoxConstraints(maxWidth: 560),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.stretch,
                children: [
                  _LocationMapPanel(
                    position: _position,
                    locating: _locating,
                    allowedLocations: data?.allowedLocations,
                    workLocation: data?.workLocation,
                  ),
                  const SizedBox(height: 16),
                  _TodayCard(locationNote: _locationNote(s), located: _position != null),
                  const SizedBox(height: 16),
                  if (data?.employeeName != null)
                    _InfoPanel(
                      title: data!.employeeName!,
                      subtitle: s.loggedInEmployee,
                      icon: Icons.person_outline,
                    ),
                  const SizedBox(height: 12),
                  if (hasShifts) ...[
                    for (final shift in data!.shifts) ...[
                      _ShiftPanel(shift: shift, date: data.date),
                      const SizedBox(height: 12),
                    ],
                  ] else if (data?.shift != null)
                    _ShiftPanel(shift: data!.shift!, date: data.date)
                  else
                    _MessagePanel(message: attendanceMessage(s, data?.message)),
                  if (data?.message != null &&
                      ((data?.shift != null) || hasShifts)) ...[
                    const SizedBox(height: 12),
                    _MessagePanel(message: attendanceMessage(s, data!.message)),
                  ],
                  const SizedBox(height: 16),
                  _StatusPanel(
                    checkIn: att?.checkIn != null
                        ? timeFmt.format(att!.checkIn!)
                        : '',
                    checkOut: att?.checkOut != null
                        ? timeFmt.format(att!.checkOut!)
                        : '',
                    hours: att?.workingHours != null
                        ? _formatHours(att!.workingHours!)
                        : '',
                  ),
                  if (CompanyFeatureService.instance.punchNote) ...[
                    const SizedBox(height: 16),
                    ResizableTextField(
                      controller: _noteCtrl,
                      leadingIcon: Icons.edit_note_outlined,
                      enabled: !_acting,
                      maxLength: 255,
                      decoration: InputDecoration(
                        labelText: s.punchNoteLabel,
                        hintText: s.punchNoteHint,
                      ),
                    ),
                  ],
                  const SizedBox(height: 16),
                  Row(
                    children: [
                      Expanded(
                        child: FilledButton.icon(
                          onPressed: (data?.canCheckIn ?? false) && !_acting && isInsideZone
                              ? _doCheckIn
                              : null,
                          style: FilledButton.styleFrom(
                            backgroundColor: Colors.green,
                            minimumSize: const Size(0, 48), // ui: ok (nút chấm công to, hành động chính của màn)
                          ),
                          icon: _acting && (data?.canCheckIn ?? false)
                              ? const _ButtonSpinner()
                              : const Icon(Icons.login),
                          label: Text(s.checkInOut.split(' / ').first),
                        ),
                      ),
                      const SizedBox(width: 12),
                      Expanded(
                        child: FilledButton.icon(
                          onPressed: (data?.canCheckOut ?? false) && !_acting && isInsideZone
                              ? _doCheckOut
                              : null,
                          style: FilledButton.styleFrom(
                            backgroundColor: Colors.orange,
                            minimumSize: const Size(0, 48), // ui: ok (nút chấm công to, hành động chính của màn)
                          ),
                          icon: _acting && (data?.canCheckOut ?? false)
                              ? const _ButtonSpinner()
                              : const Icon(Icons.logout),
                          label: Text(s.checkInOut.split(' / ').last),
                        ),
                      ),
                    ],
                  ),
                  const SizedBox(height: 20),
                  _HistorySection(
                    loading: _loadingHistory,
                    records: _history,
                  ),
                ],
              ),
            ),
          ),
        ],
      ),
    );
  }

  String _formatHours(double hours) {
    final totalMinutes = (hours * 60).round();
    final hh = totalMinutes ~/ 60;
    final mm = totalMinutes % 60;
    return '${hh.toString().padLeft(2, '0')}:${mm.toString().padLeft(2, '0')}';
  }
}
