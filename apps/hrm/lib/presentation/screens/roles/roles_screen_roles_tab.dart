part of 'roles_screen.dart';

class _RolesTab extends StatefulWidget {
  const _RolesTab();

  @override
  State<_RolesTab> createState() => _RolesTabState();
}

class _RolesTabState extends State<_RolesTab> {
  List<AppRole> _roles = [];
  List<AppPermission> _allPermissions = [];
  List<DepartmentFlat> _allDepts = [];
  final TextEditingController _searchCtrl = TextEditingController();
  String _query = '';
  int? _deptFilterId;
  bool _loading = true;
  String? _error;
  int _page = 0;
  int _pageSize = 20;

  @override
  void initState() {
    super.initState();
    _load();
    _searchCtrl.addListener(() {
      final q = foldSearchText(_searchCtrl.text);
      if (q != _query) {
        setState(() => _query = q);
      }
    });
  }

  @override
  void dispose() {
    _searchCtrl.dispose();
    super.dispose();
  }

  Future<void> _load() async {
    setState(() {
      _loading = true;
      _error = null;
    });
    try {
      final results = await Future.wait([
        ApiService.instance.get<List<AppRole>>(
          '/roles',
          (data) => (data as List)
              .map((e) => AppRole.fromJson(e as Map<String, dynamic>))
              .toList(),
        ),
        ApiService.instance.get<List<AppPermission>>(
          '/roles/permissions',
          (data) => (data as List)
              .map((e) => AppPermission.fromJson(e as Map<String, dynamic>))
              .toList(),
        ),
      ]);
      if (mounted) {
        setState(() {
          _roles = results[0] as List<AppRole>;
          _allPermissions = results[1] as List<AppPermission>;
          _loading = false;
        });
      }
    } catch (e) {
      if (mounted) {
        setState(() {
          _error = serverMsg(e);
          _loading = false;
        });
      }
    }
    // Load departments separately — failure does not block role list
    try {
      final depts =
          await DepartmentService.instance.getFlat(permission: 'ROLE_MANAGE');
      if (mounted) setState(() => _allDepts = depts);
    } catch (_) {}
  }

  Future<void> _openEditDialog({AppRole? role}) async {
    final saved = await _showInstantDialog<bool>(
      context,
      (_) => _RoleEditDialog(
        role: role,
        allPermissions: _allPermissions,
        allDepartments: _allDepts,
      ),
    );
    if (saved == true) _load();
  }

