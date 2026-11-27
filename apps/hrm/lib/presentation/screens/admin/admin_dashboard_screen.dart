import 'package:dio/dio.dart';
import 'package:fl_chart/fl_chart.dart';
import 'package:intl/intl.dart';
import 'package:bosskin_core/presentation/screens/auth/force_change_password_screen.dart' show isStrongPassword;
import 'package:bosskin_core/core/utils/dialog_utils.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import 'package:bosskin_core/core/utils/company_identity_utils.dart';
import 'package:bosskin_core/core/utils/app_module_utils.dart';
import 'package:bosskin/core/utils/company_feature_utils.dart';
import 'package:flutter/material.dart';
import 'package:bosskin_core/presentation/widgets/search_text_field.dart';
import 'package:bosskin_core/core/utils/text_utils.dart';
import 'package:go_router/go_router.dart';
import 'package:bosskin_core/core/constants/app_constants.dart';
import 'package:bosskin/l10n/app_localizations.dart';
import 'package:bosskin_core/l10n/core_localizations.dart';
import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/data/services/auth_service.dart';
import 'package:bosskin_core/core/localization/language_service.dart';
import 'package:bosskin_core/core/config/server_config.dart';
import 'package:bosskin_core/presentation/widgets/app_dropdown.dart';
import 'package:bosskin_core/presentation/widgets/date_field.dart';
import 'package:bosskin_core/presentation/widgets/form_column.dart';
import 'trial_requests_tab.dart';
import 'billing/billing_tab.dart';
import 'system_admins_tab.dart';
import 'tax_policies_tab.dart';
import 'holiday_templates_tab.dart';
import 'server_logs_tab.dart';
import 'storage_tab.dart';
import 'mcp_keys_tab.dart';
import 'package:bosskin_core/presentation/widgets/demo_data_panel.dart';
import 'package:bosskin_core/data/repositories/demo_data_repository.dart';
import 'package:bosskin_core/core/utils/company_currency_utils.dart';

class AdminDashboardScreen extends StatefulWidget {
  const AdminDashboardScreen({super.key});

  @override
  State<AdminDashboardScreen> createState() => _AdminDashboardScreenState();
}

class _AdminDashboardScreenState extends State<AdminDashboardScreen> {
  // Mục đang mở ở menu dọc; chỉ dựng mục đã từng mở (không gọi API cả 8 mục cùng lúc).
  int _section = 0;
  final Set<int> _visited = {0};
  late final Dio _dio;

  // Companies tab
  List<Map<String, dynamic>> _companies = [];
  bool _companiesLoading = true;
  String? _companiesError;

  // Stats tab
  Map<String, dynamic>? _stats;
  bool _statsLoading = true;
  String? _statsError;
  late int _selectedYear;
  late int _selectedMonth;

  // Yêu cầu dùng thử: số yêu cầu mới hiện trên tab
  int _newTrials = 0;

  @override
  void initState() {
    super.initState();
    final now = companyNow();
    _selectedYear  = now.year;
    _selectedMonth = now.month;
    _dio = Dio(BaseOptions(
      baseUrl: ServerConfig.adminUrl,
      connectTimeout: const Duration(seconds: 30),
      receiveTimeout: const Duration(seconds: 30),
    ));
    _dio.interceptors.add(InterceptorsWrapper(
      onRequest: (options, handler) async {
        final token = await AuthService.instance.getAdminToken();
        if (token != null) options.headers['Authorization'] = 'Bearer $token';
        options.headers['Accept-Language'] =
            Localizations.localeOf(context).toLanguageTag();
        handler.next(options);
      },
    ));
    WidgetsBinding.instance.addPostFrameCallback((_) {
      if (mounted) {
        _loadCompanies();
        _loadStats();
        _loadNewTrials();
      }
    });
  }

  Future<void> _loadNewTrials() async {
    try {
      final r = await _dio.get('/trial-requests/count-new');
      if (mounted) setState(() => _newTrials = ((r.data as Map)['count'] as num).toInt());
    } catch (_) {}
  }

  @override
  void dispose() {
    super.dispose();
  }

  Future<void> _loadCompanies() async {
    setState(() { _companiesLoading = true; _companiesError = null; });
    try {
      final res = await _dio.get('/companies');
      setState(() => _companies = List<Map<String, dynamic>>.from(res.data as List));
    } catch (e) {
      setState(() => _companiesError = AppLocalizations.of(context).companyLoadError);
    } finally {
      setState(() => _companiesLoading = false);
    }
  }

  Future<void> _loadStats() async {
    setState(() { _statsLoading = true; _statsError = null; });
    try {
      final res = await _dio.get('/stats',
          queryParameters: {'year': _selectedYear, 'month': _selectedMonth});
      setState(() => _stats = res.data as Map<String, dynamic>);
    } catch (e) {
      setState(() => _statsError = AppLocalizations.of(context).adminStatsLoadError);
    } finally {
      setState(() => _statsLoading = false);
    }
  }

  Future<void> _pickMonth() async {
    final now = companyNow();
    // Hiện dialog chọn tháng/năm
    int tempYear  = _selectedYear;
    int tempMonth = _selectedMonth;
    final s = AppLocalizations.of(context);

    await showInstantDialog(context, (ctx) => StatefulBuilder(
      builder: (ctx, setS) => AlertDialog(
        title: Text(s.adminStatsPickMonth),
        contentPadding: const EdgeInsets.fromLTRB(24, 16, 24, 0),
        content: SizedBox(
          width: 320,
          child: Column(mainAxisSize: MainAxisSize.min, children: [
            // Year row
            Row(children: [
              IconButton(
                onPressed: tempYear > 2020 ? () => setS(() => tempYear--) : null,
                icon: const Icon(Icons.chevron_left),
              ),
              Expanded(child: Text('$tempYear',
                  textAlign: TextAlign.center,
                  style: const TextStyle(fontSize: 18, fontWeight: FontWeight.w700))),
              IconButton(
                onPressed: tempYear < now.year ? () => setS(() => tempYear++) : null,
                icon: const Icon(Icons.chevron_right),
              ),
            ]),
            const SizedBox(height: 12),
            // Month grid
            GridView.count(
              crossAxisCount: 4,
              shrinkWrap: true,
              mainAxisSpacing: 8,
              crossAxisSpacing: 8,
              childAspectRatio: 1.6,
              physics: const NeverScrollableScrollPhysics(),
              children: List.generate(12, (i) {
                final mo = i + 1;
                final isFuture = tempYear == now.year && mo > now.month;
                final isSelected = mo == tempMonth && tempYear == _selectedYear;
                return MouseRegion(
                  cursor: isFuture ? SystemMouseCursors.basic : SystemMouseCursors.click,
                  child: GestureDetector(
                    onTap: isFuture ? null : () => setS(() => tempMonth = mo),
                    child: AnimatedContainer(
                      duration: const Duration(milliseconds: 150),
                      decoration: BoxDecoration(
                        color: isSelected
                            ? const Color(0xFF6366F1) // ui: ok
                            : mo == tempMonth
                                ? AppTheme.tint(AppTheme.primary)
                                : Colors.transparent,
                        borderRadius: BorderRadius.circular(8),
                        border: Border.all(
                          color: isSelected
                              ? const Color(0xFF6366F1) // ui: ok
                              : AppTheme.border,
                        ),
                      ),
                      alignment: Alignment.center,
                      child: Text(s.dashMonthShort('$mo'),
                          style: TextStyle(
                            fontSize: 13,
                            fontWeight: FontWeight.w600,
                            color: isFuture
                                ? AppTheme.border
                                : isSelected
                                    ? Colors.white
                                    : const Color(0xFF374151), // ui: ok
                          )),
                    ),
                  ),
                );
              }),
            ),
            const SizedBox(height: 8),
          ]),
        ),
        actions: [
          TextButton(onPressed: () => Navigator.pop(ctx), child: Text(s.cancel)),
          ElevatedButton(
            onPressed: () {
              Navigator.pop(ctx);
              setState(() {
                _selectedYear  = tempYear;
                _selectedMonth = tempMonth;
              });
              _loadStats();
            },
            child: Text(s.apply),
          ),
        ],
      ),
    ));
  }

