// Phiếu báo giá BossKin (gói 50 nhân viên) — bản Word (.docx), cùng nội dung với phieu-bao-gia-a4.html.
//   cd docs/in-an && node phieu-bao-gia-docx.js      → pdf/phieu-bao-gia-a4.docx   (cần: npm i docx)
// Đổi nội dung / giá thì sửa cả phieu-bao-gia-a4.html và file này cho khớp. Phần dùng chung: docx-common.js.
const c = require('./docx-common');
const { run, para, gap, heading, fieldRow } = c;

c.save([
  ...c.headerBlock('PHIẾU BÁO GIÁ',
    'Dịch vụ BossKin — gói 50 nhân viên · chấm công GPS · máy chấm công · quản lý phép & đơn · lưu trữ dữ liệu',
    ['Số: ………………………', 'Ngày lập: ……………………', 'Hiệu lực đến: ………………']),

  heading('1. Đơn vị cung cấp'),
  fieldRow([['Tên đơn vị:']]),
  fieldRow([['Mã số thuế:'], ['Điện thoại / Zalo:', '0865 854 002']]),
  fieldRow([['Địa chỉ:'], ['Website:', 'bosskin.io.vn']]),

  heading('2. Kính gửi khách hàng'),
  fieldRow([['Tên công ty / đơn vị:']]),
  fieldRow([['Người nhận / liên hệ:'], ['Chức vụ:']]),
  fieldRow([['Điện thoại / Zalo:'], ['Email:']]),

  heading('3. Nội dung báo giá — gói 50 nhân viên, 1 tháng'),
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

  heading('4. Điều khoản'),
  ...[['Dùng thử: ', 'miễn phí 1 tháng với dữ liệu thật của công ty, không cần thanh toán trước.'],
    ['Hỗ trợ: ', 'cài đặt ban đầu, nhập nhân viên, tạo ca, xếp lịch và xử lý sự cố 24/24.'],
    ['Thanh toán: ', 'theo đề nghị thanh toán BossKin gửi khi khách đồng ý báo giá; kích hoạt sau khi nhận tiền.'],
    ['Hiệu lực: ', 'báo giá có giá trị đến ngày ghi ở đầu phiếu. Số nhân viên vượt 50 báo giá lại theo số thực tế.'],
  ].map(([b, t]) => para([run(b, { bold: true, size: 17, color: '334155' }), run(t, { size: 17, color: c.MUTED })], { spacing: { before: 40, after: 0 } })),
  fieldRow([['Ghi chú:']]),

  gap(6),
  c.signTable(['Đại diện BossKin', 'Khách hàng xác nhận']),
  c.footerPara([
    run('BossKin', { bold: true, size: 16 }), run(' · Hotline / Zalo ', { size: 16, color: c.MUTED }), run('0865 854 002', { bold: true, size: 16 }),
    run(' · ', { size: 16, color: c.MUTED }), run('bosskin.io.vn', { bold: true, size: 16 }),
    run('  —  Cần điều chỉnh số nhân viên hoặc chức năng: nhắn Zalo.', { size: 16, color: c.MUTED }),
  ]),
], 'phieu-bao-gia-a4.docx', 'Phiếu báo giá BossKin');
