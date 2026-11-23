import '../../core/config/secure_storage.dart';
import 'dart:convert';
import 'dart:io';

import 'package:dio/dio.dart';
import 'package:flutter/foundation.dart';
import 'package:shared_preferences/shared_preferences.dart';

import '../../core/config/server_config.dart';
import '../../core/constants/app_constants.dart';
import '../../core/localization/language_service.dart';
import 'device_service.dart';

enum UserType { company, system }

/// Bước C — đăng nhập cần bước 2 (2FA). Màn đăng nhập bắt ngoại lệ này và mở màn nhập / cài mã.
class TwoFactorChallenge implements Exception {
  final String challengeToken;
  final bool setupRequired;
  final bool system;
  final bool rememberMe;
  const TwoFactorChallenge({
    required this.challengeToken,
    required this.setupRequired,
    required this.system,
    this.rememberMe = true,
  });

  String get base => system ? '/admin/auth/2fa' : '/api/v1/auth/2fa';
}

class AuthUser {
  final String email;
  final String? fullName;
  final String? avatar;
  final String token;
  final UserType type;
  final int? companyId;
  final String? companyName;

  /// V22: mã công ty (tiền tố mã NV) và đuôi email bắt buộc của tài khoản trong công ty.
  final String? companyCode;
  final String? companyDomain;

  /// V32: tiền tệ (ISO 4217), múi giờ IANA và độ lệch UTC (phút) của công ty — định dạng tiền và hiển thị ngày giờ theo công ty.
  final String? companyCurrency;
  final String? companyTimezone;
  final int? companyUtcOffsetMinutes;

  /// V24: gói chức năng công ty đang bật (ATTENDANCE, SHIFT, LEAVE, PAYROLL, CONTRACT, DOCUMENT, REPORT).
  /// null = phiên cũ / không rõ → coi như bật hết. Quyền thuộc gói tắt đã bị backend bỏ khỏi [permissions].
  final Set<String>? modules;

  /// V26: tính năng công ty đang bật (core/CompanyFeatures). null = phiên cũ / không rõ → coi như bật hết
  /// (lấy lại khi mở app qua [AuthService.syncPermissions]).
  final Set<String>? features;

  /// V74: module BẬT của công ty (HRM, SALES…); null (system admin / phiên cũ) = coi như bật.
  final Set<String>? appModules;
  final int? employeeId;
  final Set<String> permissions;

  /// permCode → list of allowed deptIds
  final Map<String, List<int>> deptScopes;

  const AuthUser({
    required this.email,
    this.fullName,
    this.avatar,
    required this.token,
    required this.type,
    this.companyId,
    this.companyName,
    this.companyCode,
    this.companyDomain,
    this.companyCurrency,
    this.companyTimezone,
    this.companyUtcOffsetMinutes,
    this.modules,
    this.features,
    this.appModules,
    this.employeeId,
    this.permissions = const {},
    this.deptScopes = const {},
  });

  bool get isSystemAdmin => type == UserType.system;

  bool get isAdmin => permissions.contains('EMPLOYEE_UPDATE');

  bool can(String permission) => permissions.contains(permission);

  /// V24: gói chức năng có bật cho công ty không (system admin / phiên cũ → có).
  bool hasModule(String module) => modules == null || modules!.contains(module);

  /// V26: tính năng có bật cho công ty không (system admin / phiên cũ → có).
  bool hasFeature(String feature) => isSystemAdmin || features == null || features!.contains(feature);

  /// V74: module (HRM, SALES…) có bật cho công ty không (system admin / phiên cũ → có).
  bool hasAppModule(String id) => isSystemAdmin || appModules == null || appModules!.contains(id);

  Map<String, dynamic> toJson() => {
        'email': email,
        'fullName': fullName,
        'avatar': avatar,
        'token': token,
        'type': type.name,
        'companyId': companyId,
        'companyName': companyName,
        'companyCode': companyCode,
        'companyDomain': companyDomain,
        'companyCurrency': companyCurrency,
        'companyTimezone': companyTimezone,
        'companyUtcOffsetMinutes': companyUtcOffsetMinutes,
        'modules': modules?.toList(),
        'features': features?.toList(),
        'appModules': appModules?.toList(),
        'employeeId': employeeId,
        'permissions': permissions.toList(),
        'deptScopes': deptScopes.map(
          (k, v) => MapEntry(k, v),
        ),
      };

