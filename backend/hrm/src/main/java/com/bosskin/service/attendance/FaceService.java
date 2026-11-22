package com.bosskin.service.attendance;

import com.bosskin.core.CompanyFeatures;
import com.bosskin.core.FaceMatcher;
import com.bosskin.core.HrmCompany;
import com.bosskin.core.SecretBox;
import com.bosskin.dto.attendance.FaceDTO;
import com.bosskin.entity.company.Company;
import com.bosskin.entity.employee.Employee;
import com.bosskin.entity.attendance.EmployeeFaceTemplate;
import com.bosskin.repository.attendance.EmployeeFaceTemplateRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import com.bosskin.service.RateLimiter;

/**
 * Chấm công bằng khuôn mặt (V89, cách A): trình duyệt tính vector, máy chủ chỉ lưu (mã hoá bằng {@code FACE_SECRET}) và so khớp.
 * Vector không bao giờ ra khỏi lớp này (không trả API, không ghi nhật ký / log).
 */
@Service
@RequiredArgsConstructor
public class FaceService {

    public static final String CONSENT_VERSION = "0.1";
    private static final String PURPOSE = "face";
    private static final int ENROLL_PER_HOUR = 10;

    private final EmployeeFaceTemplateRepository repo;
    private final RateLimiter rateLimiter;
    private final com.bosskin.audit.AuditService audit;

    @Value("${app.face.secret:}") private String secret;
    @Value("${app.face.key-id:1}") private String keyId;
    @Value("${app.face.old-secret:}") private String oldSecret;
    @Value("${app.face.old-key-id:0}") private String oldKeyId;
    @Value("${app.face.model-version:faceapi-128-v1}") private String expectedModel;

    /** Kết quả so khớp của một lượt chấm. {@code distance} null khi không có mẫu. */
    public record Outcome(FaceMatcher.Result result, Double distance) {}

    public boolean configured() { return secret != null && secret.length() >= 32; }

    /** Công ty đang dùng chấm công khuôn mặt: tính năng bật + công tắc bật. */
    public boolean active(Company company) {
        return company != null && !company.disabledFeatureSet().contains(CompanyFeatures.FACE_PUNCH)
            && HrmCompany.of(company).isFacePunchEnabled();
    }

    public void requireActive(Company company) {
        CompanyFeatures.require(company, CompanyFeatures.FACE_PUNCH);
        if (!configured()) throw new ResponseStatusException(HttpStatus.CONFLICT, "error.face.not_configured");
        if (!HrmCompany.of(company).isFacePunchEnabled())
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.face.disabled");
    }

    /** Công tắc / ngưỡng khi lưu Cài đặt công ty. */
    public void validateSettings(Boolean enabled, Double threshold, String onMismatch) {
        if (Boolean.TRUE.equals(enabled) && !configured())
            throw new ResponseStatusException(HttpStatus.CONFLICT, "error.face.not_configured");
        if (threshold != null && !FaceMatcher.thresholdValid(threshold))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.face.threshold_invalid");
        if (onMismatch != null && !onMismatch.equals("FLAG") && !onMismatch.equals("BLOCK"))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.face.on_mismatch_invalid");
    }

    @Transactional(readOnly = true)
    public FaceDTO.Status status(Employee employee) {
        boolean on = active(employee.getCompany());
        var t = repo.findByEmployeeIdAndCompanyId(employee.getId(), employee.getCompany().getId()).orElse(null);
        return new FaceDTO.Status(on, t != null, on && HrmCompany.of(employee.getCompany()).isFaceRequired(),
            on && HrmCompany.of(employee.getCompany()).isPunchPhotoEnabled(), t == null ? null : t.getModelVersion(), t == null ? null : t.getUpdatedAt());
    }

