// Phiếu thu / biên lai thanh toán BossKin — bản Word (.docx) sửa được, cùng nội dung với phieu-thu-a4.html.
//   cd docs/in-an && node phieu-thu-docx.js      → pdf/phieu-thu-a4.docx   (cần: npm i docx)
// Đổi nội dung phiếu thì sửa cả phieu-thu-a4.html và file này cho khớp.
const fs = require('fs');
const path = require('path');
const {
  Document, Packer, Paragraph, TextRun, Table, TableRow, TableCell, WidthType, BorderStyle,
  ShadingType, AlignmentType, ImageRun, VerticalAlign, TableLayoutType, CheckBox,
} = require('docx');

const FONT = 'Arial';
const NAVY = '0B1630', NAVY2 = '16306A', MUTED = '56657A', SOFT = 'F4F7FC', HEAD = 'E8EFFD';
const SZ = 19;                       // 9,5 pt
const W = 10506;                     // bề ngang nội dung (A4, lề 700 twip)
// Ô tích thật của Word (content control): bấm vào là đổi ☐ ↔ ☒, không phải gõ ký tự
const cb = () => new CheckBox({
  checked: false, checkedState: { value: '2612', font: 'MS Gothic' }, uncheckedState: { value: '2610', font: 'MS Gothic' },
});

const none = { style: BorderStyle.NONE, size: 0, color: 'FFFFFF' };
const noBorders = { top: none, bottom: none, left: none, right: none, insideHorizontal: none, insideVertical: none };
const line = (style = BorderStyle.SINGLE, color = '94A3B8', size = 4) => ({ style, size, color });
const dotted = { style: BorderStyle.DOTTED, size: 4, color: '94A3B8' };
const cellNoBorder = { top: none, bottom: none, left: none, right: none };

const run = (text, o = {}) => new TextRun({ text, font: FONT, size: SZ, ...o });
const para = (children, o = {}) =>
  new Paragraph({ children: Array.isArray(children) ? children : [run(children)], spacing: { before: 0, after: 0 }, ...o });
const gap = (pts = 3) => new Paragraph({ children: [], spacing: { before: 0, after: 0, line: pts * 20, lineRule: 'exact' } });

/** Tiêu đề mục: nền xanh đậm, chữ trắng — là bảng 1 ô để mép trái / phải thẳng hàng với mọi bảng khác */
const headingTables = new Set();   // để chèn khoảng trống lớn hơn phía trên thanh tiêu đề mục
const heading = (text) => {
  const t = new Table({
    width: { size: W, type: WidthType.DXA }, columnWidths: [W], layout: TableLayoutType.FIXED, borders: noBorders,
    rows: [new TableRow({
      children: [new TableCell({
        width: { size: W, type: WidthType.DXA }, borders: cellNoBorder,
        shading: { type: ShadingType.CLEAR, fill: NAVY2, color: 'auto' }, margins: { top: 30, bottom: 30, left: 100, right: 100 },
        children: [para([run(text, { bold: true, color: 'FFFFFF', size: 21 })])],
      })],
    })],
  });
  headingTables.add(t);
  return t;
};

// Lưới chung cho mọi dòng điền: cột nhãn trái | giá trị | khoảng cách | cột nhãn phải | giá trị.
// Dòng một trường (cả hàng) dùng đúng cột nhãn trái nên ô giá trị luôn bắt đầu cùng một vị trí.
const LBL_L = 2500, LBL_R = 2500, GAP = 300;
const VAL = Math.floor((W - GAP - LBL_L - LBL_R) / 2);          // bề ngang mỗi ô giá trị khi có 2 trường