  factory AuthUser.fromJson(Map<String, dynamic> m) => AuthUser(
        email: m['email'] as String,
        fullName: m['fullName'] as String?,
        avatar: m['avatar'] as String?,
        token: m['token'] as String,
        type:
            m['type'] == 'system' ? UserType.system : UserType.company,
        companyId: m['companyId'] as int?,
        companyName: m['companyName'] as String?,
        companyCode: m['companyCode'] as String?,
        companyDomain: m['companyDomain'] as String?,
        companyCurrency: m['companyCurrency'] as String?,
        companyTimezone: m['companyTimezone'] as String?,
        companyUtcOffsetMinutes: (m['companyUtcOffsetMinutes'] as num?)?.toInt(),
        modules: (m['modules'] as List?)?.map((e) => e.toString()).toSet(),
        features: (m['features'] as List?)?.map((e) => e.toString()).toSet(),
        appModules: (m['appModules'] as List?)?.map((e) => e.toString()).toSet(),
        employeeId: m['employeeId'] as int?,
        permissions: (m['permissions'] as List?)
                ?.map((e) => e.toString())
                .toSet() ??
            {},
        deptScopes: _parseDeptScopes(m['deptScopes']),
      );

  static Map<String, List<int>> _parseDeptScopes(dynamic raw) {
    if (raw is! Map) return {};

    return raw.map(
      (k, v) => MapEntry(
        k.toString(),
        (v as List)
            .map((e) => (e as num).toInt())
            .toList(),
      ),
    );
  }
}

class AuthService extends ChangeNotifier {
  static AuthService? _instance;

  static AuthService get instance =>
      _instance ??= AuthService._();

  static void reset() {
    _instance = null;
  }

  AuthService._();

  final _storage = appSecureStorage;

  final _dio = Dio(
    BaseOptions(
      baseUrl: ServerConfig.host,
      connectTimeout: const Duration(seconds: 30),
      receiveTimeout: const Duration(seconds: 30),
    ),
  );

  AuthUser? _currentUser;
  AuthUser? _adminUser; // giữ sysadmin khi đang impersonate
  String? _currentRefreshToken;

  /// false khi đăng nhập không chọn "ghi nhớ": token chỉ giữ trong bộ nhớ (F4).
  bool _persistSession = true;

  /// Tài khoản do admin đặt mật khẩu → phải đổi trước khi dùng (V7). Router chặn mọi màn khác.
  bool _mustChangePassword = false;
  bool get mustChangePassword => _mustChangePassword;
  static const _mustChangeKey = 'must_change_password';

  /// Backend báo 403 error.auth.password_change_required (vd. sau khi tải lại trang).
  void markPasswordChangeRequired() {
    if (_mustChangePassword) return;
    _mustChangePassword = true;
    if (_persistSession) _safeWrite(_mustChangeKey, '1');
    notifyListeners();
  }

  /// Đổi mật khẩu bắt buộc xong: backend thu hồi mọi phiên → đăng nhập lại bằng mật khẩu mới.
  Future<void> completeForcedPasswordChange(String newPassword) async {
    final email = _currentUser?.email;
    final remember = _persistSession;
    _mustChangePassword = false;
    await _safeDelete(_mustChangeKey);
    if (email != null) await login(email, newPassword, rememberMe: remember);
  }

  /// Đang refresh token — các request 401 cùng lúc dùng chung một lần refresh (F2).
  Future<bool>? _refreshInFlight;

  /// Access token đang dùng cho API (token công ty khi đang impersonate).
  String? get activeToken => _currentUser?.token;

  /// User hiển thị trên UI — luôn là sysadmin nếu đang impersonate
  AuthUser? get currentUser => _adminUser ?? _currentUser;

  /// Company user đang impersonate (null nếu không impersonate)
  AuthUser? get impersonatingUser => _adminUser != null ? _currentUser : null;

  bool get isImpersonating => _adminUser != null;