    @Transactional
    public FaceDTO.Status enroll(Employee employee, FaceDTO.EnrollRequest req) {
        Company company = employee.getCompany();
        requireActive(company);
        if (!Boolean.TRUE.equals(req.getConsent()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.face.consent_required");
        if (!FaceMatcher.isValid(req.getEmbedding()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.face.embedding_invalid");
        String model = req.getModelVersion() == null ? "" : req.getModelVersion().trim();
        if (!model.equals(expectedModel))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "error.face.model_changed");
        if (!rateLimiter.tryAcquire("face-enroll:" + employee.getId(), ENROLL_PER_HOUR, 3600))
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "error.face.too_many_attempts");

        String boxed = SecretBox.encrypt(FaceMatcher.serialize(req.getEmbedding()), secret, PURPOSE);
        var t = repo.findByEmployeeIdAndCompanyId(employee.getId(), company.getId())
            .orElseGet(() -> EmployeeFaceTemplate.builder().companyId(company.getId()).employeeId(employee.getId()).build());
        t.setTemplate(boxed);
        t.setKeyId(keyId);
        t.setModelVersion(model);
        t.setConsentAt(LocalDateTime.now());
        t.setConsentVersion(CONSENT_VERSION);
        repo.save(t);
        audit.log("FACE_ENROLL").entity("EMPLOYEE", employee.getId()).summary(employee.getEmployeeCode()).save();
        return status(employee);
    }

    /** Xoá mẫu của một nhân viên (tự xoá hoặc quản lý xoá). Trả true nếu có xoá. */
    @Transactional
    public boolean delete(Employee employee, String reason) {
        int n = repo.deleteByEmployee(employee.getId(), employee.getCompany().getId());
        if (n > 0) audit.log("FACE_DELETE").entity("EMPLOYEE", employee.getId()).summary(employee.getEmployeeCode() + "|" + reason).save();
        return n > 0;
    }

    /** Xoá âm thầm khi nghỉ việc (không báo lỗi nếu không có mẫu). */
    @Transactional
    public void deleteOnResign(Employee employee) { delete(employee, "resign"); }

    /**
     * So khớp vector gửi kèm lượt chấm. Công tắc tắt → null (không áp dụng). Chưa có mẫu → NO_TEMPLATE (vẫn cho chấm), trừ khi công ty bật "bắt buộc" → 403 error.face.required.
     * Khác phiên bản mô hình → 409 model_changed. Không khớp: FLAG ghi kết quả; BLOCK → 403 error.face.mismatch.
     * Chấm công mà không gửi vector khi công ty bật = coi như không so được (NO_TEMPLATE nếu chưa đăng ký, 400 nếu đã đăng ký).
     */
    @Transactional
    public Outcome check(Employee employee, double[] embedding, String modelVersion) {
        Company company = employee.getCompany();
        if (!active(company) || !configured()) return null;
        var t = repo.findByEmployeeIdAndCompanyId(employee.getId(), company.getId()).orElse(null);
        if (t == null) {
            if (HrmCompany.of(company).isFaceRequired())
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.face.required");
            return new Outcome(FaceMatcher.Result.NO_TEMPLATE, null);
        }
        if (embedding == null)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.face.embedding_required");
        if (!FaceMatcher.isValid(embedding))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.face.embedding_invalid");
        if (modelVersion == null || !modelVersion.trim().equals(t.getModelVersion()) || !t.getModelVersion().equals(expectedModel))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "error.face.model_changed");
        double[] stored = decrypt(t);
        if (stored == null) throw new ResponseStatusException(HttpStatus.CONFLICT, "error.face.template_unreadable");
        double dist = FaceMatcher.distance(stored, embedding);
        double threshold = HrmCompany.of(company).getFaceMatchThreshold().doubleValue();
        FaceMatcher.Result r = FaceMatcher.evaluate(dist, threshold);
        Double rounded = BigDecimal.valueOf(dist).setScale(3, RoundingMode.HALF_UP).doubleValue();
        if (r == FaceMatcher.Result.MATCH) {
            if (!keyId.equals(t.getKeyId())) { // mẫu còn mã hoá bằng khoá cũ → mã hoá lại bằng khoá hiện hành
                t.setTemplate(SecretBox.encrypt(FaceMatcher.serialize(stored), secret, PURPOSE));
                t.setKeyId(keyId);
                repo.save(t);
            }
        } else {
            audit.log("FACE_MISMATCH").entity("EMPLOYEE", employee.getId()).summary(employee.getEmployeeCode()).save();
            if ("BLOCK".equals(HrmCompany.of(company).getFaceOnMismatch()))
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.face.mismatch");
        }
        return new Outcome(r, rounded);
    }

    private double[] decrypt(EmployeeFaceTemplate t) {
        String s = null;
        if (keyId.equals(t.getKeyId())) s = SecretBox.decrypt(t.getTemplate(), secret, PURPOSE);
        else if (oldSecret != null && oldSecret.length() >= 32 && oldKeyId.equals(t.getKeyId()))
            s = SecretBox.decrypt(t.getTemplate(), oldSecret, PURPOSE);
        return FaceMatcher.parse(s);
    }
}
