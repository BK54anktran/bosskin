part of 'salary_formula_tab.dart';

List<Widget> buildSystemVarChips(
  AppLocalizations s,
  List<AllVariable> systemVars,
  void Function(String) onInsert, {
  bool compact = false,
}) {
  if (systemVars.isEmpty) return [];
  final grouped = <String, List<AllVariable>>{};
  for (final v in systemVars) {
    grouped.putIfAbsent(v.category ?? s.payVarCategoryOther, () => []).add(v);
  }
  final labelSize = compact ? 10.0 : 11.0;
  final chipSpacing = compact ? 4.0 : 6.0;
  final chipRunSpacing = compact ? 3.0 : 4.0;
  final sectionSpacing = compact ? 4.0 : 6.0;
  return grouped.entries.map((entry) => Column(
    crossAxisAlignment: CrossAxisAlignment.start,
    children: [
      Text(entry.key,
          style: TextStyle(fontSize: labelSize, fontWeight: FontWeight.w700, color: AppTheme.textSecondary)),
      SizedBox(height: compact ? 3 : 4),
      Wrap(
        spacing: chipSpacing, runSpacing: chipRunSpacing,
        children: entry.value.map((v) => ActionChip(
          label: Text(v.name, style: TextStyle(fontSize: labelSize, fontFamily: 'monospace')),
          tooltip: v.label,
          visualDensity: VisualDensity.compact,
          padding: compact ? EdgeInsets.zero : null,
          onPressed: () => onInsert(v.name),
        )).toList(),
      ),
      SizedBox(height: sectionSpacing),
    ],
  )).toList();
}

// ─── Shared helper: grouped global var chips (insert only, no edit) ────────────

List<Widget> buildGroupedGlobalChips(
    AppLocalizations s, List<FormulaVariable> vars, void Function(String) onInsert) {
  if (vars.isEmpty) return [];
  final globalLabel = s.payGlobalVarGroup;
  final Map<String, List<FormulaVariable>> grouped = {};
  for (final v in vars) {
    final key = (v.category?.isNotEmpty ?? false) ? v.category! : globalLabel;
    grouped.putIfAbsent(key, () => []).add(v);
  }
  final sortedKeys = grouped.keys.toList()
    ..sort((a, b) => a == globalLabel ? 1 : b == globalLabel ? -1 : a.compareTo(b));
  return sortedKeys.map((cat) => Column(
    crossAxisAlignment: CrossAxisAlignment.start,
    children: [
      Text(cat, style: TextStyle(fontSize: 11, fontWeight: FontWeight.w700,
          color: AppTheme.textSecondary)),
      const SizedBox(height: 3),
      Wrap(
        spacing: 4, runSpacing: 3,
        children: grouped[cat]!.map((v) => ActionChip(
          label: Text(v.name,
              style: const TextStyle(fontSize: 11, fontFamily: 'monospace',
                  color: AppTheme.warning)),
          tooltip: '${v.label}\n= ${v.expression}',
          visualDensity: VisualDensity.compact,
          backgroundColor: AppTheme.warning.withValues(alpha: 0.1),
          side: BorderSide(color: AppTheme.warning.withValues(alpha: 0.4)),
          onPressed: () => onInsert(v.name),
        )).toList(),
      ),
      const SizedBox(height: 4),
    ],
  )).toList();
}

// ─── Global Var Chip (same style as system chips, with small edit button) ──────

class _GlobalVarChip extends StatelessWidget {
  final String name;
  final String tooltip;
  final VoidCallback onInsert;
  final VoidCallback onEdit;

  const _GlobalVarChip({
    required this.name,
    required this.tooltip,
    required this.onInsert,
    required this.onEdit,
  });

  @override
  Widget build(BuildContext context) => Tooltip(
        message: tooltip,
        child: InputChip(
          label: Text(name, style: const TextStyle(fontSize: 11, fontFamily: 'monospace')),
          visualDensity: VisualDensity.compact,
          onPressed: onInsert,
          deleteIcon: Icon(Icons.edit, size: 12, color: AppTheme.textSecondary),
          onDeleted: onEdit,
        ),
      );
}

// ─── Var Chip with insert + edit buttons ──────────────────────────────────────

class _VarChip extends StatelessWidget {
  final String name;
  final String tooltip;
  final Color color;
  final VoidCallback onInsert;
  final VoidCallback onEdit;

  const _VarChip({
    required this.name,
    required this.tooltip,
    required this.color,
    required this.onInsert,
    required this.onEdit,
  });

  @override
  Widget build(BuildContext context) => Tooltip(
        message: tooltip,
        child: Container(
          decoration: BoxDecoration(
            color: color.withValues(alpha: 0.12),
            borderRadius: BorderRadius.circular(20),
            border: Border.all(color: color.withValues(alpha: 0.3)),
          ),
          child: Row(
            mainAxisSize: MainAxisSize.min,
            children: [
              InkWell(
                borderRadius: const BorderRadius.horizontal(left: Radius.circular(20)),
                onTap: onInsert,
                child: Padding(
                  padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 4),
                  child: Text(name,
                      style: TextStyle(fontSize: 11, fontFamily: 'monospace',
                          color: color, fontWeight: FontWeight.w600)),
                ),
              ),
              Container(width: 1, height: 18, color: color.withValues(alpha: 0.3)),
              InkWell(
                borderRadius: const BorderRadius.horizontal(right: Radius.circular(20)),
                onTap: onEdit,
                child: Padding(
                  padding: const EdgeInsets.symmetric(horizontal: 6, vertical: 4),
                  child: Icon(Icons.edit, size: 11, color: color),
                ),
              ),
            ],
          ),
        ),
      );
}

// ─── Private Variable Dialog ───────────────────────────────────────────────────
