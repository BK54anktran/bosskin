part of 'employee_screen.dart';

class _EmployeeCard extends StatelessWidget {
  final Employee employee;
  final VoidCallback onEdit;
  final VoidCallback onDelete;
  final VoidCallback onSalaryHistory;
  final VoidCallback onJobHistory;
  final VoidCallback onDependents;
  final VoidCallback onDocuments;

  const _EmployeeCard({
    required this.employee,
    required this.onEdit,
    required this.onDelete,
    required this.onSalaryHistory,
    required this.onJobHistory,
    required this.onDependents,
    required this.onDocuments,
  });

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final e = employee;
    final resigned = e.status == EmployeeStatus.inactive;

    final user = AuthService.instance.currentUser;
    final canSalary = user != null && (user.isSystemAdmin || user.can('PAYROLL_CREATE'));
    // V26: nút của tính năng công ty đã tắt không hiện (bấm vào chỉ gặp 403)
    final canJobHistory = user?.hasFeature('HR_JOBHISTORY') ?? true;
    final canDependents = user?.hasFeature('PAY_DEPENDENT') ?? true;
    final canDocuments = user != null && (user.isSystemAdmin || user.can('EMPLOYEE_DOCUMENT_VIEW'));
    final canEdit = user != null && (user.isSystemAdmin || user.can('EMPLOYEE_UPDATE'));
    // Người đang làm: nút Nghỉ việc; người đã nghỉ: nút Đi làm lại (cùng quyền EMPLOYEE_DELETE)
    final canDelete = user != null && (user.isSystemAdmin || user.can('EMPLOYEE_DELETE'));
    // Đặt lại mật khẩu: người đã nghỉ bị khoá tài khoản nên không cần
    final canResetPassword = !resigned && user != null && (user.isSystemAdmin || user.can('USER_MANAGE'));

    final desktopActions = Row(
      mainAxisSize: MainAxisSize.min,
      children: [
        if (canJobHistory)
          Tooltip(
            message: s.jobHistoryTitle,
            child: IconButton(
              icon: const Icon(Icons.timeline, size: 20),
              onPressed: onJobHistory,
            ),
          ),
        if (canDependents)
          Tooltip(
            message: s.dependentsTitle,
            child: IconButton(
              icon: const Icon(Icons.family_restroom_outlined, size: 20),
              onPressed: onDependents,
            ),
          ),
        if (canDocuments)
          Tooltip(
            message: s.docTitleDialog,
            child: IconButton(
              icon: const Icon(Icons.folder_shared_outlined, size: 20),
              onPressed: onDocuments,
            ),
          ),
        if (canSalary)
          Tooltip(
            message: s.salaryHistory,
            child: IconButton(
              icon: const Icon(Icons.payments_outlined, size: 20),
              onPressed: onSalaryHistory,
            ),
          ),
        if (canResetPassword)
          Tooltip(
            message: s.userResetPasswordTitle,
            child: IconButton(
              icon: const Icon(Icons.key_outlined, size: 20),
              onPressed: () => resetPasswordFlow(context,
                  name: e.fullName, endpoint: '/users/by-employee/${e.id}/reset-password'),
            ),
          ),
        if (canEdit)
          Tooltip(
            message: s.edit,
            child: IconButton(
              icon: const Icon(Icons.edit_outlined, size: 20),
              onPressed: onEdit,
            ),
          ),
        if (canDelete)
          Tooltip(
            message: resigned ? s.employeeReinstateTitle : s.employeeDeleteTitle,
            child: IconButton(
              icon: resigned
                  ? const Icon(Icons.person_add_alt_1_outlined, size: 20, color: AppTheme.primary)
                  : const Icon(Icons.person_off_outlined, size: 20, color: Colors.red),
              onPressed: onDelete,
            ),
          ),
      ],
    );