/** Một dòng các trường "Nhãn: ………" (1 hoặc 2 trường); ô giá trị có viền dưới chấm chấm. */
function fieldRow(pairs, total = W) {
  const scale = total / W;
  const lL = Math.round(LBL_L * scale), lR = Math.round(LBL_R * scale), g = Math.round(GAP * scale);
  const v = Math.floor((total - g - lL - lR) / 2);
  const cols = pairs.length === 1 ? [lL, total - lL] : [lL, v, g, lR, total - g - lL - lR - v];
  const labelCell = (text, w) =>
    new TableCell({
      width: { size: w, type: WidthType.DXA }, borders: cellNoBorder, verticalAlign: VerticalAlign.BOTTOM,
      margins: { top: 40, bottom: 20, left: 0, right: 40 },
      children: [para([run(text, { color: '334155' })])],
    });
  const valueCell = (w) =>
    new TableCell({
      width: { size: w, type: WidthType.DXA }, borders: { ...cellNoBorder, bottom: dotted },
      margins: { top: 40, bottom: 20, left: 40, right: 40 }, children: [para([run('')])],
    });
  const gapCell = (w) =>
    new TableCell({ width: { size: w, type: WidthType.DXA }, borders: cellNoBorder, children: [para([run('')])] });
  const cells = pairs.length === 1
    ? [labelCell(pairs[0][0], cols[0]), valueCell(cols[1])]
    : [labelCell(pairs[0][0], cols[0]), valueCell(cols[1]), gapCell(cols[2]), labelCell(pairs[1][0], cols[3]), valueCell(cols[4])];
  return new Table({
    width: { size: total, type: WidthType.DXA }, columnWidths: cols, layout: TableLayoutType.FIXED, borders: noBorders,
    rows: [new TableRow({ children: cells })],
  });
}

/** Dòng lựa chọn: nhãn đậm + các ô tích */
const optionsRow = (label, options, o = {}) =>
  para([
    ...(label ? [run(label + '  ', { bold: true })] : []),
    ...options.flatMap((t, i) => [cb(), run(' ' + t + (i < options.length - 1 ? '      ' : ''), { color: '334155' })]),
  ], { spacing: { before: 50, after: 0 }, ...o });

// ── Tiêu đề phiếu ────────────────────────────────────────────────────────────
const logo = new ImageRun({
  type: 'png', data: fs.readFileSync(path.join(__dirname, 'img', 'logo-192.png')),
  transformation: { width: 42, height: 42 },
  altText: { title: 'BossKin', description: 'Logo BossKin', name: 'logo' },
});
const headerTable = new Table({
  width: { size: W, type: WidthType.DXA }, columnWidths: [800, 6706, 3000], layout: TableLayoutType.FIXED, borders: noBorders,
  rows: [new TableRow({
    children: [
      new TableCell({ width: { size: 800, type: WidthType.DXA }, borders: cellNoBorder, verticalAlign: VerticalAlign.CENTER, children: [para([logo])] }),
      new TableCell({
        width: { size: 6706, type: WidthType.DXA }, borders: cellNoBorder, verticalAlign: VerticalAlign.CENTER,
        children: [
          para([run('PHIẾU THU / BIÊN LAI THANH TOÁN', { bold: true, size: 32, color: NAVY })]),
          para([run('BossKin — chấm công · xếp ca · nghỉ phép · tính lương — bosskin.io.vn · 0865 854 002', { size: 16, color: MUTED })], { spacing: { before: 30, after: 0 } }),
        ],
      }),
      new TableCell({
        width: { size: 3000, type: WidthType.DXA }, borders: cellNoBorder, verticalAlign: VerticalAlign.CENTER,
        children: [
          para([run('Số phiếu: ……………………', { color: MUTED })], { alignment: AlignmentType.RIGHT }),
          para([run('Ngày: ………………………', { color: MUTED })], { alignment: AlignmentType.RIGHT, spacing: { before: 60, after: 0 } }),
        ],
      }),
    ],
  })],
});
const rule = new Paragraph({ children: [], border: { bottom: { style: BorderStyle.SINGLE, size: 12, color: NAVY, space: 1 } }, spacing: { before: 40, after: 0 } });

// ── Bảng nội dung thanh toán ─────────────────────────────────────────────────
const itemCols = [600, 4506, 1200, 1650, 800, 1750];
const th = (text, w, align = AlignmentType.CENTER) =>
  new TableCell({
    width: { size: w, type: WidthType.DXA }, verticalAlign: VerticalAlign.CENTER,
    shading: { type: ShadingType.CLEAR, fill: HEAD, color: 'auto' }, margins: { top: 50, bottom: 50, left: 60, right: 60 },
    children: [para([run(text, { bold: true, color: NAVY })], { alignment: align })],
  });
