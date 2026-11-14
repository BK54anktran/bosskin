import 'package:bosskin/data/repositories/billing_repository.dart';
import 'package:bosskin/l10n/app_localizations.dart';
import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import 'package:bosskin_core/presentation/widgets/empty_state.dart';
import 'package:dio/dio.dart';
import 'package:flutter/material.dart';

import 'plans_view.dart';
import 'prices_view.dart';
import 'requests_view.dart';

/// Tab "Đề nghị thanh toán" ở trang system admin: phiếu, gói của từng công ty, bảng giá.
class BillingTab extends StatefulWidget {
  final Dio dio; // Dio của trang admin (baseUrl /admin, token system admin)
  const BillingTab({super.key, required this.dio});

  @override
  State<BillingTab> createState() => _BillingTabState();
}

class _BillingTabState extends State<BillingTab> with SingleTickerProviderStateMixin {
  late final TabController _tabs = TabController(length: 3, vsync: this);
  late final BillingRepository _repo = BillingRepository(widget.dio);
  int _view = 0;
  Map<String, dynamic> _summary = {};
  List<Map<String, dynamic>> _items = [];
  List<Map<String, dynamic>> _plans = [];
  bool _loading = true;
  String? _error;

  @override
  void initState() {
    super.initState();
    _load();
  }

  @override
  void dispose() {
    _tabs.dispose();
    super.dispose();
  }

  Future<void> _load() async {
    setState(() { _loading = true; _error = null; });
    try {
      final r = await Future.wait([_repo.getSummary(), _repo.getItems(), _repo.getSubscriptions()]);
      if (!mounted) return;
      setState(() {
        _summary = r[0] as Map<String, dynamic>;
        _items = r[1] as List<Map<String, dynamic>>;
        _plans = r[2] as List<Map<String, dynamic>>;
      });
    } catch (e) {
      if (mounted) setState(() => _error = serverMsg(e));
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    if (_error != null) return EmptyState(icon: Icons.error_outline, message: _error!, actionLabel: s.retry, onAction: _load);
    return Column(children: [
      Container(
        decoration: BoxDecoration(color: AppTheme.background, border: Border(bottom: BorderSide(color: AppTheme.border))),
        child: TabBar(
          controller: _tabs,
          onTap: (i) => setState(() => _view = i),
          labelColor: AppTheme.primary,
          unselectedLabelColor: AppTheme.textSecondary,
          indicatorColor: AppTheme.primary,
          indicatorWeight: 3,
          indicatorSize: TabBarIndicatorSize.tab,
          dividerColor: Colors.transparent,
          labelStyle: const TextStyle(fontSize: 14, fontWeight: FontWeight.w600),
          tabs: [
            Tab(text: s.billingViewRequests),
            Tab(text: s.billingViewPlans),
            Tab(text: s.billingViewPrices),
          ],
        ),
      ),
      Expanded(
        child: _loading
            ? const Center(child: CircularProgressIndicator())
            : switch (_view) {
                0 => RequestsView(repo: _repo, summary: _summary, items: _items, plans: _plans, onChanged: _load),
                1 => PlansView(repo: _repo, plans: _plans, items: _items, onChanged: _load),
                _ => PricesView(repo: _repo, items: _items, onChanged: _load),
              },
      ),
    ]);
  }
}
