import 'dart:async';
import 'dart:ui' as ui;

import 'package:dio/dio.dart';
import 'package:flutter/foundation.dart';
import 'package:flutter/material.dart';
import 'package:flutter_map/flutter_map.dart';
import 'package:flutter_map_cancellable_tile_provider/flutter_map_cancellable_tile_provider.dart';

import '../../data/services/api_service.dart';
import '../../data/services/auth_service.dart';
import '../config/server_config.dart';

/// Địa chỉ gốc ô bản đồ trên S3 do BE trả (`/map-tiles/config`). Lấy một lần ở lần dựng bản đồ đầu tiên;
/// lần đầu chưa có thì bản đồ đi qua BE như cũ, các lần mở sau lấy thẳng từ S3. Lỗi mạng / BE không dùng S3 → luôn qua BE.
class MapTileConfig {
  MapTileConfig._();

  static String? _s3Base;
  static bool _requested = false;

  static String? get s3Base => _s3Base;

  static void ensureLoaded() {
    if (_requested) return;
    _requested = true;
    unawaited(_load());
  }

  static Future<void> _load() async {
    try {
      final res = await ApiService.instance.dio.get('/map-tiles/config');
      final base = (res.data is Map ? (res.data as Map)['s3BaseUrl'] : null) as String?;
      _s3Base = (base != null && base.isNotEmpty) ? base : null;
    } catch (_) {
      _requested = false;   // thử lại ở lần dựng sau
    }
  }

  /// Quên cấu hình (đăng xuất / đổi máy chủ).
  static void reset() {
    _s3Base = null;
    _requested = false;
  }
}

/// Lớp nền bản đồ dùng chung cho cả app.
///
/// Ô bản đồ ưu tiên lấy thẳng từ S3 (công khai, không kèm đăng nhập, trình duyệt cache 30 ngày); S3 chưa có ô đó thì
/// gọi BE (`/api/v1/map-tiles/{z}/{x}/{y}.png`, cần đăng nhập) — BE tải từ OpenStreetMap, lưu cache và ghi lên S3 cho lần sau.
/// Không gọi thẳng tile.openstreetmap.org để người dùng ở mạng chặn OSM vẫn xem được bản đồ.
TileLayer appTileLayer() {
  final auth = AuthService.instance;
  // Khi sysadmin impersonate, dùng token của company user (giống ApiService)
  final token = (auth.impersonatingUser ?? auth.currentUser)?.token;
  final headers = {if (token != null) 'Authorization': 'Bearer $token'};
  final apiTemplate = '${ServerConfig.baseUrl}/map-tiles/{z}/{x}/{y}.png';
  MapTileConfig.ensureLoaded();
  final s3Base = MapTileConfig.s3Base;
  if (s3Base == null) {
    return TileLayer(
      urlTemplate: apiTemplate,
      userAgentPackageName: 'com.bosskin.app',
      maxNativeZoom: 18,
      tileProvider: CancellableNetworkTileProvider(headers: headers),
    );
  }
  return TileLayer(
    urlTemplate: '$s3Base/{z}/{x}/{y}.png',
    fallbackUrl: apiTemplate,
    userAgentPackageName: 'com.bosskin.app',
    maxNativeZoom: 18,
    tileProvider: _S3FirstTileProvider(apiHeaders: headers),
  );
}

/// Lấy ô từ S3 KHÔNG kèm header (S3 từ chối header Authorization của ta, và không có header tuỳ biến thì trình duyệt khỏi cần preflight CORS);
/// lỗi / chưa có ô → gọi BE kèm token.
class _S3FirstTileProvider extends TileProvider {
  _S3FirstTileProvider({required this.apiHeaders});

  final Map<String, String> apiHeaders;
  static final Dio _dio = Dio();

  @override
  ImageProvider getImage(TileCoordinates coordinates, TileLayer options) => _S3FirstImage(
        url: getTileUrl(coordinates, options),
        fallbackUrl: getTileFallbackUrl(coordinates, options) ?? '',
        apiHeaders: apiHeaders,
        dio: _dio,
      );
}

class _S3FirstImage extends ImageProvider<_S3FirstImage> {
  const _S3FirstImage({required this.url, required this.fallbackUrl, required this.apiHeaders, required this.dio});

  final String url;
  final String fallbackUrl;
  final Map<String, String> apiHeaders;
  final Dio dio;

  @override
  Future<_S3FirstImage> obtainKey(ImageConfiguration configuration) => SynchronousFuture(this);

  @override
  ImageStreamCompleter loadImage(_S3FirstImage key, ImageDecoderCallback decode) =>
      MultiFrameImageStreamCompleter(codec: _load(decode), scale: 1, debugLabel: url);

  Future<ui.Codec> _load(ImageDecoderCallback decode) async {
    Future<Uint8List> get(String u, Map<String, String>? headers) async {
      final res = await dio.get<Uint8List>(u, options: Options(headers: headers, responseType: ResponseType.bytes));
      return res.data!;
    }

    Uint8List bytes;
    try {
      bytes = await get(url, null);
    } catch (_) {
      bytes = await get(fallbackUrl, apiHeaders);
    }
    return decode(await ui.ImmutableBuffer.fromUint8List(bytes));
  }

  @override
  bool operator ==(Object other) => other is _S3FirstImage && other.url == url;

  @override
  int get hashCode => url.hashCode;
}

/// Dòng ghi nguồn dữ liệu bản đồ (giấy phép ODbL của OpenStreetMap bắt buộc). Đặt cuối `children` của mọi `FlutterMap`.
Widget appMapAttribution({Alignment alignment = Alignment.bottomRight}) => SimpleAttributionWidget(
      alignment: alignment,
      source: Text('© OpenStreetMap contributors', style: TextStyle(fontSize: 11)),
    );
