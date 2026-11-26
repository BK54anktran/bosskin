package com.bosskin.repository.sysadmin;

import com.bosskin.entity.sysadmin.McpApiKey;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public interface McpApiKeyRepository extends JpaRepository<McpApiKey, Long> {
    Optional<McpApiKey> findByKeyHash(String keyHash);

    /** Khoá còn dùng được cho công ty này (bật, chưa hết hạn, công ty nằm trong danh sách đã chọn). */
    @Query("""
        SELECT COUNT(k) > 0 FROM McpApiKey k JOIN k.companyIds c
        WHERE k.id = :id AND c = :companyId AND k.enabled = true
          AND (k.expiresAt IS NULL OR k.expiresAt > :now)""")
    boolean isUsableFor(@Param("id") Long id, @Param("companyId") Long companyId, @Param("now") LocalDateTime now);

    @Modifying
    @Query(value = "UPDATE mcp_api_keys SET last_used_at = :at WHERE id = :id", nativeQuery = true)
    void touch(@Param("id") Long id, @Param("at") LocalDateTime at);
}
