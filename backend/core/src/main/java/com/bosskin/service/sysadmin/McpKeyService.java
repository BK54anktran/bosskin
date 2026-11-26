package com.bosskin.service.sysadmin;

import com.bosskin.audit.AuditService;
import com.bosskin.entity.company.Company;
import com.bosskin.entity.role.Permission;
import com.bosskin.entity.sysadmin.McpApiKey;
import com.bosskin.entity.sysadmin.SystemAdmin;
import com.bosskin.repository.company.CompanyRepository;
import com.bosskin.repository.role.PermissionRepository;
import com.bosskin.repository.sysadmin.McpApiKeyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Khoá MCP của system admin: tạo (chọn công ty + quyền), liệt kê, bật / tắt, xoá và xác thực khoá thô.
 * Khoá dạng {@code bkmcp_<43 ký tự base64url>}, DB chỉ giữ SHA-256.
 */
@Service
@RequiredArgsConstructor
public class McpKeyService {

    public static final String PREFIX = "bkmcp_";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final McpApiKeyRepository repository;
    private final CompanyRepository companyRepository;
    private final PermissionRepository permissionRepository;
    private final AuditService audit;
    private final Clock clock;

    public List<McpApiKey> list() {
        return repository.findAll().stream().sorted(Comparator.comparing(McpApiKey::getId).reversed()).toList();
    }

    /** @return [khoá đã lưu, khoá thô — chỉ trả về lần này] */
    @Transactional
    public Map.Entry<McpApiKey, String> create(String name, Collection<Long> companyIds, Collection<String> permissionCodes,
                                               LocalDateTime expiresAt, SystemAdmin owner) {
        Checked c = check(name, companyIds, permissionCodes);
        if (expiresAt != null && !expiresAt.isAfter(LocalDateTime.now(clock))) throw bad("error.mcp.expiry_past");

        byte[] rnd = new byte[32];
        RANDOM.nextBytes(rnd);
        String raw = PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(rnd);
        McpApiKey k = repository.save(McpApiKey.builder().name(c.name()).keyPrefix(raw.substring(0, 12)).keyHash(hash(raw))
            .ownerEmail(owner.getEmail()).enabled(true).expiresAt(expiresAt)
            .companyIds(new HashSet<>(c.companyIds())).permissions(new HashSet<>(c.codes())).build());
        audit.log("MCP_KEY_CREATE").entity("MCP_KEY", k.getId())
            .summary(c.name() + " · " + c.companyIds().size() + " công ty · " + c.codes().size() + " quyền").save();
        return Map.entry(k, raw);
    }

    private record Checked(String name, Set<Long> companyIds, Set<String> codes) {}

    /** Kiểm tên, công ty, quyền (dùng chung cho tạo và sửa). */
    private Checked check(String name, Collection<Long> companyIds, Collection<String> permissionCodes) {
        String n = name == null ? "" : name.trim();
        if (n.isEmpty() || n.length() > 100) throw bad("error.mcp.name_invalid");
        Set<Long> cids = companyIds == null ? Set.of() : new LinkedHashSet<>(companyIds);
        if (cids.isEmpty()) throw bad("error.mcp.companies_required");
        if (companyRepository.findAllById(cids).size() != cids.size()) throw bad("error.mcp.company_not_found");
        Set<String> codes = permissionCodes == null ? Set.of()
            : permissionCodes.stream().filter(Objects::nonNull).map(String::trim).collect(Collectors.toCollection(LinkedHashSet::new));
        if (codes.isEmpty()) throw bad("error.mcp.permissions_required");
        Set<String> known = permissionRepository.findAll().stream().map(Permission::getCode).collect(Collectors.toSet());
        for (String c : codes) if (!known.contains(c)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.mcp.permission_unknown|" + c);

        return new Checked(n, cids, codes);
    }

    /** Sửa tên, hạn, công ty, quyền; khoá thô không đổi. Hạn giữ nguyên thì không bị coi là "đã qua". */
    @Transactional
    public McpApiKey update(Long id, String name, Collection<Long> companyIds, Collection<String> permissionCodes, LocalDateTime expiresAt) {
        McpApiKey k = get(id);
        Checked c = check(name, companyIds, permissionCodes);
        if (expiresAt != null && !expiresAt.equals(k.getExpiresAt()) && !expiresAt.isAfter(LocalDateTime.now(clock))) throw bad("error.mcp.expiry_past");
        k.setName(c.name());
        k.setExpiresAt(expiresAt);
        k.getCompanyIds().clear(); k.getCompanyIds().addAll(c.companyIds());
        k.getPermissions().clear(); k.getPermissions().addAll(c.codes());
        repository.save(k);
        audit.log("MCP_KEY_UPDATE").entity("MCP_KEY", id)
            .summary(c.name() + " · " + c.companyIds().size() + " công ty · " + c.codes().size() + " quyền").save();
        return k;
    }

    @Transactional
    public McpApiKey setEnabled(Long id, boolean enabled) {
        McpApiKey k = get(id);
        k.setEnabled(enabled);
        repository.save(k);
        audit.log(enabled ? "MCP_KEY_ENABLE" : "MCP_KEY_DISABLE").entity("MCP_KEY", id).summary(k.getName()).save();
        return k;
    }

    @Transactional
    public void delete(Long id) {
        McpApiKey k = get(id);
        repository.delete(k);
        audit.log("MCP_KEY_DELETE").entity("MCP_KEY", id).summary(k.getName()).save();
    }

    /** Tìm khoá còn dùng được theo khoá thô; null nếu sai / tắt / hết hạn. So sánh theo băm nên không lộ độ dài khớp. */
    public McpApiKey authenticate(String raw) {
        if (raw == null || !raw.startsWith(PREFIX) || raw.length() > 100) return null;
        McpApiKey k = repository.findByKeyHash(hash(raw)).orElse(null);
        return k != null && k.usableAt(LocalDateTime.now(clock)) ? k : null;
    }

    @Transactional
    public void touch(Long id) {
        repository.touch(id, LocalDateTime.now(clock));
    }

    public List<Company> companiesOf(McpApiKey k) {
        return companyRepository.findAllById(k.getCompanyIds()).stream().sorted(Comparator.comparing(Company::getId)).toList();
    }

    static String hash(String raw) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(d);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private McpApiKey get(Long id) {
        return repository.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.mcp.key_not_found"));
    }
    private static ResponseStatusException bad(String k) { return new ResponseStatusException(HttpStatus.BAD_REQUEST, k); }
}
