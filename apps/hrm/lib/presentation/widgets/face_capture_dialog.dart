import 'dart:async';

import 'package:bosskin/l10n/app_localizations.dart';
import 'package:flutter/material.dart';

import 'package:bosskin_core/core/theme/app_theme.dart';
import '../../core/utils/face_camera_utils.dart';

enum FaceCaptureMode {
  /// Đăng ký mẫu: cần tích đồng ý, người dùng bấm "Đăng ký" khi đã nhận diện được.
  enroll,

  /// Chấm công: bấm "Chụp" khi vòng đã xanh đủ lâu thì lấy vector rồi đóng hộp.
  punch,
}

/// Kết quả bấm chụp: vector 128 chiều + ảnh JPEG nhỏ (base64) khi người gọi yêu cầu lưu ảnh.
class FaceCapture {
  final List<double> embedding;
  final String? photo;
  const FaceCapture(this.embedding, this.photo);
}

/// Mở camera nhận diện khuôn mặt; trả kết quả hoặc null khi hủy. Chỉ bản web. [wantPhoto]: chụp kèm ảnh (công ty bật lưu ảnh chấm công).
Future<FaceCapture?> showFaceCaptureDialog(BuildContext context, {required FaceCaptureMode mode, bool wantPhoto = false}) {
  return showDialog<FaceCapture>(
    context: context,
    barrierDismissible: false,
    builder: (_) => _FaceCaptureDialog(mode: mode, wantPhoto: wantPhoto),
  );
}

class _FaceCaptureDialog extends StatefulWidget {
  final FaceCaptureMode mode;
  final bool wantPhoto;
  const _FaceCaptureDialog({required this.mode, required this.wantPhoto});

  @override
  State<_FaceCaptureDialog> createState() => _FaceCaptureDialogState();
}

class _FaceCaptureDialogState extends State<_FaceCaptureDialog> {
  static const _minFaceSize = 0.25; // khuôn mặt chiếm ≥ 25% bề rộng khung hình
  static const _holdMs = 1200; // thấy khuôn mặt liên tục ngần này mili giây mới cho bấm chụp

  late final FaceCameraController _cam = createFaceCameraController();
  Timer? _timer;
  String? _error;
  bool _ready = false;
  bool _done = false;
  bool _ticking = false; // một lần nhận diện mất ~0,5 giây: tick đến khi lần trước chưa xong thì bỏ qua (không tính là "không thấy mặt")
  bool _consent = false;
  DateTime? _greenSince; // lúc bắt đầu thấy khuôn mặt liên tục (null = chưa thấy)
  FaceFrame? _last;

  bool get _enroll => widget.mode == FaceCaptureMode.enroll;
  bool get _detected => _greenSince != null && _last != null;
  bool get _stable => _detected && DateTime.now().difference(_greenSince!).inMilliseconds >= _holdMs;

  @override
  void initState() {
    super.initState();
    _boot();
  }

  Future<void> _boot() async {
    try {
      await _cam.start();
      if (!mounted) return;
      setState(() => _ready = true);
      _timer = Timer.periodic(const Duration(milliseconds: 350), (_) => _tick());
    } on FaceCameraException catch (e) {
      if (mounted) setState(() => _error = e.reason);
    }
  }

  Future<void> _tick() async {
    if (_done || !_ready || _ticking) return;
    _ticking = true;
    try {
      final f = await _cam.detect();
      if (!mounted || _done) return;
      final ok = f != null && f.size >= _minFaceSize;
      setState(() {
        if (ok) {
          _greenSince ??= DateTime.now();
          _last = f;
        } else {
          _greenSince = null;
          _last = null;
        }
      });
    } finally {
      _ticking = false;
    }
  }

  void _finish() {
    if (_done || _last == null) return;
    _done = true;
    Navigator.pop(context, FaceCapture(_last!.embedding, widget.wantPhoto ? _cam.snapshot() : null));
  }

  @override
  void dispose() {
    _timer?.cancel();
    _cam.dispose();
    super.dispose();
  }

  String _status(AppLocalizations s) {
    if (_error == 'model') return s.faceModelError;
    if (_error != null) return s.faceCameraError;
    if (!_ready) return s.faceLoading;
    return _detected ? s.faceDetected : s.faceLookStraight;
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    return AlertDialog(
      title: Text(_enroll ? s.faceEnrollTitle : s.facePunchTitle),
      content: SizedBox(
        width: 360,
        child: SingleChildScrollView(
          child: Column(
            mainAxisSize: MainAxisSize.min,
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              Container(
                height: 280,
                clipBehavior: Clip.antiAlias,
                decoration: BoxDecoration(color: Colors.black, borderRadius: BorderRadius.circular(12)),
                child: Stack(
                  alignment: Alignment.center,
                  children: [
                    if (_ready) Positioned.fill(child: _cam.view()),
                    if (_error == null)
                      Container(
                        width: 150,
                        height: 200,
                        decoration: BoxDecoration(
                          shape: BoxShape.rectangle,
                          borderRadius: BorderRadius.circular(100),
                          border: Border.all(color: _detected ? AppTheme.secondary : Colors.white70, width: 3),
                        ),
                      ),
                    Positioned(
                      bottom: 10,
                      left: 12,
                      right: 12,
                      child: Center(
                        child: Container(
                          padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 5),
                          decoration: BoxDecoration(
                              color: Colors.black.withValues(alpha: 0.7), borderRadius: BorderRadius.circular(999)),
                          child: Text(_status(s),
                              textAlign: TextAlign.center,
                              style: const TextStyle(color: Colors.white, fontSize: 12)),
                        ),
                      ),
                    ),
                  ],
                ),
              ),
              if (_enroll) ...[
                const SizedBox(height: 12),
                InkWell(
                  onTap: () => setState(() => _consent = !_consent),
                  child: Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
                    Checkbox(value: _consent, onChanged: (v) => setState(() => _consent = v ?? false)),
                    Expanded(
                      child: Padding(
                        padding: const EdgeInsets.only(top: 12),
                        child: Text(s.faceConsent, style: TextStyle(fontSize: 13, color: AppTheme.textSecondary)),
                      ),
                    ),
                  ]),
                ),
              ],
            ],
          ),
        ),
      ),
      actions: [
        TextButton(onPressed: () => Navigator.pop(context), child: Text(s.cancel)),
        FilledButton(
          onPressed: (!_enroll || _consent) && _stable ? _finish : null,
          child: Text(_enroll ? s.faceEnrollAction : s.faceCapture),
        ),
      ],
    );
  }
}