    final actionsMenu = PopupMenuButton<String>(
      icon: const Icon(Icons.more_vert, size: 20),
      itemBuilder: (_) => [
        if (canJobHistory)
          PopupMenuItem(
            value: 'job',
            child: Row(children: [
              const Icon(Icons.timeline, size: 18),
              const SizedBox(width: 10),
              Text(s.jobHistoryTitle),
            ]),
          ),
        if (canDependents)
          PopupMenuItem(
            value: 'dependents',
            child: Row(children: [
              const Icon(Icons.family_restroom_outlined, size: 18),
              const SizedBox(width: 10),
              Text(s.dependentsTitle),
            ]),
          ),
        if (canDocuments)
          PopupMenuItem(
            value: 'documents',
            child: Row(children: [
              const Icon(Icons.folder_shared_outlined, size: 18),
              const SizedBox(width: 10),
              Text(s.docTitleDialog),
            ]),
          ),
        if (canSalary)
          PopupMenuItem(
            value: 'salary',
            child: Row(children: [
              const Icon(Icons.payments_outlined, size: 18),
              const SizedBox(width: 10),
              Text(s.salaryHistory),
            ]),
          ),
        if (canResetPassword)
          PopupMenuItem(
            value: 'password',
            child: Row(children: [
              const Icon(Icons.key_outlined, size: 18),
              const SizedBox(width: 10),
              Text(s.userResetPasswordTitle),
            ]),
          ),
        if (canEdit)
          PopupMenuItem(
            value: 'edit',
            child: Row(children: [
              const Icon(Icons.edit_outlined, size: 18),
              const SizedBox(width: 10),
              Text(s.edit),
            ]),
          ),
        if (canDelete)
          PopupMenuItem(
            value: 'delete',
            child: Row(children: resigned
                ? [
                    const Icon(Icons.person_add_alt_1_outlined, size: 18, color: AppTheme.primary),
                    const SizedBox(width: 10),
                    Text(s.employeeReinstateTitle),
                  ]
                : [
                    const Icon(Icons.person_off_outlined, size: 18, color: Colors.red),
                    const SizedBox(width: 10),
                    Text(s.employeeDeleteTitle, style: const TextStyle(color: Colors.red)),
                  ]),
          ),
      ],
      onSelected: (v) {
        if (v == 'job') onJobHistory();
        if (v == 'dependents') onDependents();
        if (v == 'documents') onDocuments();
        if (v == 'salary') onSalaryHistory();
        if (v == 'edit') onEdit();
        if (v == 'password') {
          resetPasswordFlow(context, name: e.fullName, endpoint: '/users/by-employee/${e.id}/reset-password');
        }
        if (v == 'delete') onDelete();
      },
    );

    final info = Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Wrap(
          spacing: 8,
          runSpacing: 4,
          crossAxisAlignment: WrapCrossAlignment.center,
          children: [
            Text(e.fullName,
                style: const TextStyle(
                    fontWeight: FontWeight.w600, fontSize: 15)),
            Container(
              padding: const EdgeInsets.symmetric(horizontal: 6, vertical: 2),
              decoration: BoxDecoration(
                color: AppTheme.surfaceAlt,
                borderRadius: BorderRadius.circular(4),
              ),
              child: Text(e.employeeCode,
                  style: TextStyle(fontSize: 11, color: AppTheme.textMuted)),
            ),
            _StatusChip(e.status),
          ],
        ),
        const SizedBox(height: 4),
        Wrap(
          spacing: 12,
          runSpacing: 2,
          children: [
            _InfoChip(Icons.email_outlined, e.email),
            _InfoChip(Icons.account_tree_outlined, e.departmentName),
            _InfoChip(Icons.work_outline, e.positionName ?? '—'),
            if (e.managerName != null) _InfoChip(Icons.supervisor_account_outlined, e.managerName!),
          ],
        ),
      ],
    );

    return Card(
      child: Padding(
        padding: const EdgeInsets.all(12),
        child: Row(
          children: [
            CircleAvatar(
              radius: 24,
              backgroundColor: Theme.of(context).colorScheme.primaryContainer,
              backgroundImage: e.avatar != null && e.avatar!.isNotEmpty
                  ? NetworkImage(e.avatar!)
                  : null,
              child: e.avatar == null || e.avatar!.isEmpty
                  ? Text(
                      e.fullName.isNotEmpty ? e.fullName[0].toUpperCase() : '?',
                      style: TextStyle(
                        fontWeight: FontWeight.bold,
                        color: Theme.of(context).colorScheme.onPrimaryContainer,
                      ),
                    )
                  : null,
            ),
            const SizedBox(width: 12),
            Expanded(child: info),
            LayoutBuilder(
              builder: (context, constraints) =>
                  MediaQuery.of(context).size.width >= 600
                      ? desktopActions
                      : actionsMenu,
            ),
          ],
        ),
      ),
    );
  }
}

class _InfoChip extends StatelessWidget {
  final IconData icon;
  final String text;
  const _InfoChip(this.icon, this.text);

  @override
  Widget build(BuildContext context) => Row(
        mainAxisSize: MainAxisSize.min,
        children: [
          Icon(icon, size: 13, color: AppTheme.textMuted),
          const SizedBox(width: 3),
          Text(text, style: TextStyle(fontSize: 12, color: AppTheme.textSecondary)),
        ],
      );
}

class _StatusChip extends StatelessWidget {
  final EmployeeStatus status;
  const _StatusChip(this.status);

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final (label, color) = switch (status) {
      EmployeeStatus.active => (s.employeeStatusActive, Colors.green),
      EmployeeStatus.inactive => (s.employeeStatusInactive, Colors.red),
      EmployeeStatus.onLeave => (s.employeeStatusOnLeave, Colors.orange),
    };
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 2),
      decoration: BoxDecoration(
        color: color.withValues(alpha: 0.1),
        borderRadius: BorderRadius.circular(12),
        border: Border.all(color: color.withValues(alpha: 0.4)),
      ),
      child: Text(label,
          style: TextStyle(
              fontSize: 11, color: color, fontWeight: FontWeight.w500)),
    );
  }
}

// ── Salary History Dialog ───────────────────────────────────────────────────
