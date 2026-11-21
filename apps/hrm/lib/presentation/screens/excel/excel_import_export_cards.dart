part of 'excel_import_export_screen.dart';

class _ExportCard extends StatelessWidget {
  final List<_TypeEntry> allTypes;
  final Set<String> selectedTypes;
  final bool exporting;
  final bool metaLoading;
  final void Function(String) onToggle;
  final void Function(List<String> keys, bool select) onToggleMany;
  final VoidCallback onExport;
  final AppLocalizations s;

  const _ExportCard({
    required this.allTypes,
    required this.selectedTypes,
    required this.exporting,
    required this.metaLoading,
    required this.onToggle,
    required this.onToggleMany,
    required this.onExport,
    required this.s,
  });

  @override
  Widget build(BuildContext context) {
    return Card(
      elevation: 0,
      shape: RoundedRectangleBorder(
        borderRadius: BorderRadius.circular(12),
        side: BorderSide(color: AppTheme.border),
      ),
      child: Padding(
        padding: const EdgeInsets.all(20),
        child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
          Row(children: [
            const Icon(Icons.upload_outlined, color: AppTheme.primary),
            const SizedBox(width: 10),
            Text(s.excelExportTitle,
                style: const TextStyle(
                    fontSize: 16, fontWeight: FontWeight.bold)),
            const SizedBox(width: 12),
            Expanded(
              child: Wrap(
                alignment: WrapAlignment.end,
                spacing: 8,
                runSpacing: 8,
                children: [
                  if (_aiPackEnabled)
                    PermissionGuard(
                      permission: 'EXCEL_IMPORT',
                      child: OutlinedButton.icon(
                        onPressed: () => showAiPackDialog(context, scope: selectedTypes.toList()),
                        icon: const Icon(Icons.auto_awesome_outlined, size: 16),
                        label: Text(s.aiPackTitle),
                      ),
                    ),
            MouseRegion(
              cursor: SystemMouseCursors.click,
              child: FilledButton.icon(
                onPressed: (exporting || metaLoading) ? null : onExport,
                icon: (exporting || metaLoading)
                    ? const SizedBox(
                        width: 14, height: 14,
                        child: CircularProgressIndicator(
                            strokeWidth: 2, color: Colors.white))
                    : const Icon(Icons.tune_outlined, size: 16),
                label: Text(selectedTypes.isEmpty
                    ? s.excelExportButton
                    : s.excelExportButtonN(selectedTypes.length)),
              ),
            ),
                ],
              ),
            ),
          ]),
          const SizedBox(height: 6),
          Text(
            s.excelExportSubtitle,
            style: TextStyle(fontSize: 12, color: AppTheme.textSecondary),
          ),
          const SizedBox(height: 16),
          _TypePicker(allTypes: allTypes, selectedTypes: selectedTypes, onToggle: onToggle, onToggleMany: onToggleMany, s: s),
          const SizedBox(height: 16),
          Container(
            padding: const EdgeInsets.all(12),
            decoration: BoxDecoration(
              color: AppTheme.tint(AppTheme.primary),
              borderRadius: BorderRadius.circular(8),
              border: Border.all(color: AppTheme.primary.withValues(alpha: 0.3)),
            ),
            child: Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
              Icon(Icons.info_outline, size: 14, color: AppTheme.primary),
              const SizedBox(width: 8),
              Expanded(
                child: Text(
                  s.excelExportHint,
                  style: TextStyle(fontSize: 12, color: AppTheme.primary),
                ),
              ),
            ]),
          ),
        ]),
      ),
    );
  }
}

// ── Import card ───────────────────────────────────────────────────────────────

class _ImportCard extends StatelessWidget {
  final ({Uint8List bytes, String filename})? pickedFile;
  final bool previewing;
  final bool importing;
  final UniversalImportResult? lastResult;
  final VoidCallback onPick;
  final VoidCallback onClear;
  final VoidCallback onPreview;
  final VoidCallback onDownloadResult;
  final VoidCallback onClearResult;
  final AppLocalizations s;

  const _ImportCard({
    required this.pickedFile,
    required this.previewing,
    required this.importing,
    required this.lastResult,
    required this.onPick,
    required this.onClear,
    required this.onPreview,
    required this.onDownloadResult,
    required this.onClearResult,
    required this.s,
  });

