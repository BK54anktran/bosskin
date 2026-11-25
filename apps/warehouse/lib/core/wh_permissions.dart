import 'package:bosskin_core/data/services/auth_service.dart';

/// Mã quyền của module Kho (khớp WarehouseFeatureModule ở backend).
class WhPerm {
  static const view = 'WAREHOUSE_VIEW';
  static const edit = 'WAREHOUSE_EDIT';
  static const post = 'WAREHOUSE_POST';
  static const manage = 'WAREHOUSE_MANAGE';
  static const costView = 'WAREHOUSE_COST_VIEW';
  static const allWarehouses = 'WAREHOUSE_ALL_WAREHOUSES';

  static bool can(String perm) => AuthService.instance.currentUser?.can(perm) ?? false;
  static bool get canView => can(view);
  static bool get canEdit => canView && can(edit);
  static bool get canPost => canView && can(post);
  static bool get canManage => canView && can(manage);
  static bool get canSeeCost => canView && can(costView);
}
