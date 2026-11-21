part of 'department_screen.dart';

class _DepartmentTile extends StatefulWidget {
  final DepartmentNode node;
  final void Function(int parentId) onAdd;
  final void Function(DepartmentNode) onEdit;
  final void Function(DepartmentNode) onDelete;

  const _DepartmentTile({
    required this.node,
    required this.onAdd,
    required this.onEdit,
    required this.onDelete,
  });

  @override
  State<_DepartmentTile> createState() => _DepartmentTileState();
}

class _DepartmentTileState extends State<_DepartmentTile> {
  bool _expanded = true;

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final node = widget.node;
    final hasChildren = node.children.isNotEmpty;
    final indent = node.level * 24.0;
    final isDesktop = MediaQuery.of(context).size.width >= 600;

    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Padding(
          padding: EdgeInsets.only(left: indent),
          child: Card(
            margin: const EdgeInsets.only(bottom: 6),
            child: Padding(
              padding: const EdgeInsets.fromLTRB(8, 4, 4, 4),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Row(
                    children: [
                      SizedBox(
                        width: 24,
                        child: hasChildren
                            ? InkWell(
                                onTap: () =>
                                    setState(() => _expanded = !_expanded),
                                child: Icon(
                                  _expanded
                                      ? Icons.expand_less
                                      : Icons.expand_more,
                                  size: 18,
                                ),
                              )
                            : Icon(Icons.circle,
                                size: 6, color: AppTheme.textMuted),
                      ),
                      const SizedBox(width: 6),
                      Icon(
                        node.level == 0
                            ? Icons.corporate_fare
                            : Icons.account_tree,
                        size: 18,
                        color: _levelColor(node.level),
                      ),
                      const SizedBox(width: 8),
                      Expanded(
                        child: Column(
                          crossAxisAlignment: CrossAxisAlignment.start,
                          children: [
                            Row(
                              children: [
                                Flexible(
                                  child: Text(
                                    node.name,
                                    overflow: TextOverflow.ellipsis,
                                    style: const TextStyle(
                                        fontWeight: FontWeight.w600,
                                        fontSize: 13),
                                  ),
                                ),
                                const SizedBox(width: 6),
                                Container(
                                  padding: const EdgeInsets.symmetric(
                                      horizontal: 5, vertical: 1),
                                  decoration: BoxDecoration(
                                    color: AppTheme.surfaceAlt,
                                    borderRadius: BorderRadius.circular(4),
                                  ),
                                  child: Text(node.code,
                                      style: TextStyle(
                                          fontSize: 11, color: AppTheme.textMuted)),
                                ),
                              ],
                            ),
                            if (node.managerName != null ||
                                node.employeeCount > 0)
                              Row(
                                children: [
                                  if (node.managerName != null) ...[
                                    Icon(Icons.person_outline,
                                        size: 12, color: AppTheme.textMuted),
                                    const SizedBox(width: 2),
                                    Flexible(
                                      child: Text(
                                        node.managerName!,
                                        overflow: TextOverflow.ellipsis,
                                        style: TextStyle(
                                            fontSize: 11,
                                            color: AppTheme.textSecondary),
                                      ),
                                    ),
                                    const SizedBox(width: 8),
                                  ],
                                  Icon(Icons.people_outline,
                                      size: 12, color: AppTheme.textMuted),
                                  const SizedBox(width: 2),
                                  Text(
                                    s.employeeCountLabel(node.employeeCount),
                                    style: TextStyle(
                                        fontSize: 11, color: AppTheme.textSecondary),
                                  ),
                                ],
                              ),
                          ],
                        ),
                      ),
                      if (isDesktop) ...[
                        SizedBox(
                          width: 32,
                          height: 32,
                          child: IconButton(
                            padding: EdgeInsets.zero,
                            tooltip: s.managePositions,
                            icon: const Icon(Icons.work_outline,
                                size: 16, color: AppTheme.primary),
                            onPressed: () => _showPositions(context, node),
                          ),
                        ),
                        PermissionGuard(
                          permission: 'DEPARTMENT_MANAGE',
                          child: SizedBox(
                            width: 32,
                            height: 32,
                            child: IconButton(
                              padding: EdgeInsets.zero,
                              tooltip: s.addSubDepartment,
                              icon: const Icon(Icons.add, size: 16),
                              onPressed: () => widget.onAdd(node.id),
                            ),
                          ),
                        ),
                        PermissionGuard(
                          permission: 'DEPARTMENT_MANAGE',
                          child: SizedBox(
                            width: 32,
                            height: 32,
                            child: IconButton(
                              padding: EdgeInsets.zero,
                              tooltip: s.edit,
                              icon: const Icon(Icons.edit_outlined, size: 16),
                              onPressed: () => widget.onEdit(node),
                            ),
                          ),
                        ),
                        PermissionGuard(
                          permission: 'DEPARTMENT_MANAGE',
                          child: SizedBox(
                            width: 32,
                            height: 32,
                            child: IconButton(
                              padding: EdgeInsets.zero,
                              tooltip: s.delete,
                              icon: const Icon(Icons.delete_outline,
                                  size: 16, color: Colors.red),
                              onPressed: () => widget.onDelete(node),
                            ),
                          ),
                        ),
                      ],
                      if (!isDesktop)
                        _ActionsMenu(
                          s: s,
                          onPositions: () => _showPositions(context, node),
                          onAdd: () => widget.onAdd(node.id),
                          onEdit: () => widget.onEdit(node),
                          onDelete: () => widget.onDelete(node),
                        ),
                    ],
                  ),
                ],
              ),
            ),
          ),
        ),
        if (hasChildren && _expanded)
          ...node.children.map((child) => _DepartmentTile(
                node: child,
                onAdd: widget.onAdd,
                onEdit: widget.onEdit,
                onDelete: widget.onDelete,
              )),
      ],
    );
  }

  void _showPositions(BuildContext context, DepartmentNode? node) {
    showInstantDialog(
      context,
      (_) => _PositionManagerDialog(department: node),
    );
  }

  Color _levelColor(int level) {
    const colors = [
      Color(0xFF3B82F6), // ui: ok
      Color(0xFF10B981), // ui: ok
      Color(0xFFF59E0B), // ui: ok
      Color(0xFF8B5CF6) // ui: ok
    ];
    return colors[level % colors.length];
  }
}

