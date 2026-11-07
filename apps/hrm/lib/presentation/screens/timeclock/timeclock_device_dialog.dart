import 'package:flutter/material.dart';
import 'package:intl/intl.dart';

import 'package:bosskin_core/core/theme/app_theme.dart';

import 'package:bosskin_core/core/utils/company_currency_utils.dart';
import 'package:bosskin_core/core/utils/dialog_utils.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import '../../../core/utils/timeclock_utils.dart';
import '../../../data/models/timeclock.dart';
import '../../../data/repositories/timeclock_repository.dart';
import 'package:bosskin_core/l10n/app_localizations.dart';
import 'package:bosskin_core/presentation/widgets/app_dropdown.dart';
import 'package:bosskin_core/presentation/widgets/collapsible_card.dart';
import 'package:bosskin_core/presentation/widgets/date_field.dart';
import 'timeclock_mapping_editor.dart';
import 'timeclock_pull_editor.dart';
import 'timeclock_token_dialog.dart';

/// Thêm / sửa máy chấm công. Thêm: chọn cách nhận (máy đẩy lên / server gọi vào máy) → chọn mẫu theo hãng (chỉ nhập vài trường)
/// hoặc "Tuỳ chỉnh" (tự khai báo mọi thứ). Sửa: chỉnh cấu hình đã lưu. Trả máy đã lưu (null khi huỷ).
class TimeclockDeviceDialog extends StatefulWidget {
  final TimeclockDevice? device;
  const TimeclockDeviceDialog({this.device, super.key});

  @override
  State<TimeclockDeviceDialog> createState() => _TimeclockDeviceDialogState();
}

class _TimeclockDeviceDialogState extends State<TimeclockDeviceDialog> {
  static const _custom = '';

  final _formKey = GlobalKey<FormState>();
  final _repo = TimeclockRepository();
  late final TextEditingController _nameCtrl;
  late DateTime _acceptFrom;
  late bool _active;
  String _mode = 'PUSH';
  String _tplId = _custom;
  List<TimeclockTemplate> _templates = [];
  bool _loadingTpl = false;
  final Map<String, TextEditingController> _fieldCtrls = {};
  final Map<String, String> _fieldSel = {};
  late TimeclockMapping _mapping;
  late TimeclockPull _pull;
  bool _saving = false;
  bool _testing = false;
  String? _error;
  TimeclockConnectionTest? _testResult;

  bool get _isEdit => widget.device != null;
  TimeclockTemplate? get _tpl => _tplId == _custom ? null : _templates.firstWhere((t) => t.id == _tplId);

  @override
  void initState() {
    super.initState();
    final d = widget.device;
    _nameCtrl = TextEditingController(text: d?.name ?? '');
    _acceptFrom = d?.acceptFrom ?? companyToday();
    _active = d?.active ?? true;
    _mapping = d?.mapping ?? TimeclockMapping();
    _pull = d?.pull ?? TimeclockPull();
    if (!_isEdit || (d?.isDriver ?? false)) _loadTemplates();
  }

  @override
  void dispose() {
    _nameCtrl.dispose();
    for (final c in _fieldCtrls.values) {
      c.dispose();
    }
    super.dispose();
  }

  Future<void> _loadTemplates() async {
    setState(() => _loadingTpl = true);
    try {
      final list = await _repo.getTemplates();
      if (!mounted) return;
      setState(() {
        _templates = list;
        if (_isEdit) {
          _prepareEditFields();
        } else {
          _pickDefaultTemplate();
        }
      });
    } catch (e) {
      if (mounted) setState(() => _error = serverMsg(e));
    } finally {
      if (mounted) setState(() => _loadingTpl = false);
    }
  }

  /// Sửa máy dùng driver: dựng các ô theo mẫu của loại máy và điền giá trị đã lưu (bí mật để trống = giữ).
  void _prepareEditFields() {
    final d = widget.device!;
    final tp = _templates.where((t) => t.vendor == d.vendor).toList();
    if (tp.isEmpty) return;
    _tplId = tp.first.id;
    final cfg = d.driverConfig ?? const {};
    for (final f in tp.first.fields) {
      if (f.type == 'SELECT') {
        _fieldSel[f.key] = cfg[f.key]?.toString() ?? f.defaultValue ?? f.options.first;
        continue;
      }
      final saved = f.type == 'PASSWORD' ? '' : (cfg[f.key]?.toString() ?? '');
      _fieldCtrls[f.key] = TextEditingController(text: saved);
    }
  }

