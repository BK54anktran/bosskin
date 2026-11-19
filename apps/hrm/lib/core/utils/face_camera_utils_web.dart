import 'dart:convert';
import 'dart:js_interop';
import 'dart:ui_web' as ui_web;

import 'package:flutter/widgets.dart';
import 'package:web/web.dart' as web;

import 'face_camera_utils.dart';

/// Cầu nối JS (`web/face/face_bridge.js`): nạp face-api.js + mô hình khi cần, mở camera, tính vector trên trình duyệt.
@JS('bosskinFace')
external _Bridge? get _bridge;

extension type _Bridge._(JSObject _) implements JSObject {
  external bool supported();
  external JSPromise<JSAny?> load();
  external JSPromise<JSAny?> start(web.HTMLVideoElement video);
  external void stop(web.HTMLVideoElement video);
  external JSPromise<JSString> detect(web.HTMLVideoElement video);
  external JSString snapshot(web.HTMLVideoElement video);
}

int _viewSeq = 0;

bool faceCameraSupported() {
  final b = _bridge;
  return b != null && b.supported();
}

FaceCameraController createFaceCameraController() => _WebFaceCamera();

class _WebFaceCamera implements FaceCameraController {
  final web.HTMLVideoElement _video = (web.document.createElement('video') as web.HTMLVideoElement)
    ..style.width = '100%'
    ..style.height = '100%'
    ..style.objectFit = 'cover'
    ..style.transform = 'scaleX(-1)' // gương: người dùng thấy như soi gương (vector tính trên khung hình gốc)
    ..autoplay = true;
  late final String _viewType = 'bosskin-face-video-${_viewSeq++}';
  bool _registered = false;
  bool _started = false;
  bool _busy = false;

  _Bridge get _b {
    final b = _bridge;
    if (b == null) throw const FaceCameraException('bridge');
    return b;
  }

  @override
  Future<void> start() async {
    try {
      await _b.load().toDart;
    } catch (_) {
      throw const FaceCameraException('model');
    }
    try {
      await _b.start(_video).toDart;
      _started = true;
    } catch (_) {
      throw const FaceCameraException('camera');
    }
  }

  @override
  Future<FaceFrame?> detect() async {
    if (!_started || _busy) return null;
    _busy = true;
    try {
      final raw = (await _b.detect(_video).toDart).toDart;
      final m = jsonDecode(raw) as Map<String, dynamic>;
      if (m['found'] != true) return null;
      final emb = (m['embedding'] as List).map((e) => (e as num).toDouble()).toList(growable: false);
      return FaceFrame(emb, (m['size'] as num).toDouble());
    } catch (_) {
      return null;
    } finally {
      _busy = false;
    }
  }

  @override
  String? snapshot() {
    try {
      final s = _b.snapshot(_video).toDart;
      return s.isEmpty ? null : s;
    } catch (_) {
      return null;
    }
  }

  @override
  Widget view() {
    if (!_registered) {
      ui_web.platformViewRegistry.registerViewFactory(_viewType, (int _) => _video);
      _registered = true;
    }
    return HtmlElementView(viewType: _viewType);
  }

  @override
  void dispose() {
    try {
      _b.stop(_video);
    } catch (_) {}
    _started = false;
  }
}