  Future<void> _logout() async {
    await AuthService.instance.logout();
    if (mounted) context.go(AppRoutes.adminLogin);
  }

  void _showCreateCompanyDialog() {
    final s = AppLocalizations.of(context);
    final formKey = GlobalKey<FormState>();
    final nameCtrl = TextEditingController();
    final codeCtrl = TextEditingController();
    final domainCtrl = TextEditingController();
    final phoneCtrl = TextEditingController();
    final emailCtrl = TextEditingController();
    final adminEmailCtrl = TextEditingController();
    final adminPassCtrl = TextEditingController();
    // Ngôn ngữ của dữ liệu mặc định tạo sẵn (tên vai trò, loại tài liệu) — mặc định theo ngôn ngữ app đang dùng
    String seedLang = LanguageService.instance.isEnglish ? 'en' : 'vi';
    bool sampleData = false;
    bool isLoading = false;

    showInstantDialog(
      context,
      (ctx) => StatefulBuilder(
        builder: (ctx, setS) => AlertDialog(
          title: Row(children: [
            const Icon(Icons.business_outlined, size: 22),
            const SizedBox(width: 8),
            Text(s.createCompanyNew, style: const TextStyle(fontSize: 18)),
          ]),
          content: SizedBox(
            width: 480,
            child: Form(
              key: formKey,
              child: SingleChildScrollView(
                padding: const EdgeInsets.only(top: FormSpacing.labelRoom),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  mainAxisSize: MainAxisSize.min,
                  children: [
                    _SectionLabel(s.companyInfoSection),
                    const SizedBox(height: FormSpacing.field),
                    _DialogField(ctrl: nameCtrl, label: s.companyName,
                        validator: (v) => (v == null || v.trim().isEmpty) ? s.requiredField : null),
                    const SizedBox(height: FormSpacing.field),
                    // V22: mã công ty là tiền tố mã NV, không đổi được sau khi tạo
                    _DialogField(ctrl: codeCtrl, label: s.companyCode, hint: s.companyCodeHint,
                        helper: s.companyCodeRule,
                        validator: (v) => (v == null || v.trim().isEmpty)
                            ? s.requiredField
                            : (!isValidCompanyCode(v) ? s.companyCodeInvalid : null)),
                    const SizedBox(height: FormSpacing.field),
                    Row(children: [
                      Expanded(child: _DialogField(ctrl: phoneCtrl, label: s.phoneNumber)),
                      const SizedBox(width: 10),
                      // V22: đuôi email bắt buộc của mọi tài khoản trong công ty
                      Expanded(child: _DialogField(ctrl: domainCtrl, label: '${s.emailDomain} *',
                          hint: s.emailDomainExample,
                          validator: (v) => (v == null || v.trim().isEmpty)
                              ? s.requiredField
                              : (!isValidEmailDomain(normalizeEmailDomain(v)) ? s.emailDomainInvalid : null))),
                    ]),
                    const SizedBox(height: FormSpacing.field),
                    _DialogField(ctrl: emailCtrl, label: s.contactEmail,
                        keyboardType: TextInputType.emailAddress),
                    const SizedBox(height: 20),
                    _SectionLabel(s.adminAccountSection),
                    const SizedBox(height: 4),
                    Text(s.accountUsedToLoginSystem,
                        style: TextStyle(fontSize: 12, color: AppTheme.textSecondary)),
                    const SizedBox(height: FormSpacing.field),
                    _DialogField(ctrl: adminEmailCtrl, label: s.adminEmailLabel,
                        keyboardType: TextInputType.emailAddress,
                        validator: (v) {
                          final domain = normalizeEmailDomain(domainCtrl.text);
                          if (v == null || !isValidCompanyEmail(domain.isEmpty ? null : domain, v)) {
                            return domain.isNotEmpty ? s.emailDomainMismatch(domain) : s.invalidEmail;
                          }
                          return null;
                        }),
                    const SizedBox(height: FormSpacing.field),
                    _DialogField(ctrl: adminPassCtrl, label: s.passwordLabel, obscureText: true,
                        validator: (v) => (v == null || !isStrongPassword(v)) ? s.passwordPolicyHint : null),
                    const SizedBox(height: FormSpacing.field),
                    DropdownButtonFormField<String>(
                      initialValue: seedLang,
                      decoration: InputDecoration(labelText: s.language),
                      items: [
                        DropdownMenuItem(value: 'vi', child: Text(s.vietnamese)),
                        DropdownMenuItem(value: 'en', child: Text(s.english)),
                      ],
                      onChanged: (v) => setS(() => seedLang = v ?? 'vi'),
                    ),
                    CheckboxListTile(
                      contentPadding: EdgeInsets.zero,
                      controlAffinity: ListTileControlAffinity.leading,
                      value: sampleData,
                      onChanged: (v) => setS(() => sampleData = v == true),
                      title: Text(s.createCompanySampleData),
                    ),
                  ],
                ),
              ),
            ),
          ),
          actions: [
            TextButton(
              onPressed: isLoading ? null : () => Navigator.pop(ctx),
              child: Text(s.cancel),
            ),
            ElevatedButton(
              onPressed: isLoading ? null : () async {
                if (!formKey.currentState!.validate()) return;
                setS(() => isLoading = true);
                try {
                  await _dio.post('/companies', data: {
                    'name': nameCtrl.text.trim(),
                    'code': codeCtrl.text.trim().toUpperCase(),
                    'adminEmail': adminEmailCtrl.text.trim(),
                    'adminPassword': adminPassCtrl.text,
                    'language': seedLang,
                    if (sampleData) 'sampleData': true,
                    'domain': normalizeEmailDomain(domainCtrl.text),
                    if (phoneCtrl.text.isNotEmpty) 'phone': phoneCtrl.text.trim(),
                    if (emailCtrl.text.isNotEmpty) 'companyEmail': emailCtrl.text.trim(),
                  });
                  if (ctx.mounted) Navigator.pop(ctx);
                  _loadCompanies();
                  _loadStats();
                } catch (e) {
                  setS(() => isLoading = false);
                  if (mounted) {
                    ScaffoldMessenger.of(context).showSnackBar(
                        SnackBar(content: Text(serverMsg(e)), backgroundColor: AppTheme.error));
                  }
                }
              },
              child: isLoading
                  ? const SizedBox(width: 18, height: 18,
                      child: CircularProgressIndicator(strokeWidth: 2, color: Colors.white))
                  : Text(s.createCompany),
            ),
          ],
        ),
      ),
      barrierDismissible: false,
    );
  }

  /// Sửa công ty: mã chỉ xem (là tiền tố mã NV, không đổi được); đổi đuôi email bị backend chặn
  /// khi trùng công ty khác hoặc còn tài khoản dùng đuôi cũ.
  void _showEditCompanyDialog(Map<String, dynamic> company) {
    final s = AppLocalizations.of(context);
    final formKey = GlobalKey<FormState>();
    final nameCtrl = TextEditingController(text: company['name'] as String? ?? '');
    final codeCtrl = TextEditingController(text: company['code'] as String? ?? '');
    final domainCtrl = TextEditingController(text: company['domain'] as String? ?? '');
    final phoneCtrl = TextEditingController(text: company['phone'] as String? ?? '');
    final emailCtrl = TextEditingController(text: company['email'] as String? ?? '');
    final addressCtrl = TextEditingController(text: company['address'] as String? ?? '');
    // V26: tính năng đang bật (thiếu trường = bật hết)
    final features = <String>{
      ...((company['features'] as List?)?.map((e) => e.toString()) ?? companyFeatureCatalog.map((f) => f.code))
    };
    // V74: module bật (thiếu trường = chỉ HRM) và danh sách module hệ thống có
    final appModules = <String>{...((company['appModules'] as List?)?.map((e) => e.toString()) ?? const ['HRM'])};
    final availableModules = ((company['availableModules'] as List?)?.map((e) => e.toString()).toList()) ?? const ['HRM'];
    // V57: đang sử dụng / dùng thử + ngày hết hạn dùng thử
    String plan = company['plan'] as String? ?? 'ACTIVE';
    DateTime? trialExpires = DateTime.tryParse(company['trialExpiresAt'] as String? ?? '');
    DateTime? activeUntil = DateTime.tryParse(company['activeUntil'] as String? ?? '');
    bool isLoading = false;
    // Danh sách tính năng: nhóm đang mở + từ khoá tìm (rỗng = chỉ theo nhóm mở)
    final openFeatureGroups = <String>{};
    final featureSearchCtrl = TextEditingController();
    final tableLimitCtrl = TextEditingController(text: '${company['customTableLimit'] ?? 20}');

    showInstantDialog(
      context,
      (ctx) => StatefulBuilder(
        builder: (ctx, setS) => AlertDialog(
          title: Row(children: [
            const Icon(Icons.edit_outlined, size: 22),
            const SizedBox(width: 8),
            Text(s.editCompany, style: const TextStyle(fontSize: 18)),
          ]),
          content: SizedBox(
            width: 480,
            child: Form(
              key: formKey,
              child: SingleChildScrollView(
                padding: const EdgeInsets.only(top: FormSpacing.labelRoom),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  mainAxisSize: MainAxisSize.min,
                  children: [
                    _DialogField(ctrl: nameCtrl, label: s.companyName,
                        validator: (v) => (v == null || v.trim().isEmpty) ? s.requiredField : null),
                    const SizedBox(height: FormSpacing.field),
                    _DialogField(ctrl: codeCtrl, label: s.companyCode, readOnly: true,
                        helper: s.companyCodeLocked),
                    const SizedBox(height: FormSpacing.field),
                    _DialogField(ctrl: domainCtrl, label: '${s.emailDomain} *', hint: s.emailDomainExample,
                        helper: s.emailDomainChangeRule,
                        validator: (v) => (v == null || v.trim().isEmpty)
                            ? s.requiredField
                            : (!isValidEmailDomain(normalizeEmailDomain(v)) ? s.emailDomainInvalid : null)),
                    const SizedBox(height: FormSpacing.field),
                    Row(children: [
                      Expanded(child: _DialogField(ctrl: phoneCtrl, label: s.phoneNumber)),
                      const SizedBox(width: 10),
                      Expanded(child: _DialogField(ctrl: emailCtrl, label: s.contactEmail,
                          keyboardType: TextInputType.emailAddress)),
                    ]),
                    const SizedBox(height: FormSpacing.field),
                    _DialogField(ctrl: addressCtrl, label: s.address),
                    const SizedBox(height: FormSpacing.field),
                    Row(children: [
                      Expanded(
                        child: AppDropdown<String>(
                          value: plan,
                          label: s.companyPlan,
                          items: [
                            DropdownMenuItem(value: 'ACTIVE', child: Text(s.companyPlanActive)),
                            DropdownMenuItem(value: 'TRIAL', child: Text(s.companyPlanTrial)),
                          ],
                          onChanged: (v) => setS(() => plan = v ?? 'ACTIVE'),
                        ),
                      ),
                      if (plan == 'TRIAL') ...[
                        const SizedBox(width: 10),
                        Expanded(
                          child: DateField(
                            label: s.companyTrialExpiresAt,
                            value: trialExpires,
                            onChanged: (d) => setS(() => trialExpires = d),
                          ),
                        ),
                      ] else ...[
                        const SizedBox(width: 10),
                        Expanded(
                          child: DateField(
                            label: s.companyActiveUntil,
                            value: activeUntil,
                            onChanged: (d) => setS(() => activeUntil = d),
                          ),
                        ),
                      ],
                    ]),
                    const SizedBox(height: 16),
                    Text(s.appModulesTitle, style: const TextStyle(fontWeight: FontWeight.w600)),
                    for (final m in availableModules)
                      CheckboxListTile(
                        dense: true,
                        contentPadding: EdgeInsets.zero,
                        controlAffinity: ListTileControlAffinity.leading,
                        value: appModules.contains(m),
                        title: Text(appModuleLabel(CoreLocalizations.of(context), m)),
                        onChanged: (v) => setS(() => v == true ? appModules.add(m) : appModules.remove(m)),
                      ),
                    if (appModules.contains('HRM')) ...[
                    const SizedBox(height: 16),
                    Text(s.companyFeaturesTitle, style: const TextStyle(fontWeight: FontWeight.w600)),
                    const SizedBox(height: 2),
                    Text(s.companyFeaturesHelper, style: TextStyle(fontSize: 12, color: AppTheme.textSecondary)),
                    const SizedBox(height: FormSpacing.field),
                    SearchTextField(
                      controller: featureSearchCtrl,
                      hint: s.search,
                      onChanged: (_) => setS(() {}),
                      onClear: () => setS(() {}),
                    ),
                    for (final g in companyFeatureGroups) ...[
                      Builder(builder: (_) {
                        final q = foldSearchText(featureSearchCtrl.text.trim());
                        final all = companyFeaturesOfGroup(g);
                        final shown = q.isEmpty
                            ? all
                            : all.where((f) => foldSearchText(companyFeatureLabel(s, f.code)).contains(q)).toList();
                        if (shown.isEmpty) return const SizedBox.shrink();
                        final open = q.isNotEmpty || openFeatureGroups.contains(g);
                        final on = all.where((f) => features.contains(f.code)).length;
                        return Column(
                          crossAxisAlignment: CrossAxisAlignment.stretch,
                          children: [
                            InkWell(
                              onTap: q.isNotEmpty
                                  ? null
                                  : () => setS(() => open ? openFeatureGroups.remove(g) : openFeatureGroups.add(g)),
                              child: Padding(
                                padding: const EdgeInsets.only(top: 10, bottom: 4),
                                child: Row(
                                  children: [
                                    Expanded(
                                      child: Text(companyFeatureGroupLabel(s, g).toUpperCase(),
                                          style: TextStyle(fontSize: 11, fontWeight: FontWeight.w700, letterSpacing: 0.6,
                                              color: AppTheme.textMuted)),
                                    ),
                                    Text('$on/${all.length}', style: TextStyle(fontSize: 11, color: AppTheme.textMuted)),
                                    Icon(open ? Icons.expand_less : Icons.expand_more, size: 18, color: AppTheme.textMuted),
                                  ],
                                ),
                              ),
                            ),
                            if (open)
                              for (final f in shown) ...[
                                CheckboxListTile(
                                  dense: true,
                                  contentPadding: EdgeInsets.zero,
                                  controlAffinity: ListTileControlAffinity.leading,
                                  value: features.contains(f.code),
                                  title: Text(companyFeatureLabel(s, f.code)),
                                  subtitle: f.requires.isNotEmpty
                                      ? Text(s.companyFeatureNeeds(f.requires.map((r) => companyFeatureLabel(s, r)).join(', ')),
                                          style: const TextStyle(fontSize: 11))
                                      : null,
                                  onChanged: (v) => setS(() => toggleCompanyFeature(features, f.code, v == true)),
                                ),
                                // Giới hạn số bảng nằm ngay dưới ô tick của tính năng Bảng dữ liệu tuỳ biến
                                if (f.code == 'CUSTOM_TABLE' && features.contains('CUSTOM_TABLE'))
                                  Padding(
                                    padding: const EdgeInsets.only(left: 40, top: FormSpacing.field, bottom: FormSpacing.field),
                                    child: _DialogField(
                                      ctrl: tableLimitCtrl,
                                      label: s.companyCustomTableLimit,
                                      keyboardType: TextInputType.number,
                                      validator: (v) {
                                        final n = int.tryParse((v ?? '').trim());
                                        return n == null || n < 0 || n > 200 ? s.companyCustomTableLimitInvalid : null;
                                      },
                                    ),
                                  ),
                              ],
                          ],
                        );
                      }),
                    ],
                    ],
                  ],
                ),
              ),
            ),
          ),
          actions: [
            TextButton(
              onPressed: isLoading ? null : () => Navigator.pop(ctx),
              child: Text(s.cancel),
            ),
            ElevatedButton(
              onPressed: isLoading ? null : () async {
                if (!formKey.currentState!.validate()) return;
                setS(() => isLoading = true);
                try {
                  await _dio.put('/companies/${company['id']}', data: {
                    'name': nameCtrl.text.trim(),
                    'domain': normalizeEmailDomain(domainCtrl.text),
                    'phone': phoneCtrl.text.trim(),
                    'companyEmail': emailCtrl.text.trim(),
                    'address': addressCtrl.text.trim(),
                    'plan': plan,
                    if (plan == 'TRIAL' && trialExpires != null) 'trialExpiresAt': DateFormat('yyyy-MM-dd').format(trialExpires!),
                    if (plan == 'ACTIVE') ...{
                      'activeUntilSet': true,
                      'activeUntil': activeUntil == null ? null : DateFormat('yyyy-MM-dd').format(activeUntil!),
                    },
                    'features': companyFeatureCatalog.map((f) => f.code).where(features.contains).toList(),
                    'appModules': availableModules.where(appModules.contains).toList(),
                    if (features.contains('CUSTOM_TABLE')) 'customTableLimit': int.tryParse(tableLimitCtrl.text.trim()),
                  });
                  if (ctx.mounted) Navigator.pop(ctx);
                  _loadCompanies();
                } catch (e) {
                  setS(() => isLoading = false);
                  if (mounted) {
                    ScaffoldMessenger.of(context).showSnackBar(
                        SnackBar(content: Text(serverMsg(e)), backgroundColor: AppTheme.error));
                  }
                }
              },
              child: isLoading
                  ? const SizedBox(width: 18, height: 18,
                      child: CircularProgressIndicator(strokeWidth: 2, color: Colors.white))
                  : Text(s.save),
            ),
          ],
        ),
      ),
      barrierDismissible: false,
    );
  }

  void _showDemoDataDialog(int id) {
    final s = AppLocalizations.of(context);
    showInstantDialog(
      context,
      (ctx) => AlertDialog(
        title: Text(s.demoDataTitle),
        content: SizedBox(
          width: 420,
          child: DemoDataPanel(repository: DemoDataRepository(dio: _dio, basePath: '/companies/$id/demo-data')),
        ),
        actions: [TextButton(onPressed: () => Navigator.pop(ctx), child: Text(s.cancel))],
      ),
    );
  }

  Future<void> _impersonateCompany(int id) async {
    try {
      await AuthService.instance.impersonateCompany(_dio, id);
      if (mounted) context.go('/dashboard');
    } catch (e) {
      if (mounted) {
        final s = AppLocalizations.of(context);
        String msg = s.companyLoginError;
        if (e is DioException && e.response?.data != null) {
          final serverKey = e.response?.data['message'] as String?;
          if (serverKey == 'error.company.inactive') {
            msg = s.loginCompanyInactive;
          } else if (serverKey != null && serverKey.isNotEmpty) {
            msg = serverKey;
          }
        }
        ScaffoldMessenger.of(context).showSnackBar(
            SnackBar(content: Text(msg), backgroundColor: AppTheme.error));
      }
    }
  }

  /// Bước C — buộc quản trị (có ROLE_MANAGE) của công ty dùng 2FA.
  Future<void> _toggleRequire2fa(int id, bool current) async {
    try {
      await _dio.put('/companies/$id/require-admin-2fa', data: {'required': !current});
      if (mounted) _loadCompanies();
    } catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(serverMsg(e))));
      }
    }
  }

  Future<void> _toggleActive(int id, bool currentActive) async {
    try {
      await _dio.patch('/companies/$id/toggle-active');
      if (mounted) { _loadCompanies(); _loadStats(); }
    } catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(content: Text(serverMsg(e))));
      }
    }
  }

  @override
  Widget build(BuildContext context) {
    final user = AuthService.instance.currentUser;
    final s = AppLocalizations.of(context);
    final wide = MediaQuery.sizeOf(context).width >= 900;
    return Scaffold(
      backgroundColor: AppTheme.background,
      appBar: AppBar(
        backgroundColor: const Color(0xFF0F172A), // ui: ok
        foregroundColor: Colors.white,
        title: Row(children: [
          Container(
            padding: const EdgeInsets.all(6),
            decoration: BoxDecoration(
              gradient: const LinearGradient(colors: [Color(0xFF6366F1), Color(0xFF8B5CF6)]), // ui: ok
              borderRadius: BorderRadius.circular(8),
            ),
            child: const Icon(Icons.shield_outlined, size: 18, color: Colors.white),
          ),
          const SizedBox(width: 10),
          if (wide) Text(s.appName, style: const TextStyle(fontWeight: FontWeight.w700)),
        ]),
        actions: [
          if (user != null)
            Padding(
              padding: const EdgeInsets.only(right: 8),
              child: Row(children: [
                const Icon(Icons.person_outline, size: 18, color: Colors.white70),
                const SizedBox(width: 6),
                ConstrainedBox(
                  constraints: BoxConstraints(maxWidth: wide ? 260 : 110),
                  child: Text(user.fullName ?? user.email,
                      maxLines: 1,
                      overflow: TextOverflow.ellipsis,
                      style: const TextStyle(color: Colors.white70, fontSize: 14)),
                ),
                const SizedBox(width: 12),
              ]),
            ),
          IconButton(icon: const Icon(Icons.logout), tooltip: s.logout, onPressed: _logout),
        ],
      ),
      drawer: wide ? null : Drawer(child: SafeArea(child: _buildNav(inDrawer: true))),
      body: wide
          ? Row(children: [
              SizedBox(
                width: 232,
                child: Material(color: AppTheme.surface, child: _buildNav(inDrawer: false)),
              ),
              VerticalDivider(width: 1, color: AppTheme.border),
              Expanded(child: _buildSections()),
            ])
          : _buildSections(),
    );
  }

  List<Widget> _sectionBuilders() => [
        _buildOverviewTab(),
        _buildCompaniesTab(),
        TrialRequestsTab(dio: _dio, onChanged: _loadNewTrials),
        BillingTab(dio: _dio),
        SystemAdminsTab(dio: _dio),
        TaxPoliciesTab(dio: _dio),
        HolidayTemplatesTab(dio: _dio),
        ServerLogsTab(dio: _dio),
        StorageTab(dio: _dio),
        McpKeysTab(dio: _dio),
      ];

  Widget _buildSections() {
    final all = _sectionBuilders();
    return IndexedStack(
      index: _section,
      children: [
        for (var i = 0; i < all.length; i++)
          _visited.contains(i) ? all[i] : const SizedBox.shrink(),
      ],
    );
  }

  void _openSection(int i, {required bool inDrawer}) {
    if (inDrawer) Navigator.pop(context);
    setState(() {
      _section = i;
      _visited.add(i);
    });
  }

  Widget _buildNav({required bool inDrawer}) {
    final s = AppLocalizations.of(context);
    final groups = <(String?, List<(int, IconData, String)>)>[
      (null, [(0, Icons.bar_chart_outlined, s.adminTabOverview)]),
      (s.adminNavCustomers, [
        (1, Icons.business_outlined, s.adminTabCompanies),
        (2, Icons.mark_email_unread_outlined, s.adminTabTrialRequests),
        (3, Icons.request_quote_outlined, s.adminTabBilling),
      ]),
      (s.adminNavSystem, [
        (4, Icons.admin_panel_settings_outlined, s.adminTabSystemAdmins),
        (5, Icons.receipt_long_outlined, s.adminTabTaxPolicies),
        (6, Icons.event_outlined, s.adminTabHolidays),
        (7, Icons.description_outlined, s.adminTabLogs),
        (8, Icons.cloud_outlined, s.adminTabStorage),
        (9, Icons.key_outlined, s.adminTabMcpKeys),
      ]),
    ];
    final children = <Widget>[];
    for (final g in groups) {
      if (g.$1 != null) {
        children.add(Padding(
          padding: const EdgeInsets.fromLTRB(12, 16, 8, 4),
          child: Text(g.$1!.toUpperCase(),
              maxLines: 1,
              overflow: TextOverflow.ellipsis,
              style: TextStyle(
                  fontSize: 11,
                  letterSpacing: 0.6,
                  fontWeight: FontWeight.w600,
                  color: AppTheme.textSecondary)),
        ));
      }
      for (final e in g.$2) {
        final active = e.$1 == _section;
        final color = AppTheme.primary;
        Widget icon = Icon(e.$2, size: 20, color: active ? color : AppTheme.textSecondary);
        if (e.$1 == 2 && _newTrials > 0) {
          icon = Badge(label: Text('$_newTrials'), child: icon);
        }
        children.add(Padding(
          padding: const EdgeInsets.symmetric(vertical: 1),
          child: Material(
            color: active ? color.withValues(alpha: 0.1) : Colors.transparent,
            borderRadius: BorderRadius.circular(8),
            child: ListTile(
              dense: true,
              visualDensity: const VisualDensity(vertical: -2),
              shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(8)),
              contentPadding: const EdgeInsets.symmetric(horizontal: 12),
              minLeadingWidth: 20,
              horizontalTitleGap: 12,
              leading: icon,
              title: Text(e.$3,
                  maxLines: 1,
                  overflow: TextOverflow.ellipsis,
                  style: TextStyle(
                      fontSize: inDrawer ? 14 : 13,
                      fontWeight: active ? FontWeight.w600 : FontWeight.w500,
                      color: active ? color : AppTheme.textPrimary)),
              onTap: () => _openSection(e.$1, inDrawer: inDrawer),
            ),
          ),
        ));
      }
    }
    return ListView(padding: const EdgeInsets.fromLTRB(6, 6, 6, 12), children: children);
  }

  // ── Overview Tab ──────────────────────────────────────────────────────────

  Widget _buildOverviewTab() {
    final s = AppLocalizations.of(context);
    if (_statsLoading) return const Center(child: CircularProgressIndicator());
    if (_statsError != null) {
      return Center(child: Column(
        mainAxisAlignment: MainAxisAlignment.center,
        children: [
          const Icon(Icons.error_outline, color: AppTheme.error, size: 48),
          const SizedBox(height: 12),
          Text(_statsError!, style: const TextStyle(color: AppTheme.error)),
          const SizedBox(height: 16),
          ElevatedButton(onPressed: _loadStats, child: Text(s.retry)),
        ],
      ));
    }
    if (_stats == null) return const SizedBox();

    final fmt = NumberFormat('#,###', 'vi_VN');
    final fmtCur = NumberFormat('#,###đ', 'vi_VN');
    final totalCompanies  = _stats!['totalCompanies'] as int? ?? 0;
    final activeCompanies = _stats!['activeCompanies'] as int? ?? 0;
    final inactiveCompanies = _stats!['inactiveCompanies'] as int? ?? 0;
    final totalEmployees  = _stats!['totalEmployees'] as int? ?? 0;
    final totalUsers      = _stats!['totalUsers'] as int? ?? 0;
    final payrollStats    = (_stats!['companyPayrollStats'] as List?) ?? [];
    final growthData      = (_stats!['companyGrowth'] as List?) ?? [];

    return RefreshIndicator(
      onRefresh: _loadStats,
      child: SingleChildScrollView(
        physics: const AlwaysScrollableScrollPhysics(),
        padding: const EdgeInsets.all(24),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            // Stats cards row
            LayoutBuilder(builder: (ctx, constraints) {
              final cols = constraints.maxWidth > 900 ? 5 : (constraints.maxWidth > 600 ? 3 : 2);
              return Wrap(
                spacing: 16, runSpacing: 16,
                children: [
                  _buildStatCard(s.adminStatsTotalCompanies, fmt.format(totalCompanies),
                      Icons.business_rounded, const Color(0xFF6366F1), constraints.maxWidth, cols), // ui: ok
                  _buildStatCard(s.adminStatsActiveCompanies, fmt.format(activeCompanies),
                      Icons.check_circle_outline, AppTheme.success, constraints.maxWidth, cols),
                  _buildStatCard(s.adminStatsInactiveCompanies, fmt.format(inactiveCompanies),
                      Icons.cancel_outlined, AppTheme.error, constraints.maxWidth, cols),
                  _buildStatCard(s.adminStatsTotalEmployees, fmt.format(totalEmployees),
                      Icons.people_outline, const Color(0xFF0EA5E9), constraints.maxWidth, cols), // ui: ok
                  _buildStatCard(s.adminStatsTotalUsers, fmt.format(totalUsers),
                      Icons.manage_accounts_outlined, const Color(0xFFF59E0B), constraints.maxWidth, cols), // ui: ok
                ],
              );
            }),
            const SizedBox(height: 28),

            // Charts row
            LayoutBuilder(builder: (ctx, constraints) {
              final wide = constraints.maxWidth > 900;
              if (wide) {
                return Row(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Expanded(child: _buildGrowthChart(growthData)),
                    const SizedBox(width: 20),
                    Expanded(child: _buildCompanyStatusChart(activeCompanies, inactiveCompanies, s)),
                  ],
                );
              }
              return Column(children: [
                _buildGrowthChart(growthData),
                const SizedBox(height: 20),
                _buildCompanyStatusChart(activeCompanies, inactiveCompanies, s),
              ]);
            }),
            const SizedBox(height: 28),

            // Payroll by company table
            _buildPayrollTable(payrollStats, fmtCur, s),
          ],
        ),
      ),
    );
  }

  Widget _buildStatCard(String label, String value, IconData icon, Color color,
      double totalWidth, int cols) {
    final cardWidth = (totalWidth - (cols - 1) * 16) / cols;
    return SizedBox(
      width: cardWidth,
      child: Container(
        padding: const EdgeInsets.all(20),
        decoration: BoxDecoration(
          color: AppTheme.background,
          borderRadius: BorderRadius.circular(12),
          border: Border.all(color: AppTheme.border),
          boxShadow: [BoxShadow(color: Colors.black.withValues(alpha: 0.04), blurRadius: 8, offset: const Offset(0,2))],
        ),
        child: Row(children: [
          Container(
            width: 44, height: 44,
            decoration: BoxDecoration(color: color.withValues(alpha: 0.12), borderRadius: BorderRadius.circular(10)),
            child: Icon(icon, color: color, size: 22),
          ),
          const SizedBox(width: 14),
          Expanded(child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Text(label, style: TextStyle(fontSize: 12, color: AppTheme.textSecondary, fontWeight: FontWeight.w500)),
              const SizedBox(height: 4),
              Text(value, style: TextStyle(fontSize: 22, fontWeight: FontWeight.w700, color: AppTheme.textPrimary)),
            ],
          )),
        ]),
      ),
    );
  }

  Widget _buildGrowthChart(List growthData) {
    final s = AppLocalizations.of(context);
    final bars = growthData.asMap().entries.map((e) {
      final d = e.value as Map<String, dynamic>;
      final count = (d['count'] as int?) ?? 0;
      return BarChartGroupData(x: e.key, barRods: [
        BarChartRodData(toY: count.toDouble(), color: const Color(0xFF6366F1), width: 16, borderRadius: BorderRadius.circular(4)), // ui: ok
      ]);
    }).toList();

    return Container(
      padding: const EdgeInsets.all(20),
      decoration: BoxDecoration(
        color: AppTheme.background, borderRadius: BorderRadius.circular(12),
        border: Border.all(color: AppTheme.border),
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(s.adminStatsCompanyGrowth,
              style: TextStyle(fontSize: 15, fontWeight: FontWeight.w700, color: AppTheme.textPrimary)),
          const SizedBox(height: 20),
          SizedBox(
            height: 200,
            child: growthData.isEmpty
                ? Center(child: Text(s.adminStatsNoPayroll, style: TextStyle(color: AppTheme.textMuted)))
                : BarChart(BarChartData(
                    barGroups: bars,
                    gridData: FlGridData(show: true, drawVerticalLine: false,
                        getDrawingHorizontalLine: (_) => FlLine(color: AppTheme.border, strokeWidth: 1)),
                    borderData: FlBorderData(show: false),
                    titlesData: FlTitlesData(
                      leftTitles: AxisTitles(sideTitles: SideTitles(showTitles: true, reservedSize: 28,
                          getTitlesWidget: (v, _) => Text(v.toInt().toString(), style: TextStyle(fontSize: 11, color: AppTheme.textMuted)))),
                      bottomTitles: AxisTitles(sideTitles: SideTitles(showTitles: true, reservedSize: 24,
                          getTitlesWidget: (v, _) {
                            final idx = v.toInt();
                            if (idx < 0 || idx >= growthData.length) return const SizedBox();
                            final d = growthData[idx] as Map<String, dynamic>;
                            return Text(s.dashMonthShort('${d['month']}'), style: TextStyle(fontSize: 11, color: AppTheme.textMuted));
                          })),
                      rightTitles: const AxisTitles(sideTitles: SideTitles(showTitles: false)),
                      topTitles: const AxisTitles(sideTitles: SideTitles(showTitles: false)),
                    ),
                    barTouchData: BarTouchData(
                      touchTooltipData: BarTouchTooltipData(
                        getTooltipItem: (group, _, rod, __) {
                          final d = growthData[group.x] as Map<String, dynamic>;
                          return BarTooltipItem(
                            '${s.dashMonthYearShort('${d['month']}', '${d['year']}')}\n${s.adminCompanyCount(rod.toY.toInt())}',
                            const TextStyle(color: Colors.white, fontSize: 12),
                          );
                        },
                      ),
                    ),
                  )),
          ),
        ],
      ),
    );
  }

  Widget _buildCompanyStatusChart(int active, int inactive, AppLocalizations s) {
    final total = active + inactive;
    return Container(
      padding: const EdgeInsets.all(20),
      decoration: BoxDecoration(
        color: AppTheme.background, borderRadius: BorderRadius.circular(12),
        border: Border.all(color: AppTheme.border),
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(s.adminStatsTotalCompanies,
              style: TextStyle(fontSize: 15, fontWeight: FontWeight.w700, color: AppTheme.textPrimary)),
          const SizedBox(height: 20),
          SizedBox(
            height: 200,
            child: total == 0
                ? Center(child: Text(s.noCompaniesYet, style: TextStyle(color: AppTheme.textMuted)))
                : Row(children: [
                    Expanded(
                      child: PieChart(PieChartData(
                        sections: [
                          PieChartSectionData(
                            value: active.toDouble(), color: AppTheme.success,
                            title: '$active', radius: 70,
                            titleStyle: const TextStyle(color: Colors.white, fontWeight: FontWeight.w700, fontSize: 14),
                          ),
                          if (inactive > 0) PieChartSectionData(
                            value: inactive.toDouble(), color: AppTheme.error,
                            title: '$inactive', radius: 70,
                            titleStyle: const TextStyle(color: Colors.white, fontWeight: FontWeight.w700, fontSize: 14),
                          ),
                        ],
                        sectionsSpace: 2,
                        centerSpaceRadius: 40,
                      )),
                    ),
                    const SizedBox(width: 20),
                    Column(
                      mainAxisAlignment: MainAxisAlignment.center,
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        _LegendItem(color: AppTheme.success, label: s.adminStatsActiveCompanies, count: active),
                        const SizedBox(height: 12),
                        _LegendItem(color: AppTheme.error, label: s.adminStatsInactiveCompanies, count: inactive),
                      ],
                    ),
                  ]),
          ),
        ],
      ),
    );
  }

  Widget _buildPayrollTable(List payrollStats, NumberFormat fmtCur, AppLocalizations s) {
    return Container(
      decoration: BoxDecoration(
        color: AppTheme.background, borderRadius: BorderRadius.circular(12),
        border: Border.all(color: AppTheme.border),
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Padding(
            padding: const EdgeInsets.fromLTRB(20, 16, 16, 0),
            child: Row(children: [
              Text(s.adminStatsPayrollByCompany,
                  style: TextStyle(fontSize: 15, fontWeight: FontWeight.w700, color: AppTheme.textPrimary)),
              const Spacer(),
              MouseRegion(
                cursor: SystemMouseCursors.click,
                child: InkWell(
                  borderRadius: BorderRadius.circular(8),
                  onTap: _pickMonth,
                  child: Container(
                    padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 7),
                    decoration: BoxDecoration(
                      border: Border.all(color: AppTheme.border),
                      borderRadius: BorderRadius.circular(8),
                    ),
                    child: Row(mainAxisSize: MainAxisSize.min, children: [
                      const Icon(Icons.calendar_month_outlined, size: 15, color: Color(0xFF6366F1)), // ui: ok
                      const SizedBox(width: 6),
                      Text(s.dashMonthYearShort('$_selectedMonth', '$_selectedYear'),
                          style: const TextStyle(fontSize: 13, fontWeight: FontWeight.w600, color: Color(0xFF6366F1))), // ui: ok
                      const SizedBox(width: 4),
                      const Icon(Icons.arrow_drop_down, size: 16, color: Color(0xFF6366F1)), // ui: ok
                    ]),
                  ),
                ),
              ),
              const SizedBox(width: 4),
            ]),
          ),
          const SizedBox(height: 4),
          if (payrollStats.isEmpty)
            Padding(
              padding: const EdgeInsets.all(24),
              child: Center(child: Text(s.adminStatsNoPayroll,
                  style: TextStyle(color: AppTheme.textMuted))),
            )
          else ...[
            const Divider(height: 16),
            // Header
            Padding(
              padding: const EdgeInsets.symmetric(horizontal: 20, vertical: 8),
              child: Row(children: [
                Expanded(flex: 3, child: Text(s.companyName,
                    style: TextStyle(fontSize: 12, fontWeight: FontWeight.w600, color: AppTheme.textSecondary))),
                Expanded(flex: 2, child: Text(s.adminStatsTotalEmployees,
                    style: TextStyle(fontSize: 12, fontWeight: FontWeight.w600, color: AppTheme.textSecondary),
                    textAlign: TextAlign.right)),
                Expanded(flex: 2, child: Text(s.adminStatsPayrolls(0).replaceAll('0 ', ''),
                    style: TextStyle(fontSize: 12, fontWeight: FontWeight.w600, color: AppTheme.textSecondary),
                    textAlign: TextAlign.right)),
                Expanded(flex: 3, child: Text(s.adminStatsPayrollThisMonth(_selectedMonth, _selectedYear),
                    style: TextStyle(fontSize: 12, fontWeight: FontWeight.w600, color: AppTheme.textSecondary),
                    textAlign: TextAlign.right)),
              ]),
            ),
            const Divider(height: 1),
            ...payrollStats.asMap().entries.map((e) {
              final d = e.value as Map<String, dynamic>;
              final isLast = e.key == payrollStats.length - 1;
              return Column(children: [
                Padding(
                  padding: const EdgeInsets.symmetric(horizontal: 20, vertical: 12),
                  child: Row(children: [
                    Expanded(flex: 3, child: Row(children: [
                      Container(width: 32, height: 32,
                        decoration: BoxDecoration(color: AppTheme.tint(AppTheme.primary), borderRadius: BorderRadius.circular(8)),
                        child: const Icon(Icons.business, size: 16, color: Color(0xFF6366F1)), // ui: ok
                      ),
                      const SizedBox(width: 10),
                      Expanded(child: Text(d['companyName'] as String? ?? '',
                          style: const TextStyle(fontWeight: FontWeight.w500, fontSize: 13),
                          maxLines: 1, overflow: TextOverflow.ellipsis)),
                    ])),
                    Expanded(flex: 2, child: Text('${d['employeeCount'] ?? 0}',
                        style: const TextStyle(fontSize: 13), textAlign: TextAlign.right)),
                    Expanded(flex: 2, child: Text('${d['payrollCount'] ?? 0}',
                        style: const TextStyle(fontSize: 13), textAlign: TextAlign.right)),
                    Expanded(flex: 3, child: Text(
                        fmtCur.format((d['totalNetSalary'] as num?) ?? 0),
                        style: const TextStyle(fontSize: 13, fontWeight: FontWeight.w600, color: Color(0xFF7C3AED)), // ui: ok
                        textAlign: TextAlign.right)),
                  ]),
                ),
                if (!isLast) const Divider(height: 1),
              ]);
            }),
            const SizedBox(height: 8),
          ],
        ],
      ),
    );
  }

  // ── Companies Tab ─────────────────────────────────────────────────────────

  Widget _buildCompaniesTab() {
    final s = AppLocalizations.of(context);
    return Column(children: [
      // Header
      Container(
        padding: const EdgeInsets.symmetric(horizontal: 24, vertical: 16),
        decoration: BoxDecoration(
          color: AppTheme.background,
          border: Border(bottom: BorderSide(color: AppTheme.border)),
        ),
        child: Row(children: [
          Expanded(
            child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
              Text(s.companyManagementTitle,
                  style: TextStyle(fontSize: 22, fontWeight: FontWeight.w700, color: AppTheme.textPrimary)),
              Text(s.companyManagementSubtitle,
                  style: TextStyle(color: AppTheme.textSecondary, fontSize: 13), maxLines: 2, overflow: TextOverflow.ellipsis),
            ]),
          ),
          const SizedBox(width: 12),
          ElevatedButton.icon(
            onPressed: _showCreateCompanyDialog,
            icon: const Icon(Icons.add, size: 18),
            label: Text(s.createCompany),
            style: ElevatedButton.styleFrom(
              backgroundColor: AppTheme.primary, foregroundColor: Colors.white,
            ),
          ),
        ]),
      ),
      Expanded(child: _buildCompanyGrid()),
    ]);
  }

  Widget _buildCompanyGrid() {
    final s = AppLocalizations.of(context);
    if (_companiesLoading) return const Center(child: CircularProgressIndicator());
    if (_companiesError != null) {
      return Center(child: Column(
        mainAxisAlignment: MainAxisAlignment.center,
        children: [
          const Icon(Icons.error_outline, color: AppTheme.error, size: 48),
          const SizedBox(height: 12),
          Text(_companiesError!, style: const TextStyle(color: AppTheme.error)),
          const SizedBox(height: 16),
          ElevatedButton(onPressed: _loadCompanies, child: Text(s.retry)),
        ],
      ));
    }
    if (_companies.isEmpty) {
      return Center(child: Column(
        mainAxisAlignment: MainAxisAlignment.center,
        children: [
          Icon(Icons.business_outlined, size: 64, color: AppTheme.textMuted),
          const SizedBox(height: 16),
          Text(s.noCompaniesYet, style: TextStyle(fontSize: 16, color: AppTheme.textSecondary)),
        ],
      ));
    }
    return RefreshIndicator(
      onRefresh: _loadCompanies,
      child: Padding(
        padding: const EdgeInsets.all(24),
        child: LayoutBuilder(builder: (ctx, constraints) {
          final cols = constraints.maxWidth > 1200 ? 4 : constraints.maxWidth > 800 ? 3 : constraints.maxWidth > 500 ? 2 : 1;
          return GridView.builder(
            gridDelegate: SliverGridDelegateWithFixedCrossAxisCount(
              crossAxisCount: cols, crossAxisSpacing: 16, mainAxisSpacing: 16, childAspectRatio: 1.5,
            ),
            itemCount: _companies.length,
            itemBuilder: (_, i) => _CompanyCard(
              company: _companies[i],
              onToggleActive: _toggleActive,
              onToggleRequire2fa: _toggleRequire2fa,
              onEdit: _showEditCompanyDialog,
              onImpersonate: _impersonateCompany,
              onDemoData: _showDemoDataDialog,
            ),
          );
        }),
      ),
    );
  }
}