  /// Cấu hình kết nối và bí mật gửi lên cho loại máy dùng driver riêng.
  (Map<String, dynamic>, Map<String, String>) _driverPayload(String vendor, Map<String, String> v) {
    String t(String k) => (v[k] ?? '').trim();
    final secrets = <String, String>{};
    // Sửa máy: giữ các tuỳ chọn đã lưu mà form không có (vd. chu kỳ gọi)
    final cfg = <String, dynamic>{...?widget.device?.driverConfig};
    switch (vendor) {
      case 'ZK_TCP':
        cfg['host'] = t('host');
        cfg['port'] = int.tryParse(t('port')) ?? 4370;
        if (!_isEdit) cfg['intervalSeconds'] = _pull.intervalSeconds;
        if (t('commKey').isNotEmpty) secrets['commKey'] = t('commKey');
      case 'SOCKET':
        cfg['host'] = t('host');
        cfg['port'] = int.tryParse(t('port')) ?? 0;
        cfg['protocol'] = v['protocol'] ?? 'TCP';
        cfg['request'] = t('request');
        if (t('readUntil').isNotEmpty) {
          cfg['readUntil'] = t('readUntil');
        } else {
          cfg.remove('readUntil');
        }
        if (t('username').isNotEmpty) {
          cfg['username'] = t('username');
        } else {
          cfg.remove('username');
        }
        if (!_isEdit) cfg['intervalSeconds'] = _pull.intervalSeconds;
        if (t('password').isNotEmpty) secrets['password'] = t('password');
      case 'WEBSOCKET':
        cfg['url'] = t('url');
        final hasToken = t('token').isNotEmpty || (widget.device?.secretsSet.contains('token') ?? false);
        cfg['authType'] = hasToken ? 'BEARER' : 'NONE';
        if (t('token').isNotEmpty) secrets['token'] = t('token');
      case 'MQTT':
        cfg['brokerUrl'] = t('brokerUrl');
        cfg['topic'] = t('topic');
        cfg['qos'] = 1;
        if (t('username').isNotEmpty) cfg['username'] = t('username');
        if (t('password').isNotEmpty) secrets['password'] = t('password');
    }
    return (cfg, secrets);
  }

  String get _driverVendor => _isEdit ? widget.device!.vendor : (_tpl?.vendor ?? '');
  bool get _isDriver => TimeclockDevice.driverVendors.contains(_driverVendor);

  /// Thử gọi vào máy HTTP với cấu hình đang soạn (chưa lưu): không ghi lượt quẹt nào.
  bool get _canTestPull {
    final d = widget.device;
    if (_isEdit) return d!.isPull;
    final t = _tpl;
    return _mode == 'PULL' && (t == null || t.vendor == 'HTTP_PULL');
  }

  Future<void> _testConnection() async {
    if (!_formKey.currentState!.validate()) return;
    setState(() {
      _testing = true;
      _testResult = null;
      _error = null;
    });
    try {
      final Map<String, dynamic> body;
      if (_isDriver) {
        final (cfg, secrets) = _driverPayload(_driverVendor, _values());
        body = {'vendor': _driverVendor, 'driverConfig': cfg, 'secrets': secrets};
        if (_driverVendor != 'ZK_TCP') body['mapping'] = _mapping.toJson();
      } else {
        final pull = _tpl == null ? _pull : _filledPull(_values());
        body = {'vendor': 'HTTP_PULL', 'driverConfig': pull.toJson(), 'mapping': _mapping.toJson()};
      }
      if (_isEdit) body['deviceId'] = widget.device!.id;
      final r = await _repo.testConnection(body);
      if (mounted) setState(() => _testResult = r);
    } catch (e) {
      if (mounted) setState(() => _error = serverMsg(e));
    } finally {
      if (mounted) setState(() => _testing = false);
    }
  }

  String _testText(AppLocalizations s, TimeclockConnectionTest r) {
    if (!r.ok) return s.timeclockTestFailed(timeclockPullErrorLabel(s, r.error ?? ''));
    if (r.note == 'no_messages') return s.timeclockTestOkNoMessages;
    if (r.note == 'broker_only') return s.timeclockTestOkBroker;
    return _driverVendor == 'ZK_TCP' || !_isDriver ? s.timeclockTestOkRows(r.total) : s.timeclockTestOk;
  }

