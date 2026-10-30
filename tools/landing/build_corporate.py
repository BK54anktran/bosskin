#!/usr/bin/env python3
"""Dựng trang giới thiệu công ty (corporate) BossKin: landing/company/index.html (vi) + landing/company/en/index.html (en)
từ MỘT bảng nội dung ở file này. CSS / JS nằm cạnh (landing/company/corporate.css, corporate.js).

    python3 tools/landing/build_corporate.py          # dựng lại
    python3 tools/landing/build_corporate.py --check  # CI: báo nếu file dựng lệch nguồn

Chỉ nêu năng lực CÓ THẬT trong hệ thống (xem CLAUDE.md / docs/he-thong). Sản phẩm chưa phát hành đánh dấu ROADMAP, không có trang chi tiết.
Trang đang `noindex` (xem landing/README.md "Trang corporate") cho tới khi chủ dự án quyết định thay trang chủ."""
import html
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import build_topics

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
OUT = {'vi': os.path.join(ROOT, 'landing', 'company', 'index.html'),
       'en': os.path.join(ROOT, 'landing', 'company', 'en', 'index.html')}
SITE = 'https://bosskin.io.vn'
APP = 'https://app.bosskin.io.vn/login'
URL = {'vi': f'{SITE}/company/', 'en': f'{SITE}/company/en/'}
E = html.escape

# ---- biểu tượng đường nét (viewBox 48×48), mỗi sản phẩm một nhận diện riêng
GLYPH = {
    'hrm': '<circle cx="24" cy="15" r="6"/><path d="M10 41c0-8 6-13 14-13s14 5 14 13"/><path class="dim" d="M6 24h4M38 24h4"/>',
    'erp': '<rect x="7" y="7" width="15" height="15"/><rect x="26" y="7" width="15" height="15"/><rect x="7" y="26" width="15" height="15"/><rect x="26" y="26" width="15" height="15"/><path d="M22 14.5h4M14.5 22v4M33.5 22v4M22 33.5h4"/>',
    'pos': '<rect x="8" y="5" width="32" height="20" rx="2"/><path d="M14 11h20M14 17h11"/><path d="M12 29h24l-3 13H15z"/>',
    'workflow': '<circle cx="9" cy="24" r="4"/><circle cx="39" cy="11" r="4"/><circle cx="39" cy="37" r="4"/><path d="M13 24h9l8-13h5M22 24l8 13h5"/>',
    'finance': '<circle cx="24" cy="24" r="17"/><path d="M24 12v24M30 18h-8a3.5 3.5 0 000 7h4a3.5 3.5 0 010 7h-9"/>',
    'bi': '<path d="M6 5v37h37"/><path d="M12 33l9-11 7 6 13-17"/><circle cx="41" cy="11" r="1.5"/>',
    'app': '<rect x="14" y="4" width="20" height="40" rx="4"/><path d="M21 39h6"/><path class="dim" d="M19 12h10M19 17h10"/>',
}
ORDER = ['hrm', 'erp', 'pos', 'workflow', 'finance', 'bi', 'app']
LIVE = {'hrm', 'workflow', 'app'}   # đang có thật (workflow = module trong HRM, app = ứng dụng web / di động của HRM)

IND_ART = {
    'fnb': '<path d="M30 40h60l-6 52H36z"/><path d="M26 40h68M38 56h44"/><path class="d" d="M48 28c0-8 8-8 8-16M64 28c0-8 8-8 8-16"/>',
    'retail': '<path d="M16 48l8-24h72l8 24"/><path d="M16 48c0 8 10 8 10 0 0 8 10 8 10 0 0 8 10 8 10 0 0 8 10 8 10 0 0 8 10 8 10 0 0 8 10 8 10 0"/><path d="M24 58v38h72V58"/><path d="M50 96V74h20v22"/>',
    'mfg': '<path d="M12 96V56l24 14V56l24 14V56l24 14V28h24v68z"/><path d="M12 96h96"/><path d="M84 28V16M96 28V10"/>',
    'services': '<circle cx="60" cy="34" r="12"/><circle cx="26" cy="62" r="9"/><circle cx="94" cy="62" r="9"/><path d="M36 96c0-14 10-24 24-24s24 10 24 24"/><path d="M10 96c0-9 6-16 16-16M110 96c0-9-6-16-16-16"/>',
    'office': '<path d="M26 100V20h68v80"/><path d="M14 100h92"/><path d="M40 36h10M70 36h10M40 54h10M70 54h10M40 72h10M70 72h10"/><path d="M54 100V88h12v12"/>',
}

ABOUT_GLYPH = ['<circle cx="48" cy="48" r="34"/><circle cx="48" cy="48" r="18"/><path d="M48 14V4M48 92V82M14 48H4M92 48H82"/>',
               '<path d="M12 84L48 12L84 84Z"/><path d="M30 84L48 48L66 84"/>',
               '<rect x="14" y="14" width="68" height="68"/><rect x="30" y="30" width="36" height="36"/><path d="M14 14L30 30M82 14L66 30M14 82L30 66M82 82L66 66"/>']

RES = {  # sản phẩm → ảnh minh hoạ (ảnh app thật, hiển thị đơn sắc bằng CSS)
    'hrm': ('/assets/man-tong-quan-w800.webp', 800, 450),
    'workflow': ('/company/img/workflow.webp', 1280, 800),
    'app': ('/assets/dt-cham-cong-w360.webp', 360, 779),
}

