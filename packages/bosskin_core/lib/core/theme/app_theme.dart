import 'package:flutter/material.dart';

/// Màu & theme của app.
///
/// Bước F — chế độ tối: màu thương hiệu / trạng thái (primary, error, warning…) giữ nguyên ở cả hai chế độ;
/// màu nền, chữ, viền là getter đổi theo [isDark]. [ThemeController] đặt [isDark] trước khi dựng lại cây widget,
/// nên các màn đọc `AppTheme.textSecondary`… nhận đúng màu (không dùng `const` với các màu này).
class AppTheme {
  /// Đang vẽ ở chế độ tối (do [ThemeController] đặt).
  static bool isDark = false;
  static bool get _dark => isDark;

  static const Color primary = Color(0xFF2563EB);
  static const Color primaryDark = Color(0xFF1D4ED8);

  /// Màu chính CỦA APP đang chạy (nút chính, ô đang focus, mục đang chọn…). Mặc định là [primary] (xanh dương, app Nhân sự);
  /// app khác đặt màu riêng bằng [setBrandColor] trước `runApp` (Kho: xanh lá). Màn hình của app khác đọc [accent],
  /// không đọc [primary] (hằng số, dùng được trong `const`).
  static Color _brand = primary;
  static Color get accent => _brand;
  static void setBrandColor(Color color) => _brand = color;
  static const Color secondary = Color(0xFF10B981);
  static const Color success = Color(0xFF10B981);
  static const Color error = Color(0xFFEF4444);
  static const Color warning = Color(0xFFF59E0B);

  /// Nền trang / ô nhập.
  static Color get surface => _dark ? const Color(0xFF0F172A) : const Color(0xFFF8FAFC);

  /// Nền thẻ, hộp thoại, ô bảng (sáng: trắng).
  static Color get background => _dark ? const Color(0xFF1E293B) : const Color(0xFFFFFFFF);

  /// Nền xen kẽ / khối phụ (dòng lẻ của bảng, khung xám nhạt).
  static Color get surfaceAlt => _dark ? const Color(0xFF273449) : const Color(0xFFF8F9FA);

  static Color get textPrimary => _dark ? const Color(0xFFF1F5F9) : const Color(0xFF0F172A);
  static Color get textSecondary => _dark ? const Color(0xFF94A3B8) : const Color(0xFF64748B);

  /// Chữ mờ hơn [textSecondary] (gợi ý, nhãn phụ).
  static Color get textMuted => _dark ? const Color(0xFF64748B) : const Color(0xFF94A3B8);
  static Color get border => _dark ? const Color(0xFF334155) : const Color(0xFFE2E8F0);

  /// Nền nhạt (đục) theo một màu trạng thái, thay cho các mã màu "-50" cố định; đọc được ở cả hai chế độ.
  /// Trộn sẵn với [background] nên chồng nhiều lớp (hàng + ô) không đậm thêm.
  static Color tint(Color c) => Color.alphaBlend(c.withValues(alpha: _dark ? 0.16 : 0.10), background);

  /// Chiều cao chuẩn của nút và ô nhập / ô chọn (quy tắc 1d): desktop 40, điện thoại 34; nút chữ (TextButton) thấp hơn 4 (điện thoại 4).
  /// Đặt cố định bằng `minimumSize` và tắt ảnh hưởng của mật độ giao diện lên nút ([VisualDensity.standard] trong `ButtonStyle`),
  /// nếu không `VisualDensity.compact` (desktop tự dùng, điện thoại đặt ở [compact]) trừ 8 dp làm nút thấp còn 30–32.
  static const double controlHeight = 40;
  static const double controlHeightCompact = 34;

  /// Cạnh nút biểu tượng (`IconButton`) trên desktop; điện thoại dùng [controlHeightCompact].
  static const double iconButtonSize = 36;

  /// Chiều cao chuẩn theo cỡ màn hình hiện tại (điện thoại < 600 dp dùng [controlHeightCompact]); cho nút / ô phải tự đặt bề ngang đầy đủ.
  static double controlHeightOf(BuildContext context) =>
      MediaQuery.sizeOf(context).width < 600 ? controlHeightCompact : controlHeight;

