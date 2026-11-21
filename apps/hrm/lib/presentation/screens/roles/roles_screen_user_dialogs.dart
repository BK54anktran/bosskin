part of 'roles_screen.dart';

class _UserRoleDialog extends StatefulWidget {
  final AppUser user;
  final List<AppRole> allRoles;
  final List<AppPermission> allPermissions;
  final List<DepartmentFlat> allDepartments;

  const _UserRoleDialog({
    required this.user,
    required this.allRoles,
    required this.allPermissions,
    required this.allDepartments,
  });

  @override
  State<_UserRoleDialog> createState() => _UserRoleDialogState();
}

class _UserRoleDialogState extends State<_UserRoleDialog>
    with SingleTickerProviderStateMixin {
  late final TabController _tab;
  late final Set<int> _selectedRoles;
  late final Set<String> _selectedPerms;
  // permCode → set of deptIds (empty = unrestricted / all company)
  Map<String, Set<int>> _deptScopes = {};
  bool _saving = false;

  String? _viewCodeForModule(String module) {
    for (final p in widget.allPermissions) {
      if (p.module == module && p.code.endsWith('_VIEW')) {
        return p.code;
      }
    }
    return null;
  }

  void _togglePermission(AppPermission perm, bool enabled) {
    final viewCode = _viewCodeForModule(perm.module);
    final isViewPermission = viewCode != null && perm.code == viewCode;

    if (enabled) {
      _selectedPerms.add(perm.code);
      if (viewCode != null) _selectedPerms.add(viewCode);
      return;
    }

    _selectedPerms.remove(perm.code);
    _deptScopes.remove(perm.code);

    if (isViewPermission) {
      final moduleCodes = widget.allPermissions
          .where((p) => p.module == perm.module)
          .map((p) => p.code)
          .toSet();
      _selectedPerms.removeAll(moduleCodes);
      _deptScopes.removeWhere((k, _) => moduleCodes.contains(k));
    }
  }

  @override
  void initState() {
    super.initState();
    _tab = TabController(length: 2, vsync: this, animationDuration: Duration.zero);
    _selectedRoles = widget.user.roles.map((r) => r.id).toSet();
    _selectedPerms = widget.user.directPermissions.toSet();
    _loadDeptScopes();
  }

  Future<void> _loadDeptScopes() async {
    try {
      final raw = await ApiService.instance.get<Map<String, dynamic>>(
        '/users/${widget.user.id}/dept-scopes',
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
    } catch (_) {
      // Silently ignore — defaults to empty (all company)
    }
  }

  @override
  void dispose() {
    _tab.dispose();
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
    setState(() => _saving = true);
    try {
      // Build dept scopes: only include checked, scopeable permissions
      final scopeBody = <String, List<int>>{};
      for (final code in _deptScopeablePerms) {
        if (_selectedPerms.contains(code)) {
          scopeBody[code] = (_deptScopes[code] ?? {}).toList();
        }
      }

      await Future.wait([
        ApiService.instance.put<Map<String, dynamic>>(
          '/users/${widget.user.id}/roles',
          (d) => d as Map<String, dynamic>,
          {'roleIds': _selectedRoles.toList()},
        ),
        ApiService.instance.put<Map<String, dynamic>>(
          '/users/${widget.user.id}/permissions',
          (d) => d as Map<String, dynamic>,
          {'permissionCodes': _selectedPerms.toList()},
        ),
        ApiService.instance.put<void>(
          '/users/${widget.user.id}/dept-scopes',
          (_) {},
          scopeBody,
        ),
      ]);

      if (!mounted) return;

      final currentUser = AuthService.instance.currentUser;
      final isSelf =
          currentUser != null && currentUser.email == widget.user.email;

      final router = GoRouter.of(context);
      Navigator.pop(context, true);

      if (isSelf) {
        final permByCode = {
          for (final p in widget.allPermissions) p.code: p,
        };
        final directModules = _selectedPerms
            .map((code) => permByCode[code]?.module)
            .whereType<String>()
            .toSet();
        final rolePerms = widget.allRoles
            .where((r) => _selectedRoles.contains(r.id))
            .expand((r) => r.permissions)
            .where((p) => !directModules.contains(p.module))
            .map((p) => p.code)
            .toSet();
        final effective = {...rolePerms, ..._selectedPerms};
        // Convert deptScopes: Set<int> → List<int>
        final scopesForAuth = _deptScopes.map(
          (k, v) => MapEntry(k, v.toList()),
        );
        AuthService.instance
            .applyPermissions(effective, deptScopes: scopesForAuth);
        router.go(AppRoutes.dashboard);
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

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final dialogHeight = MediaQuery.of(context).size.height * 0.85;
    final grouped = <String, List<AppPermission>>{};
    for (final p in widget.allPermissions) {
      grouped.putIfAbsent(p.module, () => []).add(p);
    }

    return Padding(
      padding:
          EdgeInsets.only(bottom: MediaQuery.of(context).viewInsets.bottom),
      child: Container(
        width: 640,
        height: dialogHeight,
        constraints: BoxConstraints(maxHeight: dialogHeight),
        padding: const EdgeInsets.fromLTRB(20, 20, 20, 0),
        child: Column(
          mainAxisSize: MainAxisSize.max,
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            // Header
            Row(children: [
              CircleAvatar(
                radius: 20,
                backgroundColor: AppTheme.primary.withValues(alpha: 0.12),
                child: Text(
                  (widget.user.fullName ?? widget.user.email)[0].toUpperCase(),
                  style: const TextStyle(
                      color: AppTheme.primary, fontWeight: FontWeight.w600),
                ),
              ),
              const SizedBox(width: 12),
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(widget.user.fullName ?? widget.user.email,
                        style: const TextStyle(
                            fontWeight: FontWeight.w600, fontSize: 15)),
                    if (widget.user.fullName != null)
                      Text(widget.user.email,
                          style: TextStyle(
                              fontSize: 12, color: AppTheme.textSecondary)),
                  ],
                ),
              ),
              IconButton(
                  icon: const Icon(Icons.close),
                  onPressed: () => Navigator.pop(context, false)),
            ]),
            const SizedBox(height: 8),
            TabBar(
              controller: _tab,
              labelColor: AppTheme.primary,
              unselectedLabelColor: AppTheme.textSecondary,
              indicatorColor: AppTheme.primary,
              tabs: [
                Tab(text: s.roleGroupsTab),
                Tab(text: s.directPermissionsTab)
              ],
            ),
            Flexible(
              child: TabBarView(
                controller: _tab,
                physics: const NeverScrollableScrollPhysics(),
                children: [
                  // Tab 1: Roles
                  SingleChildScrollView(
                    padding: const EdgeInsets.symmetric(vertical: 4),
                    child: Column(
                      mainAxisSize: MainAxisSize.min,
                      children: widget.allRoles.map((role) {
                        return CheckboxListTile(
                          dense: true,
                          title: Text(role.name,
                              style: const TextStyle(fontSize: 14)),
                          subtitle: role.description != null
                              ? Text(role.description!,
                                  style: TextStyle(
                                      fontSize: 12,
                                      color: AppTheme.textSecondary))
                              : null,
                          value: _selectedRoles.contains(role.id),
                          onChanged: (v) => setState(() => v == true
                              ? _selectedRoles.add(role.id)
                              : _selectedRoles.remove(role.id)),
                        );
                      }).toList(),
                    ),
                  ),
                  // Tab 2: Direct permissions grouped by module
                  SingleChildScrollView(
                    padding: const EdgeInsets.symmetric(vertical: 4),
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: grouped.entries
                          .toList()
                          .asMap()
                          .entries
                          .map((groupEntry) {
                        final index = groupEntry.key;
                        final entry = groupEntry.value;
                        final moduleName = _moduleLabel(s, entry.key);
                        return Column(
                          crossAxisAlignment: CrossAxisAlignment.start,
                          children: [
                            if (index > 0)
                              Padding(
                                padding:
                                    const EdgeInsets.only(top: 8, bottom: 8),
                                child: Container(
                                  height: 1,
                                  color: AppTheme.textSecondary
                                      .withValues(alpha: 0.28),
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
                            ...entry.value.map((p) {
                              final isChecked = _selectedPerms.contains(p.code);
                              final isScopeable =
                                  _deptScopeablePerms.contains(p.code);
                              final viewCode = _viewCodeForModule(p.module);
                              final requiresView =
                                  viewCode != null && p.code != viewCode;
                              final canEnable = !requiresView ||
                                  _selectedPerms.contains(viewCode);
                              final hasScope =
                                  _deptScopes[p.code]?.isNotEmpty ?? false;
                              final showScopeChip =
                                  isScopeable && (isChecked || hasScope);
                              return Column(
                                crossAxisAlignment: CrossAxisAlignment.start,
                                mainAxisSize: MainAxisSize.min,
                                children: [
                                  CheckboxListTile(
                                    dense: true,
                                    contentPadding: EdgeInsets.zero,
                                    title: Text(_permissionDescription(s, p),
                                        style: const TextStyle(fontSize: 13)),
                                    subtitle: Column(
                                      crossAxisAlignment:
                                          CrossAxisAlignment.start,
                                      children: [
                                        Text(p.code,
                                            style: TextStyle(
                                                fontSize: 11,
                                                color: AppTheme.textSecondary)),
                                        if (_permUiHint(s, p.code) != null)
                                          Row(
                                              crossAxisAlignment:
                                                  CrossAxisAlignment.start,
                                              children: [
                                                const Padding(
                                                  padding:
                                                      EdgeInsets.only(top: 2),
                                                  child: Icon(
                                                      Icons.visibility_outlined,
                                                      size: 10,
                                                      color: AppTheme.primary),
                                                ),
                                                const SizedBox(width: 3),
                                                Expanded(
                                                  child: Text(
                                                      _permUiHint(s, p.code)!,
                                                      style: const TextStyle(
                                                          fontSize: 11,
                                                          color:
                                                              AppTheme.primary)),
                                                ),
                                              ]),
                                      ],
                                    ),
                                    value: isChecked,
                                    onChanged: (!canEnable && !isChecked)
                                        ? null
                                        : (v) {
                                            if (v == null) return;
                                            setState(
                                                () => _togglePermission(p, v));
                                          },
                                  ),
                                  // Dept scope chip — shown when checked and scopeable
                                  if (showScopeChip)
                                    Padding(
                                      padding: const EdgeInsets.only(
                                          left: 12, bottom: 6, right: 0),
                                      child: ActionChip(
                                        avatar: Icon(
                                          Icons.domain_outlined,
                                          size: 14,
                                          color: (_deptScopes[p.code]
                                                      ?.isNotEmpty ??
                                                  false)
                                              ? Colors.orange[700]
                                              : AppTheme.primary,
                                        ),
                                        label: Text(
                                          _scopeLabel(s, p.code),
                                          style: TextStyle(
                                            fontSize: 11,
                                            color: (_deptScopes[p.code]
                                                        ?.isNotEmpty ??
                                                    false)
                                                ? Colors.orange[700]
                                                : AppTheme.primary,
                                          ),
                                        ),
                                        backgroundColor:
                                            (_deptScopes[p.code]?.isNotEmpty ??
                                                    false)
                                                ? Colors.orange
                                                    .withValues(alpha: 0.08)
                                                : AppTheme.primary
                                                    .withValues(alpha: 0.08),
                                        side: BorderSide(
                                          color: (_deptScopes[p.code]
                                                      ?.isNotEmpty ??
                                                  false)
                                              ? Colors.orange
                                                  .withValues(alpha: 0.4)
                                              : AppTheme.primary
                                                  .withValues(alpha: 0.3),
                                        ),
                                        visualDensity: VisualDensity.compact,
                                        materialTapTargetSize:
                                            MaterialTapTargetSize.shrinkWrap,
                                        onPressed: () => _showDeptPicker(
                                          p.code,
                                          p.description,
                                          allowSelfOnly:
                                              _selfScopePerms.contains(p.code),
                                        ),
                                      ),
                                    ),
                                ],
                              );
                            }),
                          ],
                        );
                      }).toList(),
                    ),
                  ),
                ],
              ),
            ),
            const Divider(height: 12),
            Padding(
              padding: const EdgeInsets.only(bottom: 16),
              child: Row(
                mainAxisAlignment: MainAxisAlignment.end,
                children: [
                  TextButton(
                    onPressed:
                        _saving ? null : () => Navigator.pop(context, false),
                    child: Text(AppLocalizations.of(context).cancel),
                  ),
                  const SizedBox(width: 8),
                  FilledButton(
                    onPressed: _saving ? null : _save,
                    child: _saving
                        ? const SizedBox(
                            width: 18,
                            height: 18,
                            child: CircularProgressIndicator(
                                strokeWidth: 2, color: Colors.white))
                        : Text(AppLocalizations.of(context).save),
                  ),
                ],
              ),
            ),
          ],
        ),
      ),
    );
  }
}

