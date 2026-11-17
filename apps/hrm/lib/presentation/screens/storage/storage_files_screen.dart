import 'package:bosskin/core/utils/storage_utils.dart';
import 'package:bosskin/data/models/employee_document.dart';
import 'package:bosskin/l10n/app_localizations.dart';
import 'package:bosskin/presentation/widgets/document_widgets.dart';
import 'dart:typed_data';

import 'package:dio/dio.dart';
import 'package:flutter/material.dart';

import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import 'package:bosskin_core/core/utils/file_picker_utils.dart';
import 'package:bosskin_core/core/utils/file_saver_utils.dart';
import 'package:bosskin_core/data/services/auth_service.dart';
import 'package:bosskin_core/core/utils/text_utils.dart';
import 'package:bosskin_core/data/services/api_service.dart';
import 'package:bosskin_core/presentation/widgets/empty_state.dart';
import 'package:bosskin_core/presentation/widgets/pagination_bar.dart';
import 'package:bosskin_core/presentation/widgets/search_text_field.dart';

/// Quản lý file của công ty: cây thư mục (loại → tháng), tìm theo tên, tải về bằng link ký. Quyền theo từng loại do máy chủ quyết.
class StorageFilesScreen extends StatefulWidget {
  const StorageFilesScreen({super.key});

  @override
  State<StorageFilesScreen> createState() => _StorageFilesScreenState();
}

class _StorageFilesScreenState extends State<StorageFilesScreen> {
  final _api = ApiService.instance;
  final _searchCtrl = TextEditingController();
  List<Map<String, dynamic>> _tree = [];
  List<Map<String, dynamic>> _items = [];
  String? _category;
  String? _month;
  int _page = 0;
  int _size = 20;
  int _total = 0;
  bool _loading = true;
  String? _error;
  final Map<int, bool> _selected = {};   // id → xoá được; giữ nguyên khi chuyển trang, xoá khi đổi thư mục / tìm kiếm
  bool _selectMode = false;
  final ScrollController _crumbCtrl = ScrollController();   // đường dẫn điện thoại: cuộn ngang, luôn thấy cấp cuối
  BuildContext? _sheetCtx;                  // hộp chọn thư mục trên điện thoại (đang mở)
  final ValueNotifier<int> _treeRev = ValueNotifier(0);   // báo hộp chọn thư mục vẽ lại khi mở / thu gọn
  String _sort = 'date', _dir = 'desc';   // date | name | size
  final Set<int> _collapsedFolders = {};   // thư mục tự tạo đang thu gọn (mặc định mở hết)
  List<Map<String, dynamic>> _folders = [];   // thư mục người dùng tự tạo (phẳng)
  int? _folderId;
  bool _busy = false;

  @override
  void initState() {
    super.initState();
    _loadTree();
    _loadFolders();
    _loadFiles();
  }

  bool _can(String code) => AuthService.instance.currentUser?.can(code) ?? false;
  bool get _canViewFolders => _can('STORAGE_VIEW');
  bool get _canUpload => _can('STORAGE_UPLOAD');
  bool get _canManageFolders => _can('STORAGE_MANAGE');

  @override
  void dispose() {
    _searchCtrl.dispose();
    _crumbCtrl.dispose();
    super.dispose();
  }

  Future<void> _loadTree() async {
    try {
      final r = await _api.dio.get<List<dynamic>>('/storage/tree');
      if (mounted) setState(() => _tree = (r.data ?? const []).cast<Map<String, dynamic>>());
    } catch (e) {
      if (mounted) setState(() => _error = serverMsg(e));
    }
  }

  Future<void> _loadFolders() async {
    if (!_canViewFolders) return;
    try {
      final r = await _api.dio.get<List<dynamic>>('/storage/folders');
      if (mounted) setState(() => _folders = (r.data ?? const []).cast<Map<String, dynamic>>());
    } catch (e) {
      if (mounted) setState(() => _error = serverMsg(e));
    }
  }