const td = (children, w, align = AlignmentType.LEFT) =>
  new TableCell({
    width: { size: w, type: WidthType.DXA }, verticalAlign: VerticalAlign.CENTER, margins: { top: 40, bottom: 40, left: 60, right: 60 },
    children: [para(children, { alignment: align })],
  });
const itemRow = (stt, content, dash = false) =>
  new TableRow({
    height: { value: 400, rule: 'atLeast' },
    children: [
      td([run(String(stt))], itemCols[0], AlignmentType.CENTER),
      td(content, itemCols[1]),
      td([run(dash ? '—' : '')], itemCols[2], AlignmentType.CENTER),
      td([run(dash ? '—' : '')], itemCols[3], AlignmentType.CENTER),
      td([run(dash ? '—' : '')], itemCols[4], AlignmentType.CENTER),
      td([run('')], itemCols[5]),
    ],
  });
const planCell = (name, hint) => [cb(), run(' '), run(name, { bold: true }), run('   ' + hint, { size: 16, color: MUTED })];
const itemBorders = { top: line(), bottom: line(), left: line(), right: line(), insideHorizontal: line(), insideVertical: line() };
const itemsTable = new Table({
  width: { size: W, type: WidthType.DXA }, columnWidths: itemCols, layout: TableLayoutType.FIXED, borders: itemBorders,
  rows: [
    new TableRow({
      tableHeader: true,
      children: [th('STT', itemCols[0]), th('Nội dung (gói / chức năng)', itemCols[1], AlignmentType.LEFT), th('Số nhân viên', itemCols[2]),
        th('Đơn giá (đ / NV / tháng)', itemCols[3]), th('Số tháng', itemCols[4]), th('Thành tiền (đ)', itemCols[5])],
    }),
    itemRow(1, planCell('Chấm công & ca làm', 'Từ 5.000đ / NV / tháng')),
    itemRow(2, planCell('Nghỉ phép & tính lương', 'Báo giá theo quy mô')),
    itemRow(3, planCell('Đầy đủ nhân sự', 'Báo giá theo quy mô')),
    itemRow(4, [run('Chức năng bật thêm / lẻ: …………………………')]),
    itemRow(5, [run('Phí hỗ trợ nhập dữ liệu / hướng dẫn (nếu có)')], true),
  ],
});

// ── Tổng tiền ────────────────────────────────────────────────────────────────
const totalsCols = [3300, 2100];
const totRow = (label, strong = false) =>   // label: chuỗi hoặc mảng run / ô tích
  new TableRow({
    children: [
      new TableCell({
        width: { size: totalsCols[0], type: WidthType.DXA }, margins: { top: 50, bottom: 50, left: 80, right: 40 },
        shading: strong ? { type: ShadingType.CLEAR, fill: SOFT, color: 'auto' } : undefined,
        children: [para(typeof label === 'string' ? [run(label, { bold: strong, color: strong ? NAVY : '0F172A' })] : label)],
      }),
      new TableCell({
        width: { size: totalsCols[1], type: WidthType.DXA }, margins: { top: 50, bottom: 50, left: 40, right: 80 },
        shading: strong ? { type: ShadingType.CLEAR, fill: SOFT, color: 'auto' } : undefined,
        children: [para([run('')])],
      }),
    ],
  });