// ── Mobile actions menu ──────────────────────────────────────────────────────

class _ActionsMenu extends StatelessWidget {
  final AppLocalizations s;
  final VoidCallback onPositions;
  final VoidCallback onAdd;
  final VoidCallback onEdit;
  final VoidCallback onDelete;

  const _ActionsMenu({
    required this.s,
    required this.onPositions,
    required this.onAdd,
    required this.onEdit,
    required this.onDelete,
  });

  @override
  Widget build(BuildContext context) {
    final user = AuthService.instance.currentUser;
    final canManage = user != null &&
        (user.isSystemAdmin || user.can('DEPARTMENT_MANAGE'));

    return PopupMenuButton<String>(
      icon: const Icon(Icons.more_vert, size: 18),
      itemBuilder: (_) => [
        PopupMenuItem(
          value: 'positions',
          child: Row(children: [
            Icon(Icons.work_outline, size: 18, color: AppTheme.primary),
            const SizedBox(width: 10),
            Text(s.managePositions),
          ]),
        ),
        if (canManage) ...[
          PopupMenuItem(
            value: 'add',
            child: Row(children: [
              const Icon(Icons.add, size: 18),
              const SizedBox(width: 10),
              Text(s.addSubDepartment),
            ]),
          ),
          PopupMenuItem(
            value: 'edit',
            child: Row(children: [
              const Icon(Icons.edit_outlined, size: 18),
              const SizedBox(width: 10),
              Text(s.edit),
            ]),
          ),
          PopupMenuItem(
            value: 'delete',
            child: Row(children: [
              const Icon(Icons.delete_outline, size: 18, color: Colors.red),
              const SizedBox(width: 10),
              Text(s.delete, style: const TextStyle(color: Colors.red)),
            ]),
          ),
        ],
      ],
      onSelected: (v) {
        if (v == 'positions') onPositions();
        if (v == 'add') onAdd();
        if (v == 'edit') onEdit();
        if (v == 'delete') onDelete();
      },
    );
  }
}

// ── Form dialog ─────────────────────────────────────────────────────────────