# ======================================================================= NỘI DUNG
C = {}
C['vi'] = dict(
    lang='vi', locale='vi_VN', home='/', hrm_url='/', help_url='/help/', other='en', other_url='/company/en/', other_label='EN',
    title='BossKin — Công nghệ kiến tạo doanh nghiệp tốt hơn',
    desc='BossKin là công ty công nghệ xây dựng hệ sinh thái phần mềm quản trị doanh nghiệp kết nối con người, quy trình, vận hành và dữ liệu.',
    skip='Bỏ qua tới nội dung', open_menu='Mở menu', close_menu='Đóng menu',
    nav=[('Sản phẩm', 'mega-p'), ('Giải pháp', '#giai-phap'), ('Ngành', '#nganh'), ('Công nghệ', '#cong-nghe'), ('Công ty', '#cong-ty'), ('Tin tức', '#tin-tuc')],
    mega_p_foot=('Hệ sinh thái đang mở rộng theo từng giai đoạn.', 'Xem toàn bộ hệ sinh thái'),
    cta_login='Đăng nhập', cta_contact='Kết nối với chúng tôi',
    eyebrow='BossKin · Technology for Better Business',
    h1='Công nghệ kiến tạo <em>doanh nghiệp tốt hơn.</em>',
    h1_en='Technology for a better way to build businesses.',
    lead='BossKin phát triển hệ sinh thái công nghệ giúp doanh nghiệp kết nối con người, quy trình và dữ liệu trên một nền tảng quản trị hiện đại.',
    cta1='Khám phá BossKin', cta2='Kết nối với chúng tôi',
    fig1='FIG 0.1 — Nền tảng kết nối', fig2='Sơ đồ định hướng', win='FIG 0.2 — BossKin HRM đang vận hành', win_alt='Màn hình tổng quan của BossKin HRM',
    hero_nodes=['Con người', 'Quy trình', 'Vận hành', 'Dữ liệu doanh nghiệp', 'Trí tuệ kinh doanh'],
    hero_core='Nền tảng BossKin',
    about_eyebrow='01 — Về BossKin',
    about_statement='BossKin là công ty công nghệ. <em>Chúng tôi xây một hệ sinh thái phần mềm, không chỉ một sản phẩm đơn lẻ,</em> để doanh nghiệp vận hành trên cùng một nguồn dữ liệu.',
    about_cols=[
        ('Tầm nhìn', 'Mọi doanh nghiệp, dù lớn hay nhỏ, đều có thể quản trị con người, quy trình và dữ liệu của mình trên một nền tảng thống nhất, rõ ràng, tin cậy.'),
        ('Sứ mệnh', 'Biến công việc quản trị rời rạc thành hệ thống liền mạch: ít thao tác lặp, ít sai sót, quyết định dựa trên dữ liệu thật.'),
        ('Triết lý công nghệ', 'Làm một việc cho thật đúng rồi mới mở rộng. Dữ liệu dùng chung, phân quyền chặt, mọi thao tác nhạy cảm đều có nhật ký.'),
    ],
    values_title='Giá trị cốt lõi',
    values=[('Chính xác', 'Tính đúng quy định trước, đẹp sau. Số liệu phải đối chiếu được.'),
            ('Minh bạch', 'Ai làm gì, khi nào đều truy vết được. Không có thao tác ẩn.'),
            ('Thực chất', 'Chỉ công bố những gì đã chạy thật; phần chưa làm được ghi rõ là lộ trình.'),
            ('Bền vững', 'Kiến trúc dùng chung, mở rộng theo giai đoạn thay vì viết lại.')],
    eco_eyebrow='02 — Hệ sinh thái sản phẩm',
    eco_h2='Một nền tảng, <em>nhiều sản phẩm kết nối.</em>',
    eco_lead='Mỗi sản phẩm giải một bài toán riêng nhưng dùng chung tài khoản, phân quyền và dữ liệu.',
    st_live='Đang vận hành', st_mod='Module trong BossKin HRM', st_road='Lộ trình · chưa phát hành',
    open_prod='Khám phá sản phẩm', see_help='Tài liệu hướng dẫn', ask='Liên hệ để biết lộ trình', no_page='Chưa có trang chi tiết',
    products={
        'hrm': ('BossKin HRM', 'Human Resource Management', 'Quản trị nhân sự', 'live',
                'Chấm công, ca làm, nghỉ phép, hồ sơ và hợp đồng, bảng lương theo quy định Việt Nam trên cùng một hệ thống.',
                ['Chấm công bằng GPS hoặc máy chấm công, ca đêm / ca gãy / ca linh hoạt', 'Nghỉ phép, duyệt đơn nhiều cấp', 'Hợp đồng, người phụ thuộc, BHXH, thuế TNCN luỹ tiến', 'Bảng lương theo công thức công ty tự đặt, KPI, báo cáo Excel']),
        'erp': ('BossKin ERP', 'Enterprise Resource Planning', 'Hoạch định nguồn lực', 'road',
                'Định hướng: gom nhân sự, vận hành và tài chính về cùng một nguồn dữ liệu quản trị.',
                ['Đang ở giai đoạn thiết kế và khảo sát nhu cầu', 'Chưa có bản dùng thử hoặc ngày phát hành']),
        'pos': ('BossKin POS', 'Point of Sale', 'Bán hàng tại điểm', 'road',
                'Định hướng: bán hàng cho cửa hàng, F&B và chuỗi nhiều chi nhánh, nối với nhân sự và báo cáo.',
                ['Đang ở giai đoạn nghiên cứu', 'Chưa có bản dùng thử hoặc ngày phát hành']),
        'workflow': ('BossKin Workflow', 'Workflow Automation', 'Tự động hoá quy trình', 'mod',
                'Công ty tự dựng mẫu đơn và chuỗi duyệt, rồi cho hệ thống chạy các bước hành động sau khi duyệt.',
                ['Tự thiết kế biểu mẫu nhiều loại ô và chuỗi duyệt tuần tự', 'Người duyệt theo quản lý trực tiếp, vai trò hoặc cá nhân', 'Bước hành động: đổi bậc lương, chức vụ, phòng ban sau khi duyệt', 'Hiện là module của BossKin HRM, chưa bán rời']),
        'finance': ('BossKin Finance', 'Financial Management', 'Quản lý tài chính', 'road',
                'Định hướng: quản lý thu chi và chi phí, liên thông với lương và vận hành.',
                ['Đang ở giai đoạn nghiên cứu', 'Chưa có bản dùng thử hoặc ngày phát hành']),
        'bi': ('BossKin BI', 'Business Intelligence', 'Trí tuệ kinh doanh', 'road',
                'Định hướng: tổng hợp dữ liệu toàn hệ sinh thái thành báo cáo và chỉ số điều hành.',
                ['Hiện BossKin HRM đã có tổng quan, cảnh báo rủi ro và báo cáo Excel riêng cho nhân sự', 'BI dùng chung toàn hệ sinh thái chưa phát hành']),
        'app': ('BossKin App', 'Mobile Applications', 'Ứng dụng di động', 'live',
                'Ứng dụng web chạy trên trình duyệt, cài được lên điện thoại Android và iPhone, dùng chung tài khoản với BossKin HRM.',
                ['Chấm công, xem phiếu lương, gửi và duyệt đơn', 'Thông báo đẩy, giao diện sáng / tối, tiếng Việt và tiếng Anh', 'Hiện phục vụ BossKin HRM']),
    },
    sol_eyebrow='03 — Giải pháp tích hợp',
    sol_h2='Ghép đúng sản phẩm cho <em>đúng bài toán.</em>',
    sol_lead='Cùng một nền tảng, doanh nghiệp bật dần những phần cần dùng. Cột bên phải cho biết sản phẩm nào tham gia và đã sẵn sàng chưa.',
    sols=[('Quản lý lực lượng lao động', 'Chấm công, ca, nghỉ phép và lương cho từng nhóm nhân sự, trên web và di động.', ['hrm', 'workflow', 'app', 'bi']),
          ('Quản lý nguồn lực doanh nghiệp', 'Đưa nhân sự, vận hành và tài chính về một nguồn dữ liệu để điều hành.', ['erp', 'finance', 'hrm', 'bi']),
          ('Vận hành bán lẻ và F&B', 'Ca làm, nhân sự và bán hàng tại điểm cho cửa hàng, quán và chuỗi.', ['pos', 'hrm', 'erp', 'app']),
          ('Quản lý đa chi nhánh', 'Địa điểm làm việc, phạm vi dữ liệu theo phòng ban, tổng hợp toàn hệ thống.', ['hrm', 'erp', 'pos', 'bi']),
          ('Tự động hoá quy trình nghiệp vụ', 'Từ đơn xin nghỉ đến thay đổi chức vụ: biểu mẫu, duyệt và thực thi tự động.', ['workflow', 'hrm', 'erp', 'app'])],
    leg_live='Đã vận hành', leg_road='Lộ trình',
    ind_eyebrow='04 — Ngành phục vụ',
    ind_h2='Cho những doanh nghiệp <em>vận hành mỗi ngày.</em>',
    inds=[('fnb', 'F&B', 'Ca ngắn, ca gãy, nhân sự thời vụ và chuỗi cửa hàng.'),
          ('retail', 'Bán lẻ', 'Nhiều điểm bán, ca xoay vòng, tính công theo ngày lễ.'),
          ('mfg', 'Sản xuất', 'Ca đêm, tăng ca theo khung giờ, lương theo sản phẩm.'),
          ('services', 'Dịch vụ', 'Nhân sự di động, chấm công theo địa điểm, duyệt đơn nhanh.'),
          ('office', 'Văn phòng', 'Hồ sơ, hợp đồng, KPI và quy trình duyệt nhiều cấp.')],
    ind_note='Hình minh hoạ đường nét. Ảnh chụp thực tế sẽ được bổ sung khi có tư liệu khách hàng đồng ý công bố.',
    tech_eyebrow='05 — Công nghệ và năng lực',
    tech_h2='Nền tảng được xây để <em>chạy thật.</em>',
    techs=[('Nền tảng đám mây', 'Đóng gói bằng container, triển khai trên hạ tầng đám mây; có sẵn mẫu hạ tầng AWS và quy trình sao lưu, khôi phục đã diễn tập.'),
           ('Tích hợp API', 'Giao diện REST có xác thực, nhận dữ liệu từ máy chấm công qua nhiều giao thức (đẩy lên hoặc server gọi vào máy), nhập và xuất Excel.'),
           ('Kiến trúc doanh nghiệp', 'Nhiều công ty trên cùng hệ thống, phân quyền theo vai trò và phạm vi phòng ban, xác thực hai lớp, nhật ký thao tác.'),
           ('Quản trị dữ liệu', 'Cơ sở dữ liệu quan hệ có quản lý phiên bản lược đồ, xoá mềm, khoá kỳ lương, nhập dữ liệu luôn qua bước xem trước.'),
           ('Tự động hoá quy trình', 'Mẫu đơn và chuỗi duyệt do công ty tự thiết kế, nhắc việc và thông báo đẩy tự động.'),
           ('Phần mềm mở rộng được', 'Giao diện một mã nguồn cho web và di động, đa ngôn ngữ. Đo thật: duyệt công 300 nhân viên × 22 ngày trong 47–50 giây.')],
    tech_note='Chỉ liệt kê năng lực đã có trong hệ thống đang vận hành.',
    co_eyebrow='06 — Công ty và con người',
    co_h2='Kỷ luật kỹ thuật, <em>tiêu chuẩn cao.</em>',
    co_rows=[('Đội ngũ', 'Người xây BossKin làm việc theo từng bài toán thực tế của khách hàng: hiểu nghiệp vụ trước, viết phần mềm sau.'),
             ('Văn hoá', 'Kiểm chứng trước khi công bố. Viết rõ quyết định và lý do. Sai thì sửa công khai, có test đi kèm.'),
             ('Môi trường làm việc', 'Mọi thay đổi quan trọng được ghi bằng văn bản; mã nguồn, kiểm thử tự động và tài liệu đi cùng nhau trong từng đợt.'),
             ('Tầm nhìn và giá trị', 'Chính xác, minh bạch, thực chất, bền vững: những giá trị đã nêu ở phần Về BossKin là tiêu chí khi ra quyết định sản phẩm.')],
    car_h='Làm việc cùng BossKin', car_p='Hiện chưa có vị trí đang tuyển công khai. Nếu bạn làm phần mềm hoặc nghiệp vụ nhân sự – lương, hãy gửi giới thiệu ngắn cho chúng tôi.',
    car_cta='Gửi hồ sơ',
    news_eyebrow='07 — Tin tức và góc nhìn',
    news_h2='Kiến thức <em>từ thực tế triển khai.</em>',
    news_all='Xem hướng dẫn đầy đủ', article='Bài viết',
    cta_h2='Cùng xây doanh nghiệp <em>tốt hơn.</em>',
    cta_en='Let’s build better businesses together.',
    cta_a='Liên hệ BossKin', cta_b='Khám phá hệ sinh thái',
    foot_about='Công ty công nghệ xây dựng hệ sinh thái phần mềm quản trị doanh nghiệp.',
    foot=[('Sản phẩm', [('BossKin HRM', 'HRM_URL'), ('BossKin Workflow', '#san-pham'), ('BossKin App', '#san-pham'), ('ERP · POS · Finance · BI (lộ trình)', '#san-pham')]),
          ('Giải pháp', [('Lực lượng lao động', '#giai-phap'), ('Nguồn lực doanh nghiệp', '#giai-phap'), ('Bán lẻ và F&B', '#giai-phap'), ('Đa chi nhánh', '#giai-phap')]),
          ('Ngành', [('F&B', '#nganh'), ('Bán lẻ', '#nganh'), ('Sản xuất', '#nganh'), ('Dịch vụ', '#nganh'), ('Văn phòng', '#nganh')]),
          ('Công ty', [('Về BossKin', '#ve-bosskin'), ('Công nghệ', '#cong-nghe'), ('Con người', '#cong-ty'), ('Tuyển dụng', '#cong-ty')]),
          ('Tin tức và hỗ trợ', [('Tin tức', '#tin-tuc'), ('Trợ giúp', 'HELP_URL'), ('Đăng nhập', APP), ('Liên hệ', 'CONTACT')])],
    copyright='BossKin. Technology for Better Business.', back='Lên đầu trang ↑',
)
C['en'] = dict(
    lang='en', locale='en_US', home='/en/', hrm_url='/en/', help_url='/help/en/', other='vi', other_url='/company/', other_label='VI',
    title='BossKin — Technology for Better Business',
    desc='BossKin is a technology company building an ecosystem of enterprise software that connects people, business processes, operations and data.',
    skip='Skip to content', open_menu='Open menu', close_menu='Close menu',
    nav=[('Products', 'mega-p'), ('Solutions', '#giai-phap'), ('Industries', '#nganh'), ('Technology', '#cong-nghe'), ('Company', '#cong-ty'), ('News', '#tin-tuc')],
    mega_p_foot=('The ecosystem expands in stages.', 'See the full ecosystem'),
    cta_login='Log in', cta_contact='Get in touch',
    eyebrow='BossKin · Technology for Better Business',
    h1='Technology for a better way to <em>build businesses.</em>',
    h1_en='Công nghệ kiến tạo doanh nghiệp tốt hơn.',
    lead='BossKin builds a technology ecosystem that helps businesses connect people, processes and data on one modern management platform.',
    cta1='Explore BossKin', cta2='Get in touch',
    fig1='FIG 0.1 — Connected platform', fig2='Direction diagram', win='FIG 0.2 — BossKin HRM in production', win_alt='BossKin HRM overview screen',
    hero_nodes=['People', 'Processes', 'Operations', 'Enterprise data', 'Business intelligence'],
    hero_core='BossKin platform',
    about_eyebrow='01 — About BossKin',
    about_statement='BossKin is a technology company. <em>We build an ecosystem of software, not a single product,</em> so a business can run on one source of truth.',
    about_cols=[
        ('Vision', 'Every business, large or small, can manage its people, processes and data on one platform that is unified, clear and dependable.'),
        ('Mission', 'Turn scattered administration into a seamless system: less repetitive work, fewer errors, decisions based on real data.'),
        ('Technology philosophy', 'Do one thing properly before expanding. Shared data, strict permissions, and an audit trail for every sensitive action.'),
    ],
    values_title='Core values',
    values=[('Precision', 'Compliant first, polished second. Numbers must reconcile.'),
            ('Transparency', 'Who did what and when is always traceable. No hidden actions.'),
            ('Substance', 'We announce only what already runs; anything not built yet is labelled roadmap.'),
            ('Durability', 'A shared architecture that grows in stages instead of being rewritten.')],
    eco_eyebrow='02 — Product ecosystem',
    eco_h2='One platform, <em>many connected products.</em>',
    eco_lead='Each product solves its own problem while sharing accounts, permissions and data.',
    st_live='In production', st_mod='Module of BossKin HRM', st_road='Roadmap · not yet released',
    open_prod='Explore product', see_help='Documentation', ask='Ask about the roadmap', no_page='No detail page yet',
    products={
        'hrm': ('BossKin HRM', 'Human Resource Management', 'People management', 'live',
                'Attendance, shifts, leave, records and contracts, and payroll built for Vietnamese regulations in one system.',
                ['GPS or time-clock attendance; night, split and flexible shifts', 'Leave and multi-level request approval', 'Contracts, dependants, social insurance, progressive income tax', 'Payroll with company-defined formulas, KPI and Excel reports']),
        'erp': ('BossKin ERP', 'Enterprise Resource Planning', 'Resource planning', 'road',
                'Direction: bring people, operations and finance onto one management data source.',
                ['Currently in design and discovery', 'No trial or release date yet']),
        'pos': ('BossKin POS', 'Point of Sale', 'Point of sale', 'road',
                'Direction: sales for shops, F&B and multi-branch chains, connected to workforce and reporting.',
                ['Currently in research', 'No trial or release date yet']),
        'workflow': ('BossKin Workflow', 'Workflow Automation', 'Workflow automation', 'mod',
                'Companies design their own forms and approval chains, then let the system run action steps after approval.',
                ['Design forms with many field types and sequential approval', 'Approvers by direct manager, role or individual', 'Action steps: change salary grade, position or department after approval', 'Today a module of BossKin HRM, not sold separately']),
        'finance': ('BossKin Finance', 'Financial Management', 'Financial management', 'road',
                'Direction: manage income, expenses and costs, linked to payroll and operations.',
                ['Currently in research', 'No trial or release date yet']),
        'bi': ('BossKin BI', 'Business Intelligence', 'Business intelligence', 'road',
                'Direction: turn data across the ecosystem into reports and management indicators.',
                ['BossKin HRM already has an overview, risk alerts and Excel reports for HR', 'Ecosystem-wide BI is not yet released']),
        'app': ('BossKin App', 'Mobile Applications', 'Mobile applications', 'live',
                'A web app that runs in the browser and installs on Android and iPhone, sharing accounts with BossKin HRM.',
                ['Clock in, view payslips, submit and approve requests', 'Push notifications, light / dark theme, Vietnamese and English', 'Currently serves BossKin HRM']),
    },
    sol_eyebrow='03 — Integrated solutions',
    sol_h2='The right products for <em>the right problem.</em>',
    sol_lead='On one platform, a business switches on only what it needs. The right-hand column shows which products take part and whether they are ready.',
    sols=[('Workforce management', 'Attendance, shifts, leave and payroll for every group of staff, on web and mobile.', ['hrm', 'workflow', 'app', 'bi']),
          ('Enterprise resource management', 'Bring people, operations and finance onto one data source for management.', ['erp', 'finance', 'hrm', 'bi']),
          ('Retail and F&B operations', 'Shifts, staffing and point of sale for shops, cafés and chains.', ['pos', 'hrm', 'erp', 'app']),
          ('Multi-branch management', 'Work locations, department-scoped data, system-wide roll-ups.', ['hrm', 'erp', 'pos', 'bi']),
          ('Business process automation', 'From a leave request to a promotion: forms, approval and automatic execution.', ['workflow', 'hrm', 'erp', 'app'])],
    leg_live='In production', leg_road='Roadmap',
    ind_eyebrow='04 — Industries',
    ind_h2='For businesses that <em>run every day.</em>',
    inds=[('fnb', 'F&B', 'Short and split shifts, seasonal staff and store chains.'),
          ('retail', 'Retail', 'Many points of sale, rotating shifts, holiday-aware pay.'),
          ('mfg', 'Manufacturing', 'Night shifts, band-based overtime, piece-rate pay.'),
          ('services', 'Services', 'Mobile staff, location-based attendance, quick approvals.'),
          ('office', 'Corporate offices', 'Records, contracts, KPI and multi-level approvals.')],
    ind_note='Line illustrations. Real photography will be added once customers approve publishing it.',
    tech_eyebrow='05 — Technology and capabilities',
    tech_h2='A platform built to <em>run for real.</em>',
    techs=[('Cloud platform', 'Containerised and deployed on cloud infrastructure, with an AWS infrastructure template and a rehearsed backup and restore procedure.'),
           ('API integration', 'An authenticated REST interface, time-clock data over several protocols (device push or server pull), Excel import and export.'),
           ('Enterprise architecture', 'Many companies on one system, role and department-scoped permissions, two-factor authentication, an action audit log.'),
           ('Data management', 'A relational database with versioned schema, soft delete, payroll period locking, and imports that always pass a preview step.'),
           ('Workflow automation', 'Company-designed forms and approval chains, automatic reminders and push notifications.'),
           ('Scalable software', 'One codebase for web and mobile, multilingual. Measured: approving attendance for 300 employees × 22 days in 47–50 seconds.')],
    tech_note='Only capabilities already present in the running system are listed.',
    co_eyebrow='06 — Company and people',
    co_h2='Engineering discipline, <em>a high standard.</em>',
    co_rows=[('Team', 'The people building BossKin work from real customer problems: understand the business first, write the software second.'),
             ('Culture', 'Verify before announcing. Write down decisions and reasons. When we are wrong, we fix it openly with a test.'),
             ('Working environment', 'Every significant change is written down; code, automated tests and documentation ship together.'),
             ('Vision and values', 'Precision, transparency, substance, durability: the values in About BossKin are the criteria for every product decision.')],
    car_h='Work with BossKin', car_p='There are no public openings right now. If you build software or know HR and payroll, send us a short introduction.',
    car_cta='Send your profile',
    news_eyebrow='07 — News and insights',
    news_h2='Knowledge <em>from real deployments.</em>',
    news_all='Read the full guides', article='Article',
    cta_h2='Let’s build better <em>businesses together.</em>',
    cta_en='Cùng xây doanh nghiệp tốt hơn.',
    cta_a='Contact BossKin', cta_b='Explore our ecosystem',
    foot_about='A technology company building an ecosystem of enterprise management software.',
    foot=[('Products', [('BossKin HRM', 'HRM_URL'), ('BossKin Workflow', '#san-pham'), ('BossKin App', '#san-pham'), ('ERP · POS · Finance · BI (roadmap)', '#san-pham')]),
          ('Solutions', [('Workforce', '#giai-phap'), ('Enterprise resources', '#giai-phap'), ('Retail and F&B', '#giai-phap'), ('Multi-branch', '#giai-phap')]),
          ('Industries', [('F&B', '#nganh'), ('Retail', '#nganh'), ('Manufacturing', '#nganh'), ('Services', '#nganh'), ('Offices', '#nganh')]),
          ('Company', [('About BossKin', '#ve-bosskin'), ('Technology', '#cong-nghe'), ('People', '#cong-ty'), ('Careers', '#cong-ty')]),
          ('News and support', [('News', '#tin-tuc'), ('Help', 'HELP_URL'), ('Log in', APP), ('Contact', 'CONTACT')])],
    copyright='BossKin. Technology for Better Business.', back='Back to top ↑',
)


