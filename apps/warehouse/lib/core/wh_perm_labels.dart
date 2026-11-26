import '../l10n/warehouse_localizations.dart';

/// Nhóm quyền hiện ở màn Phân quyền của app Kho (thứ tự hiện). Quyền của module khác giữ nguyên khi lưu, không hiện ở đây.
const whPermGroups = <(String, List<String>)>[
  ('warehouse', ['WAREHOUSE_VIEW', 'WAREHOUSE_EDIT', 'WAREHOUSE_POST', 'WAREHOUSE_MANAGE', 'WAREHOUSE_COST_VIEW', 'WAREHOUSE_ALL_WAREHOUSES']),
  ('system', ['ROLE_VIEW', 'ROLE_MANAGE', 'USER_MANAGE', 'EXCEL_EXPORT', 'EXCEL_IMPORT']),
];

String whPermGroupLabel(WarehouseLocalizations s, String group) => group == 'warehouse' ? s.whPermGroupWarehouse : s.whPermGroupSystem;

String whPermLabel(WarehouseLocalizations s, String code) => switch (code) {
      'WAREHOUSE_VIEW' => s.whPerm_WAREHOUSE_VIEW,
      'WAREHOUSE_EDIT' => s.whPerm_WAREHOUSE_EDIT,
      'WAREHOUSE_POST' => s.whPerm_WAREHOUSE_POST,
      'WAREHOUSE_MANAGE' => s.whPerm_WAREHOUSE_MANAGE,
      'WAREHOUSE_COST_VIEW' => s.whPerm_WAREHOUSE_COST_VIEW,
      'WAREHOUSE_ALL_WAREHOUSES' => s.whPerm_WAREHOUSE_ALL_WAREHOUSES,
      'ROLE_VIEW' => s.whPerm_ROLE_VIEW,
      'ROLE_MANAGE' => s.whPerm_ROLE_MANAGE,
      'USER_MANAGE' => s.whPerm_USER_MANAGE,
      'EXCEL_EXPORT' => s.whPerm_EXCEL_EXPORT,
      'EXCEL_IMPORT' => s.whPerm_EXCEL_IMPORT,
      _ => code,
    };
