import 'package:flutter/material.dart';
import 'package:go_router/go_router.dart';
import 'package:intl/intl.dart';
import 'package:bosskin_core/presentation/screens/auth/force_change_password_screen.dart' show isStrongPassword;
import 'package:bosskin_core/core/constants/app_constants.dart';
import 'package:bosskin_core/core/localization/language_service.dart';
import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import 'package:bosskin_core/core/utils/file_picker_utils.dart';
import 'package:bosskin_core/data/repositories/upload_repository.dart';
import 'package:bosskin_core/data/services/auth_service.dart';
import 'package:bosskin_core/data/services/profile_service.dart';
import 'package:bosskin/data/services/hrm_profile_service.dart';
import 'my_dependents_card.dart';
import 'my_documents_card.dart';
import 'appearance_card.dart';
import 'two_factor_card.dart';
import 'face_card.dart';
import 'remember_login_card.dart';
import 'package:bosskin/l10n/app_localizations.dart';
import 'package:bosskin_core/core/utils/company_currency_utils.dart';
import 'package:bosskin_core/presentation/widgets/spaced_card.dart';


class ProfileScreen extends StatefulWidget {
  const ProfileScreen({super.key});

  @override
  State<ProfileScreen> createState() => _ProfileScreenState();
}

class _ProfileScreenState extends State<ProfileScreen> {
  ProfileData? _profile;
  bool _loading = true;
  bool _saving = false;
  String? _error;

  // Controllers for editable fields
  final _fullNameCtrl    = TextEditingController();
  final _phoneCtrl       = TextEditingController();
  final _personalEmailCtrl = TextEditingController();
  final _avatarCtrl      = TextEditingController();
  final _currentPasswordCtrl = TextEditingController();
  final _newPasswordCtrl = TextEditingController();
  final _confirmPasswordCtrl = TextEditingController();
  String? _selectedGender;
  DateTime? _selectedDob;

  bool get _isAdmin => AuthService.instance.currentUser?.isAdmin ?? false;

  @override
  void initState() {
    super.initState();
    _fullNameCtrl.addListener(_onEditableFieldChanged);
    _phoneCtrl.addListener(_onEditableFieldChanged);
    _personalEmailCtrl.addListener(_onEditableFieldChanged);
    _avatarCtrl.addListener(_onEditableFieldChanged);
    WidgetsBinding.instance.addPostFrameCallback((_) {
      if (mounted) _loadProfile();
    });
  }

  @override
  void dispose() {
    _fullNameCtrl.removeListener(_onEditableFieldChanged);
    _phoneCtrl.removeListener(_onEditableFieldChanged);
    _personalEmailCtrl.removeListener(_onEditableFieldChanged);
    _avatarCtrl.removeListener(_onEditableFieldChanged);
    _fullNameCtrl.dispose();
    _phoneCtrl.dispose();
    _personalEmailCtrl.dispose();
    _avatarCtrl.dispose();
    _currentPasswordCtrl.dispose();
    _newPasswordCtrl.dispose();
    _confirmPasswordCtrl.dispose();
    super.dispose();
  }

  void _onEditableFieldChanged() {
    if (mounted) setState(() {});
  }

  Future<void> _loadProfile() async {
    if (AuthService.instance.isImpersonating) {
      setState(() => _loading = false);
      return;
    }
    if (AuthService.instance.currentUser?.employeeId == null) {
      setState(() => _loading = false);
      return;
    }
    final s = AppLocalizations.of(context);
    setState(() { _loading = true; _error = null; });
    try {
      final p = await HrmProfileService.instance.getMyProfile();
      await AuthService.instance.syncCurrentUserProfile(fullName: p.fullName, avatar: p.avatar);
      setState(() {
        _profile = p;
        _fullNameCtrl.text      = p.fullName;
        _phoneCtrl.text         = p.phone ?? '';
        _personalEmailCtrl.text = p.personalEmail ?? '';
        _avatarCtrl.text        = p.avatar ?? '';
        _selectedGender         = p.gender;
        _selectedDob = p.dateOfBirth != null
            ? DateTime.tryParse(p.dateOfBirth!)
            : null;
      });
    } catch (e) {
      setState(() => _error = '${s.profileLoadError}: ${serverMsg(e)}');
    } finally {
      setState(() => _loading = false);
    }
  }