// ── Dept Scope Dialog ─────────────────────────────────────────────────────────

class _DeptScopeDialog extends StatefulWidget {
  final String permDescription;
  final List<DepartmentFlat> departments;
  final Set<int> initial;
  final bool allowSelfOnly;
  final bool allowMyDepartmentPresets;

  const _DeptScopeDialog({
    required this.permDescription,
    required this.departments,
    required this.initial,
    required this.allowSelfOnly,
    required this.allowMyDepartmentPresets,
  });

  @override
  State<_DeptScopeDialog> createState() => _DeptScopeDialogState();
}

class _DeptScopeDialogState extends State<_DeptScopeDialog> {
  late Set<int> _selected;
  late bool _allCompany;
  late bool _selfOnly;
  late bool _myDeptOnly;
  late bool _myDeptAndDesc;
  late List<DepartmentFlat> _allDepts;
  late Map<int?, List<DepartmentFlat>> _childrenByParent;
  late Set<int> _expanded;
  final ScrollController _hScroll = ScrollController();
  final ScrollController _vScroll = ScrollController();

  @override
  void initState() {
    super.initState();
    _selected = Set<int>.from(widget.initial.where(
      (id) =>
          id != _scopeSelfOnlyMarker &&
          id != _scopeMyDeptOnlyMarker &&
          id != _scopeMyDeptAndDescMarker,
    ));
    _selfOnly =
        widget.allowSelfOnly && widget.initial.contains(_scopeSelfOnlyMarker);
    _myDeptOnly = widget.allowMyDepartmentPresets &&
        widget.initial.contains(_scopeMyDeptOnlyMarker);
    _myDeptAndDesc = widget.allowMyDepartmentPresets &&
        widget.initial.contains(_scopeMyDeptAndDescMarker);
    _allCompany = widget.initial.isEmpty;
    _allDepts = List<DepartmentFlat>.from(widget.departments);
    _childrenByParent = <int?, List<DepartmentFlat>>{};
    for (final d in _allDepts) {
      _childrenByParent.putIfAbsent(d.parentId, () => []).add(d);
    }
    for (final list in _childrenByParent.values) {
      list.sort((a, b) => a.name.compareTo(b.name));
    }
    _expanded = _allDepts.map((d) => d.id).toSet();
  }

