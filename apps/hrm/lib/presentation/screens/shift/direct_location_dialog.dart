import 'package:flutter/material.dart';

import 'package:bosskin_core/core/utils/error_utils.dart';
import '../../../data/repositories/work_location_repository.dart';
import 'package:bosskin/l10n/app_localizations.dart';
import '../../widgets/location_picker_field.dart';

/// Địa điểm nhập trực tiếp tại ca (V83) — dùng khi công ty tắt "Quản lý địa điểm": tên + vị trí + bán kính,
/// không đưa vào danh mục. Trả địa điểm (có id) để gắn vào phân ca; null khi huỷ.
class DirectLocationDialog extends StatefulWidget {
  const DirectLocationDialog({super.key});

  @override
  State<DirectLocationDialog> createState() => _DirectLocationDialogState();
}

class _DirectLocationDialogState extends State<DirectLocationDialog> {
  final _formKey = GlobalKey<FormState>();
  final _nameCtrl = TextEditingController();
  double? _lat;
  double? _lng;
  int _radius = 100;
  bool _saving = false;
  String? _error;

  @override
  void dispose() {
    _nameCtrl.dispose();
    super.dispose();
  }

  Future<void> _save() async {
    if (!_formKey.currentState!.validate()) return;
    setState(() {
      _saving = true;
      _error = null;
    });
    try {
      final saved = await WorkLocationRepository()
          .resolveDirect(name: _nameCtrl.text.trim(), latitude: _lat, longitude: _lng, radiusMeters: _radius);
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
                  Text(s.workLocationCreate, style: const TextStyle(fontSize: 16, fontWeight: FontWeight.w700)),
                  const SizedBox(height: 16),
                  TextFormField(
                    controller: _nameCtrl,
                    maxLength: 100,
                    decoration: InputDecoration(labelText: s.workLocationName, counterText: ''),
                    validator: (v) => (v ?? '').trim().isEmpty ? s.workLocationNameRequired : null,
                  ),
                  const SizedBox(height: 12),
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
                  if (_error != null) ...[
                    const SizedBox(height: 8),
                    Text(_error!, style: TextStyle(color: Theme.of(context).colorScheme.error, fontSize: 12)),
                  ],
                  const SizedBox(height: 16),
                  Row(mainAxisAlignment: MainAxisAlignment.end, children: [
                    TextButton(onPressed: _saving ? null : () => Navigator.pop(context), child: Text(s.cancel)),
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
