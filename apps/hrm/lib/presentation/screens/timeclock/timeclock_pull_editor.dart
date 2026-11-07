import 'package:flutter/material.dart';

import '../../../data/models/timeclock.dart';
import 'package:bosskin_core/l10n/app_localizations.dart';
import 'package:bosskin_core/presentation/widgets/app_dropdown.dart';
import 'package:bosskin_core/presentation/widgets/collapsible_card.dart';
import '../../widgets/key_value_rows_field.dart';

/// Cách server gọi vào máy (V61). Sửa thẳng vào [pull]. [hasSecret]: máy đã lưu mật khẩu (để trống = giữ).
class TimeclockPullEditor extends StatefulWidget {
  final TimeclockPull pull;
  final bool hasSecret;
  const TimeclockPullEditor({required this.pull, this.hasSecret = false, super.key});

  @override
  State<TimeclockPullEditor> createState() => _TimeclockPullEditorState();
}

class _TimeclockPullEditorState extends State<TimeclockPullEditor> {
  late final TextEditingController _url;
  late final TextEditingController _body;
  late final TextEditingController _user;
  late final TextEditingController _password;
  late final TextEditingController _interval;
  late final TextEditingController _window;
  late final TextEditingController _loginUrl;
  late final TextEditingController _loginBody;
  late final TextEditingController _tokenPath;
  late final TextEditingController _tokenHeader;
  late final TextEditingController _pageSize;
  late final TextEditingController _maxPages;
  late final TextEditingController _timeout;
  late final TextEditingController _retries;

  TimeclockPull get _p => widget.pull;

  @override
  void initState() {
    super.initState();
    _url = TextEditingController(text: _p.url);
    _body = TextEditingController(text: _p.body ?? '');
    _user = TextEditingController(text: _p.username ?? '');
    _password = TextEditingController();
    _interval = TextEditingController(text: '${_p.intervalSeconds}');
    _window = TextEditingController(text: '${_p.windowMinutes}');
    _loginUrl = TextEditingController(text: _p.loginUrl ?? '');
    _loginBody = TextEditingController(text: _p.loginBody ?? '');
    _tokenPath = TextEditingController(text: _p.tokenPath ?? '');
    _tokenHeader = TextEditingController(text: _p.tokenHeader ?? '');
    _pageSize = TextEditingController(text: _p.pageSize?.toString() ?? '');
    _maxPages = TextEditingController(text: _p.maxPages?.toString() ?? '');
    _timeout = TextEditingController(text: _p.timeoutSeconds?.toString() ?? '');
    _retries = TextEditingController(text: _p.maxRetries?.toString() ?? '');
  }

