package com.bosskin.controller.stock;

import com.bosskin.dto.WhPage;
import com.bosskin.dto.stock.StockDTO;
import com.bosskin.entity.account.User;
import com.bosskin.service.stock.StockReportService;
import com.bosskin.service.stock.StockService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

/** API tồn kho, thẻ kho, mức dùng thực tế và tổng quan (tính năng WH_STOCK). */
@RestController
@RequestMapping("/api/v1/warehouse")
@RequiredArgsConstructor
public class StockController {

    private final StockService stock;
    private final StockReportService reports;

    @GetMapping("/stock")
    public WhPage<StockDTO.Row> stock(@AuthenticationPrincipal User user, @RequestParam(required = false) Long warehouseId, @RequestParam(required = false) Long itemId,
                                      @RequestParam(required = false) String keyword, @RequestParam(required = false) String kind, @RequestParam(required = false) String group,
                                      @RequestParam(defaultValue = "false") boolean belowMin, @RequestParam(defaultValue = "false") boolean negative,
                                      @RequestParam(defaultValue = "warehouse") String groupBy, @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "50") int size) {
        return stock.stock(user, warehouseId, itemId, keyword, kind, group, belowMin, negative, groupBy, page, size);
    }

    @GetMapping("/stock/ledger")
    public StockDTO.Ledger ledger(@AuthenticationPrincipal User user, @RequestParam Long itemId, @RequestParam(required = false) Long warehouseId,
                                  @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                  @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                  @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "50") int size) {
        return stock.ledger(user, itemId, warehouseId, from, to, page, size);
    }

    @GetMapping("/stock/cost-adjustments")
    public WhPage<StockDTO.CostAdjustment> costAdjustments(@AuthenticationPrincipal User user, @RequestParam(required = false) Long warehouseId, @RequestParam(required = false) Long itemId,
                                                           @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                                           @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                                           @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "50") int size) {
        return stock.costAdjustments(user, warehouseId, itemId, from, to, page, size);
    }

    @GetMapping("/stock/report")
    public StockDTO.Report report(@AuthenticationPrincipal User user, @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                  @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to, @RequestParam(required = false) Long warehouseId,
                                  @RequestParam(required = false) Long itemId, @RequestParam(required = false) String keyword, @RequestParam(required = false) String kind,
                                  @RequestParam(required = false) String group, @RequestParam(defaultValue = "warehouse") String groupBy,
                                  @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "50") int size) {
        return reports.report(user, from, to, warehouseId, itemId, keyword, kind, group, groupBy, page, size);
    }

    @GetMapping("/stock/usage")
    public List<StockDTO.UsageRow> usage(@AuthenticationPrincipal User user, @RequestParam(required = false) Long warehouseId, @RequestParam(required = false) Long itemId,
                                         @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from, @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                         @RequestParam(defaultValue = "month") String groupBy) {
        return stock.usage(user, warehouseId, itemId, from, to, groupBy, false);
    }

    @GetMapping("/stock/count-warnings")
    public List<StockDTO.UsageRow> warnings(@AuthenticationPrincipal User user, @RequestParam(required = false) Long warehouseId,
                                            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from, @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return stock.usage(user, warehouseId, null, from, to, "count", true);
    }

    @GetMapping("/overview")
    public StockDTO.Overview overview(@AuthenticationPrincipal User user) { return stock.overview(user); }
}
