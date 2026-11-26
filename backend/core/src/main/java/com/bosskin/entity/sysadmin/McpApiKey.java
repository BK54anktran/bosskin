package com.bosskin.entity.sysadmin;

import com.bosskin.entity.BaseEntity;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

/**
 * Khoá MCP của system admin (V109). Chỉ giữ SHA-256 của khoá; khoá thô hiện một lần khi tạo.
 * Khoá chỉ thao tác được trên {@link #companyIds} và trong tập {@link #permissions}.
 */
@Entity
@Table(name = "mcp_api_keys")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class McpApiKey extends BaseEntity {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "name", nullable = false, length = 100)
    private String name;

    @Column(name = "key_prefix", nullable = false, length = 16)
    private String keyPrefix;

    @Column(name = "key_hash", nullable = false, length = 64, unique = true)
    private String keyHash;

    /** System admin tạo khoá — mọi thao tác của khoá chạy dưới danh nghĩa người này (nhật ký ghi email này). */
    @Column(name = "owner_email", nullable = false, length = 100)
    private String ownerEmail;

    @Column(name = "enabled", nullable = false)
    @Builder.Default
    private boolean enabled = true;

    @Column(name = "expires_at")
    private LocalDateTime expiresAt;

    @Column(name = "last_used_at")
    private LocalDateTime lastUsedAt;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "mcp_api_key_companies", joinColumns = @JoinColumn(name = "key_id"))
    @Column(name = "company_id")
    @Builder.Default
    private Set<Long> companyIds = new HashSet<>();

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "mcp_api_key_permissions", joinColumns = @JoinColumn(name = "key_id"))
    @Column(name = "permission_code")
    @Builder.Default
    private Set<String> permissions = new HashSet<>();

    public boolean usableAt(LocalDateTime now) {
        return enabled && (expiresAt == null || expiresAt.isAfter(now));
    }
}