const totalsBorders = { top: line(), bottom: line(), left: line(), right: line(), insideHorizontal: line(BorderStyle.SINGLE, 'E2E8F0'), insideVertical: line(BorderStyle.SINGLE, 'E2E8F0') };
const totalsTable = new Table({
  width: { size: 5400, type: WidthType.DXA }, columnWidths: totalsCols, layout: TableLayoutType.FIXED, borders: totalsBorders,
  rows: [totRow('Cộng tiền dịch vụ'), totRow('Giảm giá / khuyến mại'), totRow([run('Thuế GTGT: '), cb(), run(' KCT   '), cb(), run(' 8%   '), cb(), run(' 10%')]), totRow('TỔNG THANH TOÁN', true)],
});
const sumTable = new Table({
  width: { size: W, type: WidthType.DXA }, columnWidths: [5000, 5506], layout: TableLayoutType.FIXED, borders: noBorders,
  rows: [new TableRow({
    children: [
      new TableCell({
        width: { size: 5000, type: WidthType.DXA }, borders: cellNoBorder, margins: { top: 40, bottom: 0, left: 0, right: 200 },
        children: [
          para([run('Cách tính: ', { bold: true, size: 16, color: '334155' }),
            run('chi phí tháng = số nhân viên × đơn giá các chức năng đã bật. Bật hoặc tắt từng chức năng bất cứ lúc nào — ghi rõ chức năng và đơn giá đã thoả thuận ở từng dòng. Dùng thử miễn phí 1 tháng không cần lập phiếu thu.', { size: 16, color: MUTED })]),
          optionsRow('', ['Đơn giá đã gồm VAT', 'Đơn giá chưa gồm VAT']),
        ],
      }),
      new TableCell({
        width: { size: 5506, type: WidthType.DXA }, borders: cellNoBorder, margins: { top: 40, bottom: 0, left: 0, right: 0 },
        children: [totalsTable, para([run('')])],
      }),
    ],
  })],
});

// ── Chữ ký + phần dành cho BossKin ───────────────────────────────────────────
const signCell = (title) =>
  new TableCell({
    width: { size: W / 3, type: WidthType.DXA }, borders: cellNoBorder,
    children: [
      para([run(title, { bold: true })], { alignment: AlignmentType.CENTER }),
      para([run('(Ký, ghi rõ họ tên)', { italics: true, size: 16, color: MUTED })], { alignment: AlignmentType.CENTER }),
      new Paragraph({ children: [], spacing: { before: 0, after: 0, line: 1100, lineRule: 'exact' } }),
    ],
  });
const signTable = new Table({
  width: { size: W, type: WidthType.DXA }, columnWidths: [3502, 3502, 3502], layout: TableLayoutType.FIXED, borders: noBorders,
  rows: [new TableRow({ children: [signCell('Người nộp tiền'), signCell('Người lập phiếu'), signCell('Người thu tiền')] })],
});
const dashed = line(BorderStyle.DASHED, '94A3B8', 6);
const staffTable = new Table({
  width: { size: W, type: WidthType.DXA }, columnWidths: [W], layout: TableLayoutType.FIXED,
  borders: { top: dashed, bottom: dashed, left: dashed, right: dashed, insideHorizontal: none, insideVertical: none },
  rows: [new TableRow({
    children: [new TableCell({
      width: { size: W, type: WidthType.DXA }, margins: { top: 60, bottom: 80, left: 140, right: 140 },
      children: [
        para([run('Phần dành cho BossKin', { bold: true, color: NAVY, size: 21 })]),
        fieldRow([['Ngày kích hoạt / gia hạn:', ''], ['Người xử lý:', '']], W - 280),
        fieldRow([['Số hoá đơn VAT đã xuất:', ''], ['Ngày xuất hoá đơn:', '']], W - 280),
      ],
    })],
  })],
});