// ── Supporting Widgets ────────────────────────────────────────────────────────

class _LegendItem extends StatelessWidget {
  final Color color;
  final String label;
  final int count;
  const _LegendItem({required this.color, required this.label, required this.count});

  @override
  Widget build(BuildContext context) {
    return Row(children: [
      Container(width: 12, height: 12, decoration: BoxDecoration(color: color, borderRadius: BorderRadius.circular(3))),
      const SizedBox(width: 8),
      Text('$label ($count)', style: const TextStyle(fontSize: 12, color: Color(0xFF374151))), // ui: ok
    ]);
  }
}

class _CompanyCard extends StatelessWidget {
  final Map<String, dynamic> company;
  final Future<void> Function(int id, bool currentActive) onToggleActive;
  final Future<void> Function(int id) onImpersonate;
  final Future<void> Function(int id, bool current) onToggleRequire2fa;
  final void Function(Map<String, dynamic> company) onEdit;
  final void Function(int id) onDemoData;

  const _CompanyCard({required this.company, required this.onToggleActive, required this.onImpersonate,
      required this.onToggleRequire2fa, required this.onEdit, required this.onDemoData});

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final isActive = company['active'] as bool? ?? true;
    final empCount = company['employeeCount'] as int? ?? 0;
    final require2fa = company['requireAdmin2fa'] as bool? ?? false;
    return Card(
      elevation: 0,
      shape: RoundedRectangleBorder(
        borderRadius: BorderRadius.circular(12),
        side: BorderSide(color: isActive ? AppTheme.border : const Color(0xFFFECACA)), // ui: ok
      ),
      child: Padding(
        padding: const EdgeInsets.all(16),
        child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
          Row(children: [
            Container(
              width: 40, height: 40,
              decoration: BoxDecoration(
                color: isActive ? AppTheme.primary.withValues(alpha: 0.1) : AppTheme.tint(AppTheme.error),
                borderRadius: BorderRadius.circular(10),
              ),
              child: Icon(Icons.business, color: isActive ? AppTheme.primary : AppTheme.error, size: 22),
            ),
            const SizedBox(width: 10),
            Expanded(child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
              Text(company['name'] as String? ?? '',
                  style: TextStyle(fontWeight: FontWeight.w600, fontSize: 14, color: AppTheme.textPrimary),
                  maxLines: 1, overflow: TextOverflow.ellipsis),
              Text(company['code'] as String? ?? '',
                  style: TextStyle(fontSize: 12, color: AppTheme.textSecondary)),
            ])),
            _StatusBadge(isActive: isActive),
            const SizedBox(width: 4),
            SizedBox(
              width: 28, height: 28,
              child: Tooltip(
                message: s.loginToCompany,
                child: MouseRegion(
                  cursor: isActive ? SystemMouseCursors.click : SystemMouseCursors.basic,
                  child: InkWell(
                    borderRadius: BorderRadius.circular(6),
                    onTap: isActive ? () => onImpersonate(company['id'] as int) : null,
                    child: Icon(Icons.login, size: 16,
                        color: isActive ? AppTheme.primary : AppTheme.border),
                  ),
                ),
              ),
            ),
          ]),
          const Spacer(),
          // employee count + domain
          Row(children: [
            Icon(Icons.people_outline, size: 13, color: AppTheme.textMuted),
            const SizedBox(width: 4),
            Text(s.adminStatsEmployees(empCount),
                style: TextStyle(fontSize: 12, color: AppTheme.textSecondary)),
            if (company['domain'] != null) ...[
              const SizedBox(width: 12),
              Icon(Icons.language, size: 13, color: AppTheme.textMuted),
              const SizedBox(width: 4),
              Expanded(child: Text(company['domain'] as String,
                  style: TextStyle(fontSize: 12, color: AppTheme.textSecondary),
                  maxLines: 1, overflow: TextOverflow.ellipsis)),
            ] else const Spacer(),
          ]),
          if (company['plan'] == 'TRIAL' && company['trialExpiresAt'] != null) ...[
            const SizedBox(height: 6),
            Builder(builder: (_) {
              final until = DateTime.tryParse(company['trialExpiresAt'] as String);
              final expired = until != null && until.isBefore(DateTime(DateTime.now().year, DateTime.now().month, DateTime.now().day));
              final text = until == null ? '' : DateFormat('dd/MM/yyyy').format(until);
              return Row(children: [
                Icon(Icons.hourglass_bottom, size: 13, color: expired ? AppTheme.error : AppTheme.warning),
                const SizedBox(width: 4),
                Text(expired ? s.companyTrialExpiredOn(text) : s.companyTrialUntil(text),
                    style: TextStyle(fontSize: 12, color: expired ? AppTheme.error : AppTheme.warning)),
              ]);
            }),
          ],
          const SizedBox(height: FormSpacing.field),
          Row(children: [
            Expanded(
              child: MouseRegion(
                cursor: SystemMouseCursors.click,
                child: OutlinedButton(
                  onPressed: () => onToggleActive(company['id'] as int, isActive),
                  style: OutlinedButton.styleFrom(side: BorderSide(color: isActive ? AppTheme.error.withValues(alpha: 0.5) : AppTheme.success.withValues(alpha: 0.5)), foregroundColor: isActive ? AppTheme.error : AppTheme.success),
                  child: Text(isActive ? s.deactivate : s.activate),
                ),
              ),
            ),
            const SizedBox(width: 6),
            Tooltip(
              message: s.editCompany,
              child: IconButton(
                onPressed: () => onEdit(company),
                icon: Icon(Icons.edit_outlined, size: 18, color: AppTheme.textMuted),
              ),
            ),
            Tooltip(
              message: s.demoDataTitle,
              child: IconButton(
                onPressed: () => onDemoData(company['id'] as int),
                icon: Icon(Icons.dataset_outlined, size: 18, color: AppTheme.textMuted),
              ),
            ),
            Tooltip(
              message: require2fa ? s.twoFactorCompanyRequiredOn : s.twoFactorCompanyRequiredOff,
              child: IconButton(
                onPressed: () => onToggleRequire2fa(company['id'] as int, require2fa),
                icon: Icon(require2fa ? Icons.verified_user : Icons.shield_outlined,
                    size: 18, color: require2fa ? AppTheme.secondary : AppTheme.textMuted),
              ),
            ),
          ]),
        ]),
      ),
    );
  }
}