  bool _hasChildren(int deptId) =>
      (_childrenByParent[deptId] ?? const []).isNotEmpty;

  List<DepartmentFlat> _visibleNodes() {
    final result = <DepartmentFlat>[];
    void walk(int? parentId) {
      final children = _childrenByParent[parentId] ?? const [];
      for (final d in children) {
        result.add(d);
        if (_expanded.contains(d.id)) {
          walk(d.id);
        }
      }
    }

    walk(null);
    return result;
  }

  void _toggleExpand(int deptId) {
    setState(() {
      if (_expanded.contains(deptId)) {
        _expanded.remove(deptId);
      } else {
        _expanded.add(deptId);
      }
    });
  }

  void _toggleAllCompany(bool? v) {
    if (v != true) return;
    setState(() {
      _allCompany = true;
      _selfOnly = false;
      _myDeptOnly = false;
      _myDeptAndDesc = false;
      _selected.clear();
    });
  }

  void _toggleSelfOnly(bool? v) {
    if (!widget.allowSelfOnly) return;
    setState(() {
      if (v == true) {
        _selfOnly = true;
        _allCompany = false;
        _myDeptOnly = false;
        _myDeptAndDesc = false;
        _selected.clear();
      } else {
        _selfOnly = false;
        if (_selected.isEmpty) {
          _allCompany = true;
        }
      }
    });
  }

