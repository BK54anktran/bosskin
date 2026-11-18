import 'package:flutter/material.dart';

/// Khoảng cách chuẩn trong form (quy ước "Khoảng cách trong form" ở CLAUDE.md).
///
/// Ô nhập kiểu viền có nhãn nổi: nhãn nhô lên trên khung ~8 px và chữ phụ (helperText) nằm dưới khung,
/// nên khoảng cách giữa hai ô, hoặc giữa tiêu đề / đường kẻ và ô đầu tiên, phải >= [field] — nhỏ hơn thì nhãn dính vào
/// thứ nằm trên nó. [labelRoom] là phần chừa ở đầu vùng cuộn để nhãn của ô đầu tiên không bị cắt.
class FormSpacing {
  FormSpacing._();

  /// Giữa hai ô nhập liên tiếp, hoặc giữa tiêu đề / đường kẻ và ô nhập.
  static const double field = 16;

  /// Giữa hai mục (nhóm ô) của một form.
  static const double section = 28;

  /// Chừa ở đầu vùng cuộn / hộp thoại để nhãn nổi của ô đầu tiên không bị cắt.
  static const double labelRoom = 8;
}

/// Cột các ô nhập tự chèn khoảng cách chuẩn giữa các phần tử (và chừa chỗ cho nhãn nổi ở đầu).
/// Dùng thay cho `Column` + `SizedBox(height: …)` rải rác khi dựng form / hộp thoại nhập liệu.
class FormColumn extends StatelessWidget {
  final List<Widget> children;
  final double spacing;
  final bool topRoom;
  final CrossAxisAlignment crossAxisAlignment;

  const FormColumn({
    super.key,
    required this.children,
    this.spacing = FormSpacing.field,
    this.topRoom = true,
    this.crossAxisAlignment = CrossAxisAlignment.stretch,
  });

  @override
  Widget build(BuildContext context) {
    return Padding(
      padding: EdgeInsets.only(top: topRoom ? FormSpacing.labelRoom : 0),
      child: Column(
        mainAxisSize: MainAxisSize.min,
        crossAxisAlignment: crossAxisAlignment,
        children: [
          for (var i = 0; i < children.length; i++) ...[
            if (i > 0) SizedBox(height: spacing),
            children[i],
          ],
        ],
      ),
    );
  }
}
