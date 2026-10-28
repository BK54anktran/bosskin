package com.bosskin.service;

import com.bosskin.core.CompanyFeatures;
import com.bosskin.core.CompanyZone;
import com.bosskin.entity.Company;
import com.bosskin.entity.TimeclockDevice;
import com.bosskin.repository.CompanyRepository;
import com.bosskin.repository.TimeclockDeviceRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Bộ chuyển đổi máy chấm công họ ZKTeco (giao thức ADMS / iClock, máy tự đẩy dữ liệu) — V59.
 * Chỉ làm hai việc: nhận biết máy theo số serial và đổi dòng chữ của máy thành lượt quẹt chuẩn; phần ghép vào công
 * nằm ở {@link TimeclockPunchService}. Chưa kiểm chứng trên máy thật (xem docs/thiet-ke/may-cham-cong.md).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TimeclockAdmsService {

    public static final int MAX_BODY_BYTES = 1_048_576;
    public static final int MAX_LINES = 2000;

    /** Mã người dùng, ngày, giờ — các cột sau (trạng thái, kiểu xác thực…) không dùng. Ngăn cách bằng tab hoặc khoảng trắng. */
    private static final Pattern ATTLOG = Pattern.compile(
        "^([A-Za-z0-9._-]{1,32})[\\t ]+(\\d{4}-\\d{2}-\\d{2})[ \\tT]+(\\d{2}:\\d{2}:\\d{2})(?:[\\t ].*)?$");

    private final TimeclockDeviceRepository deviceRepo;
    private final CompanyRepository companyRepo;
    private final TimeclockPunchService punchService;
    private final Clock clock;

    /** Máy đã nhận biết: dùng được khi serial đã khai báo, máy đang bật, công ty còn dùng và có tính năng. */
    public record DeviceRef(Long id, Long companyId, ZoneId zone) {}

    public static String normalizeSerial(String raw) {
        return raw == null ? "" : raw.trim().toUpperCase(Locale.ROOT);
    }

    /** Nhận biết máy theo serial và ghi nhận "đã kết nối". Trống = máy lạ / bị tắt: bỏ qua dữ liệu. */
    @Transactional
    public Optional<DeviceRef> authenticate(String serial, String ip) {
        String sn = normalizeSerial(serial);
        if (sn.isEmpty() || sn.length() > 40) return Optional.empty();
        TimeclockDevice d = deviceRepo.findBySerialNo(sn).orElse(null);
        if (d == null || !d.isActive() || !TimeclockDevice.VENDOR_ZK_ADMS.equals(d.getVendor())) {
            log.debug("Máy chấm công không dùng được (chưa khai báo hoặc đã tắt): {}", sn);
            return Optional.empty();
        }
        return refFor(d, ip);
    }

    /** Như {@link #refFor} nhưng nạp máy (và công ty) trong giao dịch — dùng cho việc nền không có phiên JPA mở sẵn. */
    @Transactional
    public Optional<DeviceRef> refForId(Long deviceId, String ip) {
        return deviceRepo.findById(deviceId).flatMap(d -> refFor(d, ip));
    }

    /**
     * Máy còn dùng được (công ty có tính năng, chưa hết hạn) — KHÔNG ghi {@code last_seen_at}: máy kiểu thăm dò / streaming chỉ được coi là
     * "còn sống" khi có bằng chứng thật (phản hồi hợp lệ), không phải vì server vừa thử gọi.
     */
    @Transactional(readOnly = true)
    public Optional<DeviceRef> usableRef(Long deviceId) {
        return deviceRepo.findById(deviceId).flatMap(d -> {
            Company company = d.getCompany();
            ZoneId zone = CompanyZone.parseOrDefault(company.getTimezone());
            LocalDate today = LocalDate.now(clock.withZone(zone));
            if (!company.hasFeature(CompanyFeatures.TIMECLOCK) || !companyRepo.existsUsable(company.getId(), today)) return Optional.empty();
            return Optional.of(new DeviceRef(d.getId(), company.getId(), zone));
        });
    }

    /** Máy đã nhận biết (theo serial hoặc mã bí mật): còn dùng được khi công ty còn có tính năng và chưa hết hạn; ghi nhận "đã kết nối". */
    @Transactional
    public Optional<DeviceRef> refFor(TimeclockDevice d, String ip) {
        String sn = d.getSerialNo() != null ? d.getSerialNo() : "#" + d.getId();
        Company company = d.getCompany();
        ZoneId zone = CompanyZone.parseOrDefault(company.getTimezone());
        LocalDate today = LocalDate.now(clock.withZone(zone));
        if (!company.hasFeature(CompanyFeatures.TIMECLOCK) || !companyRepo.existsUsable(company.getId(), today)) {
            log.debug("Công ty của máy {} không dùng được tính năng máy chấm công", sn);
            return Optional.empty();
        }
        d.setLastSeenAt(LocalDateTime.now(clock.withZone(zone)));
        d.setLastIp(ip == null ? null : ip.substring(0, Math.min(ip.length(), 45)));
        deviceRepo.save(d);
        return Optional.of(new DeviceRef(d.getId(), company.getId(), zone));
    }

    /** Một dòng ATTLOG đã đọc. */
    record ParsedPunch(String code, LocalDateTime at, String raw) {}

    static List<ParsedPunch> parse(String body) {
        List<ParsedPunch> out = new ArrayList<>();
        if (body == null) return out;
        for (String line : body.split("\\r?\\n")) {
            String t = line.trim();
            if (t.isEmpty()) continue;
            Matcher m = ATTLOG.matcher(t);
            if (!m.matches()) continue;
            try {
                out.add(new ParsedPunch(m.group(1), LocalDateTime.parse(m.group(2) + "T" + m.group(3)), t));
            } catch (RuntimeException e) {
                // ngày không hợp lệ (vd. 2026-13-40): bỏ dòng, các dòng khác vẫn nhận
            }
            if (out.size() >= MAX_LINES) break;
        }
        return out;
    }

    /**
     * Nhận một lô ATTLOG của máy. Trả số dòng đã nhận (kể cả dòng máy gửi lại hoặc bị từ chối — đều đã được lưu hoặc đã có);
     * dòng không đọc được bị bỏ. Lỗi hệ thống (CSDL…) được ném ra để máy gửi lại cả lô: lượt đã lưu không bị ghi hai lần.
     */
    public int ingest(DeviceRef device, String body) {
        List<ParsedPunch> punches = parse(body);
        punches.sort(Comparator.comparing(ParsedPunch::at));
        ZoneId previous = CompanyZone.current();
        CompanyZone.set(device.zone());   // không có người đăng nhập: tự đặt múi giờ của công ty cho "bây giờ"
        try {
            for (ParsedPunch p : punches) {
                punchService.ingest(device.id(), p.code(), p.at(), p.raw());
            }
        } finally {
            CompanyZone.set(previous);
        }
        return punches.size();
    }
}
