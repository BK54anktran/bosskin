-- Khoá MCP của system admin: mỗi khoá chỉ thao tác được trên các công ty đã chọn và trong tập quyền đã chọn.
-- Khoá thô chỉ hiện một lần khi tạo; DB chỉ giữ SHA-256 (key_hash) và vài ký tự đầu (key_prefix) để nhận diện.
CREATE TABLE `mcp_api_keys` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `name` varchar(100) NOT NULL,
  `key_prefix` varchar(16) NOT NULL,
  `key_hash` char(64) NOT NULL,
  `owner_email` varchar(100) NOT NULL,
  `enabled` tinyint(1) NOT NULL DEFAULT '1',
  `expires_at` datetime(6) DEFAULT NULL,
  `last_used_at` datetime(6) DEFAULT NULL,
  `created_at` datetime(6) NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_mcp_api_keys_hash` (`key_hash`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `mcp_api_key_companies` (
  `key_id` bigint NOT NULL,
  `company_id` bigint NOT NULL,
  PRIMARY KEY (`key_id`,`company_id`),
  KEY `idx_mcp_key_companies_company` (`company_id`),
  CONSTRAINT `fk_mcp_key_companies_key` FOREIGN KEY (`key_id`) REFERENCES `mcp_api_keys` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_mcp_key_companies_company` FOREIGN KEY (`company_id`) REFERENCES `companies` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `mcp_api_key_permissions` (
  `key_id` bigint NOT NULL,
  `permission_code` varchar(50) NOT NULL,
  PRIMARY KEY (`key_id`,`permission_code`),
  CONSTRAINT `fk_mcp_key_permissions_key` FOREIGN KEY (`key_id`) REFERENCES `mcp_api_keys` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
