part of 'department_screen.dart';

class _DepartmentFormDialog extends StatefulWidget {
  final DepartmentNode? node;
  final int? defaultParentId;
  final List<DepartmentFlat> flatList;
  final bool allowRootCreate;
  final VoidCallback onSaved;

  const _DepartmentFormDialog({
    this.node,
    this.defaultParentId,
    required this.flatList,
    required this.allowRootCreate,
    required this.onSaved,
  });

  @override
  State<_DepartmentFormDialog> createState() => _DepartmentFormDialogState();
}

class _DepartmentFormDialogState extends State<_DepartmentFormDialog> {
  final _form = GlobalKey<FormState>();
  late final TextEditingController _name;
  late final TextEditingController _code;
  late final TextEditingController _desc;
  int? _parentId;
  bool _saving = false;
  double? _checkInLat;
  double? _checkInLng;
  int _checkInRadius = 100;
  late final TextEditingController _checkInTol;
  late final TextEditingController _allowedIps;
  late final TextEditingController _checkOutTol;
  int? _roundIn;
  int? _roundOut;
  int? _roundWork;
  bool _customAtt = false;

  @override
  void initState() {
    super.initState();
    final n = widget.node;
    _name = TextEditingController(text: n?.name ?? '');
    _code = TextEditingController(text: n?.code ?? '');
    _desc = TextEditingController(text: n?.description ?? '');
    _parentId = n?.parentId ?? widget.defaultParentId;
    _checkInLat = n?.checkInLatitude;
    _checkInLng = n?.checkInLongitude;
    _checkInRadius = n?.checkInRadiusMeters ?? 100;
    _allowedIps = TextEditingController(text: n?.allowedIps ?? '');
    _checkInTol = TextEditingController(text: n?.checkInToleranceMinutes?.toString() ?? '');
    _checkOutTol = TextEditingController(text: n?.checkOutToleranceMinutes?.toString() ?? '');
    _roundIn = n?.roundingCheckInMinutes;
    _roundOut = n?.roundingCheckOutMinutes;
    _roundWork = n?.roundingWorkMinutes;
    _customAtt = [n?.checkInToleranceMinutes, n?.checkOutToleranceMinutes, n?.roundingCheckInMinutes,
      n?.roundingCheckOutMinutes, n?.roundingWorkMinutes].any((v) => v != null);
  }

  @override
  void dispose() {
    _name.dispose();
    _code.dispose();
    _desc.dispose();
    _allowedIps.dispose();
    _checkInTol.dispose();
    _checkOutTol.dispose();
    super.dispose();
  }

  // Lọc bỏ chính nó và con cháu khỏi dropdown parent
  List<DepartmentFlat> get _parentOptions {
    if (widget.node == null) return widget.flatList;
    final selfId = widget.node!.id;
    return widget.flatList.where((d) => d.id != selfId).toList();
  }