  List<TimeclockTemplate> get _modeTemplates => _templates.where((t) => t.mode == _mode).toList();

  void _pickDefaultTemplate() {
    final list = _modeTemplates;
    _selectTemplate(list.isEmpty ? _custom : list.first.id);
  }

  void _selectTemplate(String id) {
    _tplId = id;
    for (final c in _fieldCtrls.values) {
      c.dispose();
    }
    _fieldCtrls.clear();
    _fieldSel.clear();
    final t = _tpl;
    if (t == null) {
      _mapping = TimeclockMapping();
      _pull = TimeclockPull();
      return;
    }
    for (final f in t.fields) {
      if (f.type == 'SELECT') {
        _fieldSel[f.key] = f.defaultValue ?? f.options.first;
      } else {
        _fieldCtrls[f.key] = TextEditingController(text: f.defaultValue ?? '');
      }
    }
    _mapping = t.mapping == null ? TimeclockMapping() : TimeclockMapping.fromJson(t.mapping!.toJson());
    _pull = t.pull == null ? TimeclockPull() : TimeclockPull.fromJson(t.pull!.toJson());
  }

  String _fieldLabel(AppLocalizations s, String key) => switch (key) {
        'serial' => s.timeclockSerial,
        'scheme' => s.timeclockFieldScheme,
        'host' => s.timeclockFieldHost,
        'username' => s.timeclockFieldUsername,
        'password' => s.timeclockFieldPassword,
        'port' => s.timeclockFieldPort,
        'commKey' => s.timeclockFieldCommKey,
        'url' => s.timeclockFieldUrl,
        'token' => s.timeclockFieldToken,
        'brokerUrl' => s.timeclockFieldBrokerUrl,
        'topic' => s.timeclockFieldTopic,
        'request' => s.timeclockFieldRequest,
        'readUntil' => s.timeclockFieldReadUntil,
        'protocol' => s.timeclockFieldProtocol,
        _ => key,
      };

  Map<String, String> _values() => {
        for (final e in _fieldCtrls.entries) e.key: e.value.text.trim(),
        ..._fieldSel,
      };

  /// Thay `${khoá}` của mẫu bằng giá trị đã nhập.
  String? _fill(String? text, Map<String, String> v) =>
      text?.replaceAllMapped(RegExp(r'\$\{(\w+)\}'), (m) => v[m.group(1)] ?? '');

  TimeclockPull _filledPull(Map<String, String> v) {
    final p = TimeclockPull.fromJson(_pull.toJson());
    p.url = _fill(p.url, v) ?? '';
    p.body = _fill(p.body, v);
    p.loginUrl = _fill(p.loginUrl, v);
    p.loginBody = _fill(p.loginBody, v);
    p.headers = p.headers.map((k, val) => MapEntry(k, _fill(val, v) ?? ''));
    if (v['username']?.isNotEmpty == true) p.username = v['username'];
    if (v['password']?.isNotEmpty == true) p.password = v['password'];
    p.intervalSeconds = _pull.intervalSeconds;
    p.windowMinutes = _pull.windowMinutes;
    return p;
  }

