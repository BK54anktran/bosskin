import 'package:flutter/material.dart';

/// Khoảng cách chuẩn giữa các khối (thẻ) xếp dọc trong một màn hình.
///
/// `Card` mặc định có lề 4 dp mỗi phía và mỗi thẻ tự thêm `Padding(bottom: …)` kiểu riêng nên khoảng cách giữa các thẻ lệch nhau
/// (thẻ này 16, thẻ kia 8, thẻ kế bên 24). Quy ước ở CLAUDE.md, mục "Khoảng cách giữa các khối": mọi thẻ xếp dọc dùng [SpacedCard]
/// (hoặc [CardSpacing.gap] khi phải tự dựng), không dựa vào lề mặc định của `Card`.
class CardSpacing {
  CardSpacing._();

  /// Khoảng cách giữa hai khối liền nhau.
  static const double gap = 16;
}

/// Thẻ có lề 0 và đúng [CardSpacing.gap] phía dưới. Thẻ không có nội dung (trả `SizedBox.shrink()` ở nơi gọi) không chiếm khoảng cách.
/// Thẻ cuối cùng của một danh sách cũng có khoảng cách dưới (đệm cuối trang), không cần `SizedBox` riêng.
class SpacedCard extends StatelessWidget {
  final Widget child;

  const SpacedCard({super.key, required this.child});

  @override
  Widget build(BuildContext context) {
    return Padding(
      padding: const EdgeInsets.only(bottom: CardSpacing.gap),
      child: Card(margin: EdgeInsets.zero, child: child),
    );
  }
}
