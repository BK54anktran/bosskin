package com.bosskin.service.descriptor;

import com.bosskin.core.CompanyFeatures;
import com.bosskin.dto.TimeclockDTO;
import com.bosskin.entity.TimeclockDevice;
import com.bosskin.repository.CompanyRepository;
import com.bosskin.repository.TimeclockDeviceRepository;
import com.bosskin.service.TimeclockService;
import com.bosskin.util.ExcelColumn;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Excel máy chấm công — CHỈ phần mô tả (hãng, số serial, tên, bật / tắt, nhận từ ngày, trạng thái). Không có địa chỉ gọi vào máy, cấu hình driver,
 * mật khẩu, token hay cách đọc dữ liệu: những thứ đó có thể thành đường kết nối ra ngoài / bí mật nên chỉ làm ở màn Máy chấm công.
 * Nhập chỉ TẠO được máy kiểu "máy đẩy lên" (ZK_ADMS, cần serial) và luôn tạo ở trạng thái TẮT — người quản lý bật ở màn hình; còn lại là sửa tên / bật tắt /
 * ngày nhận của máy đã có. Máy đã có lượt quẹt không xoá (chỉ tắt).
 */
@Component
@Order(95)
@RequiredArgsConstructor
public class TimeclockDeviceDescriptor extends CatalogDescriptor<TimeclockDeviceDescriptor.Row, TimeclockDevice> {

    private final TimeclockDeviceRepository repo;
    private final TimeclockService service;
    private final CompanyRepository companyRepo;

    @Data
    public static class Row {
        private String vendor;
        private String serialNo;
        private String name;
        private String active;
        private String acceptFrom;
        private String status;
    }

    @Override public String sheetKey() { return "excel.sheet.timeclock_device.list"; }
    @Override public String type()     { return "timeclock_device"; }

    @Override
    public List<ExcelColumn<Row>> columns() {
        return List.of(
            ExcelColumn.ofI18n("excel.col.tcDevice.vendor",     r -> r.getVendor(),     (r, v) -> r.setVendor(v)),
            ExcelColumn.ofI18n("excel.col.tcDevice.serialNo",   r -> r.getSerialNo(),   (r, v) -> r.setSerialNo(v)),
            ExcelColumn.ofI18n("excel.col.tcDevice.name",       r -> r.getName(),       (r, v) -> r.setName(v)),
            ExcelColumn.ofI18n("excel.col.tcDevice.active",     r -> r.getActive(),     (r, v) -> r.setActive(v)),
            ExcelColumn.ofI18n("excel.col.tcDevice.acceptFrom", r -> r.getAcceptFrom(), (r, v) -> r.setAcceptFrom(v)),
            ExcelColumn.readOnlyI18n("excel.col.tcDevice.status", r -> r.getStatus())
        );
    }

    @Override public Row newRow() { return new Row(); }

    @Override
    public List<Row> loadForExport(Long companyId, Long userId, Map<String, String> filters) {
        if (!enabled(companyId)) return List.of();
        List<Row> out = new ArrayList<>();
        for (TimeclockDTO.DeviceResponse d : service.listDevices(companyId, false)) {
            Row r = new Row();
            r.setVendor(d.getVendor());
            r.setSerialNo(d.getSerialNo() == null ? "" : d.getSerialNo());
            r.setName(d.getName());
            r.setActive(String.valueOf(d.isActive()));
            r.setAcceptFrom(d.getAcceptFrom() == null ? "" : d.getAcceptFrom().toString());
            r.setStatus(d.getStatus());
            out.add(r);
        }
        return out;
    }

    @Override
    public String getIdentifier(Row row) {
        String s = serial(row);
        return s.isEmpty() ? (row.getName() == null ? "" : row.getName().trim()) : s;
    }

    @Override protected String keyOf(Row row) { return keyFor(serial(row), row.getName()); }