  Future<void> _updateAvatar() async {
    final picked = await pickImageFile();
    if (picked == null || !mounted) return;

    setState(() => _saving = true);
    try {
      final bytes = picked.bytes;
      final filename = picked.filename;
      final url = await UploadRepository().uploadImage(
        bytes: bytes,
        filename: filename,
        folder: 'avatars',
      );
      final updated = await HrmProfileService.instance.updateAvatar(url);
      await AuthService.instance.syncCurrentUserProfile(fullName: updated.fullName, avatar: updated.avatar);
      if (!mounted) return;
      final s = AppLocalizations.of(context);
      setState(() {
        _profile = updated;
        _avatarCtrl.text = url;
      });
      _showSnack(s.avatarUpdatedSuccess, success: true);
    } catch (e) {
      if (mounted) {
        final s = AppLocalizations.of(context);
        _showSnack('${s.errorPrefix}: ${serverMsg(e)}');
      }
    } finally {
      if (mounted) setState(() => _saving = false);
    }
  }

  Future<void> _adminSave() async {
    final s = AppLocalizations.of(context);
    setState(() => _saving = true);
    try {
      final updated = await HrmProfileService.instance.adminUpdateProfile(
        fullName:      _fullNameCtrl.text.trim().isEmpty ? null : _fullNameCtrl.text.trim(),
        gender:        _selectedGender,
        dateOfBirth:   _selectedDob != null
            ? DateFormat('yyyy-MM-dd').format(_selectedDob!)
            : null,
        phone:         _phoneCtrl.text.trim().isEmpty ? null : _phoneCtrl.text.trim(),
        personalEmail: _personalEmailCtrl.text.trim().isEmpty ? null : _personalEmailCtrl.text.trim(),
        avatar:        _avatarCtrl.text.trim().isEmpty ? null : _avatarCtrl.text.trim(),
      );
      await AuthService.instance.syncCurrentUserProfile(fullName: updated.fullName, avatar: updated.avatar);
      setState(() => _profile = updated);
      if (mounted) _showSnack(s.saveSuccess, success: true);
    } catch (e) {
      if (mounted) _showSnack('${s.errorPrefix}: ${serverMsg(e)}');
    } finally {
      setState(() => _saving = false);
    }
  }

  Future<void> _submitRequest() async {
    final s = AppLocalizations.of(context);
    final hasChange = _hasProfileChanges();

    if (!hasChange) {
      _showSnack(s.noChanges);
      return;
    }

    setState(() => _saving = true);
    try {
      await HrmProfileService.instance.submitEditRequest(
        fullName: _fullNameCtrl.text.trim() != (_profile?.fullName ?? '')
            ? _fullNameCtrl.text.trim() : null,
        gender: _selectedGender != _profile?.gender ? _selectedGender : null,
        dateOfBirth: _selectedDob != null
            ? DateFormat('yyyy-MM-dd').format(_selectedDob!) : null,
        phone: _phoneCtrl.text.trim() != (_profile?.phone ?? '')
            ? _phoneCtrl.text.trim() : null,
        personalEmail: _personalEmailCtrl.text.trim() != (_profile?.personalEmail ?? '')
            ? _personalEmailCtrl.text.trim() : null,
      );
      if (mounted) {
        _showSnack(s.requestSentSuccess, success: true);
        await _loadProfile();
      }
    } catch (e) {
      if (mounted) _showSnack('${s.errorPrefix}: ${serverMsg(e)}');
    } finally {
      setState(() => _saving = false);
    }
  }