  static ButtonStyle _buttonStyle({
    required double height,
    required double fontSize,
    required double iconSize,
    required EdgeInsets padding,
  }) {
    return ButtonStyle(
      minimumSize: WidgetStatePropertyAll(Size(0, height)),
      padding: WidgetStatePropertyAll(padding),
      visualDensity: VisualDensity.standard,
      tapTargetSize: MaterialTapTargetSize.shrinkWrap,
      iconSize: WidgetStatePropertyAll(iconSize),
      shape: WidgetStatePropertyAll(RoundedRectangleBorder(borderRadius: BorderRadius.circular(8))),
      textStyle: WidgetStatePropertyAll(TextStyle(fontSize: fontSize, fontWeight: FontWeight.w600)),
    );
  }

  static ThemeData get light => _build(Brightness.light);
  static ThemeData get dark => _build(Brightness.dark);

  static ThemeData _build(Brightness brightness) {
    final isDarkTheme = brightness == Brightness.dark;
    final surfaceC = isDarkTheme ? const Color(0xFF0F172A) : const Color(0xFFF8FAFC);
    final cardC = isDarkTheme ? const Color(0xFF1E293B) : Colors.white;
    final textC = isDarkTheme ? const Color(0xFFF1F5F9) : const Color(0xFF0F172A);
    final borderC = isDarkTheme ? const Color(0xFF334155) : const Color(0xFFE2E8F0);
    final scheme = ColorScheme.fromSeed(
      seedColor: _brand,
      brightness: brightness,
      surface: isDarkTheme ? cardC : surfaceC,
      error: error,
    ).copyWith(primary: _brand, onPrimary: Colors.white);
    return ThemeData(
      useMaterial3: true,
      brightness: brightness,
      colorScheme: scheme,
      scaffoldBackgroundColor: isDarkTheme ? surfaceC : null,
      // fontFamily: 'Inter',  // thêm lại khi có file font trong assets/fonts/
      appBarTheme: AppBarTheme(
        backgroundColor: cardC,
        foregroundColor: textC,
        elevation: 0,
        centerTitle: false,
        titleTextStyle: TextStyle(
          // fontFamily: 'Inter',  // thêm lại khi có file font trong assets/fonts/
          fontSize: 18,
          fontWeight: FontWeight.w600,
          color: textC,
        ),
      ),
      cardTheme: CardThemeData(
        elevation: 0,
        shape: RoundedRectangleBorder(
          borderRadius: BorderRadius.circular(12),
          side: BorderSide(color: borderC),
        ),
        color: cardC,
      ),
      // Điện thoại: lề hộp thoại 16 (mặc định 40) để hộp rộng thêm ~48dp, ít phải cuộn ngang / bị cắt
      dialogTheme: DialogThemeData(
          backgroundColor: cardC, insetPadding: const EdgeInsets.symmetric(horizontal: 16, vertical: 24)),
      dividerColor: borderC,
      visualDensity: VisualDensity.compact,
      // Nút biểu tượng: desktop 36, điện thoại 34 ([compact]) — không để mật độ giao diện làm co còn 32.
      iconButtonTheme: IconButtonThemeData(
        style: ButtonStyle(
          minimumSize: const WidgetStatePropertyAll(Size(iconButtonSize, iconButtonSize)),
          visualDensity: VisualDensity.standard,
          tapTargetSize: MaterialTapTargetSize.shrinkWrap,
        ),
      ),
      elevatedButtonTheme: ElevatedButtonThemeData(
        style: _buttonStyle(
                height: controlHeight, fontSize: 14, iconSize: 18, padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 8))
            .merge(ElevatedButton.styleFrom(backgroundColor: _brand, foregroundColor: Colors.white)),
      ),
      filledButtonTheme: FilledButtonThemeData(
        style: _buttonStyle(
            height: controlHeight, fontSize: 14, iconSize: 18, padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 8)),
      ),
      outlinedButtonTheme: OutlinedButtonThemeData(
        style: _buttonStyle(
            height: controlHeight, fontSize: 14, iconSize: 18, padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 8)),
      ),
      textButtonTheme: TextButtonThemeData(
        style: _buttonStyle(
            height: controlHeight - 4, fontSize: 14, iconSize: 18, padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 6)),
      ),
      canvasColor: cardC,
      inputDecorationTheme: InputDecorationTheme(
        // Mọi ô dùng cùng kiểu dày đặc: ô không khai isDense từng cao 48 trong khi ô isDense cao 40 (lệch nhau trên cùng form).
        isDense: true,
        filled: true,
        fillColor: surfaceC,
        border: OutlineInputBorder(
          borderRadius: BorderRadius.circular(10),
          borderSide: BorderSide(color: borderC),
        ),
        enabledBorder: OutlineInputBorder(
          borderRadius: BorderRadius.circular(10),
          borderSide: BorderSide(color: borderC),
        ),
        focusedBorder: OutlineInputBorder(
          borderRadius: BorderRadius.circular(10),
          borderSide: BorderSide(color: _brand, width: 2),
        ),
        // Chiều cao ô = padding dọc × 2 + dòng chữ (14) ≈ 40; `constraints.minHeight` không ép được ô isDense nên chỉnh bằng padding.
        contentPadding: const EdgeInsets.symmetric(horizontal: 16, vertical: 11.5),
        constraints: const BoxConstraints(minHeight: controlHeight),
        prefixIconConstraints: const BoxConstraints(minWidth: 40, minHeight: controlHeight),
        suffixIconConstraints: const BoxConstraints(minWidth: 40, minHeight: controlHeight),
      ),
    );
  }

  /// Điện thoại (< 600 dp): nút, ô nhập, combobox, tab gọn lại cho cân đối (chiều cao ~38, chữ 13, lề ngang nhỏ).
  static ThemeData compact(ThemeData base) {
    const h = controlHeightCompact;
    const pad = EdgeInsets.symmetric(horizontal: 12, vertical: 8);
    ButtonStyle s(double height, EdgeInsets p) => _buttonStyle(height: height, fontSize: 13, iconSize: 16, padding: p);
    final in0 = base.inputDecorationTheme;
    return base.copyWith(
      visualDensity: VisualDensity.compact,
      materialTapTargetSize: MaterialTapTargetSize.shrinkWrap,
      // Chữ nhập (bodyLarge 16 × 0.9 = 14,4) với dòng cao 1,5 chỉ 21,6 dp, thấp hơn ô chọn (nội dung tối thiểu 24 dp) 2,4 dp
      // nên ô nhập thấp hơn ô chọn cùng hàng; nâng chiều cao dòng để hai loại ô bằng nhau.
      textTheme: base.textTheme.copyWith(bodyLarge: base.textTheme.bodyLarge?.copyWith(height: 1.7)),
      elevatedButtonTheme: ElevatedButtonThemeData(
        style: s(h, pad).merge(ElevatedButton.styleFrom(backgroundColor: _brand, foregroundColor: Colors.white)),
      ),
      filledButtonTheme: FilledButtonThemeData(style: s(h, pad)),
      outlinedButtonTheme: OutlinedButtonThemeData(style: s(h, pad)),
      textButtonTheme: TextButtonThemeData(style: s(h - 4, const EdgeInsets.symmetric(horizontal: 10, vertical: 6))),
      iconButtonTheme: IconButtonThemeData(
        style: ButtonStyle(
          minimumSize: const WidgetStatePropertyAll(Size(h, h)),
          visualDensity: VisualDensity.standard,
          tapTargetSize: MaterialTapTargetSize.shrinkWrap,
        ),
      ),
      inputDecorationTheme: in0.copyWith(
        isDense: true,
        // Dòng chữ 13 (≈ 16) + padding dọc 9 × 2 ≈ 34.
        contentPadding: const EdgeInsets.symmetric(horizontal: 12, vertical: 9),
        constraints: const BoxConstraints(minHeight: controlHeightCompact),
        prefixIconConstraints: const BoxConstraints(minWidth: 36, minHeight: controlHeightCompact),
        suffixIconConstraints: const BoxConstraints(minWidth: 36, minHeight: controlHeightCompact),
        labelStyle: const TextStyle(fontSize: 13),
        hintStyle: const TextStyle(fontSize: 13),
        helperStyle: const TextStyle(fontSize: 11),
        errorStyle: const TextStyle(fontSize: 11),
      ),
      tabBarTheme: base.tabBarTheme.copyWith(
        labelStyle: const TextStyle(fontSize: 13, fontWeight: FontWeight.w600),
        unselectedLabelStyle: const TextStyle(fontSize: 13),
        labelPadding: const EdgeInsets.symmetric(horizontal: 12),
      ),
      listTileTheme: base.listTileTheme.copyWith(dense: true, minVerticalPadding: 4),
    );
  }
}
