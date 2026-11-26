import 'package:bosskin_core/data/services/auth_service.dart';
import 'package:flutter/foundation.dart';
import 'package:shared_preferences/shared_preferences.dart';

import '../data/wh_api.dart';
import '../presentation/widgets/wh_ui.dart';
import 'wh_permissions.dart';

/// Bộ lọc kho dùng chung cho mọi màn hình (hiện ở thanh trên): [selected] null = tất cả kho người dùng được thấy.
/// Danh sách kho do API trả theo quyền (xem mọi kho, hoặc chỉ kho được gán) nên người chỉ được gán một kho thì chỉ có kho đó.
class WhScope extends ChangeNotifier {
  static final WhScope instance = WhScope._();
  WhScope._() {
    AuthService.instance.addListener(_onAuth);
  }

  List<Map<String, dynamic>> _warehouses = [];
  int? _selected;
  bool _loading = false;
  String? _loadedFor;

  List<Map<String, dynamic>> get warehouses => _warehouses;
  int? get selected => _selected;

  /// Chỉ có đúng một kho để chọn (người được gán một kho): không có lựa chọn "Tất cả kho".
  bool get single => _warehouses.length == 1 && !WhPerm.can(WhPerm.allWarehouses);

  String _key() => 'wh_scope_${AuthService.instance.currentUser?.email ?? ''}';

  void _onAuth() {
    final who = AuthService.instance.currentUser?.email;
    if (who == null) {
      _warehouses = [];
      _selected = null;
      _loadedFor = null;
      notifyListeners();
    }
  }

  /// Tải danh sách kho (một lần cho mỗi tài khoản) và khôi phục lựa chọn đã lưu.
  Future<void> ensureLoaded() async {
    final who = AuthService.instance.currentUser?.email;
    if (who == null || _loading || _loadedFor == who) return;
    _loading = true;
    try {
      final m = Map<String, dynamic>.from(await WhApi.get('/warehouses', query: {'size': 200, 'active': true}) as Map);
      _warehouses = m.maps('content');
      final saved = (await SharedPreferences.getInstance()).getInt(_key());
      _selected = _warehouses.any((w) => w.integer('id') == saved) ? saved : null;
      if (single) _selected = _warehouses.first.integer('id');
      _loadedFor = who;
    } catch (_) {
      // không chặn màn hình khi không tải được danh sách kho
    } finally {
      _loading = false;
      notifyListeners();
    }
  }

  Future<void> select(int? id) async {
    if (_selected == id) return;
    _selected = id;
    notifyListeners();
    try {
      final p = await SharedPreferences.getInstance();
      id == null ? await p.remove(_key()) : await p.setInt(_key(), id);
    } catch (_) {}
  }

  /// Tải lại danh sách kho (sau khi thêm / sửa kho hoặc đổi người được gán).
  Future<void> reload() async {
    _loadedFor = null;
    await ensureLoaded();
  }

  Map<String, dynamic>? get selectedWarehouse {
    for (final w in _warehouses) {
      if (w.integer('id') == _selected) return w;
    }
    return null;
  }
}