  Future<void> _cancelProfileChanges() async {
    if (_saving) return;
    final p = _profile;
    if (p == null) return;

    setState(() {
      _fullNameCtrl.text = p.fullName;
      _phoneCtrl.text = p.phone ?? '';
      _personalEmailCtrl.text = p.personalEmail ?? '';
      _avatarCtrl.text = p.avatar ?? '';
      _selectedGender = p.gender;
      _selectedDob = p.dateOfBirth != null
          ? DateTime.tryParse(p.dateOfBirth!)
          : null;
    });
  }

  bool _hasProfileChanges() {
    if (_profile == null) return false;

    final fullNameChanged =
        _fullNameCtrl.text.trim() != (_profile?.fullName ?? '');
    final phoneChanged =
        _phoneCtrl.text.trim() != (_profile?.phone ?? '');
    final emailChanged =
        _personalEmailCtrl.text.trim() != (_profile?.personalEmail ?? '');
    final genderChanged = _selectedGender != _profile?.gender;
    final dobChanged = !_sameDate(_selectedDob, _profile?.dateOfBirth);

    return fullNameChanged ||
        phoneChanged ||
        emailChanged ||
        genderChanged ||
        dobChanged;
  }

  bool _sameDate(DateTime? selected, String? isoDate) {
    final currentDate =
        isoDate == null || isoDate.isEmpty ? null : DateTime.tryParse(isoDate);

    if (selected == null && currentDate == null) return true;
    if (selected == null || currentDate == null) return false;

    return selected.year == currentDate.year &&
        selected.month == currentDate.month &&
        selected.day == currentDate.day;
  }

  Future<void> _changePassword() async {
    final s = AppLocalizations.of(context);
    final current = _currentPasswordCtrl.text;
    final next = _newPasswordCtrl.text;
    final confirm = _confirmPasswordCtrl.text;

    if (current.isEmpty || next.isEmpty || confirm.isEmpty) {
      _showSnack(s.fillAllPasswordFields);
      return;
    }
    if (!isStrongPassword(next)) {
      _showSnack(s.newPasswordMinLength);
      return;
    }
    if (next != confirm) {
      _showSnack(s.passwordMismatch);
      return;
    }

    setState(() => _saving = true);
    try {
      await ProfileService.instance.changePassword(
        currentPassword: current,
        newPassword: next,
        confirmPassword: confirm,
      );
      if (!mounted) return;
      _showSnack(s.updatePasswordSuccess, success: true);
      await AuthService.instance.logout();
      if (mounted) context.go(AppRoutes.login);
    } catch (e) {
      if (mounted) _showSnack('${s.errorPrefix}: ${serverMsg(e)}');
    } finally {
      if (mounted) setState(() => _saving = false);
    }
  }

  void _showSnack(String msg, {bool success = false}) {
    ScaffoldMessenger.of(context).showSnackBar(SnackBar(
      content: Text(msg),
      backgroundColor: success ? AppTheme.secondary : AppTheme.error,
    ));
  }

  Future<void> _pickDate() async {
    final now = companyNow();
    final s = AppLocalizations.of(context);
    final picked = await showDatePicker(
      context: context,
      initialDate: _selectedDob ?? DateTime(1990),
      firstDate: DateTime(1950),
      lastDate: now,
      locale: LanguageService.instance.locale,
      helpText: s.chooseDate,
      cancelText: s.dateCancel,
      confirmText: s.dateOk,
    );
    if (picked != null) setState(() => _selectedDob = picked);
  }

  @override
  Widget build(BuildContext context) {
    if (AuthService.instance.isImpersonating) {
      return _buildImpersonatePlaceholder(context);
    }
    if (_loading) return const Center(child: CircularProgressIndicator());
    if (AuthService.instance.currentUser?.employeeId == null) return _buildAccountOnly();
    if (_error != null) return Center(child: Text(_error!, style: const TextStyle(color: AppTheme.error)));
    return _buildBody();
  }

