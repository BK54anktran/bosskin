import 'package:flutter/material.dart';

import 'package:bosskin_core/core/utils/error_utils.dart';
import '../../../core/utils/timeclock_utils.dart';
import '../../../data/models/timeclock.dart';
import '../../../data/repositories/timeclock_repository.dart';
import 'package:bosskin_core/l10n/app_localizations.dart';
import 'package:bosskin_core/presentation/widgets/app_dropdown.dart';

/// Cách đọc dữ liệu máy chấm công (V60) + ô thử trên dữ liệu mẫu. Sửa thẳng vào [mapping].
class TimeclockMappingEditor extends StatefulWidget {
  final TimeclockMapping mapping;

  /// Cho phép định dạng "tham số URL" (chỉ hợp với máy đẩy lên).
  final bool allowQuery;
  const TimeclockMappingEditor({required this.mapping, this.allowQuery = true, super.key});

  @override
  State<TimeclockMappingEditor> createState() => _TimeclockMappingEditorState();
}

class _TimeclockMappingEditorState extends State<TimeclockMappingEditor> {
  static const _fixedFormats = ['ISO', 'EPOCH_S', 'EPOCH_MS'];

  late final TextEditingController _records;
  late final TextEditingController _code;
  late final TextEditingController _time;
  late final TextEditingController _date;
  late final TextEditingController _delimiter;
  late final TextEditingController _pattern;
  late final TextEditingController _zone;
  final _sample = TextEditingController();
  bool _patternMode = false;
  bool _testing = false;
  TimeclockMappingTest? _result;
  String? _testError;

  TimeclockMapping get _m => widget.mapping;

  @override
  void initState() {
    super.initState();
    _records = TextEditingController(text: _m.recordsPath ?? '');
    _code = TextEditingController(text: _m.codeField);
    _time = TextEditingController(text: _m.timeField);
    _date = TextEditingController(text: _m.dateField ?? '');
    _delimiter = TextEditingController(text: _m.delimiter == '\t' ? '\\t' : (_m.delimiter ?? ','));
    _patternMode = !_fixedFormats.contains(_m.timeFormat);
    _pattern = TextEditingController(text: _patternMode ? _m.timeFormat : '');
    _zone = TextEditingController(text: _m.timeZone == 'COMPANY' ? '' : _m.timeZone);
  }

  @override
  void dispose() {
    for (final c in [_records, _code, _time, _date, _delimiter, _pattern, _zone, _sample]) {
      c.dispose();
    }
    super.dispose();
  }