  Future<void> _delete(AppRole role) async {
    final s = AppLocalizations.of(context);
    final ok = await _showInstantDialog<bool>(
      context,
      (ctx) => AlertDialog(
        title: Text(s.deleteRoleTitle),
        content: Text(s.deleteRolePrompt(role.name)),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(ctx, false),
            child: Text(s.cancel),
          ),
          FilledButton(
            style: FilledButton.styleFrom(backgroundColor: AppTheme.error),
            onPressed: () => Navigator.pop(ctx, true),
            child: Text(s.delete),
          ),
        ],
      ),
    );
    if (ok != true) return;
    try {
      await ApiService.instance.delete('/roles/${role.id}');
      _load();
    } catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(
              content: Text(serverMsg(e)), backgroundColor: AppTheme.error),
        );
      }
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final deptScopeIds = _expandedDepartmentScopeIds(_allDepts, _deptFilterId);
    final filtered = _roles.where((r) {
      final matchesDept = _deptFilterId == null
          ? true
          : (_deptFilterId == 0
              ? r.roleViewAllCompany
              : (!r.roleViewAllCompany &&
                  r.roleViewDepartmentId != null &&
                  deptScopeIds.contains(r.roleViewDepartmentId!)));
      if (!matchesDept) return false;
      if (_query.isEmpty) return true;
      final byName = foldSearchText(r.name).contains(_query);
      final byDesc = foldSearchText(r.description ?? '').contains(_query);
      final byPerm =
          r.permissions.any((p) => foldSearchText(p.code).contains(_query));
      return byName || byDesc || byPerm;
    }).toList();
    if (_loading) return const Center(child: CircularProgressIndicator());
    if (_error != null) {
      return Center(
        child: Column(mainAxisSize: MainAxisSize.min, children: [
          Text(_error!, style: const TextStyle(color: AppTheme.error)),
          const SizedBox(height: 12),
          OutlinedButton(onPressed: _load, child: Text(s.retry)),
        ]),
      );
    }

    return Column(
      children: [
        Padding(
          padding: const EdgeInsets.fromLTRB(16, 12, 16, 12),
          child: LayoutBuilder(
            builder: (context, constraints) {
              final isMobile = constraints.maxWidth < 600;
              final searchField = SearchTextField(
                controller: _searchCtrl,
                onChanged: (_) => setState(() {}),
                onClear: () => setState(() {}),
              );
              final deptField = DepartmentPickerField(
                departments: _allDepts,
                value: _deptFilterId == 0 ? null : _deptFilterId,
                allowAll: true,
                allLabel: _deptFilterId == 0 ? s.scopeCompanyLabel : s.all,
                label: s.department,
                compact: true,
                onChanged: (v) => setState(() => _deptFilterId = v),
              );
              final addBtn = PermissionGuard(
                permission: 'ROLE_MANAGE',
                child: FilledButton.icon(
                  onPressed: () => _openEditDialog(),
                  icon: const Icon(Icons.add),
                  label: Text(s.addRole),
                ),
              );
              if (isMobile) {
                return Column(
                  crossAxisAlignment: CrossAxisAlignment.stretch,
                  children: [
                    searchField,
                    const SizedBox(height: 12),
                    Row(
                      children: [
                        Expanded(child: deptField),
                        const SizedBox(width: 8),
                        addBtn,
                      ],
                    ),
                  ],
                );
              }
              return Row(
                children: [
                  Expanded(child: searchField),
                  const SizedBox(width: 8),
                  deptField,
                  const SizedBox(width: 8),
                  addBtn,
                ],
              );
            },
          ),
        ),
        Expanded(
          child: filtered.isEmpty
              ? EmptyState(
                  icon: Icons.admin_panel_settings_outlined,
                  message: _roles.isEmpty ? s.noRolesYet : s.noResults,
                )
              : RefreshIndicator(
                  onRefresh: _load,
                  child: ListView.separated(
                    padding: const EdgeInsets.fromLTRB(16, 16, 16, 8),
                    itemCount: _pageSize.clamp(0, filtered.length - _page * _pageSize),
                    separatorBuilder: (_, __) => const SizedBox(height: 8),
                    itemBuilder: (_, i) {
                      final r = filtered[_page * _pageSize + i];
                      return _RoleCard(
                        role: r,
                        visiblePermissionCodes: _allPermissions.isEmpty
                            ? null
                            : {for (final p in _allPermissions) p.code},
                        onTap: r.isSystem
                            ? () => ScaffoldMessenger.of(context).showSnackBar(
                                SnackBar(content: Text(s.roleSystemLocked)))
                            : () => _openEditDialog(role: r),
                        onDelete: () => _delete(r),
                      );
                    },
                  ),
                ),
        ),
        PaginationBar(
          total: filtered.length,
          page: _page,
          pageSize: _pageSize,
          onPageSizeChanged: (v) => setState(() { _pageSize = v; _page = 0; }),
          onPrev: _page > 0 ? () => setState(() => _page--) : null,
          onNext: (_page + 1) * _pageSize < filtered.length ? () => setState(() => _page++) : null,
        ),
      ],
    );
  }
}

class _RoleCard extends StatelessWidget {
  final AppRole role;
  /// Mã quyền đang hiện ở màn Phân quyền (đã bỏ quyền của tính năng công ty bị tắt); null = đếm hết.
  final Set<String>? visiblePermissionCodes;
  final VoidCallback onTap;
  final VoidCallback onDelete;

