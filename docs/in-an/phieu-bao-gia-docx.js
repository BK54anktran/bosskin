// Phiếu báo giá BossKin (gói 50 nhân viên) — bản Word (.docx), cùng nội dung với phieu-bao-gia-a4.html.
//   cd docs/in-an && node phieu-bao-gia-docx.js      → pdf/phieu-bao-gia-a4.docx   (cần: npm i docx)
// Đổi nội dung / giá thì sửa cả phieu-bao-gia-a4.html và file này cho khớp. Phần dùng chung: docx-common.js.
const c = require('./docx-common');
const { run, para, gap, heading, fieldRow } = c;

c.save([
  ...c.headerBlock('PHIẾU BÁO GIÁ',
    'Dịch vụ BossKin — gói 50 nhân viên · chấm công GPS · máy chấm công · quản lý phép & đơn · lưu trữ dữ liệu',
    []),

  heading('Nội dung báo giá — gói 50 nhân viên, 1 tháng'),
  c.quoteTable([
    ['Vận hành, bảo trì', '50', '5.000', '1', '250.000'],
    ['Chấm công GPS', '50', '5.000', '1', '250.000'],
    ['Máy chấm công', '50', '7.000', '1', '350.000'],
    ['Quản lý phép', '50', '3.000', '1', '150.000'],
    ['Quản lý đơn', '50', '3.000', '1', '150.000'],
    ['Lưu trữ dữ liệu', '50', '3.000', '1', '150.000'],
  ]),
  c.sumBlock('chi phí tháng = số nhân viên × tổng đơn giá các chức năng đã bật (26.000đ / NV / tháng). Đơn giá chưa gồm VAT. Bật hoặc tắt từng chức năng bất cứ lúc nào; chi phí tính lại theo chức năng còn bật.',
    ['1.300.000', '130.000', '1.430.000']),
  fieldRow([['Bằng chữ:', 'Một triệu bốn trăm ba mươi nghìn đồng chẵn.']]),

  gap(6),
  c.footerPara([
    run('BossKin', { bold: true, size: 16 }), run(' · Hotline / Zalo ', { size: 16, color: c.MUTED }), run('0865 854 002', { bold: true, size: 16 }),
    run(' · ', { size: 16, color: c.MUTED }), run('bosskin.io.vn', { bold: true, size: 16 }),
    run('  —  Cần điều chỉnh số nhân viên hoặc chức năng: nhắn Zalo.', { size: 16, color: c.MUTED }),
  ]),
], 'phieu-bao-gia-a4.docx', 'Phiếu báo giá BossKin');