def svg_icon(pid, cls=''):
    return f'<svg viewBox="0 0 48 48" aria-hidden="true"{(" class=" + chr(34) + cls + chr(34)) if cls else ""}>{GLYPH[pid]}</svg>'


def arrow():
    return '<span class="ar" aria-hidden="true">→</span>'


def hero_svg(c):
    n = c['hero_nodes']
    # desktop: 5 nút quanh lõi
    pos = [(150, 130), (150, 390), (600, 70), (1050, 130), (1050, 390)]
    core = (600, 260)
    desk = ['<svg class="hero-svg hd" viewBox="0 0 1200 520" role="img" aria-label="%s">' % E(c['fig2'])]
    desk.append('<circle class="ln dim" cx="600" cy="260" r="210"/><circle class="ln dim" cx="600" cy="260" r="130"/>')
    for i, (x, y) in enumerate(pos):
        desk.append(f'<path class="ln draw" style="animation-delay:{.3 + i * .15}s" d="M{x} {y} L{core[0]} {core[1]}"/>')
        desk.append(f'<path class="flow" style="animation-delay:{i * .4}s" d="M{x} {y} L{core[0]} {core[1]}"/>')
    for i, (x, y) in enumerate(pos):
        desk.append(f'<rect class="nd" x="{x - 92}" y="{y - 22}" width="184" height="44" rx="22"/><text x="{x}" y="{y + 5}" text-anchor="middle">{E(n[i])}</text>')
        desk.append(f'<circle class="pulse" cx="{x}" cy="{y - 36}" r="2.5" style="animation-delay:{i * .6}s"/>')
    desk.append(f'<rect class="nd" x="{core[0] - 110}" y="{core[1] - 34}" width="220" height="68" rx="34" style="stroke:#fff"/><text x="{core[0]}" y="{core[1] + 5}" text-anchor="middle" style="font-size:15px;fill:#fff">{E(c["hero_core"])}</text>')
    desk.append('</svg>')
    # điện thoại: xếp dọc
    mob = ['<svg class="hero-svg hm" viewBox="0 0 360 520" role="img" aria-label="%s">' % E(c['fig2'])]
    ys = [60, 140, 220, 300, 380]
    mob.append('<path class="ln draw" d="M60 60V440"/>')
    mob.append('<path class="flow" d="M60 60V440"/>')
    for i, y in enumerate(ys):
        mob.append(f'<path class="ln dim" d="M60 {y}H110"/><rect class="nd" x="110" y="{y - 22}" width="220" height="44" rx="22"/><text x="220" y="{y + 5}" text-anchor="middle">{E(n[i])}</text><circle class="pulse" cx="60" cy="{y}" r="3.5" style="animation-delay:{i * .5}s"/>')
    mob.append(f'<rect class="nd" x="40" y="446" width="290" height="52" rx="26" style="stroke:#fff"/><text x="185" y="478" text-anchor="middle" style="font-size:14px;fill:#fff">{E(c["hero_core"])}</text>')
    mob.append('</svg>')
    return ''.join(desk) + ''.join(mob)