  const _RoleCard({
    required this.role,
    this.visiblePermissionCodes,
    required this.onTap,
    required this.onDelete,
  });

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    return Card(
      child: InkWell(
        onTap: onTap,
        borderRadius: BorderRadius.circular(12),
        child: Padding(
          padding: const EdgeInsets.all(14),
          child: Row(
            children: [
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Row(
                      children: [
                        Text(
                          role.name,
                          style: const TextStyle(
                              fontWeight: FontWeight.w600, fontSize: 15),
                        ),
                        if (role.isSystem) ...[
                          const SizedBox(width: 8),
                          Icon(Icons.lock_outline, size: 14, color: AppTheme.textSecondary),
                          const SizedBox(width: 4),
                          Text(s.roleSystemBadge,
                              style: TextStyle(fontSize: 11, color: AppTheme.textSecondary)),
                        ],
                        if (role.isDefault) ...[
                          const SizedBox(width: 8),
                          Container(
                            padding: const EdgeInsets.symmetric(
                                horizontal: 6, vertical: 2),
                            decoration: BoxDecoration(
                              color: AppTheme.primary.withValues(alpha: 0.1),
                              borderRadius: BorderRadius.circular(4),
                            ),
                            child: Text(
                              s.defaultLabel,
                              style: const TextStyle(
                                  fontSize: 11,
                                  color: AppTheme.primary,
                                  fontWeight: FontWeight.w500),
                            ),
                          ),
                        ],
                      ],
                    ),
                    if (role.description != null &&
                        role.description!.isNotEmpty) ...[
                      const SizedBox(height: 2),
                      Text(
                        role.description!,
                        style: TextStyle(
                            fontSize: 12, color: AppTheme.textSecondary),
                      ),
                    ],
                    const SizedBox(height: 4),
                    Text(
                      '${visiblePermissionCodes == null ? role.permissions.length : role.permissions.where((p) => visiblePermissionCodes!.contains(p.code)).length} ${s.permissionsLabel}',
                      style: TextStyle(
                          fontSize: 12, color: AppTheme.textSecondary),
                    ),
                  ],
                ),
              ),
              PermissionGuard(
                permission: 'ROLE_MANAGE',
                child: role.isSystem
                    ? const SizedBox(width: 40)
                    : IconButton(
                        icon: const Icon(Icons.edit_outlined, size: 18),
                        tooltip: AppLocalizations.of(context).edit,
                        onPressed: onTap,
                      ),
              ),
              PermissionGuard(
                permission: 'ROLE_MANAGE',
                child: (role.isDefault || role.isSystem)
                    ? const SizedBox(width: 40)
                    : IconButton(
                        icon: const Icon(Icons.delete_outline,
                            size: 18, color: AppTheme.error),
                        tooltip: AppLocalizations.of(context).delete,
                        onPressed: onDelete,
                      ),
              ),
            ],
          ),
        ),
      ),
    );
  }
}

// ── Role Edit Dialog ──────────────────────────────────────────────────────────

class _RoleEditDialog extends StatefulWidget {
  final AppRole? role;
  final List<AppPermission> allPermissions;
  final List<DepartmentFlat> allDepartments;

  const _RoleEditDialog({
    this.role,
    required this.allPermissions,
    required this.allDepartments,
  });

  @override
  State<_RoleEditDialog> createState() => _RoleEditDialogState();
}

class _RoleEditDialogState extends State<_RoleEditDialog> {
  final _nameCtrl = TextEditingController();
  final _descCtrl = TextEditingController();
  final Set<String> _selected = {};
  bool _roleViewAllCompany = true;
  int? _roleViewDepartmentId;
  // permCode → set of deptIds (empty = unrestricted / all company)
  Map<String, Set<int>> _deptScopes = {};
  bool _saving = false;

  void _togglePermission(AppPermission perm, bool enabled) {
    if (enabled) {
      _selected.add(perm.code);
      var reqCode = perm.requiredRule;
      while (reqCode != null) {
        _selected.add(reqCode);
        final reqPerm = widget.allPermissions.where((p) => p.code == reqCode).firstOrNull;
        reqCode = reqPerm?.requiredRule;
      }
      return;
    }
    _selected.remove(perm.code);
    _deptScopes.remove(perm.code);
    _disableDependents(perm.code);
  }

