package com.bosskin.warehouse;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Ghi sổ ĐỒNG THỜI (tích hợp, cần Docker). Mã hoá hai lỗi từng gặp ở smoke: (1) khoá chết do INSERT IGNORE + SELECT … FOR UPDATE; (2) ghi sổ / huỷ cùng một phiếu từ
 * nhiều luồng bị thực hiện nhiều lần vì trạng thái đọc từ entity JPA cũ sau khi khoá.
 */
class PostingConcurrencyTest extends WhIntegrationTest {

    private <T> List<T> parallel(int threads, List<Callable<T>> jobs) throws Exception {
        ExecutorService ex = Executors.newFixedThreadPool(threads);
        try {
            List<Future<T>> fs = ex.invokeAll(jobs);
            List<T> out = new ArrayList<>();
            for (Future<T> f : fs) out.add(f.get());
            return out;
        } finally {
            ex.shutdownNow();
        }
    }

    @Test
    @DisplayName("Cùng một phiếu ghi sổ từ 6 luồng: đúng một lần thành công, tồn giảm đúng một lần")
    void samePostOnce() throws Exception {
        long wh = warehouse("CC1"), it = item("CC1", null, null);
        posted("RECEIPT", wh, null, line(it, 100, 10.0));
        long x = draft("ISSUE", wh, null, line(it, 7, null));
        List<Callable<Integer>> jobs = new ArrayList<>();
        for (int i = 0; i < 6; i++) jobs.add(() -> api.post(admin, B + "/documents/" + x + "/post", null).status());
        List<Integer> res = parallel(6, jobs);
        assertThat(res.stream().filter(s -> s == 200).count()).as("kết quả %s", res).isEqualTo(1);
        assertThat(res).allMatch(s -> s == 200 || s == 400);
        assertThat(qty(wh, it)).isEqualTo(93.0);
    }

    @Test
    @DisplayName("Cùng một phiếu huỷ từ 6 luồng: đúng một phiếu đảo, tồn về như trước")
    void sameCancelOnce() throws Exception {
        long wh = warehouse("CC2"), it = item("CC2", null, null);
        posted("RECEIPT", wh, null, line(it, 100, 10.0));
        long x = posted("ISSUE", wh, null, line(it, 7, null));
        List<Callable<Integer>> jobs = new ArrayList<>();
        for (int i = 0; i < 6; i++) jobs.add(() -> api.post(admin, B + "/documents/" + x + "/cancel", null).status());
        List<Integer> res = parallel(6, jobs);
        assertThat(res.stream().filter(s -> s == 200).count()).as("kết quả %s", res).isEqualTo(1);
        assertThat(qty(wh, it)).isEqualTo(100.0);
    }

    @Test
    @DisplayName("Nhiều phiếu nhập / xuất cùng một hàng ghi sổ song song: không khoá chết, tồn = tổng biến động, chuỗi số dư nối tiếp")
    void manyDocsSameItem() throws Exception {
        long wh = warehouse("CC3"), it = item("CC3", null, null);
        posted("RECEIPT", wh, null, line(it, 100, 10.0));
        List<Long> docs = new ArrayList<>();
        List<Callable<Integer>> jobs = new ArrayList<>();
        double expect = 100;
        for (int n = 0; n < 16; n++) {
            boolean receipt = n % 3 == 0;
            double q = 1 + (n % 7);
            expect += receipt ? q : -q;
            long id = draft(receipt ? "RECEIPT" : "ISSUE", wh, null, line(it, q, receipt ? 10.0 + n : null));
            jobs.add(() -> api.post(admin, B + "/documents/" + id + "/post", null).status());
        }
        List<Integer> res = parallel(8, jobs);
        assertThat(res).as("kết quả %s", res).allMatch(s -> s == 200);
        assertThat(qty(wh, it)).isEqualTo(expect);
        JsonNode led = api.get(admin, B + "/stock/ledger?itemId=" + it + "&warehouseId=" + wh + "&size=200").expectOk().body().path("entries").path("content");
        assertThat(led.size()).isEqualTo(17);
        double prev = 0;
        for (JsonNode e : led) {
            double delta = e.path("inQty").asDouble(0) - e.path("outQty").asDouble(0);
            assertThat(e.path("balanceAfter").asDouble()).isEqualTo(prev + delta);
            prev += delta;
        }
    }

    @Test
    @DisplayName("Nhiều phiếu xuất nhiều mặt hàng, thứ tự dòng ngẫu nhiên, ghi sổ song song: không khoá chết")
    void multiItemDocsNoDeadlock() throws Exception {
        long wh = warehouse("CC4");
        long[] items = {item("CC4A", null, null), item("CC4B", null, null), item("CC4C", null, null), item("CC4D", null, null)};
        Object[][] seed = new Object[4][];
        for (int i = 0; i < 4; i++) seed[i] = line(items[i], 1000, 5.0);
        posted("RECEIPT", wh, null, seed);
        List<Callable<Integer>> jobs = new ArrayList<>();
        java.util.Random rnd = new java.util.Random(7);
        int[] used = new int[4];
        for (int n = 0; n < 16; n++) {
            List<Integer> idx = new ArrayList<>(List.of(0, 1, 2, 3));
            java.util.Collections.shuffle(idx, rnd);
            Object[][] ls = new Object[3][];
            for (int k = 0; k < 3; k++) { ls[k] = line(items[idx.get(k)], 2, null); used[idx.get(k)] += 2; }
            long id = draft("ISSUE", wh, null, ls);
            jobs.add(() -> api.post(admin, B + "/documents/" + id + "/post", null).status());
        }
        List<Integer> res = parallel(8, jobs);
        assertThat(res).as("kết quả %s", res).allMatch(s -> s == 200);
        for (int i = 0; i < 4; i++) assertThat(qty(wh, items[i])).isEqualTo(1000.0 - used[i]);
    }
}
