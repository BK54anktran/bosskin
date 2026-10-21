// Phiếu thu / biên lai thanh toán BossKin — bản Word (.docx) sửa được, cùng nội dung với phieu-thu-a4.html.
//   cd docs/in-an && node phieu-thu-docx.js      → pdf/phieu-thu-a4.docx   (cần: npm i docx)
// Đổi nội dung phiếu thì sửa cả phieu-thu-a4.html và file này cho khớp. Phần dùng chung: docx-common.js.
const c = require('./docx-common');

const { run, para, gap, heading, fieldRow, optionsRow } = c;

c.save([
  ...c.headerBlock('PHIẾU THU / BIÊN LAI THANH TOÁN',
    'BossKin — chấm công · xếp ca · nghỉ phép · tính lương — bosskin.io.vn · 0865 854 002',
    ['Số phiếu: ……………………', 'Ngày: ………………………']),

  heading('1. Khách hàng'),
  fieldRow([['Tên công ty / đơn vị:']]),
  fieldRow([['Mã số thuế:'], ['Điện thoại / Zalo:']]),
  fieldRow([['Địa chỉ:']]),
  fieldRow([['Người nộp tiền:'], ['Chức vụ:']]),
  fieldRow([['Email:'], ['Mã công ty trên BossKin:']]),

  heading('2. Nội dung thanh toán'),
  c.itemsTable(),
  c.sumBlock('chi phí tháng = số nhân viên × đơn giá các chức năng đã bật. Bật hoặc tắt từng chức năng bất cứ lúc nào — ghi rõ chức năng và đơn giá đã thoả thuận ở từng dòng. Dùng thử miễn phí 1 tháng không cần lập phiếu thu.'),
  fieldRow([['Bằng chữ:']]),

  heading('3. Kỳ sử dụng và hình thức thanh toán'),
  fieldRow([['Kỳ sử dụng từ ngày:'], ['đến ngày:']]),
  optionsRow('Đợt:', ['Thanh toán đủ', 'Tạm ứng', 'Phần còn lại', 'Gia hạn', 'Gói mới']),
  optionsRow('Hình thức:', ['Tiền mặt', 'Chuyển khoản', 'Ví điện tử', 'Khác: ……………………']),
  fieldRow([['Ngân hàng / ví nhận:'], ['Số tham chiếu giao dịch:']]),
  fieldRow([['Ngày nhận tiền:'], ['Số tiền đã nhận:']]),

  heading('4. Hoá đơn VAT'),
  optionsRow('', ['Không cần xuất hoá đơn', 'Xuất theo thông tin ở mục 1', 'Xuất theo thông tin khác (ghi bên dưới)']),
  fieldRow([['Tên đơn vị xuất hoá đơn:'], ['Mã số thuế:']]),
  fieldRow([['Địa chỉ / email nhận HĐ:']]),
  fieldRow([['Ghi chú:']]),

  gap(6),
  c.signTable(['Người nộp tiền', 'Người lập phiếu', 'Người thu tiền']),
  gap(4),
  c.dashedBox('Phần dành cho BossKin', [
    [['Ngày kích hoạt / gia hạn:'], ['Người xử lý:']],
    [['Số hoá đơn VAT đã xuất:'], ['Ngày xuất hoá đơn:']],
  ]),
  c.footerPara([
    run('BossKin', { bold: true, size: 16 }), run(' · Hotline / Zalo ', { size: 16, color: c.MUTED }), run('0865 854 002', { bold: true, size: 16 }),
    run(' · ', { size: 16, color: c.MUTED }), run('bosskin.io.vn', { bold: true, size: 16 }),
    run('  —  Giữ phiếu này làm chứng từ thanh toán.', { size: 16, color: c.MUTED }),
  ]),
], 'phieu-thu-a4.docx', 'Phiếu thu / Biên lai thanh toán BossKin');