  void _disableDependents(String code) {
    for (final p in widget.allPermissions) {
      if (p.requiredRule == code && _selected.contains(p.code)) {
        _selected.remove(p.code);
        _deptScopes.remove(p.code);
        _disableDependents(p.code);
      }
    }
  }

  @override
  void initState() {
    super.initState();
    if (widget.role != null) {
      _nameCtrl.text = widget.role!.name;
      _descCtrl.text = widget.role!.description ?? '';
      _roleViewAllCompany = widget.role!.roleViewAllCompany;
      _roleViewDepartmentId = widget.role!.roleViewDepartmentId;
      _selected.addAll(widget.role!.permissions.map((p) => p.code));
      _loadDeptScopes();
    }
  }

  Future<void> _loadDeptScopes() async {
    try {
      final raw = await ApiService.instance.get<Map<String, dynamic>>(
        '/roles/${widget.role!.id}/dept-scopes',
        (d) => d as Map<String, dynamic>,
      );
      if (mounted) {
        setState(() {
          _deptScopes = raw.map((k, v) => MapEntry(
                k,
                (v as List).map((e) => (e as num).toInt()).toSet(),
              ));
        });
      }
    } catch (_) {}
  }

  @override
  void dispose() {
    _nameCtrl.dispose();
    _descCtrl.dispose();
    super.dispose();
  }

  String _moduleLabel(AppLocalizations s, String module) => permissionModuleLabel(s, module);

  String? _permUiHint(AppLocalizations s, String code) => permissionUiHint(s, code);

  String _permissionDescription(AppLocalizations s, AppPermission perm) =>
      permissionDescription(s, perm.code, perm.description);

  String _scopeLabel(AppLocalizations s, String permCode) {
    final ids = _deptScopes[permCode];
    if (ids == null || ids.isEmpty) return s.scopeCompanyLabel;
    if (ids.length == 1 && ids.contains(_scopeSelfOnlyMarker)) {
      return s.scopeSelfLabel;
    }
    if (ids.length == 1 && ids.contains(_scopeMyDeptOnlyMarker)) {
      return s.scopeMyDepartmentLabel;
    }
    if (ids.length == 1 && ids.contains(_scopeMyDeptAndDescMarker)) {
      return s.scopeMyDepartmentAndBelowLabel;
    }
    if (ids.contains(_scopeSelfOnlyMarker)) {
      return s.scopeSelfPlusDepartments(ids.length - 1);
    }
    if (ids.length == 1) {
      final dept =
          widget.allDepartments.where((d) => d.id == ids.first).firstOrNull;
      return dept?.name ?? s.scopeOneDepartment;
    }
    return s.scopeDepartments(ids.length);
  }

  Future<void> _showDeptPicker(
    String permCode,
    String permDesc, {
    bool allowSelfOnly = false,
  }) async {
    final initial = Set<int>.from(_deptScopes[permCode] ?? {});
    final result = await _showInstantDialog<Set<int>>(
      context,
      (_) => _DeptScopeDialog(
        permDescription: permDesc,
        departments: widget.allDepartments,
        initial: initial,
        allowSelfOnly: allowSelfOnly,
        allowMyDepartmentPresets:
            AuthService.instance.currentUser?.employeeId != null,
      ),
    );
    if (result != null) {
      setState(() {
        if (result.isEmpty) {
          _deptScopes.remove(permCode);
        } else {
          _deptScopes[permCode] = result;
        }
      });
    }
  }