  Future<void> _save() async {
    if (!_form.currentState!.validate()) return;
    setState(() => _saving = true);
    final data = {
      'name': _name.text.trim(),
      'code': _code.text.trim().toUpperCase(),
      'description': _desc.text.trim().isEmpty ? null : _desc.text.trim(),
      'parentId': _parentId,
      'checkInLatitude': _checkInLat,
      'checkInLongitude': _checkInLng,
      'checkInRadiusMeters': _checkInRadius,
      'checkInToleranceMinutes': _customAtt ? int.tryParse(_checkInTol.text.trim()) : null,
      'checkOutToleranceMinutes': _customAtt ? int.tryParse(_checkOutTol.text.trim()) : null,
      'roundingCheckInMinutes': _customAtt ? _roundIn : null,
      'roundingCheckOutMinutes': _customAtt ? _roundOut : null,
      'roundingWorkMinutes': _customAtt ? _roundWork : null,
      'attendanceSettingsSet': true,
      'allowedIps': _allowedIps.text.trim(),
    };
    try {
      if (widget.node == null) {
        await DepartmentService.instance.create(data);
      } else {
        await DepartmentService.instance.update(widget.node!.id, data);
      }
      if (mounted) {
        Navigator.pop(context);
        widget.onSaved();
      }
    } catch (e) {
      setState(() => _saving = false);
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(content: Text(serverMsg(e)), backgroundColor: Colors.red),
        );
      }
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final isEdit = widget.node != null;
    return AlertDialog(
      title: Text(isEdit ? s.editDepartment : s.addDepartment),
      content: SizedBox(
        width: 480,
        height: 560,
        child: Form(
          key: _form,
          child: SingleChildScrollView(
            child: Column(
              mainAxisSize: MainAxisSize.min,
              children: [
                TextFormField(
                  controller: _name,
                  decoration: InputDecoration(labelText: s.departmentNameLabel),
                  validator: (v) =>
                      v == null || v.trim().isEmpty ? s.requiredField : null,
                ),
                const SizedBox(height: FormSpacing.field),
                TextFormField(
                  controller: _code,
                  decoration: InputDecoration(
                      labelText: s.departmentCodeLabel,
                      hintText: s.departmentCodeHintAlt),
                  validator: (v) =>
                      v == null || v.trim().isEmpty ? s.requiredField : null,
                ),
                const SizedBox(height: FormSpacing.field),
                DepartmentPickerField(
                  departments: _parentOptions,
                  value: _parentId,
                  label: s.parentDepartment,
                  allowAll: widget.allowRootCreate,
                  allLabel: s.noParentDepartment,
                  onChanged: (v) => setState(() => _parentId = v),
                ),
                const SizedBox(height: FormSpacing.field),
                TextFormField(
                  controller: _desc,
                  decoration: InputDecoration(labelText: s.descriptionLabel),
                  maxLines: 2,
                ),
                const SizedBox(height: FormSpacing.field),
                SwitchListTile(
                  contentPadding: EdgeInsets.zero,
                  value: _customAtt,
                  onChanged: (v) => setState(() => _customAtt = v),
                  title: Text(s.departmentAttendanceSettings),
                ),
                if (_customAtt) ...[
                TextFormField(
                  controller: _checkInTol,
                  keyboardType: TextInputType.number,
                  decoration: InputDecoration(
                      labelText: s.uiCheckInToleranceMinutes,
                      floatingLabelBehavior: FloatingLabelBehavior.always,
                      hintText: s.departmentUseCompany),
                ),
                const SizedBox(height: FormSpacing.field),
                TextFormField(
                  controller: _checkOutTol,
                  keyboardType: TextInputType.number,
                  decoration: InputDecoration(
                      labelText: s.uiCheckOutToleranceMinutes,
                      floatingLabelBehavior: FloatingLabelBehavior.always,
                      hintText: s.departmentUseCompany),
                ),
                const SizedBox(height: FormSpacing.field),
                DropdownButtonFormField<int?>(
                  initialValue: _roundIn,
                  isExpanded: true,
                  decoration: InputDecoration(labelText: s.uiRoundCheckIn),
                  items: const [null, 1, 5, 15, 30, 60]
                      .map((v) => DropdownMenuItem<int?>(
                            value: v,
                            child: Text(v == null ? s.departmentUseCompany : s.uiMinutesValue('$v')),
                          ))
                      .toList(),
                  onChanged: (v) => setState(() => _roundIn = v),
                ),
                const SizedBox(height: FormSpacing.field),
                DropdownButtonFormField<int?>(
                  initialValue: _roundOut,
                  isExpanded: true,
                  decoration: InputDecoration(labelText: s.uiRoundCheckOut),
                  items: const [null, 1, 5, 15, 30, 60]
                      .map((v) => DropdownMenuItem<int?>(
                            value: v,
                            child: Text(v == null ? s.departmentUseCompany : s.uiMinutesValue('$v')),
                          ))
                      .toList(),
                  onChanged: (v) => setState(() => _roundOut = v),
                ),
                const SizedBox(height: FormSpacing.field),
                DropdownButtonFormField<int?>(
                  initialValue: _roundWork,
                  isExpanded: true,
                  decoration: InputDecoration(labelText: s.uiRoundWorkHours),
                  items: const [null, 1, 5, 15, 30, 60]
                      .map((v) => DropdownMenuItem<int?>(
                            value: v,
                            child: Text(v == null ? s.departmentUseCompany : s.uiMinutesValue('$v')),
                          ))
                      .toList(),
                  onChanged: (v) => setState(() => _roundWork = v),
                ),
                ],
                if (AuthService.instance.currentUser?.hasFeature('ATT_IP') ?? true) ...[
                  const SizedBox(height: FormSpacing.field),
                  AllowedIpsField(controller: _allowedIps),
                ],
                const SizedBox(height: 16),
                Align(
                  alignment: Alignment.centerLeft,
                  child: Text(s.checkInRadius,
                      style: const TextStyle(fontWeight: FontWeight.w600, fontSize: 13)),
                ),
                const SizedBox(height: FormSpacing.field),
                LocationPickerField(
                  latitude: _checkInLat,
                  longitude: _checkInLng,
                  radiusMeters: _checkInRadius,
                  onChanged: (lat, lng, r) => setState(() {
                    _checkInLat = lat;
                    _checkInLng = lng;
                    _checkInRadius = r;
                  }),
                ),
              ],
            ),
          ),
        ),
      ),
      actions: [
        TextButton(
          onPressed: _saving ? null : () => Navigator.pop(context),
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
              : Text(isEdit ? s.save : s.create),
        ),
      ],
    );
  }
}