class _StatusBadge extends StatelessWidget {
  final bool isActive;
  const _StatusBadge({required this.isActive});

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 3),
      decoration: BoxDecoration(
        color: isActive ? AppTheme.tint(AppTheme.secondary) : AppTheme.tint(AppTheme.error),
        borderRadius: BorderRadius.circular(20),
      ),
      child: Text(
        isActive ? s.employeeStatusActive : s.stopped,
        style: TextStyle(fontSize: 11, fontWeight: FontWeight.w600,
            color: isActive ? AppTheme.success : AppTheme.error),
      ),
    );
  }
}

class _SectionLabel extends StatelessWidget {
  final String text;
  const _SectionLabel(this.text);

  @override
  Widget build(BuildContext context) {
    return Row(children: [
      Text(text, style: TextStyle(fontWeight: FontWeight.w600, fontSize: 13, color: AppTheme.textPrimary)),
      const SizedBox(width: 8),
      const Expanded(child: Divider()),
    ]);
  }
}

class _DialogField extends StatelessWidget {
  final TextEditingController ctrl;
  final String label;
  final String? hint;
  final TextInputType? keyboardType;
  final bool obscureText;
  final bool readOnly;
  final String? helper;
  final String? Function(String?)? validator;

  const _DialogField({
    required this.ctrl, required this.label,
    this.hint, this.keyboardType, this.obscureText = false, this.readOnly = false, this.helper, this.validator,
  });

  @override
  Widget build(BuildContext context) {
    return TextFormField(
      controller: ctrl,
      keyboardType: keyboardType,
      obscureText: obscureText,
      readOnly: readOnly,
      validator: validator,
      decoration: InputDecoration(
        labelText: label, hintText: hint, helperText: helper, helperMaxLines: 3, isDense: true,
        filled: readOnly, fillColor: readOnly ? AppTheme.surfaceAlt : null,
        border: OutlineInputBorder(borderRadius: BorderRadius.circular(8)),
        contentPadding: const EdgeInsets.symmetric(horizontal: 12, vertical: 10),
      ),
    );
  }
}