  /// Chỉ cho test: đặt người dùng hiện tại mà không gọi API / bộ nhớ máy.
  @visibleForTesting
  void debugSetUser(AuthUser? user, {AuthUser? impersonatedBy}) {
    _currentUser = user;
    _adminUser = impersonatedBy;
    notifyListeners();
  }

  bool get _isLinuxDev =>
      !kIsWeb && Platform.isLinux;

  // Windows desktop dùng SharedPreferences thay vì SecureStorage (ổn định hơn)
  bool get _useSharedPrefs =>
      !kIsWeb && !Platform.isAndroid && !Platform.isIOS && Platform.isWindows;

  // =========================================================
  // SAFE STORAGE HELPERS
  // =========================================================

  Future<String?> _safeRead(String key) async {
    if (_isLinuxDev) {
      if (key == AppConstants.tokenKey || key == AppConstants.adminTokenKey) {
        return _currentUser?.token;
      }
      if (key == AppConstants.refreshTokenKey) return _currentRefreshToken;
      return null;
    }
    if (_useSharedPrefs) {
      try {
        final prefs = await SharedPreferences.getInstance();
        return prefs.getString(key);
      } catch (e) {
        debugPrint('SharedPrefs read error: $e');
        return null;
      }
    }
    try {
      return await _storage.read(key: key);
    } catch (e) {
      debugPrint('Storage read error: $e');
      return null;
    }
  }

  Future<void> _safeWrite(String key, String value) async {
    if (_isLinuxDev) return;
    if (_useSharedPrefs) {
      try {
        final prefs = await SharedPreferences.getInstance();
        await prefs.setString(key, value);
      } catch (e) {
        debugPrint('SharedPrefs write error: $e');
      }
      return;
    }
    try {
      await _storage.write(key: key, value: value);
    } catch (e) {
      debugPrint('Storage write error: $e');
    }
  }

  Future<void> _safeDelete(String key) async {
    if (_isLinuxDev) return;
    if (_useSharedPrefs) {
      try {
        final prefs = await SharedPreferences.getInstance();
        await prefs.remove(key);
      } catch (e) {
        debugPrint('SharedPrefs delete error: $e');
      }
      return;
    }
    try {
      await _storage.delete(key: key);
    } catch (e) {
      debugPrint('Storage delete error: $e');
    }
  }

  Map<String, String> _requestHeaders({bool includeToken = false}) {
    final headers = <String, String>{
      'Accept-Language': LanguageService.instance.locale.toLanguageTag(),
    };
    if (includeToken && _currentUser?.token != null) {
      headers['Authorization'] = 'Bearer ${_currentUser!.token}';
    }
    return headers;
  }

  // =========================================================
  // RESTORE SESSION + AUTO LOGIN
  // =========================================================

  /// Restore session từ storage, sau đó verify token với server.
  /// Nếu token hết hạn → thử refresh. Nếu refresh thất bại → clear session.
  Future<void> restoreAndVerify() async {
    await restoreSession();
    if (_currentUser == null) return;

    final ok = await _verifyToken();
    if (!ok) {
      // Token hết hạn, thử refresh
      final refreshed = await refreshToken();
      if (!refreshed) {
        // Refresh cũng hết hạn → logout
        await logout();
      }
    } else {
      // Quyền / gói chức năng lưu từ lần đăng nhập trước có thể đã cũ → lấy lại để menu khớp backend.
      await syncPermissions(force: true);
    }
  }

  DateTime? _lastPermissionSync;

  /// Lấy lại quyền + gói chức năng (V24) qua refresh token: system admin tắt gói / admin đổi vai trò khi người dùng
  /// đang đăng nhập thì menu ẩn theo mà không cần đăng xuất. Không force → tối đa 1 lần / phút (gọi khi API trả 403).
  /// Lỗi bỏ qua (không đăng xuất); impersonate / system admin không có refresh token của công ty nên bỏ qua.
  Future<void> syncPermissions({bool force = false}) async {
    final user = _currentUser;
    if (user == null || user.isSystemAdmin || isImpersonating) return;
    final now = DateTime.now();
    if (!force &&
        _lastPermissionSync != null &&
        now.difference(_lastPermissionSync!) < const Duration(minutes: 1)) {
      return;
    }
    _lastPermissionSync = now;
    await refreshToken();
  }