// ── Position Manager Dialog ──────────────────────────────────────────────────

class _PositionManagerDialog extends StatefulWidget {
  /// null = quản lý chức vụ chung của công ty
  final DepartmentNode? department;
  const _PositionManagerDialog({this.department});

  @override
  State<_PositionManagerDialog> createState() => _PositionManagerDialogState();
}

class _PositionManagerDialogState extends State<_PositionManagerDialog> {
  List<PositionModel> _positions = [];
  bool _loading = true;

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    setState(() => _loading = true);
    try {
      final dept = widget.department;
      // Phòng ban: chỉ chức vụ riêng của phòng (chức vụ chung quản lý ở nút "Chức vụ chung")
      final list = dept == null
          ? (await PositionService.instance.getAll()).where((p) => p.common).toList()
          : (await PositionService.instance.getByDepartment(dept.id))
              .where((p) => !p.common)
              .toList();
      if (mounted) {
        setState(() {
          _positions = list;
          _loading = false;
        });
      }
    } catch (_) {
      if (mounted) setState(() => _loading = false);
    }
  }

  void _showForm({PositionModel? pos}) async {
    await showInstantDialog(
      context,
      (_) => _PositionFormDialog(
        position: pos,
        departmentId: widget.department?.id,
      ),
    );
    _load();
  }

  Future<void> _delete(PositionModel pos) async {
    final s = AppLocalizations.of(context);
    final ok = await showInstantDialog<bool>(
      context,
      (ctx) => AlertDialog(
        title: Text(s.deletePositionTitle),
        content: Text(s.deletePositionPrompt(pos.name)),
        actions: [
          TextButton(
              onPressed: () => Navigator.pop(ctx, false),
              child: Text(s.cancel)),
          FilledButton(
            style: FilledButton.styleFrom(backgroundColor: Colors.red),
            onPressed: () => Navigator.pop(ctx, true),
            child: Text(s.delete),
          ),
        ],
      ),
    );
    if (ok != true) return;
    try {
      await PositionService.instance.delete(pos.id);
      _load();
    } catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(content: Text(serverMsg(e)), backgroundColor: Colors.red),
        );
      }
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    return AlertDialog(
      title: Row(
        children: [
          const Icon(Icons.work_outline, size: 20),
          const SizedBox(width: 8),
          Expanded(
              child: Text(widget.department == null
                  ? s.commonPositions
                  : s.positionsOfDepartment(widget.department!.name))),
          IconButton(
            icon: const Icon(Icons.add_circle_outline),
            tooltip: s.addPosition,
            onPressed: () => _showForm(),
          ),
        ],
      ),
      content: SizedBox(
        width: 480,
        child: Column(
          mainAxisSize: MainAxisSize.min,
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            if (widget.department != null) ...[
              Text(s.commonPositionsHint,
                  style: TextStyle(fontSize: 12, color: AppTheme.textSecondary)),
              const SizedBox(height: FormSpacing.field),
            ],
            Flexible(
              child: _loading
            ? const Center(child: CircularProgressIndicator())
            : _positions.isEmpty
                ? Center(
                    child: Column(
                      mainAxisSize: MainAxisSize.min,
                      children: [
                        Icon(Icons.work_off_outlined,
                            size: 48, color: AppTheme.textMuted),
                        const SizedBox(height: FormSpacing.field),
                        Text(s.noPositionsYet,
                            style: TextStyle(color: AppTheme.textSecondary)),
                        const SizedBox(height: FormSpacing.field),
                        FilledButton.icon(
                          onPressed: () => _showForm(),
                          icon: const Icon(Icons.add, size: 16),
                          label: Text(s.addPosition),
                        ),
                      ],
                    ),
                  )
                : ListView.separated(
                    shrinkWrap: true,
                    itemCount: _positions.length,
                    separatorBuilder: (_, __) => const Divider(height: 1),
                    itemBuilder: (_, i) {
                      final pos = _positions[i];
                      return Padding(
                        padding: const EdgeInsets.symmetric(
                            horizontal: 12, vertical: 8),
                        child: Row(
                          crossAxisAlignment: CrossAxisAlignment.start,
                          children: [
                            Expanded(
                              child: Column(
                                crossAxisAlignment: CrossAxisAlignment.start,
                                children: [
                                  Container(
                                    padding: const EdgeInsets.symmetric(
                                        horizontal: 6, vertical: 2),
                                    decoration: BoxDecoration(
                                      color: AppTheme.primary
                                          .withValues(alpha: 0.1),
                                      borderRadius: BorderRadius.circular(4),
                                    ),
                                    child: Text(
                                      pos.code,
                                      style: const TextStyle(
                                        fontSize: 11,
                                        color: AppTheme.primary,
                                        fontWeight: FontWeight.w600,
                                      ),
                                    ),
                                  ),
                                  const SizedBox(height: 3),
                                  Text(
                                    pos.name,
                                    style: const TextStyle(fontSize: 13),
                                    overflow: TextOverflow.ellipsis,
                                    maxLines: 2,
                                  ),
                                ],
                              ),
                            ),
                            const SizedBox(width: 8),
                            SizedBox(
                              width: 28,
                              height: 28,
                              child: IconButton(
                                padding: EdgeInsets.zero,
                                iconSize: 16,
                                icon: const Icon(Icons.edit_outlined,
                                    color: AppTheme.primary),
                                onPressed: () => _showForm(pos: pos),
                              ),
                            ),
                            SizedBox(
                              width: 28,
                              height: 28,
                              child: IconButton(
                                padding: EdgeInsets.zero,
                                iconSize: 16,
                                icon: const Icon(Icons.delete_outline,
                                    color: Colors.red),
                                onPressed: () => _delete(pos),
                              ),
                            ),
                          ],
                        ),
                      );
                    },
                  ),
            ),
          ],
        ),
      ),
      actions: [
        TextButton(
            onPressed: () => Navigator.pop(context), child: Text(s.close)),
      ],
    );
  }
}