  @override
  Widget build(BuildContext context) {
    return Card(
      elevation: 0,
      shape: RoundedRectangleBorder(
        borderRadius: BorderRadius.circular(12),
        side: BorderSide(color: AppTheme.border),
      ),
      child: Padding(
        padding: const EdgeInsets.all(20),
        child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
          Row(children: [
            const Icon(Icons.download_outlined, color: AppTheme.secondary),
            const SizedBox(width: 10),
            Text(s.excelImportTitle,
                style: const TextStyle(
                    fontSize: 16, fontWeight: FontWeight.bold)),
          ]),
          const SizedBox(height: 6),
          Text(
            s.excelImportSubtitle,
            style: TextStyle(fontSize: 12, color: AppTheme.textSecondary),
          ),
          const SizedBox(height: 12),
          PermissionGuard(
            permission: 'EXCEL_IMPORT',
            child: Wrap(spacing: 12, runSpacing: 6, crossAxisAlignment: WrapCrossAlignment.center, children: [
              const ExcelTemplateButton(path: '/excel/template'),
              if (_aiPackEnabled)
                OutlinedButton.icon(
                  onPressed: () => showAiJsonImportDialog(context),
                  icon: const Icon(Icons.auto_awesome_outlined, size: 16),
                  label: Text(s.aiPackImportTitle),
                ),
              Text(s.excelTemplateIntro, style: TextStyle(fontSize: 12, color: AppTheme.textSecondary)),
            ]),
          ),
          const SizedBox(height: 16),
          if (pickedFile == null)
            _DropZone(onTap: onPick, s: s)
          else
            _SelectedFile(
              filename: pickedFile!.filename,
              bytes: pickedFile!.bytes,
              onClear: onClear,
              onPreview: onPreview,
              previewing: previewing || importing,
              s: s,
            ),
          if (lastResult != null) ...[
            const SizedBox(height: 12),
            _ResultBanner(
              result: lastResult!,
              onDownload: onDownloadResult,
              onDismiss: onClearResult,
              s: s,
            ),
          ],
          const SizedBox(height: 16),
          _ImportSteps(s: s),
        ]),
      ),
    );
  }
}

class _DropZone extends StatelessWidget {
  final VoidCallback onTap;
  final AppLocalizations s;
  const _DropZone({required this.onTap, required this.s});

  @override
  Widget build(BuildContext context) {
    return MouseRegion(
      cursor: SystemMouseCursors.click,
      child: GestureDetector(
        onTap: onTap,
        child: Container(
          height: 100,
          width: double.infinity,
          decoration: BoxDecoration(
            color: AppTheme.surfaceAlt,
            borderRadius: BorderRadius.circular(10),
            border: Border.all(
              color: AppTheme.primary.withValues(alpha: 0.3),
              style: BorderStyle.solid,
              width: 1.5,
            ),
          ),
          child: Column(
              mainAxisAlignment: MainAxisAlignment.center,
              crossAxisAlignment: CrossAxisAlignment.center,
              children: [
                Icon(Icons.cloud_download_outlined,
                    size: 32, color: AppTheme.primary.withValues(alpha: 0.6)),
                const SizedBox(height: 8),
                Text(s.excelImportDropzone,
                    style: TextStyle(
                        fontSize: 13,
                        color: AppTheme.primary.withValues(alpha: 0.8))),
              ]),
        ),
      ),
    );
  }
}

class _SelectedFile extends StatelessWidget {
  final String filename;
  final Uint8List bytes;
  final VoidCallback onClear;
  final VoidCallback onPreview;
  final bool previewing;
  final AppLocalizations s;

  const _SelectedFile({
    required this.filename,
    required this.bytes,
    required this.onClear,
    required this.onPreview,
    required this.previewing,
    required this.s,
  });

