-- Liên kết phiếu tồn (đếm) với các phiếu nhập / xuất điều chỉnh chênh lệch sinh từ nó (docs/thiet-ke/warehouse.md mục 14).
-- Không dùng source_type / source_id của wh_documents vì cặp đó duy nhất (một nguồn một phiếu), còn một phiếu tồn có thể sinh nhiều phiếu điều chỉnh qua nhiều lượt.
CREATE TABLE `wh_count_adjustments` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `company_id` bigint NOT NULL,
  `count_document_id` bigint NOT NULL,
  `adjustment_document_id` bigint NOT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_wh_countadj_doc` (`adjustment_document_id`),
  KEY `idx_wh_countadj_count` (`count_document_id`),
  KEY `idx_wh_countadj_company` (`company_id`),
  CONSTRAINT `fk_wh_countadj_count` FOREIGN KEY (`count_document_id`) REFERENCES `wh_documents` (`id`),
  CONSTRAINT `fk_wh_countadj_adjust` FOREIGN KEY (`adjustment_document_id`) REFERENCES `wh_documents` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
