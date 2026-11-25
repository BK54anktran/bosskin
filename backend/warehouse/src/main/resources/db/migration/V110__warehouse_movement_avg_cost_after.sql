-- Giá vốn bình quân SAU mỗi dòng sổ kho (giá trị tồn sau dòng = balance_after × avg_cost_after) — để báo cáo Nhập–Xuất–Tồn có giá trị đầu / cuối kỳ
-- mà không phải phát lại sổ. Dòng cũ được tính lại bằng cách phát lại sổ theo thứ tự id của từng (kho, hàng), đúng quy tắc StockMath:
-- nhập khi tồn ≤ 0 → giá = giá nhập; nhập khi tồn > 0 → bình quân gia quyền; xuất giữ giá bình quân.
ALTER TABLE `wh_stock_movements` ADD COLUMN `avg_cost_after` decimal(18,4) NOT NULL DEFAULT 0 AFTER `balance_after`;

SET SESSION cte_max_recursion_depth = 10000000;

UPDATE `wh_stock_movements` m
JOIN (
  WITH RECURSIVE ordered AS (
    SELECT id, warehouse_id, item_id, quantity_delta, unit_cost, balance_after,
           ROW_NUMBER() OVER (PARTITION BY warehouse_id, item_id ORDER BY id) AS rn
    FROM `wh_stock_movements`
  ), replay AS (
    SELECT o.id, o.warehouse_id, o.item_id, o.rn, o.balance_after,
           CAST(CASE WHEN o.quantity_delta > 0 THEN o.unit_cost ELSE 0 END AS DECIMAL(18,4)) AS avg_after
    FROM ordered o WHERE o.rn = 1
    UNION ALL
    SELECT o.id, o.warehouse_id, o.item_id, o.rn, o.balance_after,
           CAST(CASE
             WHEN o.quantity_delta <= 0 THEN r.avg_after
             WHEN r.balance_after <= 0 OR o.balance_after = 0 THEN o.unit_cost
             ELSE (r.balance_after * r.avg_after + o.quantity_delta * o.unit_cost) / o.balance_after
           END AS DECIMAL(18,4))
    FROM replay r JOIN ordered o ON o.warehouse_id = r.warehouse_id AND o.item_id = r.item_id AND o.rn = r.rn + 1
  )
  SELECT id, avg_after FROM replay
) x ON x.id = m.id
SET m.avg_cost_after = x.avg_after;