  Widget _buildPasswordCard(AppLocalizations s) {
    return _InfoCard(
      title: s.changePassword,
      subtitle: s.passwordNote,
      children: [
        _EditableField(
          label: s.currentPassword,
          controller: _currentPasswordCtrl,
          obscureText: true,
        ),
        const SizedBox(height: 12),
        _EditableField(
          label: s.newPassword,
          controller: _newPasswordCtrl,
          obscureText: true,
        ),
        const SizedBox(height: 12),
        _EditableField(
          label: s.confirmPassword,
          controller: _confirmPasswordCtrl,
          obscureText: true,
        ),
        const SizedBox(height: 16),
        Align(
          alignment: Alignment.centerRight,
          child: FilledButton.icon(
            onPressed: _saving ? null : _changePassword,
            icon: const Icon(Icons.lock_reset_outlined),
            label: Text(s.changePassword),
          ),
        ),
      ],
    );
  }

  /// Tài khoản quản trị không gắn nhân viên (vd. admin công ty): chỉ có phần tài khoản — 2FA và đổi mật khẩu.
  Widget _buildAccountOnly() {
    final s = AppLocalizations.of(context);
    final user = AuthService.instance.currentUser;
    return SingleChildScrollView(
      padding: const EdgeInsets.all(20),
      child: Center(
        child: ConstrainedBox(
          constraints: const BoxConstraints(maxWidth: 720),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              _InfoCard(
                title: s.profileAccountTitle,
                subtitle: s.profileNoEmployeeNote,
                children: [
                  Text(user?.email ?? '', style: const TextStyle(fontSize: 16, fontWeight: FontWeight.w600)),
                ],
              ),
              const AppearanceCard(),
              const TwoFactorCard(),
              const RememberLoginCard(),
              _buildPasswordCard(s),
            ],
          ),
        ),
      ),
    );
  }

  Widget _buildImpersonatePlaceholder(BuildContext context) {
    final s = AppLocalizations.of(context);
    final user = AuthService.instance.currentUser;
    return Center(
      child: Column(
        mainAxisSize: MainAxisSize.min,
        children: [
          const Icon(Icons.admin_panel_settings_outlined, size: 64, color: AppTheme.primary),
          const SizedBox(height: 16),
          Text(
            user?.email ?? '',
            style: const TextStyle(fontSize: 18, fontWeight: FontWeight.bold),
          ),
          const SizedBox(height: 8),
          Text(
            s.impersonatingCompanyNotice,
            style: TextStyle(color: AppTheme.textSecondary),
            textAlign: TextAlign.center,
          ),
        ],
      ),
    );
  }

  Widget _buildBody() {
    final s = AppLocalizations.of(context);
    final p = _profile!;
    return SingleChildScrollView(
      padding: const EdgeInsets.all(20),
      child: Center(
        child: ConstrainedBox(
          constraints: const BoxConstraints(maxWidth: 720),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              _AvatarSection(
                avatarUrl: p.avatar,
                name: p.fullName,
                onEdit: _updateAvatar,
                saving: _saving,
              ),
              const SizedBox(height: 24),
              _InfoCard(
                title: s.workInfo,
                children: [
                  _ReadOnlyField(s.employeeCode, p.employeeCode),
                  _ReadOnlyField(s.department, p.departmentName),
                  _ReadOnlyField(s.position, p.positionName),
                  _ReadOnlyField(s.workEmail, p.workEmail),
                  _ReadOnlyField(
                    s.joinDate,
                    p.joinDate != null
                        ? DateFormat('dd/MM/yyyy').format(DateTime.parse(p.joinDate!))
                        : '-',
                  ),
                ],
              ),
              _InfoCard(
                title: _isAdmin
                    ? s.editInfoAdminTitle
                    : s.editInfoTitle,
                subtitle: _isAdmin
                    ? null
                    : s.editInfoSubtitle,
                children: [
                  _EditableField(
                    label: s.fullName,
                    controller: _fullNameCtrl,
                    readOnly: false,
                  ),
                  const SizedBox(height: 12),
                  _GenderDropdown(
                    strings: s,
                    value: _selectedGender,
                    onChanged: (v) => setState(() => _selectedGender = v),
                  ),
                  const SizedBox(height: 12),
                  _DateField(
                    label: s.dateOfBirth,
                    value: _selectedDob,
                    onTap: _pickDate,
                  ),
                  const SizedBox(height: 12),
                  _EditableField(
                    label: s.phone,
                    controller: _phoneCtrl,
                    keyboardType: TextInputType.phone,
                  ),
                  const SizedBox(height: 12),
                  _EditableField(
                    label: s.personalEmail,
                    controller: _personalEmailCtrl,
                    keyboardType: TextInputType.emailAddress,
                  ),
                  if (_hasProfileChanges()) ...[
                    const SizedBox(height: 20),
                    Row(
                      children: [
                        Expanded(
                          child: OutlinedButton.icon(
                            onPressed: _saving ? null : _cancelProfileChanges,
                            icon: const Icon(Icons.close, size: 18),
                            label: Text(s.cancel),
                            style: OutlinedButton.styleFrom(
                              minimumSize: Size.fromHeight(AppTheme.controlHeightOf(context)), // ui: ok (nút tràn ngang, cao theo theme)
                              shape: RoundedRectangleBorder(
                                borderRadius: BorderRadius.circular(12),
                              ),
                              foregroundColor: AppTheme.textPrimary,
                              side: BorderSide(
                                color: AppTheme.textSecondary,
                              ),
                            ),
                          ),
                        ),
                        const SizedBox(width: 12),
                        Expanded(
                          child: ElevatedButton.icon(
                            icon: Icon(
                              _isAdmin ? Icons.save_outlined : Icons.send_outlined,
                              size: 18,
                            ),
                            label: Text(
                              _isAdmin ? s.saveChanges : s.sendRequest,
                            ),
                            onPressed: _saving
                                ? null
                                : (_isAdmin ? _adminSave : _submitRequest),
                            style: ElevatedButton.styleFrom(
                              minimumSize: Size.fromHeight(AppTheme.controlHeightOf(context)), // ui: ok (nút tràn ngang, cao theo theme)
                              shape: RoundedRectangleBorder(
                                borderRadius: BorderRadius.circular(12),
                              ),
                            ),
                          ),
                        ),
                      ],
                    ),
                  ],
                ],
              ),
              // V26: thẻ của tính năng công ty đã tắt không hiện (khỏi gọi API bị chặn mỗi lần mở Hồ sơ)
              if (AuthService.instance.currentUser?.hasFeature('PAY_DEPENDENT') ?? true) const MyDependentsCard(),
              if (AuthService.instance.currentUser?.hasFeature('HR_DOCUMENT') ?? true) const MyDocumentsCard(),
              const FaceCard(),
              const AppearanceCard(),
              const TwoFactorCard(),
              const RememberLoginCard(),
              _buildPasswordCard(s),
            ],
          ),
        ),
      ),
    );
  }
}