  Future<bool> _verifyToken() async {
    if (_currentUser == null) return false;
    try {
      await _dio.get(
        '/api/v1/profile',
        options: Options(headers: _requestHeaders(includeToken: true)),
      );
      return true;
    } catch (e) {
      if (e is DioException) {
        final status = e.response?.statusCode;
        if (status == 401 || status == 403) return false;
        // Network error hoặc server down → coi như token còn hợp lệ
        return true;
      }
      return true;
    }
  }

  /// Web: tab mở ở /admin... là phiên system admin, còn lại là phiên công ty — hai phiên lưu ở hai nhóm khoá riêng
  /// nên đăng nhập đồng thời được ở hai tab. Nền tảng khác (không có địa chỉ trang): ưu tiên phiên công ty.
  bool get _startsAsSystemAdmin => kIsWeb && Uri.base.path.startsWith('/admin');

  Future<AuthUser?> _readStoredSession(String userKey, String tokenKey) async {
    final userJson = await _safeRead(userKey);
    final token = await _safeRead(tokenKey);
    if (userJson == null || token == null) return null;
    try {
      return AuthUser.fromJson(jsonDecode(userJson) as Map<String, dynamic>);
    } catch (_) {
      await _safeDelete(userKey);
      await _safeDelete(tokenKey);
      return null;
    }
  }

  Future<void> restoreSession() async {
    // Chỉ nạp MỘT phiên theo loại tab; phiên impersonate chỉ giữ trong bộ nhớ nên không khôi phục.
    Future<AuthUser?> readAdmin() => _readStoredSession(AppConstants.adminUserKey, AppConstants.adminTokenKey);
    Future<AuthUser?> readCompany() => _readStoredSession(AppConstants.userKey, AppConstants.tokenKey);

    if (_startsAsSystemAdmin) {
      _currentUser = await readAdmin();
    } else if (kIsWeb) {
      _currentUser = await readCompany();
    } else {
      _currentUser = await readCompany() ?? await readAdmin();
    }
    if (_currentUser != null) _persistSession = true;
    _mustChangePassword = _currentUser != null &&
        !_currentUser!.isSystemAdmin &&
        await _safeRead(_mustChangeKey) == '1';
  }

  // =========================================================
  // COMPANY LOGIN
  // =========================================================

  Future<AuthUser> login(
    String email,
    String password, {
    bool rememberMe = true,
  }) async {
    final deviceId =
        await DeviceService.instance.getOrCreateDeviceId();

    final res = await _dio.post(
      '/api/v1/auth/login',
      data: {
        'email': email,
        'password': password,
        'deviceId': deviceId,
      },
      options: Options(headers: _requestHeaders()),
    );
    final data = Map<String, dynamic>.from(res.data as Map);
    if (data['twoFactor'] != null) {
      throw TwoFactorChallenge(
        challengeToken: data['challengeToken'] as String,
        setupRequired: data['twoFactor'] == 'SETUP_REQUIRED',
        system: false,
        rememberMe: rememberMe,
      );
    }
    return _applyCompanyLogin(data, rememberMe);
  }

  // ── Bước C: bước 2 đăng nhập ───────────────────────────────────────
  /// Bắt đầu cài 2FA khi bị buộc: trả {secret, otpauthUri} để hiện mã QR.
  Future<Map<String, dynamic>> twoFactorSetup(TwoFactorChallenge ch) async {
    final res = await _dio.post('${ch.base}/setup',
        data: {'challengeToken': ch.challengeToken},
        options: Options(headers: _requestHeaders()));
    return Map<String, dynamic>.from(res.data as Map);
  }

  /// Nhập mã đầu tiên để bật 2FA rồi đăng nhập luôn; trả mã dự phòng (hiện một lần).
  Future<List<String>> twoFactorEnable(TwoFactorChallenge ch, String code) async {
    final res = await _dio.post('${ch.base}/enable',
        data: {'challengeToken': ch.challengeToken, 'code': code},
        options: Options(headers: _requestHeaders()));
    final data = Map<String, dynamic>.from(res.data as Map);
    if (ch.system) {
      await _applyAdminLogin(data);
    } else {
      await _applyCompanyLogin(data, ch.rememberMe);
    }
    return ((data['recoveryCodes'] as List?) ?? const []).map((e) => e.toString()).toList();
  }