  Future<void> _test() async {
    setState(() {
      _testing = true;
      _testError = null;
      _result = null;
    });
    try {
      final r = await TimeclockRepository().testMapping(_m, _sample.text);
      if (mounted) setState(() => _result = r);
    } catch (e) {
      if (mounted) setState(() => _testError = serverMsg(e));
    } finally {
      if (mounted) setState(() => _testing = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final formats = [
      const DropdownMenuItem(value: 'JSON', child: Text('JSON')),
      const DropdownMenuItem(value: 'CSV', child: Text('CSV')),
      const DropdownMenuItem(value: 'XML', child: Text('XML')),
      const DropdownMenuItem(value: 'TEXT', child: Text('TEXT')),
      if (widget.allowQuery) DropdownMenuItem(value: 'QUERY', child: Text(s.timeclockMapFormatQuery)),
    ];
    final timeFormats = [
      const DropdownMenuItem(value: 'ISO', child: Text('ISO 8601')),
      DropdownMenuItem(value: 'EPOCH_S', child: Text(s.timeclockMapTimeFormatEpochS)),
      DropdownMenuItem(value: 'EPOCH_MS', child: Text(s.timeclockMapTimeFormatEpochMs)),
      DropdownMenuItem(value: 'PATTERN', child: Text(s.timeclockMapTimeFormatPattern)),
    ];
    return Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
      AppDropdown<String>(
        value: _m.format,
        label: s.timeclockMapFormat,
        items: formats,
        onChanged: (v) => setState(() => _m.format = v ?? _m.format),
      ),
      if (_m.format == 'JSON' || _m.format == 'XML') ...[
        const SizedBox(height: 12),
        TextField(
          controller: _records,
          decoration: InputDecoration(labelText: s.timeclockMapRecordsPath, hintText: 'data.events'),
          onChanged: (v) => _m.recordsPath = v,
        ),
      ],
      if (_m.format == 'TEXT') ...[
        const SizedBox(height: 12),
        AppDropdown<String>(
          value: _m.textLayout ?? 'KEYVALUE',
          label: s.timeclockMapTextLayout,
          items: [
            DropdownMenuItem(value: 'KEYVALUE', child: Text(s.timeclockMapTextKeyValue)),
            DropdownMenuItem(value: 'FIXED', child: Text(s.timeclockMapTextFixed)),
          ],
          onChanged: (v) => setState(() => _m.textLayout = v),
        ),
      ],
      if (_m.format == 'CSV' || (_m.format == 'TEXT' && (_m.textLayout ?? 'KEYVALUE') == 'KEYVALUE')) ...[
        const SizedBox(height: 12),
        TextField(
          controller: _delimiter,
          decoration: InputDecoration(labelText: s.timeclockMapDelimiter, hintText: ', ; \\t WS'),
          onChanged: (v) => _m.delimiter = v == '\\t' ? '\t' : v,
        ),
      ],
      if (_m.format == 'CSV')
        SwitchListTile(
          contentPadding: EdgeInsets.zero,
          value: _m.hasHeader,
          onChanged: (v) => setState(() => _m.hasHeader = v),
          title: Text(s.timeclockMapHasHeader),
        ),
      const SizedBox(height: 12),
      TextField(controller: _code, decoration: InputDecoration(labelText: s.timeclockMapCodeField), onChanged: (v) => _m.codeField = v),
      const SizedBox(height: 12),
      TextField(controller: _time, decoration: InputDecoration(labelText: s.timeclockMapTimeField), onChanged: (v) => _m.timeField = v),
      const SizedBox(height: 12),
      TextField(controller: _date, decoration: InputDecoration(labelText: s.timeclockMapDateField), onChanged: (v) => _m.dateField = v),
      const SizedBox(height: 12),
      AppDropdown<String>(
        value: _patternMode ? 'PATTERN' : _m.timeFormat,
        label: s.timeclockMapTimeFormat,
        items: timeFormats,
        onChanged: (v) => setState(() {
          _patternMode = v == 'PATTERN';
          _m.timeFormat = _patternMode ? _pattern.text : (v ?? 'ISO');
        }),
      ),
      if (_patternMode) ...[
        const SizedBox(height: 12),
        TextField(
          controller: _pattern,
          decoration: InputDecoration(labelText: s.timeclockMapTimePattern, hintText: 'dd/MM/yyyy HH:mm:ss'),
          onChanged: (v) => _m.timeFormat = v,
        ),
      ],
      const SizedBox(height: 12),
      TextField(
        controller: _zone,
        decoration: InputDecoration(labelText: s.timeclockMapTimeZone, hintText: 'COMPANY · UTC · +07:00'),
        onChanged: (v) => _m.timeZone = v.trim().isEmpty ? 'COMPANY' : v.trim(),
      ),
      const SizedBox(height: 16),
      Text(s.timeclockTestTitle, style: const TextStyle(fontSize: 13, fontWeight: FontWeight.w700)),
      const SizedBox(height: 8),
      TextField(
        controller: _sample,
        minLines: 3,
        maxLines: 6,
        decoration: InputDecoration(labelText: s.timeclockTestSample),
        onChanged: (_) => setState(() {}),
      ),
      const SizedBox(height: 8),
      Align(
        alignment: Alignment.centerLeft,
        child: FilledButton.tonal(
          onPressed: _testing || _sample.text.trim().isEmpty && _m.format != 'QUERY' ? null : _test,
          child: _testing
              ? const SizedBox(width: 16, height: 16, child: CircularProgressIndicator(strokeWidth: 2))
              : Text(s.timeclockTestRun),
        ),
      ),
      if (_testError != null)
        Padding(
          padding: const EdgeInsets.only(top: 8),
          child: Text(_testError!, style: TextStyle(color: Theme.of(context).colorScheme.error, fontSize: 12)),
        ),
      if (_result != null) ...[
        const SizedBox(height: 8),
        Text(s.timeclockTestResult(_result!.valid, _result!.total), style: const TextStyle(fontSize: 12, fontWeight: FontWeight.w600)),
        for (final r in _result!.rows.take(20))
          Padding(
            padding: const EdgeInsets.only(top: 2),
            child: Text(
              r.error == null ? '${r.code} · ${timeclockDateTime(r.at!)}' : '#${r.line} ${serverKeyMsg(r.error!)}',
              style: TextStyle(fontSize: 12, color: r.error == null ? null : Theme.of(context).colorScheme.error),
            ),
          ),
      ],
    ]);
  }
}