    @Override
    protected Map<String, TimeclockDevice> existing(Long companyId) {
        Map<String, TimeclockDevice> m = new LinkedHashMap<>();
        for (TimeclockDevice d : repo.findByCompanyIdOrderByNameAsc(companyId)) {
            if (d.getSerialNo() != null && !d.getSerialNo().isBlank()) m.putIfAbsent(keyFor(d.getSerialNo().toUpperCase(Locale.ROOT), null), d);
            m.putIfAbsent(keyFor("", d.getName()), d);
        }
        return m;
    }

    @Override
    protected boolean enabled(Long companyId) {
        return companyRepo.findById(companyId).map(c -> c.hasFeature(CompanyFeatures.TIMECLOCK)).orElse(false);
    }

    @Override
    protected String missingField(Row row) {
        boolean noName = row.getName() == null || row.getName().isBlank();
        return noName && serial(row).isEmpty() ? "error.timeclock.import_identity_required" : null;
    }

    @Override
    protected String upsert(Long companyId, Row d, TimeclockDevice e, boolean dryRun) {
        LocalDate accept = null;
        if (d.getAcceptFrom() != null && !d.getAcceptFrom().isBlank()) {
            try { accept = LocalDate.parse(d.getAcceptFrom().trim()); }
            catch (Exception ex) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.accept_from_invalid"); }
        }
        if (e == null) {
            String vendor = d.getVendor() == null || d.getVendor().isBlank() ? TimeclockDevice.VENDOR_ZK_ADMS : d.getVendor().trim().toUpperCase(Locale.ROOT);
            if (!TimeclockDevice.VENDOR_ZK_ADMS.equals(vendor)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.import_vendor_unsupported|" + vendor);
            }
            if (serial(d).isEmpty()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.serial_invalid");
            if (d.getName() == null || d.getName().isBlank()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.import_identity_required");
            if (!dryRun) {
                TimeclockDTO.DeviceUpsert u = new TimeclockDTO.DeviceUpsert();
                u.setVendor(vendor);
                u.setSerialNo(serial(d));
                u.setName(d.getName().trim());
                u.setActive(false); // máy tạo từ file luôn tắt — bật ở màn Máy chấm công
                u.setAcceptFrom(accept);
                service.createDevice(companyId, u, null);
            }
            return null;
        }
        String name = d.getName() == null || d.getName().isBlank() ? e.getName() : d.getName().trim();
        Boolean active = d.getActive() == null || d.getActive().isBlank() ? null : bool(d.getActive());
        List<String> parts = new ArrayList<>();
        if (!e.getName().equals(name)) parts.add("name: " + e.getName() + " → " + name);
        if (active != null && e.isActive() != active) parts.add("active: " + e.isActive() + " → " + active);
        if (accept != null && !Objects.equals(e.getAcceptFrom(), accept)) parts.add("acceptFrom: " + e.getAcceptFrom() + " → " + accept);
        if (parts.isEmpty()) return "";
        if (!dryRun) {
            // Sửa chỉ ba trường; các phần khác của máy (mapping, pull, driver, bí mật) để trống = giữ nguyên
            TimeclockDTO.DeviceUpsert u = new TimeclockDTO.DeviceUpsert();
            u.setName(name);
            u.setActive(active);
            u.setAcceptFrom(accept);
            service.updateDevice(e.getId(), companyId, u, null);
        }
        return String.join(" | ", parts);
    }

    @Override
    protected void checkRemove(Long companyId, TimeclockDevice e) {
        throw new ResponseStatusException(HttpStatus.CONFLICT, "error.timeclock.cannot_delete");
    }

    @Override protected void remove(Long companyId, TimeclockDevice e) { checkRemove(companyId, e); }

    private static String serial(Row r) { return r.getSerialNo() == null ? "" : r.getSerialNo().trim().toUpperCase(Locale.ROOT); }

    private static String keyFor(String serial, String name) {
        return serial != null && !serial.isEmpty() ? "s:" + serial : "n:" + (name == null ? "" : name.trim().toLowerCase(Locale.ROOT));
    }

    private static boolean bool(String v) {
        String s = v.trim().toLowerCase(Locale.ROOT);
        return s.equals("true") || s.equals("1") || s.equals("x") || s.equals("yes") || s.equals("có") || s.equals("co");
    }
}