  /// Nhập mã 2FA (hoặc mã dự phòng) để hoàn tất đăng nhập.
  Future<AuthUser> twoFactorVerify(TwoFactorChallenge ch, String code) async {
    final res = await _dio.post('${ch.base}/verify',
        data: {'challengeToken': ch.challengeToken, 'code': code},
        options: Options(headers: _requestHeaders()));
    final data = Map<String, dynamic>.from(res.data as Map);
    return ch.system ? _applyAdminLogin(data) : _applyCompanyLogin(data, ch.rememberMe);
  }

  Future<AuthUser> _applyCompanyLogin(Map<String, dynamic> data, bool rememberMe) async {
    final token =
        data['accessToken'] as String;

    final refreshToken =
        data['refreshToken'] as String?;

    final userMap =
        data['user'] as Map<String, dynamic>;

    final rawPerms = userMap['permissions'];

    final perms = rawPerms is List
        ? rawPerms
            .map((e) => e.toString())
            .toSet()
        : <String>{};

    _currentUser = AuthUser(
      email: userMap['email'] as String,
      fullName: userMap['fullName'] as String?,
      avatar: userMap['avatar'] as String?,
      token: token,
      type: UserType.company,
      companyId: userMap['companyId'] as int?,
      companyName:
          userMap['companyName'] as String?,
      companyCode: userMap['companyCode'] as String?,
      companyDomain: userMap['companyDomain'] as String?,
      companyCurrency: userMap['companyCurrency'] as String?,
      companyTimezone: userMap['companyTimezone'] as String?,
      companyUtcOffsetMinutes: (userMap['companyUtcOffsetMinutes'] as num?)?.toInt(),
      modules: (userMap['modules'] as List?)?.map((e) => e.toString()).toSet(),
      features: (userMap['features'] as List?)?.map((e) => e.toString()).toSet(),
      appModules: (userMap['appModules'] as List?)?.map((e) => e.toString()).toSet(),
      employeeId: userMap['employeeId'] as int?,
      permissions: perms,
    );

    _mustChangePassword = userMap['mustChangePassword'] == true;
    _persistSession = rememberMe;
    if (rememberMe) {
      await Future.wait([
        _mustChangePassword
            ? _safeWrite(_mustChangeKey, '1')
            : _safeDelete(_mustChangeKey),
        _safeWrite(AppConstants.tokenKey, token),
        _safeWrite(AppConstants.userKey, jsonEncode(_currentUser!.toJson())),
        if (refreshToken != null)
          _safeWrite(AppConstants.refreshTokenKey, refreshToken),
      ]);
    }
    _currentRefreshToken = refreshToken;

    notifyListeners();

    return _currentUser!;
  }

  Future<void> refreshCurrentUserProfile() async {
    if (_currentUser == null) return;

    try {
      final res = await _dio.get(
        '/api/v1/profile',
        options: Options(headers: _requestHeaders(includeToken: true)),
      );
      final data = res.data as Map<String, dynamic>;
      _currentUser = AuthUser(
        email: _currentUser!.email,
        fullName: data['fullName'] as String? ?? _currentUser!.fullName,
        avatar: data['avatar'] as String? ?? _currentUser!.avatar,
        token: _currentUser!.token,
        type: _currentUser!.type,
        companyId: _currentUser!.companyId,
        companyName: _currentUser!.companyName,
        companyCode: _currentUser!.companyCode,
        companyDomain: _currentUser!.companyDomain,
        companyCurrency: _currentUser!.companyCurrency,
        companyTimezone: _currentUser!.companyTimezone,
        companyUtcOffsetMinutes: _currentUser!.companyUtcOffsetMinutes,
      modules: _currentUser!.modules,
      features: _currentUser!.features,
      appModules: _currentUser!.appModules,
        employeeId: _currentUser!.employeeId,
        permissions: _currentUser!.permissions,
        deptScopes: _currentUser!.deptScopes,
      );

      await _persistCurrentUser();
      notifyListeners();
    } catch (e) {
      debugPrint('Refresh current user profile failed: $e');
    }
  }