// ── Ghép phiếu ───────────────────────────────────────────────────────────────
const children = [
  headerTable, rule,
  heading('1. Khách hàng'),
  fieldRow([['Tên công ty / đơn vị:', '']]),
  fieldRow([['Mã số thuế:', ''], ['Điện thoại / Zalo:', '']]),
  fieldRow([['Địa chỉ:', '']]),
  fieldRow([['Người nộp tiền:', ''], ['Chức vụ:', '']]),
  fieldRow([['Email:', ''], ['Mã công ty trên BossKin:', '']]),
  heading('2. Nội dung thanh toán'),
  itemsTable,
  sumTable,
  fieldRow([['Bằng chữ:', '']]),
  heading('3. Kỳ sử dụng và hình thức thanh toán'),
  fieldRow([['Kỳ sử dụng từ ngày:', ''], ['đến ngày:', '']]),
  optionsRow('Đợt:', ['Thanh toán đủ', 'Tạm ứng', 'Phần còn lại', 'Gia hạn', 'Gói mới']),
  optionsRow('Hình thức:', ['Tiền mặt', 'Chuyển khoản', 'Ví điện tử', 'Khác: ……………………']),
  fieldRow([['Ngân hàng / ví nhận:', ''], ['Số tham chiếu giao dịch:', '']]),
  fieldRow([['Ngày nhận tiền:', ''], ['Số tiền đã nhận:', '']]),
  heading('4. Hoá đơn VAT'),
  optionsRow('', ['Không cần xuất hoá đơn', 'Xuất theo thông tin ở mục 1', 'Xuất theo thông tin khác (ghi bên dưới)']),
  fieldRow([['Tên đơn vị xuất hoá đơn:', ''], ['Mã số thuế:', '']]),
  fieldRow([['Địa chỉ / email nhận HĐ:', '']]),
  fieldRow([['Ghi chú:', '']]),
  gap(6),
  signTable,
  gap(4),
  staffTable,
  para([run('BossKin', { bold: true, size: 16 }), run(' · Hotline / Zalo ', { size: 16, color: MUTED }), run('0865 854 002', { bold: true, size: 16 }),
    run(' · ', { size: 16, color: MUTED }), run('bosskin.io.vn', { bold: true, size: 16 }),
    run('  —  Giữ phiếu này làm chứng từ thanh toán.', { size: 16, color: MUTED })], { spacing: { before: 100, after: 0 } }),
];

// Giữa các bảng liền nhau cần một đoạn trống nhỏ, nếu không Word gộp chúng thành một bảng
const spaced = [];
children.forEach((c, i) => {
  spaced.push(c);
  const next = children[i + 1];
  if (c instanceof Table && next instanceof Table) spaced.push(gap(headingTables.has(next) ? 8 : headingTables.has(c) ? 3 : 1));
});

const doc = new Document({
  creator: 'BossKin',
  title: 'Phiếu thu / Biên lai thanh toán BossKin',
  styles: { default: { document: { run: { font: FONT, size: SZ } } } },
  sections: [{
    properties: { page: { size: { width: 11906, height: 16838 }, margin: { top: 560, bottom: 460, left: 700, right: 700 } } },
    children: spaced,
  }],
});

const out = path.join(__dirname, 'pdf', 'phieu-thu-a4.docx');
// docx-js không gán mã (w:id) cho từng ô tích; thiếu mã thì một số trình mở (LibreOffice) gộp trạng thái các ô với nhau → thêm mã riêng
const JSZip = require(require.resolve('jszip', { paths: [path.dirname(require.resolve('docx')), __dirname] }));   // jszip đi kèm gói docx
Packer.toBuffer(doc).then(async (buf) => {
  const zip = await JSZip.loadAsync(buf);
  let xml = await zip.file('word/document.xml').async('string');
  let n = 7000;
  xml = xml.replace(/<w:sdtPr><w14:checkbox>/g, () => `<w:sdtPr><w:id w:val="${n++}"/><w14:checkbox>`);
  // Nội dung ô tích ghi như Word tự tạo (ký tự ☐ thường, font MS Gothic) thay vì <w:sym> — hiển thị đúng ở mọi trình mở
  xml = xml.replace(/<w:r><w:sym w:char="2610" w:font="MS Gothic"\/><\/w:r>/g,
    '<w:r><w:rPr><w:rFonts w:ascii="MS Gothic" w:eastAsia="MS Gothic" w:hAnsi="MS Gothic" w:hint="eastAsia"/></w:rPr><w:t>\u2610</w:t></w:r>');
  zip.file('word/document.xml', xml);
  fs.writeFileSync(out, await zip.generateAsync({ type: 'nodebuffer', compression: 'DEFLATE' }));
  console.log('ok', out, '— ô tích:', n - 7000);
});
