import 'dart:typed_data';

import 'package:bosskin/l10n/app_localizations.dart';

import 'package:dio/dio.dart';
import 'package:flutter/material.dart';
import 'package:intl/intl.dart';
import 'package:bosskin_core/core/utils/file_saver_utils.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import 'package:bosskin/core/utils/permission_labels.dart';
import 'package:bosskin_core/core/utils/text_utils.dart';
import 'package:go_router/go_router.dart';
import 'package:bosskin_core/core/constants/app_constants.dart';
import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/data/models/app_user.dart';
import 'package:bosskin_core/data/models/department_model.dart';
import 'package:bosskin_core/data/models/role.dart';
import 'package:bosskin_core/data/services/api_service.dart';
import 'package:bosskin_core/data/services/auth_service.dart';
import 'package:bosskin_core/data/services/department_service.dart';
import '../../widgets/department_picker_field.dart';
import 'package:bosskin_core/presentation/widgets/permission_guard.dart';
import '../../widgets/reset_password_flow.dart';
import 'package:bosskin_core/presentation/widgets/empty_state.dart';
import 'package:bosskin_core/presentation/widgets/pagination_bar.dart';
import 'package:bosskin_core/presentation/widgets/search_text_field.dart';
import 'package:bosskin_core/core/utils/company_currency_utils.dart';
import 'package:bosskin_core/presentation/widgets/form_column.dart';

part 'roles_screen_roles_tab.dart';
part 'roles_screen_users_tab.dart';
part 'roles_screen_user_dialogs.dart';

Future<T?> _showInstantDialog<T>(BuildContext context, WidgetBuilder builder,
    {bool dismissible = true}) {
  return showGeneralDialog<T>(
    context: context,
    pageBuilder: (ctx, _, __) => builder(ctx),
    transitionDuration: Duration.zero,
    barrierDismissible: dismissible,
    barrierLabel: '',
    barrierColor: Colors.black54,
  );
}

Future<T?> _showInstantSheet<T>(BuildContext context, WidgetBuilder builder) {
  return showModalBottomSheet<T>(
    context: context,
    isScrollControlled: true,
    shape: const RoundedRectangleBorder(
      borderRadius: BorderRadius.vertical(top: Radius.circular(16)),
    ),
    builder: builder,
  );
}

// Only VIEW permissions support per-department scoping;
// write/manage permissions are bounded by their corresponding VIEW scope
const _deptScopeablePerms = {
  'EMPLOYEE_VIEW',
  'DEPARTMENT_VIEW',
  'ATTENDANCE_VIEW',
  'SHIFT_VIEW',
  'PAYROLL_VIEW',
  'LEAVE_VIEW',
  'ROLE_VIEW',
  'USER_MANAGE',
  'WORKFLOW_VIEW',
  'TIMECLOCK_VIEW',
  'KPI_VIEW',
  'PIECE_VIEW',
  'CUSTOM_TABLE_VIEW',
};

const _selfScopePerms = {
  'ATTENDANCE_VIEW',
  'PAYROLL_VIEW',
  'SHIFT_VIEW',
  'EMPLOYEE_VIEW',
  'LEAVE_VIEW',
};

const int _scopeSelfOnlyMarker = -1;
const int _scopeMyDeptOnlyMarker = -2;
const int _scopeMyDeptAndDescMarker = -3;

Widget _deptOptionLabel(DepartmentFlat d) {
  return Padding(
    padding: EdgeInsets.only(left: d.level > 0 ? d.level * 18.0 : 0),
    child: Row(
      mainAxisSize: MainAxisSize.max,
      children: [
        if (d.level > 0) ...[
          Text(
            '+',
            style: TextStyle(
              fontSize: 16,
              fontWeight: FontWeight.w800,
              color: AppTheme.textSecondary,
            ),
          ),
          const SizedBox(width: 4),
        ],
        Expanded(
          child: Text(
            '${d.name} (${d.code})',
            maxLines: 1,
            softWrap: false,
            overflow: TextOverflow.ellipsis,
          ),
        ),
      ],
    ),
  );
}

Set<int> _expandedDepartmentScopeIds(
  List<DepartmentFlat> departments,
  int? rootDeptId,
) {
  if (rootDeptId == null) return <int>{};
  final childrenByParent = <int, List<int>>{};
  for (final d in departments) {
    final parentId = d.parentId;
    if (parentId == null) continue;
    childrenByParent.putIfAbsent(parentId, () => <int>[]).add(d.id);
  }
  final result = <int>{rootDeptId};
  final queue = <int>[rootDeptId];
  var index = 0;
  while (index < queue.length) {
    final current = queue[index++];
    for (final child in childrenByParent[current] ?? const <int>[]) {
      if (result.add(child)) queue.add(child);
    }
  }
  return result;
}

class RolesScreen extends StatefulWidget {
  const RolesScreen({super.key});

  @override
  State<RolesScreen> createState() => _RolesScreenState();
}

class _RolesScreenState extends State<RolesScreen>
    with SingleTickerProviderStateMixin {
  late final TabController _tabController;

  @override
  void initState() {
    super.initState();
    _tabController = TabController(length: 2, vsync: this, animationDuration: Duration.zero);
  }

  @override
  void dispose() {
    _tabController.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    return Column(
      children: [
        Container(
          color: AppTheme.background,
          child: TabBar(
            controller: _tabController,
            labelColor: AppTheme.primary,
            unselectedLabelColor: AppTheme.textSecondary,
            indicatorColor: AppTheme.primary,
            tabs: [
              Tab(text: s.roles),
              Tab(text: s.user),
            ],
          ),
        ),
        Expanded(
          child: TabBarView(
            controller: _tabController,
            physics: const NeverScrollableScrollPhysics(),
            children: const [
              _RolesTab(),
              _UsersTab(),
            ],
          ),
        ),
      ],
    );
  }
}

// ── Roles Tab ─────────────────────────────────────────────────────────────────
