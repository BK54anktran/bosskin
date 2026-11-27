import 'package:flutter/foundation.dart';

import 'package:bosskin_core/data/services/auth_service.dart';
import '../models/custom_table.dart';
import '../repositories/custom_table_repository.dart';

/// Các bảng dữ liệu tuỳ biến hiện ở menu của người dùng (nhóm "Dữ liệu"). Nạp sau đăng nhập; lỗi mạng → không hiện, không chặn giao diện.
class CustomTableMenuService extends ChangeNotifier {
  CustomTableMenuService._();
  static final CustomTableMenuService instance = CustomTableMenuService._();

  final _repo = CustomTableRepository();
  List<CtMenuItem> _items = const [];

  List<CtMenuItem> get items => _items;

  Future<void> refresh() async {
    final user = AuthService.instance.currentUser;
    var next = const <CtMenuItem>[];
    if (user != null && !user.isSystemAdmin && user.hasFeature('CUSTOM_TABLE')) {
      try {
        next = await _repo.menu();
      } catch (_) {
        next = const [];
      }
    }
    if (_sameAs(next)) return;
    _items = next;
    notifyListeners();
  }

  bool _sameAs(List<CtMenuItem> other) {
    if (other.length != _items.length) return false;
    for (var i = 0; i < other.length; i++) {
      if (other[i].code != _items[i].code || other[i].name != _items[i].name || other[i].icon != _items[i].icon) return false;
    }
    return true;
  }
}