  Future<void> syncCurrentUserProfile({required String fullName, String? avatar}) async {
    if (_currentUser == null) return;

    _currentUser = AuthUser(
      email: _currentUser!.email,
      fullName: fullName,
      avatar: avatar,
      token: _currentUser!.token,
      type: _currentUser!.type,
      companyId: _currentUser!.companyId,
      companyName: _currentUser!.companyName,
      companyCode: _currentUser!.companyCode,
      companyDomain: _currentUser!.companyDomain,
      companyCurrency: _currentUser!.companyCurrency,
      companyTimezone: _currentUser!.companyTimezone,
      companyUtcOffsetMinutes: _currentUser!.companyUtcOffsetMinutes,
      modules: _currentUser!.modules,
      features: _currentUser!.features,
      appModules: _currentUser!.appModules,
      employeeId: _currentUser!.employeeId,
      permissions: _currentUser!.permissions,
      deptScopes: _currentUser!.deptScopes,
    );

    await _persistCurrentUser();
    notifyListeners();
  }

  /// Ghi lại thông tin người dùng đang dùng vào đúng nhóm khoá của phiên. Phiên impersonate không ghi
  /// (không được đè phiên công ty thật của tab khác) và phiên không "ghi nhớ" cũng không ghi.
  Future<void> _persistCurrentUser() async {
    final user = _currentUser;
    if (user == null || isImpersonating) return;
    if (!user.isSystemAdmin && !_persistSession) return;
    await _safeWrite(
      user.isSystemAdmin ? AppConstants.adminUserKey : AppConstants.userKey,
      jsonEncode(user.toJson()),
    );
  }

  // =========================================================
  // REFRESH TOKEN
  // =========================================================

  /// Đổi refresh token lấy access token mới. Nhiều lời gọi đồng thời dùng chung một
  /// request (refresh token chỉ dùng được 1 lần vì backend xoay vòng) (F2).
  Future<bool> refreshToken() {
    return _refreshInFlight ??= _doRefresh().whenComplete(() => _refreshInFlight = null);
  }

  /// Phiên hết hạn và không refresh được: đăng xuất (đang impersonate thì về lại sysadmin) (F3).
  Future<void> handleSessionExpired() async {
    if (isImpersonating) {
      await logoutCompany();
    } else {
      await logout();
    }
  }

  Future<bool> _doRefresh() async {
    // System admin / impersonate không có refresh token; refresh token trong kho là của phiên công ty ở tab khác.
    if (_currentUser?.isSystemAdmin == true || isImpersonating) return false;
    final storedRefresh = _currentRefreshToken ?? await _safeRead(
      AppConstants.refreshTokenKey,
    );

    if (storedRefresh == null) {
      return false;
    }

    try {
      final deviceId =
          await DeviceService.instance.getOrCreateDeviceId();

      final res = await _dio.post(
        '/api/v1/auth/refresh',
        data: {
          'refreshToken': storedRefresh,
          'deviceId': deviceId,
        },
        options: Options(headers: _requestHeaders()),
      );

      final token =
          res.data['accessToken'] as String;

      final refreshToken =
          res.data['refreshToken'] as String?;

      final userMap =
          res.data['user'] as Map<String, dynamic>;

      final rawPerms = userMap['permissions'];

      final perms = rawPerms is List
          ? rawPerms
              .map((e) => e.toString())
              .toSet()
          : <String>{};

      _currentUser = AuthUser(
        email: userMap['email'] as String,
        fullName: userMap['fullName'] as String?,
        avatar: userMap['avatar'] as String?,
        token: token,
        type: UserType.company,
        companyId: userMap['companyId'] as int?,
        companyName:
            userMap['companyName'] as String?,
        companyCode: userMap['companyCode'] as String?,
        companyDomain: userMap['companyDomain'] as String?,
        companyCurrency: userMap['companyCurrency'] as String?,
        companyTimezone: userMap['companyTimezone'] as String?,
        companyUtcOffsetMinutes: (userMap['companyUtcOffsetMinutes'] as num?)?.toInt(),
      modules: (userMap['modules'] as List?)?.map((e) => e.toString()).toSet(),
      features: (userMap['features'] as List?)?.map((e) => e.toString()).toSet(),
      appModules: (userMap['appModules'] as List?)?.map((e) => e.toString()).toSet(),
        employeeId:
            userMap['employeeId'] as int?,
        permissions: perms,
      );

      if (_persistSession) {
        await Future.wait([
          _safeWrite(
            AppConstants.tokenKey,
            token,
          ),
          _safeWrite(
            AppConstants.userKey,
            jsonEncode(_currentUser!.toJson()),
          ),
          if (refreshToken != null)
            _safeWrite(
              AppConstants.refreshTokenKey,
              refreshToken,
            ),
        ]);
      }
      _currentRefreshToken = refreshToken;

      notifyListeners();

      return true;
    } catch (_) {
      return false;
    }
  }