// ── Sub-widgets ─────────────────────────────────────────────────────────────

class _AvatarSection extends StatelessWidget {
  final String? avatarUrl;
  final String name;
  final VoidCallback onEdit;
  final bool saving;

  const _AvatarSection({
    required this.avatarUrl,
    required this.name,
    required this.onEdit,
    required this.saving,
  });

  @override
  Widget build(BuildContext context) {
    return Center(
      child: Stack(
        children: [
          CircleAvatar(
            radius: 52,
            backgroundColor: AppTheme.primary.withValues(alpha: 0.12),
            backgroundImage:
                avatarUrl != null && avatarUrl!.isNotEmpty
                    ? NetworkImage(avatarUrl!)
                    : null,
            child: (avatarUrl == null || avatarUrl!.isEmpty)
                ? Text(
                    name.isNotEmpty ? name[0].toUpperCase() : 'U',
                    style: const TextStyle(
                        fontSize: 36,
                        fontWeight: FontWeight.w700,
                        color: AppTheme.primary),
                  )
                : null,
          ),
          Positioned(
            bottom: 0,
            right: 0,
            child: MouseRegion(
              cursor: saving ? SystemMouseCursors.basic : SystemMouseCursors.click,
              child: GestureDetector(
                onTap: saving ? null : onEdit,
                child: Container(
                  width: 32,
                  height: 32,
                  decoration: BoxDecoration(
                    color: AppTheme.primary,
                    shape: BoxShape.circle,
                    border: Border.all(color: Colors.white, width: 2),
                  ),
                  child: const Icon(Icons.edit, size: 16, color: Colors.white),
                ),
              ),
            ),
          ),
        ],
      ),
    );
  }
}