  void _toggleMyDeptOnly(bool? v) {
    if (!widget.allowMyDepartmentPresets) return;
    setState(() {
      if (v == true) {
        _myDeptOnly = true;
        _myDeptAndDesc = false;
        _selfOnly = false;
        _allCompany = false;
        _selected.clear();
      } else {
        _myDeptOnly = false;
        if (_selected.isEmpty && !_selfOnly && !_myDeptAndDesc) {
          _allCompany = true;
        }
      }
    });
  }

  void _toggleMyDeptAndDesc(bool? v) {
    if (!widget.allowMyDepartmentPresets) return;
    setState(() {
      if (v == true) {
        _myDeptAndDesc = true;
        _myDeptOnly = false;
        _selfOnly = false;
        _allCompany = false;
        _selected.clear();
      } else {
        _myDeptAndDesc = false;
        if (_selected.isEmpty && !_selfOnly && !_myDeptOnly) {
          _allCompany = true;
        }
      }
    });
  }

  void _toggleDept(int id, bool? v) {
    setState(() {
      if (v == true) {
        _selected.add(id);
        _allCompany = false;
        _selfOnly = false;
        _myDeptOnly = false;
        _myDeptAndDesc = false;
      } else {
        _selected.remove(id);
        if (_selected.isEmpty) _allCompany = true;
      }
    });
  }

