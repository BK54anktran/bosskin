import 'package:flutter/material.dart';

import 'package:bosskin_core/core/utils/dialog_utils.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import '../../../core/utils/work_location_utils.dart';
import '../../../data/models/work_location.dart';
import '../../../data/repositories/work_location_repository.dart';
import 'package:bosskin_core/data/services/auth_service.dart';
import 'package:bosskin/l10n/app_localizations.dart';
import 'package:bosskin_core/presentation/widgets/app_dropdown.dart';
import '../../widgets/location_picker_field.dart';
import '../../../data/services/company_feature_service.dart';
import 'direct_location_dialog.dart';
import 'package:bosskin_core/presentation/widgets/form_column.dart';

/// Người dùng được tạo địa điểm ngay từ ô chọn địa điểm (cần quyền quản lý địa điểm).
bool get canCreateWorkLocation => AuthService.instance.currentUser?.can('WORK_LOCATION_MANAGE') ?? false;

/// Hàm cho mục "Thêm địa điểm" ở ô chọn địa điểm: bật Quản lý địa điểm → tạo địa điểm vào danh mục (cần quyền quản lý);
/// tắt → nhập địa điểm trực tiếp tại ca (V83, không vào danh mục). null = không có mục này.
Future<WorkLocation?> Function()? workLocationCreator(BuildContext context) {
  if (CompanyFeatureService.instance.workLocations) {
    return canCreateWorkLocation ? () => createWorkLocation(context) : null;
  }
  return () => showInstantDialog<WorkLocation>(context, (_) => const DirectLocationDialog());
}

/// Mở hộp tạo địa điểm từ ô chọn địa điểm; trả địa điểm vừa tạo (null khi huỷ).
Future<WorkLocation?> createWorkLocation(BuildContext context) =>
    showInstantDialog<WorkLocation>(context, (_) => const WorkLocationFormDialog());

/// Tạo / sửa địa điểm làm việc (V35). Trả địa điểm đã lưu (null khi huỷ).
class WorkLocationFormDialog extends StatefulWidget {
  final WorkLocation? location;
  const WorkLocationFormDialog({this.location, super.key});

  @override
  State<WorkLocationFormDialog> createState() => _WorkLocationFormDialogState();
}

class _WorkLocationFormDialogState extends State<WorkLocationFormDialog> {
  final _formKey = GlobalKey<FormState>();
  final _repo = WorkLocationRepository();
  late final TextEditingController _codeCtrl;
  late final TextEditingController _nameCtrl;
  late final TextEditingController _addressCtrl;
  late final TextEditingController _noteCtrl;
  late String _type;
  late String _color;
  late bool _active;
  double? _lat;
  double? _lng;
  late int _radius;
  bool _saving = false;
  String? _error;

  @override
  void initState() {
    super.initState();
    final l = widget.location;
    _codeCtrl = TextEditingController(text: l?.code ?? '');
    _nameCtrl = TextEditingController(text: l?.name ?? '');
    _addressCtrl = TextEditingController(text: l?.address ?? '');
    _noteCtrl = TextEditingController(text: l?.note ?? '');
    _type = l?.type ?? 'OFFICE';
    _color = (l?.color != null && RegExp(r'^#[0-9A-Fa-f]{6}$').hasMatch(l!.color!))
        ? l.color!.toUpperCase()
        : workLocationColorHex(workLocationPalette.first);
    _active = l?.active ?? true;
    _lat = l?.latitude;
    _lng = l?.longitude;
    _radius = l?.radiusMeters ?? 100;
  }

  @override
  void dispose() {
    _codeCtrl.dispose();
    _nameCtrl.dispose();
    _addressCtrl.dispose();
    _noteCtrl.dispose();
    super.dispose();
  }

  String? _blankToNull(String v) => v.trim().isEmpty ? null : v.trim();