def status_label(c, k):
    return {'live': c['st_live'], 'mod': c['st_mod'], 'road': c['st_road']}[k]


def products_block(c):
    lst, panels = [], []
    for i, pid in enumerate(ORDER):
        name, full, short, st, desc, bullets = c['products'][pid]
        sel = 'true' if i == 0 else 'false'
        lst.append(f'<button class="eco-item" role="tab" id="tab-{pid}" aria-selected="{sel}" aria-controls="pan-{pid}" data-id="{pid}" tabindex="{0 if i == 0 else -1}">'
                   f'{svg_icon(pid)}<span><b>{E(name)}</b><small>{E(short)}</small></span><span class="num mono">0{i + 1}</span></button>')
        if pid in RES:
            src, w, h = RES[pid]
            vis = f'<div class="eco-vis"><img src="{src}" width="{w}" height="{h}" loading="{"eager" if pid == "hrm" else "lazy"}" alt="{E(name)}" style="{"object-fit:contain;padding:14px" if pid == "app" else ""}"></div>'
        else:
            vis = f'<div class="eco-vis"><svg class="big" viewBox="0 0 48 48" aria-hidden="true">{GLYPH[pid]}</svg></div>'
        if pid == 'hrm':
            foot = f'<a class="tlink" href="{c["hrm_url"]}">{E(c["open_prod"])} {arrow()}</a><a class="tlink" href="{c["help_url"]}">{E(c["see_help"])} {arrow()}</a>'
        elif pid == 'app':
            foot = f'<a class="tlink" href="{APP}">{E(c["cta_login"])} {arrow()}</a>'
        elif pid == 'workflow':
            foot = f'<a class="tlink" href="{c["hrm_url"]}">{E(c["open_prod"])} (BossKin HRM) {arrow()}</a>'
        else:
            foot = f'<a class="tlink" href="#lien-he" data-contact>{E(c["ask"])} {arrow()}</a><span class="note">{E(c["no_page"])}</span>'
        panels.append(
            f'<div class="eco-panel" role="tabpanel" id="pan-{pid}" aria-labelledby="tab-{pid}" data-id="{pid}"{" data-on" if i == 0 else ""}>'
            f'<div class="eco-top"><span class="mono">{E(full)}</span><span class="status{" road" if st == "road" else ""}"><i></i>{E(status_label(c, st))}</span></div>'
            f'<div class="eco-body"><div><h3>{E(name)}</h3><p>{E(desc)}</p><ul>{"".join(f"<li>{E(b)}</li>" for b in bullets)}</ul></div>{vis}</div>'
            f'<div class="eco-foot">{foot}</div></div>')
    return f'<div class="eco rv"><div class="eco-list" role="tablist" aria-orientation="vertical">{"".join(lst)}</div><div class="eco-panels">{"".join(panels)}</div></div>'


