import 'package:bosskin/l10n/app_localizations.dart';
import 'package:flutter/material.dart';
import 'package:intl/intl.dart';

import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import 'package:bosskin_core/data/services/auth_service.dart';
import '../../../core/utils/face_camera_utils.dart';
import '../../../data/repositories/face_repository.dart';
import '../../widgets/face_capture_dialog.dart';
import 'package:bosskin_core/presentation/widgets/spaced_card.dart';

/// Mục "Khuôn mặt chấm công" ở màn Hồ sơ (V89): đăng ký / đăng ký lại / xoá mẫu của chính mình.
/// Chỉ hiện khi công ty bật tính năng + công tắc, tài khoản có quyền FACE_SELF và đang chạy bản web (cách A).
class FaceCard extends StatefulWidget {
  const FaceCard({super.key});

  @override
  State<FaceCard> createState() => _FaceCardState();
}

class _FaceCardState extends State<FaceCard> {
  final _repo = FaceRepository();
  FaceStatus? _status;
  bool _busy = false;

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    final u = AuthService.instance.currentUser;
    if (u == null || !u.hasFeature('FACE_PUNCH') || !u.can('FACE_SELF')) return;
    try {
      final st = await _repo.getMine();
      if (mounted) setState(() => _status = st);
    } catch (_) {
      // Không chặn màn Hồ sơ khi không lấy được trạng thái
    }
  }

  void _snack(String msg, {bool error = false}) {
    ScaffoldMessenger.of(context).showSnackBar(
      SnackBar(content: Text(msg), backgroundColor: error ? AppTheme.error : null),
    );
  }

  Future<void> _enroll() async {
    final s = AppLocalizations.of(context);
    if (!faceCameraSupported()) {
      _snack(s.faceNotSupported, error: true);
      return;
    }
    final cap = await showFaceCaptureDialog(context, mode: FaceCaptureMode.enroll);
    if (cap == null || !mounted) return;
    setState(() => _busy = true);
    try {
      final st = await _repo.enroll(cap.embedding, faceModelVersion);
      if (!mounted) return;
      setState(() => _status = st);
      _snack(s.faceEnrollSuccess);
    } catch (e) {
      if (mounted) _snack(serverMsg(e), error: true);
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  Future<void> _delete() async {
    final s = AppLocalizations.of(context);
    final ok = await showDialog<bool>(
      context: context,
      builder: (ctx) => AlertDialog(
        title: Text(s.faceDeleteTitle),
        content: Text(s.faceDeleteConfirm),
        actions: [
          TextButton(onPressed: () => Navigator.pop(ctx, false), child: Text(s.cancel)),
          FilledButton(onPressed: () => Navigator.pop(ctx, true), child: Text(s.faceDelete)),
        ],
      ),
    );
    if (ok != true || !mounted) return;
    setState(() => _busy = true);
    try {
      await _repo.deleteMine();
      await _load();
      if (mounted) _snack(s.faceDeleteSuccess);
    } catch (e) {
      if (mounted) _snack(serverMsg(e), error: true);
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final st = _status;
    if (st == null || !st.enabled) return const SizedBox.shrink();
    final s = AppLocalizations.of(context);
    final date = st.enrolledAt == null ? '' : DateFormat('dd/MM/yyyy').format(st.enrolledAt!);
    return SpacedCard(
      child: Padding(
        padding: const EdgeInsets.all(20),
        child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
          Row(children: [
            Icon(st.enrolled ? Icons.face_retouching_natural : Icons.face_outlined,
                color: st.enrolled ? AppTheme.secondary : AppTheme.textSecondary, size: 20),
            const SizedBox(width: 8),
            Expanded(
              child: Text(s.faceCardTitle,
                  style: TextStyle(fontSize: 15, fontWeight: FontWeight.w600, color: AppTheme.textPrimary)),
            ),
            Text(st.enrolled ? s.faceStatusEnrolled(date) : s.faceStatusNotEnrolled,
                style: TextStyle(
                    fontSize: 12,
                    fontWeight: FontWeight.w600,
                    color: st.enrolled ? AppTheme.secondary : AppTheme.textSecondary)),
          ]),
          const SizedBox(height: 16),
          Wrap(spacing: 10, runSpacing: 10, children: [
            FilledButton(
              onPressed: _busy ? null : _enroll,
              child: Text(st.enrolled ? s.faceReenroll : s.faceEnrollCard),
            ),
            if (st.enrolled)
              OutlinedButton(
                onPressed: _busy ? null : _delete,
                style: OutlinedButton.styleFrom(foregroundColor: AppTheme.error),
                child: Text(s.faceDelete),
              ),
          ]),
        ]),
      ),
    );
  }
}