  Future<void> _loadFiles() async {
    setState(() => _loading = true);
    try {
      final r = await _api.dio.get<Map<String, dynamic>>('/storage/files', queryParameters: {
        if (_category != null) 'category': _category,
        if (_folderId != null) 'folderId': _folderId,
        if (_month != null) 'month': _month,
        if (_searchCtrl.text.trim().isNotEmpty) 'keyword': _searchCtrl.text.trim(),
        'sort': _sort,
        'dir': _dir,
        'page': _page,
        'size': _size,
      });
      if (!mounted) return;
      setState(() {
        _items = (r.data!['items'] as List).cast<Map<String, dynamic>>();
        _total = (r.data!['total'] as num).toInt();
        _error = null;
      });
    } catch (e) {
      if (mounted) setState(() => _error = serverMsg(e));
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  void _select(String? category, String? month) {
    setState(() { _category = category; _month = month; _folderId = null; _page = 0; _selected.clear(); });
    _loadFiles();
  }

  void _closeSheet() {
    final c = _sheetCtx;
    _sheetCtx = null;
    if (c != null && c.mounted && Navigator.canPop(c)) Navigator.pop(c);
  }

  void _openTreeSheet(AppLocalizations s) {
    showModalBottomSheet<void>(
      context: context,
      isScrollControlled: true,
      showDragHandle: true,
      builder: (ctx) {
        _sheetCtx = ctx;
        return ConstrainedBox(
          constraints: BoxConstraints(maxHeight: MediaQuery.of(ctx).size.height * 0.75),
          child: SingleChildScrollView(child: ValueListenableBuilder<int>(valueListenable: _treeRev, builder: (_, __, ___) => _folderTree(s))),
        );
      },
    ).whenComplete(() => _sheetCtx = null);
  }

  /// Gốc của khu vực "File của công ty": mọi tệp tự tải lên (kể cả trong thư mục con) + thư mục cấp 1.
  void _selectCompany() => _select('FOLDER', null);

  void _selectFolder(int id) {
    setState(() { _category = null; _month = null; _folderId = id; _page = 0; _selected.clear(); });
    _loadFiles();
  }

  Future<DocumentLink> _link(int id) async {
    final r = await _api.dio.get<Map<String, dynamic>>('/storage/files/$id/link');
    return DocumentLink.fromJson(r.data!);
  }

  List<int> get _selectedIds => _selected.keys.toList();
  bool get _anyDeletable => _selected.values.any((d) => d);

  void _toggle(Map<String, dynamic> f, bool on) {
    final id = (f['id'] as num).toInt();
    on ? _selected[id] = f['deletable'] == true : _selected.remove(id);
  }

  void _exitSelect() => setState(() { _selectMode = false; _selected.clear(); });

  Future<void> _downloadSelected() async {
    final s = AppLocalizations.of(context);
    setState(() => _busy = true);
    try {
      final r = await _api.dio.post<List<int>>('/storage/files/zip',
          data: {'ids': _selectedIds}, options: Options(responseType: ResponseType.bytes));
      await saveFileToDevice(Uint8List.fromList(r.data ?? const []), 'files.zip');
    } catch (e) {
      if (mounted) ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(await _errText(e, s)), backgroundColor: AppTheme.error));
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  /// Lỗi trả về dạng byte (responseType bytes) → đọc lại mã lỗi trong thân.
  Future<String> _errText(Object e, AppLocalizations s) async {
    if (e is DioException && e.response?.data is List<int>) {
      try {
        final txt = String.fromCharCodes(e.response!.data as List<int>);
        final m = RegExp(r'"message"\s*:\s*"([^"]+)"').firstMatch(txt);
        if (m != null) return serverKeyMsg(m.group(1)!);
      } catch (_) {}
    }
    return serverMsg(e);
  }

  Future<void> _deleteSelected({Map<String, dynamic>? single}) async {
    final s = AppLocalizations.of(context);
    final ok = await showDialog<bool>(
      context: context,
      builder: (ctx) => AlertDialog(
        title: Text(single == null ? s.storageFilesDeleteTitle : s.storageFileDeleteTitle),
        content: Text(single == null ? s.storageFilesDeleteBody : '${single['fileName']}\n\n${s.storageFilesDeleteBody}'),
        actions: [
          TextButton(onPressed: () => Navigator.pop(ctx, false), child: Text(s.cancel)),
          FilledButton(
              style: FilledButton.styleFrom(backgroundColor: AppTheme.error),
              onPressed: () => Navigator.pop(ctx, true),
              child: Text(s.storageFilesDelete)),
        ],
      ),
    );
    if (ok != true) return;
    setState(() => _busy = true);
    try {
      final r = await _api.dio.post<Map<String, dynamic>>('/storage/files/delete', data: {'ids': single == null ? _selectedIds : [(single['id'] as num).toInt()]});
      final skipped = (r.data!['skipped'] as List).length;
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(SnackBar(
            content: Text('${s.storageFilesDeleted}: ${r.data!['deleted']}${skipped > 0 ? ' · ${s.storageFilesSkipped}: $skipped' : ''}')));
      }
      if (single == null) {
        if (mounted) setState(() { _selected.clear(); _selectMode = false; });
      } else {
        _selected.remove((single['id'] as num).toInt());
      }
      await _loadTree();
      await _loadFolders();   // số tệp của thư mục tự tạo (cây bên trái) cũng đổi
      await _loadFiles();
    } catch (e) {
      if (mounted) ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(serverMsg(e)), backgroundColor: AppTheme.error));
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  Widget _selectionBar(AppLocalizations s) {
    if (!_selectMode) {
      return Padding(
        padding: const EdgeInsets.fromLTRB(16, 0, 16, 4),
        child: Row(children: [
          OutlinedButton.icon(
            onPressed: _items.isEmpty ? null : () => setState(() => _selectMode = true),
            icon: const Icon(Icons.checklist, size: 16),
            label: Text(s.storageSelectMode),
          ),
          const Spacer(),
          _sortMenu(s),
        ]),
      );
    }
    final allOnPage = _items.isNotEmpty && _items.every((f) => _selected.containsKey((f['id'] as num).toInt()));
    return Padding(
      padding: const EdgeInsets.symmetric(horizontal: 16),
      child: Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
        Expanded(child: Align(alignment: Alignment.centerLeft, child: Wrap(spacing: 8, runSpacing: 4, crossAxisAlignment: WrapCrossAlignment.center, children: [
        Checkbox(
          value: allOnPage,
          onChanged: _items.isEmpty ? null : (v) => setState(() { for (final f in _items) { _toggle(f, v == true); } }),
        ),
        Text(s.storageFilesSelectAll, style: TextStyle(color: AppTheme.textSecondary, fontSize: 13)),
        if (_selected.isNotEmpty) ...[
          Text('${s.storageFilesSelected}: ${_selected.length}', style: const TextStyle(fontWeight: FontWeight.w600)),
          OutlinedButton.icon(
            onPressed: _busy ? null : _downloadSelected,
            icon: const Icon(Icons.download_outlined, size: 16),
            label: Text(s.storageFilesDownloadZip),
          ),
          if (_anyDeletable)
            OutlinedButton.icon(
              onPressed: _busy ? null : _deleteSelected,
              style: OutlinedButton.styleFrom(foregroundColor: AppTheme.error),
              icon: const Icon(Icons.delete_outline, size: 16),
              label: Text(s.storageFilesDelete),
            ),
        ],
        TextButton(onPressed: _exitSelect, child: Text(s.cancel)),
        ]))),
        _sortMenu(s),
      ]),
    );
  }

  Future<String?> _askName(AppLocalizations s, {String? initial, bool file = false}) {
    final ctrl = TextEditingController(text: initial);
    return showDialog<String>(
      context: context,
      builder: (ctx) => AlertDialog(
        title: Text(initial == null ? s.storageNewFolder : s.storageRename),
        content: TextField(controller: ctrl, autofocus: true, maxLength: file ? 255 : 100, decoration: InputDecoration(labelText: file ? s.storageFileName : s.storageFolderName),
            onSubmitted: (v) => Navigator.pop(ctx, v)),
        actions: [
          TextButton(onPressed: () => Navigator.pop(ctx), child: Text(s.cancel)),
          FilledButton(onPressed: () => Navigator.pop(ctx, ctrl.text), child: Text(s.save)),
        ],
      ),
    );
  }

  Future<void> _folderAction(Future<void> Function() call) async {
    try {
      await call();
      await _loadFolders();
    } catch (e) {
      if (mounted) ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(serverMsg(e)), backgroundColor: AppTheme.error));
    }
  }

  Future<void> _createFolder(AppLocalizations s, int? parentId) async {
    final name = await _askName(s);
    if (name == null || name.trim().isEmpty) return;
    await _folderAction(() async {
      final r = await _api.dio.post<Map<String, dynamic>>('/storage/folders', data: {'name': name, if (parentId != null) 'parentId': parentId});
      await _loadFolders();
      if (mounted) _selectFolder((r.data!['id'] as num).toInt());
    });
  }

  Future<void> _renameFolder(AppLocalizations s, Map<String, dynamic> f) async {
    final name = await _askName(s, initial: f['name'] as String);
    if (name == null || name.trim().isEmpty || name.trim() == f['name']) return;
    await _folderAction(() => _api.dio.patch('/storage/folders/${f['id']}', data: {'name': name}));
  }

  Future<void> _renameFile(AppLocalizations s, Map<String, dynamic> f) async {
    final name = await _askName(s, initial: f['fileName'] as String, file: true);
    if (name == null || name.trim().isEmpty || name.trim() == f['fileName']) return;
    try {
      await _api.dio.patch('/storage/files/${f['id']}', data: {'name': name});
      await _loadFiles();
    } catch (e) {
      if (mounted) ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(serverMsg(e)), backgroundColor: AppTheme.error));
    }
  }

  Future<void> _deleteFolder(AppLocalizations s, Map<String, dynamic> f) async {
    final ok = await showDialog<bool>(
      context: context,
      builder: (ctx) => AlertDialog(
        title: Text(s.storageDeleteFolderTitle),
        content: Text(f['name'] as String),
        actions: [
          TextButton(onPressed: () => Navigator.pop(ctx, false), child: Text(s.cancel)),
          FilledButton(
              style: FilledButton.styleFrom(backgroundColor: AppTheme.error),
              onPressed: () => Navigator.pop(ctx, true),
              child: Text(s.storageFilesDelete)),
        ],
      ),
    );
    if (ok != true) return;
    await _folderAction(() async {
      await _api.dio.delete('/storage/folders/${f['id']}');
      if (_folderId == (f['id'] as num).toInt() && mounted) _select(null, null);
    });
  }

  Future<void> _uploadToFolder(AppLocalizations s) async {
    final id = _folderId;
    if (id == null) return;
    final picked = await pickOfficeFile();
    if (picked == null) return;
    setState(() => _busy = true);
    try {
      final form = FormData.fromMap({'files': MultipartFile.fromBytes(picked.bytes, filename: picked.filename)});
      final r = await _api.dio.post<Map<String, dynamic>>('/storage/folders/$id/upload', data: form);
      final skipped = (r.data!['skipped'] as List).cast<Map<String, dynamic>>();
      if (mounted) {
        final msg = skipped.isEmpty ? s.storageUploaded : serverKeyMsg(skipped.first['reason'] as String);
        ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(msg), backgroundColor: skipped.isEmpty ? null : AppTheme.error));
      }
      await _loadFolders();
      await _loadFiles();
    } catch (e) {
      if (mounted) ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(serverMsg(e)), backgroundColor: AppTheme.error));
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  Widget _folderMenu(AppLocalizations s, Map<String, dynamic> f, int id, {double size = 24}) {
    if (!_canUpload && !_canManageFolders) return const SizedBox.shrink();
    return PopupMenuButton<String>(
      tooltip: '',
      icon: Icon(Icons.more_vert, size: size),
      onSelected: (v) {
        _closeSheet();
        if (v == 'add') _createFolder(s, id);
        if (v == 'rename') _renameFolder(s, f);
        if (v == 'delete') _deleteFolder(s, f);
      },
      itemBuilder: (_) => [
        if (_canUpload) PopupMenuItem(value: 'add', child: Text(s.storageAddSubfolder)),
        if (_canManageFolders) PopupMenuItem(value: 'rename', child: Text(s.storageRename)),
        if (_canManageFolders) PopupMenuItem(value: 'delete', child: Text(s.storageDeleteFolder)),
      ],
    );
  }

  /// Số tệp của thư mục kể cả mọi thư mục con (chỉ để hiển thị; tổng dung lượng vẫn cộng từng thư mục một lần).
  int _subtreeFiles(int id) {
    var n = 0;
    for (final x in _folders) {
      final xid = (x['id'] as num).toInt();
      if (xid == id) n += (x['files'] as num).toInt();
      if ((x['parentId'] as num?)?.toInt() == id) n += _subtreeFiles(xid);
    }
    return n;
  }

  /// Cây thư mục tự tạo: thụt lề theo cấp, menu ⋮ (thêm thư mục con / đổi tên / xoá). Thư mục theo loại ở trên là cố định, không có menu.
  List<Widget> _userFolderNodes(AppLocalizations s, int? parentId, int depth) {
    final out = <Widget>[];
    for (final f in _folders.where((x) => (x['parentId'] as num?)?.toInt() == parentId)) {
      final id = (f['id'] as num).toInt();
      final hasChildren = _folders.any((x) => (x['parentId'] as num?)?.toInt() == id);
      final collapsed = _collapsedFolders.contains(id);
      out.add(ListTile(
        dense: true,
        contentPadding: EdgeInsets.only(left: 4.0 + depth * 18, right: 4),
        leading: Row(mainAxisSize: MainAxisSize.min, children: [
          SizedBox(
            width: 28,
            child: hasChildren
                ? IconButton(
                    padding: EdgeInsets.zero,
                    visualDensity: VisualDensity.compact,
                    icon: Icon(collapsed ? Icons.chevron_right : Icons.expand_more, size: 20),
                    onPressed: () { setState(() => collapsed ? _collapsedFolders.remove(id) : _collapsedFolders.add(id)); _treeRev.value++; },
                  )
                : null,
          ),
          const Icon(Icons.folder_outlined, size: 20),
        ]),
        title: Text('${f['name']} (${_subtreeFiles(id)})', overflow: TextOverflow.ellipsis),
        selected: _folderId == id,
        onTap: () { _selectFolder(id); _closeSheet(); },
        trailing: _folderMenu(s, f, id, size: 18),
      ));
      if (!collapsed) out.addAll(_userFolderNodes(s, id, depth + 1));
    }
    return out;
  }

  String _monthLabel(String m) => m.length == 7 ? '${m.substring(5)}/${m.substring(0, 4)}' : m;

  Widget _folderTree(AppLocalizations s) {
    return Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
      ListTile(
        dense: true,
        leading: const Icon(Icons.folder_open_outlined, size: 20),
        title: Text(s.storageFilesAll),
        selected: _category == null && _folderId == null,
        onTap: () { _select(null, null); _closeSheet(); },
      ),
      if (_tree.isNotEmpty) Divider(height: 1, color: AppTheme.border),
      for (final f in _tree)
        ExpansionTile(
          key: PageStorageKey('folder-${f['category']}'),
          dense: true,
          leading: const Icon(Icons.folder_outlined, size: 20),
          title: Text('${storageCategoryLabel(s, f['category'] as String)} (${f['files']})',
              style: TextStyle(fontWeight: _category == f['category'] && _month == null ? FontWeight.w700 : FontWeight.w500)),
          initiallyExpanded: _category == f['category'],
          onExpansionChanged: (open) { if (open) _select(f['category'] as String, null); },
          children: [
            for (final m in (f['months'] as List).cast<Map<String, dynamic>>())
              ListTile(
                dense: true,
                contentPadding: const EdgeInsets.only(left: 56, right: 16),
                title: Text('${_monthLabel(m['month'] as String)} (${m['files']})'),
                selected: _category == f['category'] && _month == m['month'],
                onTap: () { _select(f['category'] as String, m['month'] as String); _closeSheet(); },
              ),
          ],
        ),
      if (_canViewFolders) ...[
        Divider(height: 1, color: AppTheme.border),
        ListTile(
          dense: true,
          leading: const Icon(Icons.folder_shared_outlined, size: 20),
          title: Text(s.storageMyFiles, style: const TextStyle(fontWeight: FontWeight.w600)),
          selected: _category == 'FOLDER' && _folderId == null,
          onTap: () { _selectCompany(); _closeSheet(); },
          trailing: _canUpload ? IconButton(tooltip: s.storageNewFolder, icon: const Icon(Icons.create_new_folder_outlined, size: 20), onPressed: () { _closeSheet(); _createFolder(s, null); }) : null,
        ),
        ..._userFolderNodes(s, null, 0),
      ],
    ]);
  }

  /// Đường dẫn thư mục đang xem (bấm vào từng cấp để quay lại).
  Widget _breadcrumb(AppLocalizations s, {bool compact = false}) {
    final parts = <(String, VoidCallback?)>[(s.storageFilesAll, () => _select(null, null))];
    if (_folderId != null) {
      final chain = <Map<String, dynamic>>[];
      int? cur = _folderId;
      while (cur != null && chain.length < 10) {
        final f = _folders.where((x) => (x['id'] as num).toInt() == cur).firstOrNull;
        if (f == null) break;
        chain.insert(0, f);
        cur = (f['parentId'] as num?)?.toInt();
      }
      parts.add((s.storageMyFiles, _selectCompany));
      for (final f in chain) {
        final id = (f['id'] as num).toInt();
        parts.add((f['name'] as String, () => _selectFolder(id)));
      }
    } else if (_category != null) {
      final cat = _category!;
      parts.add((storageCategoryLabel(s, cat), () => _select(cat, null)));
      if (_month != null) parts.add((_monthLabel(_month!), null));
    }
    if (parts.length == 1) return const SizedBox.shrink();
    final children = <Widget>[];
    for (var i = 0; i < parts.length; i++) {
      final last = i == parts.length - 1;
      if (i > 0) children.add(Icon(Icons.chevron_right, size: 16, color: AppTheme.textMuted));
      final text = Text(parts[i].$1,
          style: TextStyle(fontSize: 13, fontWeight: last ? FontWeight.w700 : FontWeight.w500, color: last ? AppTheme.textPrimary : AppTheme.primary));
      children.add(last || parts[i].$2 == null
          ? text
          : MouseRegion(cursor: SystemMouseCursors.click, child: InkWell(onTap: parts[i].$2, child: text)));
    }
    if (compact) {
      // điện thoại: một dòng canh trái, dài quá thì cuộn ngang tới cấp cuối (thư mục đang xem)
      WidgetsBinding.instance.addPostFrameCallback((_) {
        if (_crumbCtrl.hasClients) _crumbCtrl.jumpTo(_crumbCtrl.position.maxScrollExtent);
      });
      return Padding(
        padding: const EdgeInsets.fromLTRB(16, 0, 16, 4),
        child: Align(
          alignment: Alignment.centerLeft,
          child: SingleChildScrollView(controller: _crumbCtrl, scrollDirection: Axis.horizontal, child: Row(children: [for (final c in children) Padding(padding: const EdgeInsets.only(right: 4), child: c)])),
        ),
      );
    }
    return Padding(
      padding: const EdgeInsets.fromLTRB(16, 0, 16, 8),
      child: Align(alignment: Alignment.centerLeft, child: Wrap(crossAxisAlignment: WrapCrossAlignment.center, spacing: 4, runSpacing: 4, children: children)),
    );
  }

  String _sortLabel(AppLocalizations s) => switch ('$_sort:$_dir') {
        'date:asc' => s.storageSortOldest,
        'name:asc' => s.storageSortNameAsc,
        'name:desc' => s.storageSortNameDesc,
        'size:desc' => s.storageSortSizeDesc,
        'size:asc' => s.storageSortSizeAsc,
        _ => s.storageSortNewest,
      };

  Widget _sortMenu(AppLocalizations s) {
    return PopupMenuButton<String>(
      tooltip: s.storageSort,
      onSelected: (v) {
        final p = v.split(':');
        setState(() { _sort = p[0]; _dir = p[1]; _page = 0; });
        _loadFiles();
      },
      itemBuilder: (_) => [
        for (final o in [
          ('date:desc', s.storageSortNewest),
          ('date:asc', s.storageSortOldest),
          ('name:asc', s.storageSortNameAsc),
          ('name:desc', s.storageSortNameDesc),
          ('size:desc', s.storageSortSizeDesc),
          ('size:asc', s.storageSortSizeAsc),
        ])
          CheckedPopupMenuItem(value: o.$1, checked: o.$1 == '$_sort:$_dir', child: Text(o.$2)),
      ],
      child: Padding(
        padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 6),
        child: Row(mainAxisSize: MainAxisSize.min, children: [
          Icon(Icons.sort, size: 18, color: AppTheme.textSecondary),
          const SizedBox(width: 4),
          Text(_sortLabel(s), style: TextStyle(fontSize: 13, color: AppTheme.textSecondary)),
          Icon(Icons.arrow_drop_down, size: 18, color: AppTheme.textSecondary),
        ]),
      ),
    );
  }

  /// Thư mục con của thư mục đang xem (hiện đầu danh sách); ẩn khi đang tìm kiếm.
  List<Map<String, dynamic>> get _subFolders => (_folderId == null && _category != 'FOLDER') || _searchCtrl.text.trim().isNotEmpty
      ? const []
      : (_folders.where((x) => (x['parentId'] as num?)?.toInt() == _folderId).toList()
        ..sort((a, b) => (_sort == 'name' && _dir == 'desc' ? -1 : 1) * (a['name'] as String).toLowerCase().compareTo((b['name'] as String).toLowerCase())));

  Widget _fileList(AppLocalizations s, {bool compact = false}) {
    return Column(children: [
      Padding(
        padding: EdgeInsets.fromLTRB(compact ? 8 : 16, compact ? 8 : 12, compact ? 8 : 16, compact ? 4 : 8),
        child: Row(children: [
          if (compact) IconButton(tooltip: s.storageFilesFolders, icon: const Icon(Icons.folder_outlined), onPressed: () => _openTreeSheet(s)),
          Expanded(
            child: SearchTextField(
              controller: _searchCtrl,
              hint: s.storageFilesSearchHint,
              onChanged: (_) { _page = 0; _selected.clear(); _loadFiles(); },
              onClear: () { _page = 0; _selected.clear(); _loadFiles(); },
            ),
          ),
          if (_folderId != null && _canUpload) ...[
            const SizedBox(width: 8),
            if (compact)
              IconButton.filled(tooltip: s.storageUpload, onPressed: _busy ? null : () => _uploadToFolder(s), icon: const Icon(Icons.upload_outlined, size: 20))
            else
              FilledButton.icon(
                onPressed: _busy ? null : () => _uploadToFolder(s),
                icon: const Icon(Icons.upload_outlined, size: 18),
                label: Text(s.storageUpload),
              ),
          ],
        ]),
      ),
      _breadcrumb(s, compact: compact),
      _selectionBar(s),
      Expanded(
        child: _loading
            ? const Center(child: CircularProgressIndicator())
            : (_items.isEmpty && _subFolders.isEmpty)
                ? EmptyState(icon: Icons.folder_off_outlined, message: _error ?? s.storageFilesEmpty)
                : ListView.separated(
                    padding: const EdgeInsets.symmetric(horizontal: 16),
                    itemCount: _subFolders.length + _items.length,
                    separatorBuilder: (_, __) => Divider(height: 1, color: AppTheme.border),
                    itemBuilder: (_, i) {
                      if (i < _subFolders.length) {
                        final d = _subFolders[i];
                        final did = (d['id'] as num).toInt();
                        return ListTile(
                          contentPadding: EdgeInsets.zero,
                          onTap: () => _selectFolder(did),
                          leading: const Icon(Icons.folder_outlined),
                          title: Text(d['name'] as String, overflow: TextOverflow.ellipsis),
                          subtitle: Text('${_subtreeFiles(did)} ${s.adminStorageFilesUnit}', style: TextStyle(fontSize: 12, color: AppTheme.textSecondary)),
                          trailing: _folderMenu(s, d, did),
                        );
                      }
                      final f = _items[i - _subFolders.length];
                      final date = (f['createdAt'] as String?)?.substring(0, 10) ?? '';
                      final by = f['createdBy'] as String?;
                      return ListTile(
                        contentPadding: EdgeInsets.zero,
                        onTap: _selectMode ? () => setState(() => _toggle(f, !_selected.containsKey((f['id'] as num).toInt()))) : null,
                        leading: Row(mainAxisSize: MainAxisSize.min, children: [
                          if (_selectMode)
                            Checkbox(
                              value: _selected.containsKey((f['id'] as num).toInt()),
                              onChanged: (v) => setState(() => _toggle(f, v == true)),
                            ),
                          const Icon(Icons.insert_drive_file_outlined),
                        ]),
                        title: Text(f['fileName'] as String, overflow: TextOverflow.ellipsis),
                        subtitle: Text(
                            '${formatFileSize(f['sizeBytes'] as num)} · ${storageCategoryLabel(s, f['category'] as String)} · $date${by != null ? ' · $by' : ''}',
                            style: TextStyle(fontSize: 12, color: AppTheme.textSecondary)),
                        trailing: PopupMenuButton<String>(
                          tooltip: '',
                          icon: const Icon(Icons.more_vert),
                          onSelected: (v) {
                            if (v == 'download') downloadDocument(context, () => _link((f['id'] as num).toInt()));
                            if (v == 'rename') _renameFile(s, f);
                            if (v == 'delete') _deleteSelected(single: f);
                          },
                          itemBuilder: (_) => [
                            PopupMenuItem(value: 'download', child: Text(s.storageFilesDownload)),
                            if (f['renamable'] == true) PopupMenuItem(value: 'rename', child: Text(s.storageRename)),
                            if (f['deletable'] == true) PopupMenuItem(value: 'delete', child: Text(s.storageFilesDelete)),
                          ],
                        ),
                      );
                    },
                  ),
      ),
      PaginationBar(
        total: _total,
        page: _page,
        pageSize: _size,
        onPageSizeChanged: (v) { _size = v; _page = 0; _loadFiles(); },
        onPrev: _page > 0 ? () { _page--; _loadFiles(); } : null,
        onNext: (_page + 1) * _size < _total ? () { _page++; _loadFiles(); } : null,
      ),
    ]);
  }

  Widget _totalBar(AppLocalizations s) {
    final files = _tree.fold<num>(0, (a, f) => a + (f['files'] as num)) + _folders.fold<num>(0, (a, f) => a + (f['files'] as num));
    final bytes = _tree.fold<num>(0, (a, f) => a + (f['bytes'] as num)) + _folders.fold<num>(0, (a, f) => a + (f['bytes'] as num));
    return Container(
      width: double.infinity,
      padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 12),
      decoration: BoxDecoration(border: Border(bottom: BorderSide(color: AppTheme.border))),
      child: Text('${s.adminStorageTotal}: ${storageUsageText(s, bytes, files)}',
          style: const TextStyle(fontSize: 15, fontWeight: FontWeight.w600)),
    );
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    return Column(children: [
      _totalBar(s),
      Expanded(child: _body(s)),
    ]);
  }

  Widget _body(AppLocalizations s) {
    return LayoutBuilder(builder: (context, c) {
      if (c.maxWidth >= 800) {
        return Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
          SizedBox(width: 280, child: SingleChildScrollView(child: _folderTree(s))),
          VerticalDivider(width: 1, color: AppTheme.border),
          Expanded(child: _fileList(s)),
        ]);
      }
      return _fileList(s, compact: true);
    });
  }
}