  // =========================================================
  // ADMIN LOGIN
  // =========================================================

  Future<AuthUser> adminLogin(
    String email,
    String password,
  ) async {
    final res = await _dio.post(
      '/admin/auth/login',
      data: {
        'email': email,
        'password': password,
      },
      options: Options(headers: _requestHeaders()),
    );
    final data = Map<String, dynamic>.from(res.data as Map);
    if (data['twoFactor'] != null) {
      throw TwoFactorChallenge(
        challengeToken: data['challengeToken'] as String,
        setupRequired: data['twoFactor'] == 'SETUP_REQUIRED',
        system: true,
      );
    }
    return _applyAdminLogin(data);
  }

  Future<AuthUser> _applyAdminLogin(Map<String, dynamic> data) async {
    final token =
        data['accessToken'] as String;

    final userMap =
        data['user'] as Map<String, dynamic>;

    _currentUser = AuthUser(
      email: userMap['email'] as String,
      fullName: userMap['fullName'] as String?,
      token: token,
      type: UserType.system,
    );

    // Không xoá phiên công ty: có thể đang đăng nhập ở tab khác trên cùng máy.
    _adminUser = null;
    _persistSession = true;
    await Future.wait([
      _safeWrite(AppConstants.adminTokenKey, token),
      _safeWrite(AppConstants.adminUserKey, jsonEncode(_currentUser!.toJson())),
    ]);
    _currentRefreshToken = null;

    return _currentUser!;
  }

  // =========================================================
  // IMPERSONATE COMPANY
  // =========================================================

  Future<AuthUser> impersonateCompany(
    Dio adminDio,
    int companyId,
  ) async {
    final res = await adminDio.post(
      '/companies/$companyId/impersonate',
      options: Options(headers: _requestHeaders(includeToken: true)),
    );

    final token =
        res.data['accessToken'] as String;

    final userMap =
        res.data['user'] as Map<String, dynamic>;

    final rawPerms = userMap['permissions'];

    final perms = rawPerms is List
        ? rawPerms
            .map((e) => e.toString())
            .toSet()
        : <String>{};

    // Giữ lại sysadmin trước khi ghi đè
    _adminUser = _currentUser;

    _currentUser = AuthUser(
      email: userMap['email'] as String,
      fullName: userMap['fullName'] as String?,
      avatar: userMap['avatar'] as String?,
      token: token,
      type: UserType.company,
      companyId: userMap['companyId'] as int?,
      companyName: userMap['companyName'] as String?,
      companyCode: userMap['companyCode'] as String?,
      companyDomain: userMap['companyDomain'] as String?,
      companyCurrency: userMap['companyCurrency'] as String?,
      companyTimezone: userMap['companyTimezone'] as String?,
      companyUtcOffsetMinutes: (userMap['companyUtcOffsetMinutes'] as num?)?.toInt(),
      modules: (userMap['modules'] as List?)?.map((e) => e.toString()).toSet(),
      features: (userMap['features'] as List?)?.map((e) => e.toString()).toSet(),
      appModules: (userMap['appModules'] as List?)?.map((e) => e.toString()).toSet(),
      employeeId: userMap['employeeId'] as int?,
      permissions: perms,
    );

    // Phiên impersonate chỉ giữ trong bộ nhớ của tab này, không ghi vào kho (tránh đè phiên công ty thật).
    _currentRefreshToken = null;

    notifyListeners();
    return _currentUser!;
  }