def news_block(c):
    lang = c['lang']
    items = []
    for t in build_topics.TOPICS:
        if lang == 'vi':
            href, title = f'/{t["slug"]}/', t['h1']
        else:
            e = build_topics.EN[t['slug']]
            href, title = f'/en/{e["slug"]}/', e.get('h1') or e.get('title', '').split(' | ')[0]
        items.append((href, title, t['modified'], build_topics.IMAGES.get(t['slug'], 'man-tong-quan.webp')))
    f = items[0]
    feat = (f'<a class="news-feat rv" href="{f[0]}"><div class="im"><img src="/assets/{f[3].replace(".webp", "-w800.webp") if f[3] in ("man-xep-ca.webp", "man-nghi-phep.webp", "man-tong-quan.webp") else f[3]}" width="800" height="450" loading="lazy" alt=""></div>'
            f'<div class="tx"><span class="mono" style="color:var(--gray)">{E(c["article"])} · {f[2]}</span><h3>{E(f[1])}</h3><span class="tlink" style="color:var(--black)">{E(c["news_all"])} {arrow()}</span></div></a>')
    rest = ''.join(f'<a href="{h}"><span class="mono">{E(c["article"])} · {d}</span><b>{E(t)}</b>{arrow()}</a>' for h, t, d, _ in items[1:])
    return f'<div class="news">{feat}<div class="news-list rv" style="--d:.1s">{rest}</div></div>'