// ── Position Form Dialog ─────────────────────────────────────────────────────

class _PositionFormDialog extends StatefulWidget {
  final PositionModel? position;
  /// null = chức vụ chung
  final int? departmentId;
  const _PositionFormDialog({this.position, this.departmentId});

  @override
  State<_PositionFormDialog> createState() => _PositionFormDialogState();
}

class _PositionFormDialogState extends State<_PositionFormDialog> {
  final _form = GlobalKey<FormState>();
  late final TextEditingController _name;
  late final TextEditingController _code;
  late final TextEditingController _desc;
  bool _saving = false;

  @override
  void initState() {
    super.initState();
    final p = widget.position;
    _name = TextEditingController(text: p?.name ?? '');
    _code = TextEditingController(text: p?.code ?? '');
    _desc = TextEditingController(text: p?.description ?? '');
  }

  @override
  void dispose() {
    _name.dispose();
    _code.dispose();
    _desc.dispose();
    super.dispose();
  }

  Future<void> _save() async {
    if (!_form.currentState!.validate()) return;
    setState(() => _saving = true);
    final data = {
      'name': _name.text.trim(),
      'code': _code.text.trim().toUpperCase(),
      'departmentId': widget.departmentId,
      'description': _desc.text.trim().isEmpty ? null : _desc.text.trim(),
    };
    try {
      if (widget.position == null) {
        await PositionService.instance.create(data);
      } else {
        await PositionService.instance.update(widget.position!.id, data);
      }
      if (mounted) Navigator.pop(context);
    } catch (e) {
      setState(() => _saving = false);
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(content: Text(serverMsg(e)), backgroundColor: Colors.red),
        );
      }
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final isEdit = widget.position != null;
    return AlertDialog(
      title: Text(isEdit ? s.editPosition : s.addPosition),
      content: SizedBox(
        width: 400,
        child: Form(
          key: _form,
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              TextFormField(
                controller: _name,
                decoration: InputDecoration(labelText: s.positionNameLabel),
                validator: (v) =>
                    v == null || v.trim().isEmpty ? s.requiredField : null,
              ),
              const SizedBox(height: FormSpacing.field),
              TextFormField(
                controller: _code,
                decoration: InputDecoration(
                    labelText: s.positionCodeLabel,
                    hintText: s.positionCodeHintText),
                validator: (v) =>
                    v == null || v.trim().isEmpty ? s.requiredField : null,
              ),
              const SizedBox(height: FormSpacing.field),
              TextFormField(
                controller: _desc,
                decoration: InputDecoration(labelText: s.descriptionLabel),
                maxLines: 2,
              ),
            ],
          ),
        ),
      ),
      actions: [
        TextButton(
            onPressed: _saving ? null : () => Navigator.pop(context),
            child: Text(s.cancel)),
        FilledButton(
          onPressed: _saving ? null : _save,
          child: _saving
              ? const SizedBox(
                  width: 18,
                  height: 18,
                  child: CircularProgressIndicator(
                      strokeWidth: 2, color: Colors.white))
              : Text(isEdit ? s.save : s.create),
        ),
      ],
    );
  }
}