  // =========================================================
  // APPLY PERMISSIONS
  // =========================================================

  void applyPermissions(
    Set<String> newPermissions, {
    Map<String, List<int>>? deptScopes,
  }) {
    if (_currentUser == null) return;

    _currentUser = AuthUser(
      email: _currentUser!.email,
      fullName: _currentUser!.fullName,
      avatar: _currentUser!.avatar,
      token: _currentUser!.token,
      type: _currentUser!.type,
      companyId: _currentUser!.companyId,
      companyName: _currentUser!.companyName,
      companyCode: _currentUser!.companyCode,
      companyDomain: _currentUser!.companyDomain,
      companyCurrency: _currentUser!.companyCurrency,
      companyTimezone: _currentUser!.companyTimezone,
      companyUtcOffsetMinutes: _currentUser!.companyUtcOffsetMinutes,
      modules: _currentUser!.modules,
      features: _currentUser!.features,
      appModules: _currentUser!.appModules,
      employeeId: _currentUser!.employeeId,
      permissions: newPermissions,
      deptScopes:
          deptScopes ?? _currentUser!.deptScopes,
    );

    _persistCurrentUser();

    notifyListeners();
  }

  // =========================================================
  // LOGOUT
  // =========================================================

  /// main.dart gắn NotificationService.deviceToken (tránh import vòng).
  Future<String?> Function()? deviceFcmToken;

  /// Đăng xuất phiên của tab này — chỉ xoá nhóm khoá của loại phiên đang dùng (system admin hoặc công ty),
  /// phiên loại kia đăng nhập ở tab khác vẫn giữ.
  Future<void> logout() async {
    final wasSystem = currentUser?.isSystemAdmin == true;
    // Thu hồi phiên ở backend (bỏ qua lỗi mạng). System admin không có refresh token; kho chỉ có refresh token công ty.
    final refresh = wasSystem
        ? null
        : (_currentRefreshToken ?? await _safeRead(AppConstants.refreshTokenKey));
    if (!wasSystem) {
      try {
        // Gửi kèm FCM token của máy này để backend gỡ — người sau đăng nhập
        // trên cùng máy không nhận nhầm thông báo của người trước (F10). Gửi cả khi không còn refresh token (vẫn phải gỡ token thông báo).
        final fcmToken = await deviceFcmToken?.call();
        if (refresh != null || fcmToken != null) {
          await _dio.post('/api/v1/auth/logout',
              data: {if (refresh != null) 'refreshToken': refresh, if (fcmToken != null) 'fcmToken': fcmToken},
              options: Options(headers: _requestHeaders()));
        }
      } catch (_) {}
    }
    _currentUser = null;
    _adminUser = null;
    _currentRefreshToken = null;
    _mustChangePassword = false;

    notifyListeners();

    await Future.wait(wasSystem
        ? [
            _safeDelete(AppConstants.adminTokenKey),
            _safeDelete(AppConstants.adminUserKey),
          ]
        : [
            _safeDelete(_mustChangeKey),
            _safeDelete(AppConstants.tokenKey),
            _safeDelete(AppConstants.refreshTokenKey),
            _safeDelete(AppConstants.userKey),
          ]);
  }

  /// Thoát impersonate: quay về phiên system admin (phiên công ty thật trong kho không bị đụng tới).
  Future<void> logoutCompany() async {
    _currentUser = _adminUser; // restore sysadmin
    _adminUser = null;
    _currentRefreshToken = null;

    notifyListeners();
  }

  // =========================================================
  // TOKEN HELPERS
  // =========================================================

  Future<bool> isLoggedIn() async {
    final token = await _safeRead(
      AppConstants.tokenKey,
    );

    return token != null;
  }

  Future<bool> isAdminLoggedIn() async {
    final token = await _safeRead(
      AppConstants.adminTokenKey,
    );

    return token != null;
  }

  Future<String?> getToken() {
    return _safeRead(
      AppConstants.tokenKey,
    );
  }

  Future<String?> getAdminToken() {
    return _safeRead(
      AppConstants.adminTokenKey,
    );
  }
}