  Future<void> _save() async {
    final s = AppLocalizations.of(context);
    if (_nameCtrl.text.trim().isEmpty) {
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(
            content: Text(s.roleNameRequired), backgroundColor: AppTheme.error),
      );
      return;
    }
    if (!_roleViewAllCompany && _roleViewDepartmentId == null) {
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(
            content: Text(s.pleaseChooseDepartment),
            backgroundColor: AppTheme.error),
      );
      return;
    }
    setState(() => _saving = true);
    try {
      // Build dept scopes: only include checked, scopeable permissions
      final scopeBody = <String, List<int>>{};
      for (final code in _deptScopeablePerms) {
        if (_selected.contains(code)) {
          scopeBody[code] = (_deptScopes[code] ?? {}).toList();
        }
      }

      final body = {
        'name': _nameCtrl.text.trim(),
        'description': _descCtrl.text.trim(),
        'roleViewAllCompany': _roleViewAllCompany,
        'roleViewDepartmentId':
            _roleViewAllCompany ? null : _roleViewDepartmentId,
        'permissions': _selected.toList(),
        'deptScopes': scopeBody,
      };
      if (widget.role != null) {
        await ApiService.instance.put<Map<String, dynamic>>(
          '/roles/${widget.role!.id}',
          (data) => data as Map<String, dynamic>,
          body,
        );
      } else {
        await ApiService.instance.post<Map<String, dynamic>>(
          '/roles',
          (data) => data as Map<String, dynamic>,
          body,
        );
      }
      if (!mounted) return;
      final router = GoRouter.of(context);
      final oldPerms = AuthService.instance.currentUser?.permissions ?? {};
      Navigator.pop(context, true);

      // Refresh token to pick up role changes for the current user
      final refreshed = await AuthService.instance.refreshToken();
      if (refreshed) {
        final newPerms = AuthService.instance.currentUser?.permissions ?? {};
        if (!oldPerms.containsAll(newPerms) ||
            !newPerms.containsAll(oldPerms)) {
          router.go(AppRoutes.dashboard);
        }
      }
    } catch (e) {
      if (mounted) {
        setState(() => _saving = false);
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(
              content: Text(serverMsg(e)), backgroundColor: AppTheme.error),
        );
      }
    }
  }

  List<Widget> _buildPermTree(
    AppLocalizations s,
    Map<String, List<AppPermission>> childrenMap,
    AppPermission perm,
    int depth,
  ) {
    final isChecked = _selected.contains(perm.code);
    final canEnable = perm.requiredRule == null || _selected.contains(perm.requiredRule);
    final isScopeable = _deptScopeablePerms.contains(perm.code);
    final indent = depth * 20.0;
    final result = <Widget>[];

    result.add(Padding(
      padding: EdgeInsets.only(left: indent),
      child: CheckboxListTile(
        dense: true,
        contentPadding: EdgeInsets.zero,
        title: Text(_permissionDescription(s, perm),
            style: const TextStyle(fontSize: 13)),
        subtitle: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Text(perm.code,
                style: TextStyle(
                    fontSize: 11, color: AppTheme.textSecondary)),
            if (_permUiHint(s, perm.code) != null)
              Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
                const Padding(
                  padding: EdgeInsets.only(top: 2),
                  child: Icon(Icons.visibility_outlined,
                      size: 10, color: AppTheme.primary),
                ),
                const SizedBox(width: 3),
                Expanded(
                  child: Text(_permUiHint(s, perm.code)!,
                      style: const TextStyle(
                          fontSize: 11, color: AppTheme.primary)),
                ),
              ]),
          ],
        ),
        value: isChecked,
        onChanged: (!canEnable && !isChecked)
            ? null
            : (v) {
                if (v == null) return;
                setState(() => _togglePermission(perm, v));
              },
      ),
    ));

    if (isChecked && isScopeable) {
      result.add(Padding(
        padding: EdgeInsets.only(left: indent + 12, bottom: 6),
        child: ActionChip(
          avatar: Icon(
            Icons.domain_outlined,
            size: 14,
            color: (_deptScopes[perm.code]?.isNotEmpty ?? false)
                ? Colors.orange[700]
                : AppTheme.primary,
          ),
          label: Text(
            _scopeLabel(s, perm.code),
            style: TextStyle(
              fontSize: 11,
              color: (_deptScopes[perm.code]?.isNotEmpty ?? false)
                  ? Colors.orange[700]
                  : AppTheme.primary,
            ),
          ),
          backgroundColor: (_deptScopes[perm.code]?.isNotEmpty ?? false)
              ? Colors.orange.withValues(alpha: 0.08)
              : AppTheme.primary.withValues(alpha: 0.08),
          side: BorderSide(
            color: (_deptScopes[perm.code]?.isNotEmpty ?? false)
                ? Colors.orange.withValues(alpha: 0.4)
                : AppTheme.primary.withValues(alpha: 0.3),
          ),
          visualDensity: VisualDensity.compact,
          materialTapTargetSize: MaterialTapTargetSize.shrinkWrap,
          onPressed: () => _showDeptPicker(
            perm.code,
            perm.description,
            allowSelfOnly: _selfScopePerms.contains(perm.code),
          ),
        ),
      ));
    }

    for (final child in (childrenMap[perm.code] ?? [])) {
      result.addAll(_buildPermTree(s, childrenMap, child, depth + 1));
    }
    return result;
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final dialogHeight = MediaQuery.of(context).size.height * 0.95;
    final grouped = <String, List<AppPermission>>{};
    for (final p in widget.allPermissions) {
      grouped.putIfAbsent(p.module, () => []).add(p);
    }
    return AlertDialog(
      title: Text(widget.role != null ? s.editRole : s.addRole),
      content: SizedBox(
        width: 480,
        child: SingleChildScrollView(
          child: Column(
            mainAxisSize: MainAxisSize.min,
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              TextField(
                controller: _nameCtrl,
                decoration:
                    InputDecoration(labelText: s.roleNameLabel, isDense: true),
              ),
              const SizedBox(height: FormSpacing.field),
              TextField(
                controller: _descCtrl,
                decoration: InputDecoration(
                    labelText: s.descriptionLabel, isDense: true),
              ),
              const SizedBox(height: FormSpacing.field),
              DepartmentPickerField(
                departments: widget.allDepartments,
                value: _roleViewDepartmentId,
                label: s.department,
                allowAll: true,
                onChanged: (v) => setState(() {
                  _roleViewDepartmentId = v;
                  _roleViewAllCompany = v == null;
                }),
              ),
              const SizedBox(height: FormSpacing.section),
              Text(s.permissionsLabel,
                  style: TextStyle(
                      fontWeight: FontWeight.w600,
                      fontSize: 13,
                      color: AppTheme.textPrimary)),
              const SizedBox(height: 8),
              ...grouped.entries.toList().asMap().entries.map((groupEntry) {
                final index = groupEntry.key;
                final entry = groupEntry.value;
                final moduleName = _moduleLabel(s, entry.key);
                final permsInModule = entry.value;
                final moduleCodesSet =
                    permsInModule.map((p) => p.code).toSet();
                final childrenMap = <String, List<AppPermission>>{};
                for (final p in permsInModule) {
                  if (p.requiredRule != null &&
                      moduleCodesSet.contains(p.requiredRule)) {
                    childrenMap.putIfAbsent(p.requiredRule!, () => []).add(p);
                  }
                }
                final roots = permsInModule
                    .where((p) =>
                        p.requiredRule == null ||
                        !moduleCodesSet.contains(p.requiredRule))
                    .toList();
                return Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    if (index > 0)
                      Padding(
                        padding: const EdgeInsets.only(top: 8, bottom: 8),
                        child: Container(
                          height: 1,
                          color: AppTheme.textSecondary.withValues(alpha: 0.28),
                        ),
                      ),
                    Padding(
                      padding: const EdgeInsets.only(top: 8, bottom: 4),
                      child: Text(
                        moduleName,
                        style: const TextStyle(
                            fontSize: 12,
                            fontWeight: FontWeight.w600,
                            color: AppTheme.primary),
                      ),
                    ),
                    ...roots.expand(
                        (perm) => _buildPermTree(s, childrenMap, perm, 0)),
                  ],
                );
              }),
            ],
          ),
        ),
      ),
      actions: [
        TextButton(
          onPressed: _saving ? null : () => Navigator.pop(context, false),
          child: Text(s.cancel),
        ),
        FilledButton(
          onPressed: _saving ? null : _save,
          child: _saving
              ? const SizedBox(
                  width: 18,
                  height: 18,
                  child: CircularProgressIndicator(
                      strokeWidth: 2, color: Colors.white))
              : Text(s.save),
        ),
      ],
    );
  }
}

// ── Users Tab ─────────────────────────────────────────────────────────────────