  Future<void> _save() async {
    if (!_formKey.currentState!.validate()) return;
    setState(() {
      _saving = true;
      _error = null;
    });
    try {
      final base = <String, dynamic>{'name': _nameCtrl.text.trim(), 'acceptFrom': _dayText(_acceptFrom), 'active': _active};
      final d = widget.device;
      TimeclockDevice saved;
      if (d != null) {
        if (d.vendor != 'ZK_ADMS' && d.vendor != 'ZK_TCP') base['mapping'] = _mapping.toJson();
        if (d.isPull) base['pull'] = _pull.toJson();
        if (d.isDriver) {
          final (cfg, secrets) = _driverPayload(d.vendor, _values());
          base['driverConfig'] = cfg;
          if (secrets.isNotEmpty) base['secrets'] = secrets;
        }
        saved = await _repo.updateDevice(d.id, base);
      } else {
        final t = _tpl;
        if (t == null) {
          base['vendor'] = _mode == 'PULL' ? 'HTTP_PULL' : 'GENERIC';
          base['mapping'] = _mapping.toJson();
          if (_mode == 'PULL') base['pull'] = _pull.toJson();
        } else if (TimeclockDevice.driverVendors.contains(t.vendor)) {
          final (cfg, secrets) = _driverPayload(t.vendor, _values());
          base['vendor'] = t.vendor;
          base['driverConfig'] = cfg;
          if (secrets.isNotEmpty) base['secrets'] = secrets;
          if (t.vendor != 'ZK_TCP') base['mapping'] = _mapping.toJson();
        } else {
          final v = _values();
          base['template'] = t.id;
          base['templateValues'] = v;
          if (t.vendor == 'GENERIC') base['mapping'] = _mapping.toJson();
          if (t.vendor == 'HTTP_PULL') base['pull'] = _filledPull(v).toJson();
        }
        saved = await _repo.createDevice(base);
      }
      if (!mounted) return;
      final token = saved.ingestToken;
      if (token != null) await showInstantDialog<void>(context, (_) => TimeclockTokenDialog(token: token));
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

  static String _dayText(DateTime d) =>
      '${d.year.toString().padLeft(4, '0')}-${d.month.toString().padLeft(2, '0')}-${d.day.toString().padLeft(2, '0')}';

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final t = _tpl;
    final d = widget.device;
    final custom = !_isEdit && t == null;
    // Khối cấu hình: sửa máy (theo loại máy), thêm với "Tuỳ chỉnh", hoặc mẫu máy đẩy lên loại chung (chỉnh tên trường)
    final driverMapping = _isDriver && _driverVendor != 'ZK_TCP';
    final showMapping = _isEdit ? (d!.vendor != 'ZK_ADMS' && d.vendor != 'ZK_TCP') : (custom || t?.vendor == 'GENERIC' || driverMapping);
    final showPull = _isEdit ? d!.isPull : (_mode == 'PULL' && custom);
    final pullTemplate = !_isEdit && _mode == 'PULL' && t != null && (t.vendor == 'HTTP_PULL' || t.vendor == 'ZK_TCP');
    return Dialog(
      shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(16)),
      child: ConstrainedBox(
        constraints: const BoxConstraints(maxWidth: 520),
        child: Padding(
          padding: const EdgeInsets.all(24),
          child: Form(
            key: _formKey,
            child: SingleChildScrollView(
              child: Column(mainAxisSize: MainAxisSize.min, crossAxisAlignment: CrossAxisAlignment.start, children: [
                Text(_isEdit ? s.timeclockDeviceEdit : s.timeclockDeviceAdd, style: const TextStyle(fontSize: 16, fontWeight: FontWeight.w700)),
                const SizedBox(height: 20),
                if (!_isEdit) ...[
                  SizedBox(
                    width: double.infinity,
                    child: SegmentedButton<String>(
                      showSelectedIcon: false,
                      segments: [
                        ButtonSegment(value: 'PUSH', label: Text(s.timeclockModePush, overflow: TextOverflow.ellipsis)),
                        ButtonSegment(value: 'PULL', label: Text(s.timeclockModePull, overflow: TextOverflow.ellipsis)),
                      ],
                      selected: {_mode},
                      onSelectionChanged: (v) => setState(() {
                        _mode = v.first;
                        _pickDefaultTemplate();
                      }),
                    ),
                  ),
                  const SizedBox(height: 12),
                  if (_loadingTpl)
                    const Center(child: Padding(padding: EdgeInsets.all(8), child: CircularProgressIndicator(strokeWidth: 2)))
                  else
                    AppDropdown<String>(
                      value: _tplId,
                      label: s.timeclockTemplate,
                      items: [
                        for (final tp in _modeTemplates) DropdownMenuItem(value: tp.id, child: Text(timeclockTemplateLabel(s, tp.id))),
                        DropdownMenuItem(value: _custom, child: Text(s.timeclockTemplateCustom)),
                      ],
                      onChanged: (v) => setState(() => _selectTemplate(v ?? _custom)),
                    ),
                  const SizedBox(height: 12),
                ],
                if (_isEdit && d!.serialNo != null) ...[
                  TextFormField(initialValue: d.serialNo, readOnly: true, decoration: InputDecoration(labelText: s.timeclockSerial)),
                  const SizedBox(height: 12),
                ],
                TextFormField(
                  controller: _nameCtrl,
                  maxLength: 100,
                  decoration: InputDecoration(labelText: s.timeclockDeviceName, counterText: ''),
                  validator: (v) => (v ?? '').trim().isEmpty ? s.requiredField : null,
                ),
                if (t != null || (_isEdit && d!.isDriver && _tpl != null))
                  for (final f in (_tpl ?? t)!.fields) ...[
                    const SizedBox(height: 12),
                    if (f.type == 'SELECT')
                      AppDropdown<String>(
                        value: _fieldSel[f.key],
                        label: _fieldLabel(s, f.key),
                        items: [for (final o in f.options) DropdownMenuItem(value: o, child: Text(o))],
                        onChanged: (v) => setState(() => _fieldSel[f.key] = v ?? _fieldSel[f.key]!),
                      )
                    else
                      TextFormField(
                        controller: _fieldCtrls[f.key],
                        obscureText: f.type == 'PASSWORD',
                        decoration: InputDecoration(
                          labelText: f.key == 'host' && (_driverVendor == 'ZK_TCP' || _driverVendor == 'SOCKET') ? s.timeclockFieldHostName : _fieldLabel(s, f.key),
                          hintText: f.type == 'PASSWORD' && (d?.secretsSet.contains(f.key) ?? false) ? '••••••••' : null,
                        ),
                        validator: (v) => f.required && (v ?? '').trim().isEmpty ? s.requiredField : null,
                      ),
                  ],
                const SizedBox(height: 12),
                DateField(
                  label: s.timeclockAcceptFrom,
                  value: _acceptFrom,
                  onChanged: (v) => setState(() => _acceptFrom = v ?? _acceptFrom),
                ),
                SwitchListTile(
                  contentPadding: EdgeInsets.zero,
                  value: _active,
                  onChanged: (v) => setState(() => _active = v),
                  title: Text(s.timeclockDeviceActive),
                ),
                if (pullTemplate) ...[
                  const SizedBox(height: 4),
                  TextFormField(
                    initialValue: '${_pull.intervalSeconds}',
                    keyboardType: TextInputType.number,
                    decoration: InputDecoration(labelText: s.timeclockPullInterval),
                    onChanged: (v) => _pull.intervalSeconds = int.tryParse(v) ?? _pull.intervalSeconds,
                  ),
                ],
                if (showPull) ...[
                  const SizedBox(height: 8),
                  CollapsibleCard(
                    title: s.timeclockPullTitle,
                    initiallyExpanded: true,
                    children: [
                      const SizedBox(height: 4),
                      TimeclockPullEditor(key: ValueKey('pull-$_tplId-$_mode'), pull: _pull, hasSecret: d?.pullHasSecret ?? false),
                    ],
                  ),
                ],
                if (showMapping) ...[
                  const SizedBox(height: 8),
                  CollapsibleCard(
                    title: s.timeclockMappingTitle,
                    initiallyExpanded: custom || (_isEdit && d!.mapping == null),
                    children: [
                      const SizedBox(height: 4),
                      TimeclockMappingEditor(
                        key: ValueKey('map-$_tplId-$_mode'),
                        mapping: _mapping,
                        allowQuery: !(showPull),
                      ),
                    ],
                  ),
                ],
                if ((_isDriver && _tpl != null) || _canTestPull) ...[
                  const SizedBox(height: 12),
                  Align(
                    alignment: Alignment.centerLeft,
                    child: OutlinedButton(
                      onPressed: _testing || _saving ? null : _testConnection,
                      child: _testing
                          ? const SizedBox(width: 16, height: 16, child: CircularProgressIndicator(strokeWidth: 2))
                          : Text(s.timeclockTestConnection),
                    ),
                  ),
                  if (_testResult != null) ...[
                    const SizedBox(height: 8),
                    Text(_testText(s, _testResult!),
                        style: TextStyle(fontSize: 12, color: _testResult!.ok ? AppTheme.success : Theme.of(context).colorScheme.error)),
                    for (final r in _testResult!.rows)
                      Text('${r.code ?? ''}  ${r.at == null ? '' : DateFormat('dd/MM HH:mm:ss').format(r.at!)}',
                          style: TextStyle(fontSize: 12, color: AppTheme.textSecondary)),
                  ],
                ],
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
              ]),
            ),
          ),
        ),
      ),
    );
  }
}
