// Hoá đơn thanh toán / đề nghị thanh toán BossKin gửi khách — bản Word (.docx), cùng nội dung với de-nghi-thanh-toan-a4.html.
//   cd docs/in-an && node de-nghi-thanh-toan-docx.js      → pdf/de-nghi-thanh-toan-a4.docx   (cần: npm i docx)
// Đổi nội dung thì sửa cả de-nghi-thanh-toan-a4.html và file này cho khớp. Phần dùng chung: docx-common.js.
const c = require('./docx-common');

const { run, para, gap, heading, fieldRow, optionsRow } = c;

c.save([
  ...c.headerBlock('HOÁ ĐƠN THANH TOÁN',
    'Đề nghị thanh toán dịch vụ BossKin — chấm công · xếp ca · nghỉ phép · tính lương · không thay thế hoá đơn GTGT',
    ['Số: ………………………', 'Ngày lập: ……………………', 'Hạn thanh toán: ……………']),

  heading('1. Đơn vị cung cấp'),
  fieldRow([['Tên đơn vị:']]),
  fieldRow([['Mã số thuế:'], ['Điện thoại / Zalo:', '0865 854 002']]),
  fieldRow([['Địa chỉ:'], ['Website:', 'bosskin.io.vn']]),

  heading('2. Khách hàng'),
  fieldRow([['Tên công ty / đơn vị:']]),
  fieldRow([['Mã số thuế:'], ['Điện thoại / Zalo:']]),
  fieldRow([['Địa chỉ:']]),
  fieldRow([['Người nhận / liên hệ:'], ['Chức vụ:']]),
  fieldRow([['Email:'], ['Mã công ty trên BossKin:']]),

  heading('3. Nội dung dịch vụ'),
  fieldRow([['Kỳ sử dụng từ ngày:'], ['đến ngày:']]),
  c.itemsTable(),
  c.sumBlock('chi phí tháng = số nhân viên × đơn giá các chức năng đã bật. Bật hoặc tắt từng chức năng bất cứ lúc nào. Dùng thử miễn phí 1 tháng không cần lập hoá đơn này.'),
  fieldRow([['Bằng chữ:']]),

  heading('4. Hướng dẫn thanh toán'),
  optionsRow('Hình thức:', ['Chuyển khoản', 'Tiền mặt', 'Ví điện tử', 'Khác: ……………………']),
  fieldRow([['Chủ tài khoản:'], ['Số tài khoản / ví:']]),
  fieldRow([['Ngân hàng / chi nhánh:']]),
  fieldRow([['Nội dung chuyển khoản:']]),
  para([run('Nội dung chuyển khoản gợi ý: ', { bold: true, size: 16, color: '334155' }),
    run('<Mã công ty> – <Tên công ty> – <Gói / kỳ sử dụng>. Sau khi nhận tiền, BossKin xác nhận bằng phiếu thu và kích hoạt / gia hạn tài khoản.', { size: 16, color: c.MUTED })],
    { spacing: { before: 50, after: 0 } }),
  optionsRow('Hoá đơn VAT:', ['Không cần xuất', 'Cần xuất — như mục 2', 'Cần xuất — thông tin khác (ghi chú)']),
  fieldRow([['Ghi chú:']]),

  gap(6),
  c.signTable(['Người lập', 'Đại diện BossKin', 'Khách hàng xác nhận']),
  c.footerPara([
    run('BossKin', { bold: true, size: 16 }), run(' · Hotline / Zalo ', { size: 16, color: c.MUTED }), run('0865 854 002', { bold: true, size: 16 }),
    run(' · ', { size: 16, color: c.MUTED }), run('bosskin.io.vn', { bold: true, size: 16 }),
    run('  —  Thắc mắc về hoá đơn hoặc cần hỗ trợ: nhắn Zalo.', { size: 16, color: c.MUTED }),
  ]),
], 'de-nghi-thanh-toan-a4.docx', 'Hoá đơn thanh toán / Đề nghị thanh toán BossKin');
