import 'package:bosskin_core/l10n/core_localizations.dart';

/// Nhãn module (V74); module mới chưa có bản dịch thì hiện mã.
String appModuleLabel(CoreLocalizations s, String id) => switch (id) {
      'HRM' => s.appModuleHrm,
      'SALES' => s.appModuleSales,
      'WAREHOUSE' => s.appModuleWarehouse,
      'ACCOUNTING' => s.appModuleAccounting,
      _ => id,
    };
