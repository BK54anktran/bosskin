import 'package:bosskin/l10n/app_localizations.dart';
import 'package:bosskin_core/core/utils/text_utils.dart';

/// Nhãn loại tệp của sổ lưu trữ (mã do backend trả: `StorageRegistry` / module).
String storageCategoryLabel(AppLocalizations s, String category) => switch (category) {
      'DOCUMENT' => s.storageCategoryDocument,
      'KPI' => s.storageCategoryKpi,
      'WORKFLOW' => s.storageCategoryWorkflow,
      'EXCEL_HISTORY' => s.storageCategoryExcelHistory,
      'UPLOAD' => s.storageCategoryUpload,
      'AVATAR' => s.storageCategoryAvatar,
      'ATT_PHOTO' => s.storageCategoryAttPhoto,
      'FOLDER' => s.storageMyFiles,
      _ => s.storageCategoryOther,
    };

/// "12,3 MB · 4 tệp".
String storageUsageText(AppLocalizations s, num bytes, num files) => '${formatFileSize(bytes)} · $files ${s.adminStorageFilesUnit}';
