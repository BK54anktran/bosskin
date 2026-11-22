package com.bosskin.service.timeclock;

import com.bosskin.dto.timeclock.TimeclockDTO;
import com.bosskin.dto.timeclock.TimeclockMapping;

import java.util.List;

/**
 * Mẫu cấu hình có sẵn cho máy chấm công loại chung (V60). Chỉ là điểm xuất phát để sửa: các mẫu dựng theo tài liệu công khai
 * của từng hãng và có test trên dữ liệu mẫu tự soạn, <b>chưa mẫu nào được đối chiếu với dữ liệu thật của máy</b> ({@code verified = false}).
 * Tên hiển thị do app dịch theo {@code id}.
 */
public final class TimeclockPresets {

    private TimeclockPresets() {}

    public static List<TimeclockDTO.PresetResponse> all() {
        return List.of(
            preset("CSV_HEADER", csv(",", true, "code", "time", null, "ISO")),
            preset("CSV_EXCEL_VN", csv(",", true, "Mã", "Thời gian", null, "dd/MM/yyyy HH:mm:ss")),
            preset("ZK_ATTLOG", csv("WS", false, "1", "3", "2", "ISO")),
            preset("JSON_FLAT", json(null, "code", "time", "ISO")),
            preset("HIKVISION_EVENT", json("AcsEvent.InfoList", "employeeNoString", "time", "ISO")),
            preset("QUERY_PARAMS", query("code", "time", "ISO")),
            preset("EPOCH_JSON", json("data", "userId", "timestamp", "EPOCH_S")));
    }

    private static TimeclockDTO.PresetResponse preset(String id, TimeclockMapping m) {
        return TimeclockDTO.PresetResponse.builder().id(id).verified(false).mapping(TimeclockMappingParser.normalize(m)).build();
    }

    private static TimeclockMapping csv(String delim, boolean header, String code, String time, String date, String timeFormat) {
        TimeclockMapping m = new TimeclockMapping();
        m.setFormat(TimeclockMapping.CSV); m.setDelimiter(delim); m.setHasHeader(header);
        m.setCodeField(code); m.setTimeField(time); m.setDateField(date); m.setTimeFormat(timeFormat);
        return m;
    }

    private static TimeclockMapping json(String records, String code, String time, String timeFormat) {
        TimeclockMapping m = new TimeclockMapping();
        m.setFormat(TimeclockMapping.JSON); m.setRecordsPath(records);
        m.setCodeField(code); m.setTimeField(time); m.setTimeFormat(timeFormat);
        return m;
    }

    private static TimeclockMapping query(String code, String time, String timeFormat) {
        TimeclockMapping m = new TimeclockMapping();
        m.setFormat(TimeclockMapping.QUERY);
        m.setCodeField(code); m.setTimeField(time); m.setTimeFormat(timeFormat);
        return m;
    }
}