  double _treeContentWidth() {
    final maxLevel =
        _allDepts.fold<int>(0, (m, d) => d.level > m ? d.level : m);
    return 380 + (maxLevel * 28);
  }

  @override
  void dispose() {
    _hScroll.dispose();
    _vScroll.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    return AlertDialog(
      title: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        mainAxisSize: MainAxisSize.min,
        children: [
          Text(s.scopeDepartmentLabel,
              style:
                  const TextStyle(fontSize: 16, fontWeight: FontWeight.w600)),
          Text(
            widget.permDescription,
            style: TextStyle(
                fontSize: 12,
                color: AppTheme.textSecondary,
                fontWeight: FontWeight.normal),
          ),
        ],
      ),
      content: SizedBox(
        width: 440,
        height: 460,
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            // "All company" option
            CheckboxListTile(
              dense: true,
              contentPadding: EdgeInsets.zero,
              title: Text(s.scopeCompanyLabel,
                  style: const TextStyle(
                      fontWeight: FontWeight.w600, fontSize: 14)),
              subtitle: Text(s.scopeCompanyDesc,
                  style: TextStyle(
                      fontSize: 11, color: AppTheme.textSecondary)),
              value: _allCompany,
              onChanged: _toggleAllCompany,
              activeColor: AppTheme.primary,
            ),
            if (widget.allowSelfOnly)
              CheckboxListTile(
                dense: true,
                contentPadding: EdgeInsets.zero,
                title: Text(s.scopeSelfLabel,
                    style: const TextStyle(
                        fontWeight: FontWeight.w600, fontSize: 14)),
                subtitle: Text(s.scopeSelfDesc,
                    style: TextStyle(
                        fontSize: 11, color: AppTheme.textSecondary)),
                value: _selfOnly,
                onChanged: _toggleSelfOnly,
                activeColor: AppTheme.primary,
              ),
            if (widget.allowMyDepartmentPresets)
              CheckboxListTile(
                dense: true,
                contentPadding: EdgeInsets.zero,
                title: Text(s.scopeMyDepartmentLabel,
                    style: const TextStyle(
                        fontWeight: FontWeight.w600, fontSize: 14)),
                subtitle: Text(s.scopeMyDepartmentDesc,
                    style: TextStyle(
                        fontSize: 11, color: AppTheme.textSecondary)),
                value: _myDeptOnly,
                onChanged: _toggleMyDeptOnly,
                activeColor: AppTheme.primary,
              ),
            if (widget.allowMyDepartmentPresets)
              CheckboxListTile(
                dense: true,
                contentPadding: EdgeInsets.zero,
                title: Text(s.scopeMyDepartmentAndBelowLabel,
                    style: const TextStyle(
                        fontWeight: FontWeight.w600, fontSize: 14)),
                subtitle: Text(s.scopeMyDepartmentAndBelowDesc,
                    style: TextStyle(
                        fontSize: 11, color: AppTheme.textSecondary)),
                value: _myDeptAndDesc,
                onChanged: _toggleMyDeptAndDesc,
                activeColor: AppTheme.primary,
              ),
            const Divider(height: 12),
            Text(s.orSelectSpecificDepartment,
                style: TextStyle(
                    fontSize: 11, color: AppTheme.textSecondary)),
            const SizedBox(height: 4),
            Expanded(
              child: Scrollbar(
                controller: _hScroll,
                thumbVisibility: true,
                scrollbarOrientation: ScrollbarOrientation.bottom,
                child: SingleChildScrollView(
                  controller: _hScroll,
                  scrollDirection: Axis.horizontal,
                  child: SizedBox(
                    width: _treeContentWidth(),
                    child: ListView.builder(
                      controller: _vScroll,
                      itemCount: _visibleNodes().length,
                      itemBuilder: (_, i) {
                        final dept = _visibleNodes()[i];
                        final hasChildren = _hasChildren(dept.id);
                        final isExpanded = _expanded.contains(dept.id);

                        return CheckboxListTile(
                          dense: true,
                          contentPadding: EdgeInsets.zero,
                          title: Row(
                            children: [
                              SizedBox(width: dept.level * 18.0),
                              SizedBox(
                                width: 18,
                                child: hasChildren
                                    ? InkWell(
                                        onTap: () => _toggleExpand(dept.id),
                                        child: Text(
                                          isExpanded ? '-' : '+',
                                          textAlign: TextAlign.center,
                                          style: TextStyle(
                                            fontSize: 18,
                                            fontWeight: FontWeight.w900,
                                            color: AppTheme.textPrimary,
                                          ),
                                        ),
                                      )
                                    : const SizedBox.shrink(),
                              ),
                              const SizedBox(width: 6),
                              if (dept.level > 0) ...[
                                Icon(Icons.subdirectory_arrow_right,
                                    size: 16, color: AppTheme.textMuted),
                                const SizedBox(width: 6),
                              ],
                              Expanded(
                                child: Text(
                                  '${dept.name} (${dept.code})',
                                  maxLines: 1,
                                  softWrap: false,
                                  overflow: TextOverflow.ellipsis,
                                  style: const TextStyle(fontSize: 13),
                                ),
                              ),
                            ],
                          ),
                          value: _selected.contains(dept.id),
                          onChanged: (v) => _toggleDept(dept.id, v),
                          activeColor: AppTheme.primary,
                        );
                      },
                    ),
                  ),
                ),
              ),
            ),
          ],
        ),
      ),
      actions: [
        TextButton(
          onPressed: () => Navigator.pop(context),
          child: Text(s.cancel),
        ),
        FilledButton(
          onPressed: () => Navigator.pop(
            context,
            _selfOnly
                ? <int>{_scopeSelfOnlyMarker}
                : _myDeptOnly
                    ? <int>{_scopeMyDeptOnlyMarker}
                    : _myDeptAndDesc
                        ? <int>{_scopeMyDeptAndDescMarker}
                        : _selected,
          ),
          child: Text(s.confirm),
        ),
      ],
    );
  }
}