  String get _size {
    final kb = bytes.lengthInBytes / 1024;
    return kb < 1024
        ? '${kb.toStringAsFixed(1)} KB'
        : '${(kb / 1024).toStringAsFixed(1)} MB';
  }

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 12),
      decoration: BoxDecoration(
        color: AppTheme.tint(AppTheme.secondary),
        borderRadius: BorderRadius.circular(10),
        border: Border.all(color: AppTheme.secondary.withValues(alpha: 0.3)),
      ),
      child: Row(children: [
        const Icon(Icons.insert_drive_file_outlined,
            color: AppTheme.success, size: 28),
        const SizedBox(width: 12),
        Expanded(
          child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
            Text(filename,
                style: const TextStyle(
                    fontWeight: FontWeight.w600, fontSize: 13),
                overflow: TextOverflow.ellipsis),
            Text(_size,
                style: TextStyle(fontSize: 11, color: AppTheme.textSecondary)),
          ]),
        ),
        const SizedBox(width: 12),
        MouseRegion(
          cursor: SystemMouseCursors.click,
          child: FilledButton.icon(
            onPressed: previewing ? null : onPreview,
            style: FilledButton.styleFrom(
                backgroundColor: AppTheme.secondary),
            icon: previewing
                ? const SizedBox(
                    width: 14, height: 14,
                    child: CircularProgressIndicator(
                        strokeWidth: 2, color: Colors.white))
                : const Icon(Icons.preview_outlined, size: 16),
            label: Text(s.excelImportPreviewBtn),
          ),
        ),
        const SizedBox(width: 6),
        MouseRegion(
          cursor: SystemMouseCursors.click,
          child: IconButton(
            onPressed: onClear,
            icon: const Icon(Icons.close, size: 18),
            tooltip: s.excelImportClearFile,
            color: AppTheme.textSecondary,
          ),
        ),
      ]),
    );
  }
}

class _ImportSteps extends StatelessWidget {
  final AppLocalizations s;
  const _ImportSteps({required this.s});

  @override
  Widget build(BuildContext context) {
    final steps = [
      (Icons.upload_outlined,       s.excelStepExport),
      (Icons.edit_outlined,         s.excelStepFill),
      (Icons.download_outlined,     s.excelStepPick),
      (Icons.preview_outlined,      s.excelStepPreview),
      (Icons.check_circle_outlined, s.excelStepConfirm),
    ];
    return Row(
      children: List.generate(steps.length * 2 - 1, (i) {
        if (i.isOdd) {
          return Expanded(
              child: Divider(color: AppTheme.border, thickness: 1));
        }
        final (icon, label) = steps[i ~/ 2];
        return Expanded(
          child: Column(mainAxisSize: MainAxisSize.min, children: [
            Container(
              width: 32, height: 32,
              decoration: BoxDecoration(
                color: AppTheme.primary.withValues(alpha: 0.08),
                shape: BoxShape.circle,
              ),
              child: Icon(icon, size: 16, color: AppTheme.primary),
            ),
            const SizedBox(height: 4),
            Text(label,
                textAlign: TextAlign.center,
                style: TextStyle(fontSize: 11, color: AppTheme.textSecondary)),
          ]),
        );
      }),
    );
  }
}

// ── Result banner ─────────────────────────────────────────────────────────────

class _ResultBanner extends StatelessWidget {
  final UniversalImportResult result;
  final VoidCallback onDownload;
  final VoidCallback onDismiss;
  final AppLocalizations s;

  const _ResultBanner({
    required this.result,
    required this.onDownload,
    required this.onDismiss,
    required this.s,
  });

  @override
  Widget build(BuildContext context) {
    final hasError = result.error > 0;
    final color = hasError ? AppTheme.warning : AppTheme.success;
    final parts = <String>[];
    if (result.ok    > 0) parts.add(s.excelImportResultOk(result.ok));
    if (result.error > 0) parts.add(s.excelImportResultError(result.error));
    if (result.skip  > 0) parts.add(s.excelImportResultSkip(result.skip));

    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 10),
      decoration: BoxDecoration(
        color: color.withValues(alpha: 0.08),
        borderRadius: BorderRadius.circular(8),
        border: Border.all(color: color.withValues(alpha: 0.3)),
      ),
      child: Row(children: [
        Icon(hasError ? Icons.warning_amber_rounded : Icons.check_circle_outline,
            size: 18, color: color),
        const SizedBox(width: 10),
        Expanded(
          child: Text(parts.join(' · '),
              style: TextStyle(fontSize: 13, color: color, fontWeight: FontWeight.w600)),
        ),
        MouseRegion(
          cursor: SystemMouseCursors.click,
          child: TextButton.icon(
            onPressed: onDownload,
            icon: Icon(Icons.download_outlined, size: 16, color: color),
            label: Text(s.excelImportResultDownload, style: TextStyle(color: color, fontSize: 12)),
          ),
        ),
        IconButton(
          onPressed: onDismiss,
          icon: const Icon(Icons.close, size: 16),
          color: AppTheme.textSecondary,
          visualDensity: VisualDensity.compact,
        ),
      ]),
    );
  }
}

// ── History card ──────────────────────────────────────────────────────────────