  @override
  void dispose() {
    for (final c in [_url, _body, _user, _password, _interval, _window, _loginUrl, _loginBody, _tokenPath, _tokenHeader, _pageSize, _maxPages, _timeout, _retries]) {
      c.dispose();
    }
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final needsUser = _p.authType == 'BASIC' || _p.authType == 'DIGEST';
    return Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
      TextField(
        controller: _url,
        keyboardType: TextInputType.url,
        decoration: InputDecoration(labelText: s.timeclockPullUrl, hintText: 'https://192.168.1.50/api/events?from={from}&to={to}'),
        onChanged: (v) => _p.url = v,
      ),
      const SizedBox(height: 12),
      AppDropdown<String>(
        value: _p.method,
        label: s.timeclockPullMethod,
        items: const [DropdownMenuItem(value: 'GET', child: Text('GET')), DropdownMenuItem(value: 'POST', child: Text('POST'))],
        onChanged: (v) => setState(() => _p.method = v ?? 'GET'),
      ),
      const SizedBox(height: 12),
      KeyValueRowsField(
        label: s.timeclockPullQueryParams,
        initial: _p.queryParams,
        onChanged: (v) => _p.queryParams = v,
        lockable: true,
        initialLocked: _p.lockedParams,
        onLockedChanged: (v) => _p.lockedParams = v,
      ),
      const SizedBox(height: 12),
      KeyValueRowsField(
        label: s.timeclockPullHeaders,
        initial: _p.headers,
        onChanged: (v) => _p.headers = v,
        lockable: true,
        initialLocked: _p.lockedHeaders,
        onLockedChanged: (v) => _p.lockedHeaders = v,
      ),
      if (_p.method == 'POST') ...[
        const SizedBox(height: 12),
        TextField(
          controller: _body,
          minLines: 3,
          maxLines: 8,
          decoration: InputDecoration(labelText: s.timeclockPullBody),
          onChanged: (v) => _p.body = v,
        ),
      ],
      const SizedBox(height: 12),
      AppDropdown<String>(
        value: _p.authType,
        label: s.timeclockPullAuth,
        items: [
          DropdownMenuItem(value: 'NONE', child: Text(s.timeclockPullAuthNone)),
          const DropdownMenuItem(value: 'BASIC', child: Text('Basic')),
          const DropdownMenuItem(value: 'DIGEST', child: Text('Digest')),
          const DropdownMenuItem(value: 'BEARER', child: Text('Bearer')),
        ],
        onChanged: (v) => setState(() => _p.authType = v ?? 'NONE'),
      ),
      const SizedBox(height: 12),
      TextField(
        controller: _user,
        decoration: InputDecoration(labelText: s.timeclockFieldUsername),
        onChanged: (v) => _p.username = v,
      ),
      const SizedBox(height: 12),
      TextField(
        controller: _password,
        obscureText: true,
        decoration: InputDecoration(labelText: needsUser || _p.authType == 'BEARER' ? s.timeclockPullPassword : s.timeclockFieldPassword,
            hintText: widget.hasSecret ? '••••••••' : null),
        onChanged: (v) => _p.password = v,
      ),
      const SizedBox(height: 12),
      Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
        Expanded(
          child: TextField(
            controller: _interval,
            keyboardType: TextInputType.number,
            decoration: InputDecoration(labelText: s.timeclockPullInterval),
            onChanged: (v) => _p.intervalSeconds = int.tryParse(v) ?? _p.intervalSeconds,
          ),
        ),
        const SizedBox(width: 12),
        Expanded(
          child: TextField(
            controller: _window,
            keyboardType: TextInputType.number,
            decoration: InputDecoration(labelText: s.timeclockPullWindow),
            onChanged: (v) => _p.windowMinutes = int.tryParse(v) ?? _p.windowMinutes,
          ),
        ),
      ]),
      const SizedBox(height: 12),
      Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
        Expanded(
          child: TextField(
            controller: _timeout,
            keyboardType: TextInputType.number,
            decoration: InputDecoration(labelText: s.timeclockPullTimeout),
            onChanged: (v) => _p.timeoutSeconds = int.tryParse(v),
          ),
        ),
        const SizedBox(width: 12),
        Expanded(
          child: TextField(
            controller: _retries,
            keyboardType: TextInputType.number,
            decoration: InputDecoration(labelText: s.timeclockPullRetries),
            onChanged: (v) => _p.maxRetries = int.tryParse(v),
          ),
        ),
      ]),
      const SizedBox(height: 12),
      CollapsibleCard(
        title: s.timeclockPullLogin,
        initiallyExpanded: (_p.loginUrl ?? '').isNotEmpty,
        children: [
          const SizedBox(height: 4),
          TextField(controller: _loginUrl, decoration: InputDecoration(labelText: s.timeclockPullLoginUrl), onChanged: (v) => _p.loginUrl = v),
          const SizedBox(height: 12),
          TextField(
            controller: _loginBody,
            minLines: 2,
            maxLines: 5,
            decoration: InputDecoration(labelText: s.timeclockPullLoginBody),
            onChanged: (v) => _p.loginBody = v,
          ),
          const SizedBox(height: 12),
          TextField(controller: _tokenPath, decoration: InputDecoration(labelText: s.timeclockPullTokenPath), onChanged: (v) => _p.tokenPath = v),
          const SizedBox(height: 12),
          TextField(controller: _tokenHeader, decoration: InputDecoration(labelText: s.timeclockPullTokenHeader), onChanged: (v) => _p.tokenHeader = v),
        ],
      ),
      const SizedBox(height: 12),
      CollapsibleCard(
        title: s.timeclockPullPaging,
        initiallyExpanded: _p.pageSize != null,
        children: [
          const SizedBox(height: 4),
          Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
            Expanded(
              child: TextField(
                controller: _pageSize,
                keyboardType: TextInputType.number,
                decoration: InputDecoration(labelText: s.timeclockPullPageSize),
                onChanged: (v) => _p.pageSize = int.tryParse(v),
              ),
            ),
            const SizedBox(width: 12),
            Expanded(
              child: TextField(
                controller: _maxPages,
                keyboardType: TextInputType.number,
                decoration: InputDecoration(labelText: s.timeclockPullMaxPages),
                onChanged: (v) => _p.maxPages = int.tryParse(v),
              ),
            ),
          ]),
        ],
      ),
    ]);
  }
}