  Future<void> _save() async {
    if (!_formKey.currentState!.validate()) return;
    setState(() {
      _saving = true;
      _error = null;
    });
    final body = WorkLocation(
      id: widget.location?.id ?? 0,
      code: _codeCtrl.text.trim().toUpperCase(),
      name: _nameCtrl.text.trim(),
      type: _type,
      address: _blankToNull(_addressCtrl.text),
      latitude: _lat,
      longitude: _lng,
      radiusMeters: _radius,
      color: _color,
      note: _blankToNull(_noteCtrl.text),
      active: _active,
    );
    try {
      final saved = widget.location == null
          ? await _repo.create(body)
          : await _repo.update(widget.location!.id, body);
      if (mounted) Navigator.pop(context, saved);
    } catch (e) {
      if (mounted) {
        setState(() {
          _saving = false;
          _error = serverMsg(e);
        });
      }
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final isEdit = widget.location != null;
    return Dialog(
      shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(16)),
      child: ConstrainedBox(
        constraints: const BoxConstraints(maxWidth: 520),
        child: Padding(
          padding: const EdgeInsets.all(24),
          child: Form(
            key: _formKey,
            child: SingleChildScrollView(
              child: Column(
                mainAxisSize: MainAxisSize.min,
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(isEdit ? s.workLocationEdit : s.workLocationCreate,
                      style: const TextStyle(fontSize: 16, fontWeight: FontWeight.w700)),
                  const SizedBox(height: 20),
                  Wrap(spacing: 12, runSpacing: 12, children: [
                    SizedBox(
                      width: 150,
                      child: TextFormField(
                        controller: _codeCtrl,
                        maxLength: 20,
                        textCapitalization: TextCapitalization.characters,
                        decoration: InputDecoration(labelText: s.workLocationCode, counterText: ''),
                        validator: (v) => RegExp(r'^[A-Za-z0-9_.-]{1,20}$').hasMatch((v ?? '').trim())
                            ? null
                            : s.workLocationCodeInvalid,
                      ),
                    ),
                    SizedBox(
                      width: 300,
                      child: TextFormField(
                        controller: _nameCtrl,
                        maxLength: 100,
                        decoration: InputDecoration(labelText: s.workLocationName, counterText: ''),
                        validator: (v) => (v ?? '').trim().isEmpty ? s.workLocationNameRequired : null,
                      ),
                    ),
                  ]),
                  const SizedBox(height: FormSpacing.field),
                  AppDropdown<String>(
                    value: _type,
                    label: s.workLocationType,
                    onChanged: (v) => setState(() => _type = v ?? 'OTHER'),
                    items: [
                      for (final t in WorkLocation.types)
                        DropdownMenuItem(value: t, child: Text(workLocationTypeLabel(s, t))),
                    ],
                  ),
                  const SizedBox(height: FormSpacing.field),
                  TextFormField(
                    controller: _addressCtrl,
                    maxLength: 255,
                    decoration: InputDecoration(labelText: s.workLocationAddress, counterText: ''),
                  ),
                  const SizedBox(height: FormSpacing.field),
                  Text(s.workLocationColor, style: const TextStyle(fontSize: 12, fontWeight: FontWeight.w600)),
                  const SizedBox(height: 6),
                  Wrap(spacing: 8, runSpacing: 8, children: [
                    for (final c in workLocationPalette)
                      InkWell(
                        onTap: () => setState(() => _color = workLocationColorHex(c)),
                        borderRadius: BorderRadius.circular(16),
                        child: Container(
                          width: 28,
                          height: 28,
                          decoration: BoxDecoration(
                            color: c,
                            shape: BoxShape.circle,
                            border: Border.all(
                              color: _color == workLocationColorHex(c) ? Colors.black87 : Colors.transparent,
                              width: 2.5,
                            ),
                          ),
                        ),
                      ),
                  ]),
                  const SizedBox(height: 16),
                  Text(s.workLocationCoordinates, style: const TextStyle(fontSize: 12, fontWeight: FontWeight.w600)),
                  const SizedBox(height: 4),
                  Text(s.workLocationCoordinatesHint,
                      style: TextStyle(fontSize: 11, color: Theme.of(context).hintColor)),
                  const SizedBox(height: FormSpacing.field),
                  LocationPickerField(
                    latitude: _lat,
                    longitude: _lng,
                    radiusMeters: _radius,
                    onChanged: (lat, lng, radius) {
                      _lat = lat;
                      _lng = lng;
                      _radius = radius;
                    },
                  ),
                  const SizedBox(height: FormSpacing.field),
                  TextFormField(
                    controller: _noteCtrl,
                    maxLength: 255,
                    decoration: InputDecoration(labelText: s.workLocationNote, counterText: ''),
                  ),
                  SwitchListTile(
                    contentPadding: EdgeInsets.zero,
                    value: _active,
                    onChanged: (v) => setState(() => _active = v),
                    title: Text(s.workLocationActive),
                    subtitle: Text(s.workLocationActiveHint, style: const TextStyle(fontSize: 11)),
                  ),
                  if (_error != null) ...[
                    const SizedBox(height: FormSpacing.field),
                    Text(_error!, style: TextStyle(color: Theme.of(context).colorScheme.error, fontSize: 12)),
                  ],
                  const SizedBox(height: 16),
                  Row(mainAxisAlignment: MainAxisAlignment.end, children: [
                    TextButton(
                        onPressed: _saving ? null : () => Navigator.pop(context, false), child: Text(s.cancel)),
                    const SizedBox(width: 8),
                    FilledButton(
                      onPressed: _saving ? null : _save,
                      child: _saving
                          ? const SizedBox(width: 16, height: 16, child: CircularProgressIndicator(strokeWidth: 2))
                          : Text(s.save),
                    ),
                  ]),
                ],
              ),
            ),
          ),
        ),
      ),
    );
  }
}