class _InfoCard extends StatelessWidget {
  final String title;
  final String? subtitle;
  final List<Widget> children;

  const _InfoCard({
    required this.title,
    this.subtitle,
    required this.children,
  });

  @override
  Widget build(BuildContext context) {
    return SpacedCard(
      child: Padding(
        padding: const EdgeInsets.all(20),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Text(title,
                style: TextStyle(
                    fontSize: 15,
                    fontWeight: FontWeight.w600,
                    color: AppTheme.textPrimary)),
            if (subtitle != null) ...[
              const SizedBox(height: 4),
              Text(subtitle!,
                  style: TextStyle(
                      fontSize: 12, color: AppTheme.textSecondary)),
            ],
            const SizedBox(height: 16),
            ...children,
          ],
        ),
      ),
    );
  }
}

class _ReadOnlyField extends StatelessWidget {
  final String label;
  final String value;
  const _ReadOnlyField(this.label, this.value);

  @override
  Widget build(BuildContext context) {
    return Padding(
      padding: const EdgeInsets.only(bottom: 12),
      child: Row(
        children: [
          SizedBox(
            width: 140,
            child: Text(label,
                style: TextStyle(
                    fontSize: 13, color: AppTheme.textSecondary)),
          ),
          Expanded(
            child: Text(value,
                style: TextStyle(
                    fontSize: 13,
                    fontWeight: FontWeight.w500,
                    color: AppTheme.textPrimary)),
          ),
        ],
      ),
    );
  }
}

class _EditableField extends StatelessWidget {
  final String label;
  final TextEditingController controller;
  final TextInputType keyboardType;
  final bool readOnly;
  final bool obscureText;

  const _EditableField({
    required this.label,
    required this.controller,
    this.keyboardType = TextInputType.text,
    this.readOnly = false,
    this.obscureText = false,
  });

  @override
  Widget build(BuildContext context) {
    return TextFormField(
      controller: controller,
      readOnly: readOnly,
      obscureText: obscureText,
      keyboardType: keyboardType,
      decoration: InputDecoration(
        labelText: label,
        labelStyle:
            TextStyle(fontSize: 13, color: AppTheme.textSecondary),
      ),
    );
  }
}

class _GenderDropdown extends StatelessWidget {
  final AppLocalizations strings;
  final String? value;
  final ValueChanged<String?> onChanged;

  const _GenderDropdown({
    required this.strings,
    required this.value,
    required this.onChanged,
  });

  @override
  Widget build(BuildContext context) {
    return DropdownButtonFormField<String>(
      initialValue: value,
      borderRadius: BorderRadius.circular(12),
      decoration: InputDecoration(labelText: strings.gender),
      items: [
        DropdownMenuItem(value: 'MALE',   child: Text(strings.genderMale)),
        DropdownMenuItem(value: 'FEMALE', child: Text(strings.genderFemale)),
        DropdownMenuItem(value: 'OTHER',  child: Text(strings.genderOther)),
      ],
      onChanged: onChanged,
    );
  }
}

class _DateField extends StatelessWidget {
  final String label;
  final DateTime? value;
  final VoidCallback onTap;

  const _DateField({
    required this.label,
    required this.value,
    required this.onTap,
  });

  @override
  Widget build(BuildContext context) {
    return GestureDetector(
      onTap: onTap,
      child: AbsorbPointer(
        child: TextFormField(
          readOnly: true,
          decoration: InputDecoration(
            labelText: label,
            suffixIcon: const Icon(Icons.calendar_today_outlined, size: 18),
          ),
          controller: TextEditingController(
            text: value != null
                ? DateFormat('dd/MM/yyyy').format(value!)
                : '',
          ),
        ),
      ),
    );
  }
}
