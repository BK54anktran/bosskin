import 'package:flutter/material.dart';

/// Ô nhập nhiều dòng có góc kéo (dưới phải) để người dùng tự mở rộng / thu nhỏ chiều cao.
class ResizableTextField extends StatefulWidget {
  final TextEditingController controller;
  final bool enabled;
  final int? maxLength;
  final InputDecoration decoration;
  /// Biểu tượng đầu ô, luôn bám góc trên bên trái dù ô cao bao nhiêu.
  final IconData? leadingIcon;
  final double minHeight;
  final double maxHeight;

  const ResizableTextField({
    super.key,
    required this.controller,
    required this.decoration,
    this.enabled = true,
    this.leadingIcon,
    this.maxLength,
    this.minHeight = 88,
    this.maxHeight = 320,
  });

  @override
  State<ResizableTextField> createState() => _ResizableTextFieldState();
}

class _ResizableTextFieldState extends State<ResizableTextField> {
  late double _height = widget.minHeight;

  void _drag(DragUpdateDetails d) {
    setState(() => _height = (_height + d.delta.dy).clamp(widget.minHeight, widget.maxHeight));
  }

  @override
  Widget build(BuildContext context) {
    final color = Theme.of(context).colorScheme.onSurfaceVariant;
    return SizedBox(
      height: _height,
      child: Stack(
        children: [
          TextField(
            controller: widget.controller,
            enabled: widget.enabled,
            maxLength: widget.maxLength,
            maxLines: null,
            minLines: null,
            expands: true,
            textAlignVertical: TextAlignVertical.top,
            decoration: widget.leadingIcon == null
                ? widget.decoration
                : widget.decoration.copyWith(prefixIcon: const SizedBox(width: 40, height: 0)),
          ),
          if (widget.leadingIcon != null)
            Positioned(
              left: 12,
              top: 12,
              child: IgnorePointer(child: Icon(widget.leadingIcon, size: 20, color: color)),
            ),
          Positioned(
            right: 4,
            bottom: widget.maxLength != null ? 26 : 4,
            child: MouseRegion(
              cursor: SystemMouseCursors.resizeUpDown,
              child: GestureDetector(
                behavior: HitTestBehavior.opaque,
                onVerticalDragUpdate: _drag,
                child: SizedBox(
                  width: 24,
                  height: 24,
                  child: CustomPaint(painter: _GripPainter(color)),
                ),
              ),
            ),
          ),
        ],
      ),
    );
  }
}

class _GripPainter extends CustomPainter {
  final Color color;
  _GripPainter(this.color);

  @override
  void paint(Canvas canvas, Size size) {
    final p = Paint()
      ..color = color
      ..strokeWidth = 1.5
      ..strokeCap = StrokeCap.round;
    canvas.drawLine(Offset(size.width - 4, size.height - 12), Offset(size.width - 12, size.height - 4), p);
    canvas.drawLine(Offset(size.width - 4, size.height - 6), Offset(size.width - 6, size.height - 4), p);
  }

  @override
  bool shouldRepaint(_GripPainter old) => old.color != color;
}
