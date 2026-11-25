import 'wh_errors_catalog.dart';
import 'wh_errors_template.dart';
import 'wh_errors_voucher.dart';

/// Bản dịch mã lỗi backend của module Kho (gộp ba nhóm). Đăng ký lúc khởi động: registerErrorMessages(vi: whErrorMessagesVi, en: whErrorMessagesEn).
final Map<String, String> whErrorMessagesVi = {...whCatalogErrorsVi, ...whVoucherErrorsVi, ...whTemplateErrorsVi};
final Map<String, String> whErrorMessagesEn = {...whCatalogErrorsEn, ...whVoucherErrorsEn, ...whTemplateErrorsEn};
