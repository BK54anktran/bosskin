package com.bosskin.service.attendance;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

import java.util.HashMap;

import static org.assertj.core.api.Assertions.assertThat;

/** Ô vị trí trong file Excel xuất bảng công: tên địa điểm đã lưu, không có thì toạ độ; có toạ độ thì gắn link Google Maps. */
class AttendanceLocationCellTest {

    private Cell cell(String name, Double lat, Double lng) throws Exception {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            CellStyle cs = wb.createCellStyle();
            Row row = wb.createSheet("s").createRow(0);
            AttendanceTimesheetExporter.locationCell(wb, new HashMap<>(), row, 0, name, lat, lng, cs);
            Cell c = row.getCell(0);
            // đọc ngay trong phạm vi workbook còn mở
            result = new Object[] {c.getStringCellValue(), c.getHyperlink() == null ? null : c.getHyperlink().getAddress()};
            return c;
        }
    }

    private Object[] result;

    @Test
    void savedNameWithCoordsKeepsNameAndLink() throws Exception {
        cell("Trụ sở", 10.7770, 106.7010);
        assertThat(result[0]).isEqualTo("Trụ sở");
        assertThat(result[1]).isEqualTo("https://www.google.com/maps?q=10.777000,106.701000");
    }

    @Test
    void noSavedNameShowsCoordinatesWithLink() throws Exception {
        cell(null, 10.14061, 105.25628);
        assertThat(result[0]).isEqualTo("10.14061, 105.25628");
        assertThat(result[1]).isEqualTo("https://www.google.com/maps?q=10.140610,105.256280");
    }

    @Test
    void nothingMeansBlankCell() throws Exception {
        cell(null, null, null);
        assertThat(result[0]).isEqualTo("");
        assertThat(result[1]).isNull();
    }

    @Test
    void savedNameWithoutCoordsHasNoLink() throws Exception {
        cell("Kho", null, null);
        assertThat(result[0]).isEqualTo("Kho");
        assertThat(result[1]).isNull();
    }
}