def sol_block(c):
    rows = []
    for i, (t, d, ps) in enumerate(c['sols']):
        chips = ''.join(f'<a class="chip{"" if p in LIVE else " road"}" href="#eco-{p}" data-go-eco="{p}"><i></i>{E(c["products"][p][0].replace("BossKin ", ""))}</a>' for p in ps)
        rows.append(f'<div class="sol-row rv" style="--d:{i * .05}s"><span class="mono">0{i + 1}</span><div><h3>{E(t)}</h3><p>{E(d)}</p></div><div class="chips">{chips}</div></div>')
    return f'<div class="sol">{"".join(rows)}</div><div class="legend"><span><i></i>{E(c["leg_live"])}</span><span><i class="h"></i>{E(c["leg_road"])}</span></div>'


def foot_href(v, c):
    if v == 'HRM_URL':
        return c['hrm_url']
    if v == 'HELP_URL':
        return c['help_url']
    if v == 'CONTACT':
        return '#lien-he'
    return v


def page(c):
    L = c['lang']
    nav_li = []
    for label, tgt in c['nav']:
        if tgt == 'mega-p':
            nav_li.append(f'<li><button type="button" data-mega="mega-p" aria-expanded="false" aria-controls="mega-p">{E(label)}</button></li>')
        else:
            nav_li.append(f'<li><a href="{tgt}">{E(label)}</a></li>')
    mega_items = ''.join(
        f'<a href="#eco-{p}" data-go-eco="{p}"><b>{svg_icon(p).replace("<svg ", "<svg width=18 height=18 fill=none stroke=currentColor stroke-width=1.4 ")}{E(c["products"][p][0])}'
        f'{"" if p in LIVE else " <span class=\"tag\">" + E(c["leg_road"]) + "</span>"}</b><span>{E(c["products"][p][2])}</span></a>' for p in ORDER)
    mpanel_links = ''.join(f'<a class="big" href="{t if not t.startswith("mega") else "#san-pham"}">{E(l)}{arrow()}</a>' for l, t in c['nav'])
    news = news_block(c)
    def foot_li(t, u):
        h = foot_href(u, c)
        return f'<li><a href="{h}">{E(t)}</a></li>'
    foot_cols = ''.join(f'<div><h4>{E(h)}</h4><ul>{"".join(foot_li(t, u) for t, u in items)}</ul></div>' for h, items in c['foot'])
    about_cols = ''.join(
        f'<div class="col rv" style="--d:{i * .08}s"><span class="mono">0{i + 1}</span>'
        f'<svg class="glyph" viewBox="0 0 96 96" aria-hidden="true">{ABOUT_GLYPH[i]}</svg>'
        f'<h3>{E(t)}</h3><p>{E(d)}</p></div>' for i, (t, d) in enumerate(c['about_cols']))
    vals = ''.join(f'<div class="rv" style="--d:{i * .06}s"><span class="mono">V.0{i + 1}</span><b>{E(t)}</b><p>{E(d)}</p></div>' for i, (t, d) in enumerate(c['values']))
    inds = ''.join(
        f'<div class="ind-card rv" style="--d:{i * .06}s"><span class="mono">0{i + 1}</span><div class="ind-art"><svg viewBox="0 0 120 120" aria-hidden="true">{IND_ART[k]}</svg></div><h3>{E(t)}</h3><p>{E(d)}</p></div>'
        for i, (k, t, d) in enumerate(c['inds']))
    techs = ''.join(f'<div class="rv" style="--d:{i * .05}s"><span class="mono">T.0{i + 1}</span><h3>{E(t)}</h3><p>{E(d)}</p></div>' for i, (t, d) in enumerate(c['techs']))
    co_rows = ''.join(f'<div class="rv"><span class="mono">{E(t)}</span><div><p>{E(d)}</p></div></div>' for t, d in c['co_rows'])
    other_alt = f'<link rel="alternate" hreflang="{c["other"]}" href="{URL[c["other"]]}">'
    ld = ('{"@context":"https://schema.org","@type":"Organization","name":"BossKin","url":"%s","logo":"%s/assets/logo-192.png",'
          '"description":"%s"}') % (SITE + '/', SITE, E(c['desc']).replace('"', '\\"'))
    return f'''<!doctype html>
<html lang="{L}">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>{E(c["title"])}</title>
<meta name="description" content="{E(c["desc"])}">
<meta name="robots" content="noindex,follow">
<link rel="canonical" href="{URL[L]}">
<link rel="alternate" hreflang="{L}" href="{URL[L]}">
{other_alt}
<meta property="og:type" content="website"><meta property="og:site_name" content="BossKin"><meta property="og:locale" content="{c["locale"]}">
<meta property="og:title" content="{E(c["title"])}"><meta property="og:description" content="{E(c["desc"])}"><meta property="og:url" content="{URL[L]}">
<meta property="og:image" content="{SITE}/assets/logo-192.png">
<meta name="theme-color" content="#171717">
<link rel="icon" href="/assets/logo-80.png">
<link rel="preload" href="/assets/fonts/be-vietnam-pro-500-latin.woff2" as="font" type="font/woff2" crossorigin>
<link rel="stylesheet" href="/assets/fonts/fonts.css">
<link rel="stylesheet" href="/company/corporate.css">
<script type="application/ld+json">{ld}</script>
</head>
<body>
<a class="skip" href="#main">{E(c["skip"])}</a>
<header class="hdr">
  <div class="wrap">
    <a class="brand" href="{URL[L]}" aria-label="BossKin"><img src="/assets/logo-80.png" width="32" height="32" alt="">BossKin</a>
    <ul class="nav" style="padding:0">{"".join(nav_li)}</ul>
    <div class="hdr-actions">
      <a class="lang" href="{c["other_url"]}" hreflang="{c["other"]}" lang="{c["other"]}">{c["other_label"]}</a>
      <a class="btn btn-solid" href="#lien-he" data-contact>{E(c["cta_contact"])}</a>
    </div>
    <button class="burger" type="button" aria-expanded="false" aria-controls="mpanel" aria-label="{E(c["open_menu"])}" data-open="{E(c["open_menu"])}" data-close="{E(c["close_menu"])}"><i></i><i></i></button>
    <div class="mega" id="mega-p" role="region" aria-label="{E(c["nav"][0][0])}">
      <div class="mega-grid">{mega_items}</div>
      <div class="mega-foot"><span>{E(c["mega_p_foot"][0])}</span><a href="#san-pham" data-go-eco="hrm">{E(c["mega_p_foot"][1])} →</a></div>
    </div>
  </div>
</header>
<nav class="mpanel dark" id="mpanel" aria-label="Menu">
  {mpanel_links}
  <div class="btn-row"><a class="btn btn-solid" href="#lien-he" data-contact>{E(c["cta_contact"])}</a><a class="btn btn-line" href="{APP}">{E(c["cta_login"])}</a></div>
  <div class="btn-row"><a class="btn btn-line" href="{c["other_url"]}" hreflang="{c["other"]}">{c["other_label"]}</a></div>
</nav>

<main id="main">
<section class="hero dark" id="dau-trang">
  <div class="wrap">
    <div class="hero-grid">
      <span class="eyebrow mono rv">{E(c["eyebrow"])}</span>
      <h1 class="rv" style="--d:.05s">{c["h1"]}</h1>
      <div class="meta rv" style="--d:.12s">
        <p class="lead">{E(c["lead"])}</p>
        <p class="en" lang="{c["other"]}">{E(c["h1_en"])}</p>
      </div>
      <div class="btn-row rv" style="--d:.18s">
        <a class="btn btn-solid" href="#ve-bosskin">{E(c["cta1"])} {arrow()}</a>
        <a class="btn btn-line" href="#lien-he" data-contact>{E(c["cta2"])}</a>
      </div>
    </div>
    <div class="figure rv" style="--d:.25s"><span class="cap mono">{E(c["fig1"])}</span>{hero_svg(c)}</div>
    <div class="win rv" style="--d:.3s"><div class="win-bar"><i></i><i></i><i></i><span class="mono">{E(c["win"])}</span></div><img src="/assets/man-tong-quan.webp" width="1600" height="900" alt="{E(c["win_alt"])}" fetchpriority="low"></div>
  </div>
</section>

<section class="light" id="ve-bosskin">
  <div class="wrap">
    <div class="sec-head"><span class="eyebrow mono rv">{E(c["about_eyebrow"])}</span><p class="statement rv" style="color:var(--black)">{c["about_statement"]}</p></div>
    <div class="cols3">{about_cols}</div>
    <h3 class="rv" style="margin-top:clamp(56px,8vw,96px)">{E(c["values_title"])}</h3>
    <div class="values" style="margin-top:28px">{vals}</div>
  </div>
</section>

<section class="dark" id="san-pham">
  <div class="wrap">
    <div class="sec-head"><span class="eyebrow mono rv">{E(c["eco_eyebrow"])}</span><h2 class="rv">{c["eco_h2"]}</h2><p class="lead rv">{E(c["eco_lead"])}</p></div>
    {products_block(c)}
  </div>
</section>

<section class="off" id="giai-phap">
  <div class="wrap">
    <div class="sec-head"><span class="eyebrow mono rv">{E(c["sol_eyebrow"])}</span><h2 class="rv wide">{c["sol_h2"]}</h2><p class="lead rv">{E(c["sol_lead"])}</p></div>
    {sol_block(c)}
  </div>
</section>

<section class="dark" id="nganh">
  <div class="wrap">
    <div class="sec-head"><span class="eyebrow mono rv">{E(c["ind_eyebrow"])}</span><h2 class="rv">{c["ind_h2"]}</h2></div>
    <div class="ind">{inds}</div>
    <p class="verified rv">{E(c["ind_note"])}</p>
  </div>
</section>

<section class="light" id="cong-nghe">
  <div class="wrap">
    <div class="sec-head"><span class="eyebrow mono rv">{E(c["tech_eyebrow"])}</span><h2 class="rv">{c["tech_h2"]}</h2></div>
    <div class="tech">{techs}</div>
    <p class="verified rv">{E(c["tech_note"])}</p>
  </div>
</section>

<section class="dark" id="cong-ty">
  <div class="wrap">
    <div class="co-grid">
      <div><span class="eyebrow mono rv">{E(c["co_eyebrow"])}</span><h2 class="rv">{c["co_h2"]}</h2></div>
      <div class="co-list">{co_rows}</div>
    </div>
    <div class="careers rv"><div><h3>{E(c["car_h"])}</h3><p style="max-width:56ch">{E(c["car_p"])}</p></div><a class="btn btn-solid" href="#lien-he" data-contact>{E(c["car_cta"])} {arrow()}</a></div>
  </div>
</section>

<section class="light" id="tin-tuc">
  <div class="wrap">
    <div class="sec-head"><span class="eyebrow mono rv">{E(c["news_eyebrow"])}</span><h2 class="rv">{c["news_h2"]}</h2></div>
    {news}
  </div>
</section>

<section class="dark cta" id="lien-he">
  <svg class="cta-ring" viewBox="0 0 400 400" aria-hidden="true"><circle cx="200" cy="200" r="190"/><circle cx="200" cy="200" r="140"/><circle cx="200" cy="200" r="90"/><circle cx="200" cy="200" r="40"/></svg>
  <div class="wrap" style="position:relative">
    <h2 class="rv">{c["cta_h2"]}</h2>
    <p class="lead rv" lang="{c["other"]}" style="margin-bottom:36px">{E(c["cta_en"])}</p>
    <div class="btn-row rv"><a class="btn btn-solid" href="mailto:bosskinhrm@gmail.com" data-contact>{E(c["cta_a"])} {arrow()}</a><a class="btn btn-line" href="#san-pham">{E(c["cta_b"])}</a></div>
    <p class="rv" style="margin-top:28px"><a class="tlink" data-phone href="tel:">&nbsp;</a></p>
  </div>
</section>
</main>

<footer class="foot">
  <div class="wrap">
    <div class="foot-grid">
      <div class="about"><a class="brand" href="{URL[L]}"><img src="/assets/logo-80.png" width="36" height="36" alt="">BossKin</a><p>{E(c["foot_about"])}</p></div>
      {foot_cols}
    </div>
    <div class="foot-base"><span>© <span id="yr">2026</span> {E(c["copyright"])}</span><a href="#dau-trang">{E(c["back"])}</a></div>
  </div>
</footer>
<script src="/site-config.js"></script>
<script src="/company/corporate.js" defer></script>
</body>
</html>
'''


def main():
    built = {k: page(C[k]) for k in ('vi', 'en')}
    if '--check' in sys.argv:
        for k, p in OUT.items():
            if not os.path.isfile(p) or open(p, encoding='utf-8').read() != built[k]:
                sys.exit(f'✘ {os.path.relpath(p, ROOT)} cũ so với tools/landing/build_corporate.py — chạy python3 tools/landing/build_corporate.py')
        print('✔ trang corporate khớp nguồn')
        return
    for k, p in OUT.items():
        os.makedirs(os.path.dirname(p), exist_ok=True)
        open(p, 'w', encoding='utf-8', newline='\n').write(built[k])
        print('đã dựng', os.path.relpath(p, ROOT))


if __name__ == '__main__':
    main()
