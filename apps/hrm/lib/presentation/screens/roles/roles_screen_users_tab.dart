part of 'roles_screen.dart';

class _UsersTab extends StatefulWidget {
  const _UsersTab();

  @override
  State<_UsersTab> createState() => _UsersTabState();
}

class _UsersTabState extends State<_UsersTab> {
  List<AppUser> _users = [];
  List<AppRole> _roles = [];
  List<AppPermission> _allPermissions = [];
  List<DepartmentFlat> _allDepts = [];
  final TextEditingController _searchCtrl = TextEditingController();
  String _query = '';
  int? _filterDeptId;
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
        ApiService.instance.get<List<AppUser>>(
          '/users',
          (data) => (data as List)
              .map((e) => AppUser.fromJson(e as Map<String, dynamic>))
              .toList(),
        ),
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
          _users = results[0] as List<AppUser>;
          _roles = results[1] as List<AppRole>;
          _allPermissions = results[2] as List<AppPermission>;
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
    // Load departments separately — failure does not break the user list
    try {
      final depts =
          await DepartmentService.instance.getFlat(permission: 'ROLE_MANAGE');
      if (mounted) setState(() => _allDepts = depts);
    } catch (_) {}
  }

  Future<void> _openRoleDialog(AppUser user) async {
    final saved = await _showInstantDialog<bool>(
      context,
      (_) => Dialog(
        insetPadding: const EdgeInsets.symmetric(horizontal: 24, vertical: 24),
        shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(20)),
        child: _UserRoleDialog(
          user: user,
          allRoles: _roles,
          allPermissions: _allPermissions,
          allDepartments: _allDepts,
        ),
      ),
    );
    if (saved == true) _load();
  }

  Future<void> _toggleEnabled(AppUser user) async {
    final s = AppLocalizations.of(context);
    if (user.enabled) {
      final ok = await showDialog<bool>(
        context: context,
        builder: (ctx) => AlertDialog(
          title: Text(s.disableUserTitle),
          content: Text(s.disableUserPrompt(user.fullName ?? user.email)),
          actions: [
            TextButton(
              onPressed: () => Navigator.pop(ctx, false),
              child: Text(s.cancel),
            ),
            FilledButton(
              style: FilledButton.styleFrom(backgroundColor: AppTheme.error),
              onPressed: () => Navigator.pop(ctx, true),
              child: Text(s.disable),
            ),
          ],
        ),
      );
      if (ok != true) return;
    }
    try {
      await ApiService.instance.patch<Map<String, dynamic>>(
        '/users/${user.id}/enabled',
        (data) => data as Map<String, dynamic>,
        {'enabled': !user.enabled},
      );
      if (mounted) _load();
    } catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(
              content: Text(serverMsg(e)), backgroundColor: AppTheme.error),
        );
      }
    }
  }

  /// D9 — đặt lại mật khẩu cho một tài khoản: hiện mật khẩu tạm một lần, NV phải đổi khi đăng nhập.
  Future<void> _resetPassword(AppUser user) => resetPasswordFlow(context,
      name: user.fullName ?? user.email, endpoint: '/users/${user.id}/reset-password');

  /// D9 — cấp mật khẩu tạm mới cho các tài khoản chưa đổi mật khẩu lần đầu, tải về file Excel để phát cho NV.
  Future<void> _issueInitialPasswords() async {
    final s = AppLocalizations.of(context);
    final ok = await showDialog<bool>(
      context: context,
      builder: (ctx) => AlertDialog(
        title: Text(s.userInitialPasswordsTitle),
        content: Text(s.userInitialPasswordsConfirm),
        actions: [
          TextButton(onPressed: () => Navigator.pop(ctx, false), child: Text(s.cancel)),
          FilledButton(onPressed: () => Navigator.pop(ctx, true), child: Text(s.confirm)),
        ],
      ),
    );
    if (ok != true) return;
    try {
      final r = await ApiService.instance.dio.post('/users/initial-passwords',
          options: Options(responseType: ResponseType.bytes));
      await saveFileToDevice(Uint8List.fromList(r.data as List<int>),
          'mat-khau-tam-${DateFormat('yyyyMMdd-HHmm').format(companyNow())}.xlsx');
    } catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(content: Text(serverMsg(e)), backgroundColor: AppTheme.error),
        );
      }
    }
  }

  /// Bước C — gỡ 2FA cho người mất điện thoại; lần đăng nhập sau không cần mã.
  Future<void> _reset2fa(AppUser user) async {
    final s = AppLocalizations.of(context);
    final ok = await showDialog<bool>(
      context: context,
      builder: (ctx) => AlertDialog(
        title: Text(s.twoFactorResetTooltip),
        content: Text(s.twoFactorResetConfirm(user.fullName ?? user.email)),
        actions: [
          TextButton(onPressed: () => Navigator.pop(ctx, false), child: Text(s.cancel)),
          FilledButton(onPressed: () => Navigator.pop(ctx, true), child: Text(s.confirm)),
        ],
      ),
    );
    if (ok != true) return;
    try {
      await ApiService.instance.dio.delete('/users/${user.id}/2fa');
      if (mounted) _load();
    } catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(content: Text(serverMsg(e)), backgroundColor: AppTheme.error),
        );
      }
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final deptScopeIds = _filterDeptId == null
        ? null
        : _expandedDepartmentScopeIds(_allDepts, _filterDeptId);
    final filtered = _users.where((u) {
      if (deptScopeIds != null) {
        if (u.departmentId == null || !deptScopeIds.contains(u.departmentId)) return false;
      }
      if (_query.isNotEmpty) {
        final byName = foldSearchText(u.fullName ?? '').contains(_query);
        final byEmail = foldSearchText(u.email).contains(_query);
        final byRole = u.roles.any((r) => foldSearchText(r.name).contains(_query));
        if (!byName && !byEmail && !byRole) return false;
      }
      return true;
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
          padding: const EdgeInsets.fromLTRB(16, 12, 16, 8),
          child: LayoutBuilder(builder: (context, c) {
            final search = SearchTextField(
              controller: _searchCtrl,
              onChanged: (_) => setState(() { _page = 0; }),
              onClear: () => setState(() { _page = 0; }),
            );
            final dept = DepartmentPickerField(
              compact: true,
              departments: _allDepts,
              value: _filterDeptId,
              label: s.department,
              allowAll: true,
              onChanged: (v) => setState(() { _filterDeptId = v; _page = 0; }),
            );
            final export = PermissionGuard(
              permission: 'USER_MANAGE',
              child: OutlinedButton.icon(
                onPressed: _issueInitialPasswords,
                icon: const Icon(Icons.key_outlined, size: 18),
                label: Text(s.userInitialPasswordsButton),
              ),
            );
            // Điện thoại: tìm kiếm, phòng ban, nút xuất xếp thành 3 hàng thay vì ép chung một hàng
            if (c.maxWidth < 600) {
              return Column(
                crossAxisAlignment: CrossAxisAlignment.stretch,
                children: [
                  search,
                  const SizedBox(height: 8),
                  dept,
                  const SizedBox(height: 8),
                  Align(alignment: Alignment.centerRight, child: export),
                ],
              );
            }
            return Row(
              children: [
                Expanded(child: search),
                const SizedBox(width: 12),
                SizedBox(width: 220, child: dept),
                const SizedBox(width: 12),
                export,
              ],
            );
          }),
        ),
        Expanded(
          child: filtered.isEmpty
              ? EmptyState(
                  icon: Icons.people_outline,
                  message: _users.isEmpty ? s.noUsersYet : s.noResults,
                )
              : RefreshIndicator(
                  onRefresh: _load,
                  child: ListView.separated(
                    padding: const EdgeInsets.all(16),
                    itemCount: _pageSize.clamp(0, filtered.length - _page * _pageSize),
                    separatorBuilder: (_, __) => const SizedBox(height: 8),
                    itemBuilder: (_, i) {
                      final u = filtered[_page * _pageSize + i];
                      return _UserCard(
                        user: u,
                        onTap: () => _openRoleDialog(u),
                        onToggleEnabled: () => _toggleEnabled(u),
                        onReset2fa: () => _reset2fa(u),
                        onResetPassword: () => _resetPassword(u),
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

class _UserCard extends StatelessWidget {
  final AppUser user;
  final VoidCallback onTap;
  final VoidCallback onToggleEnabled;
  final VoidCallback onReset2fa;
  final VoidCallback onResetPassword;

  const _UserCard({
    required this.user,
    required this.onTap,
    required this.onToggleEnabled,
    required this.onReset2fa,
    required this.onResetPassword,
  });

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final initials = (user.fullName ?? user.email)[0].toUpperCase();

    return Card(
      child: InkWell(
        onTap: onTap,
        borderRadius: BorderRadius.circular(12),
        child: Padding(
          padding: const EdgeInsets.all(12),
          child: Row(
            children: [
              CircleAvatar(
                radius: 22,
                backgroundColor: user.enabled
                    ? AppTheme.primary.withValues(alpha: 0.12)
                    : AppTheme.textMuted.withValues(alpha: 0.15),
                backgroundImage:
                    user.avatar != null ? NetworkImage(user.avatar!) : null,
                child: user.avatar == null
                    ? Text(initials,
                        style: TextStyle(
                          fontWeight: FontWeight.w600,
                          color: user.enabled
                              ? AppTheme.primary
                              : AppTheme.textSecondary,
                          fontSize: 14,
                        ))
                    : null,
              ),
              const SizedBox(width: 12),
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Row(children: [
                      Flexible(
                        child: Text(
                          user.fullName ?? user.email,
                          style: TextStyle(
                            fontWeight: FontWeight.w600,
                            fontSize: 14,
                            color: user.enabled
                                ? AppTheme.textPrimary
                                : AppTheme.textSecondary,
                          ),
                          overflow: TextOverflow.ellipsis,
                        ),
                      ),
                      const SizedBox(width: 6),
                      Container(
                        padding: const EdgeInsets.symmetric(
                            horizontal: 6, vertical: 1),
                        decoration: BoxDecoration(
                          color: user.enabled
                              ? AppTheme.success.withValues(alpha: 0.1)
                              : AppTheme.textMuted.withValues(alpha: 0.15),
                          borderRadius: BorderRadius.circular(4),
                        ),
                        child: Text(
                          user.enabled
                              ? s.employeeStatusActive
                              : s.employeeStatusInactive,
                          style: TextStyle(
                              fontSize: 11,
                              color: user.enabled
                                  ? AppTheme.success
                                  : AppTheme.textSecondary,
                              fontWeight: FontWeight.w500),
                        ),
                      ),
                    ]),
                    if (user.fullName != null) ...[
                      const SizedBox(height: 1),
                      Text(user.email,
                          style: TextStyle(
                              fontSize: 12, color: AppTheme.textSecondary)),
                    ],
                    if (user.roles.isNotEmpty) ...[
                      const SizedBox(height: 4),
                      Wrap(
                        spacing: 4,
                        runSpacing: 2,
                        children: user.roles
                            .map((r) => Container(
                                  padding: const EdgeInsets.symmetric(
                                      horizontal: 6, vertical: 2),
                                  decoration: BoxDecoration(
                                    color: AppTheme.primary
                                        .withValues(alpha: 0.08),
                                    borderRadius: BorderRadius.circular(4),
                                    border: Border.all(
                                        color: AppTheme.primary
                                            .withValues(alpha: 0.25)),
                                  ),
                                  child: Text(r.name,
                                      style: const TextStyle(
                                          fontSize: 11,
                                          color: AppTheme.primary)),
                                ))
                            .toList(),
                      ),
                    ],
                  ],
                ),
              ),
              if (user.totpEnabled && user.email != AuthService.instance.currentUser?.email)   // tự gỡ ở Hồ sơ
                PermissionGuard(
                  permission: 'USER_MANAGE',
                  child: IconButton(
                    tooltip: s.twoFactorResetTooltip,
                    icon: const Icon(Icons.phonelink_lock, size: 18, color: AppTheme.secondary),
                    onPressed: onReset2fa,
                  ),
                ),
              if (user.email != AuthService.instance.currentUser?.email)
                PermissionGuard(
                  permission: 'USER_MANAGE',
                  child: IconButton(
                    tooltip: s.userResetPasswordTitle,
                    icon: Icon(Icons.key_outlined, size: 18, color: AppTheme.textSecondary),
                    onPressed: onResetPassword,
                  ),
                ),
              PermissionGuard(
                permission: 'USER_MANAGE',
                child: Transform.scale(
                  scale: 0.75,
                  child: Switch(
                    value: user.enabled,
                    onChanged: (_) => onToggleEnabled(),
                    activeThumbColor: AppTheme.primary,
                  ),
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }
}

// ── User Role Dialog ──────────────────────────────────────────────────────────
