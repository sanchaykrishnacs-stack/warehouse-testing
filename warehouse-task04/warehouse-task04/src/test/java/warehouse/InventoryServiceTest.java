package warehouse;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class InventoryServiceTest {

    private static Movement mv(String id, String sku, String dir, String qty, String wh) {
        return new Movement(id, sku, dir, qty, wh);
    }

    // ---------- T01 Normal ----------
    @Test
    void T01_normal_in_then_out() {
        InventoryService s = new InventoryService();
        assertTrue(s.apply(mv("M1", "SKU-001", "in", "11", "WH-B")).accepted());
        assertTrue(s.apply(mv("M2", "SKU-001", "out", "1", "WH-B")).accepted());
        assertEquals(10, s.getStock("WH-B", "SKU-001"));
    }

    // ---------- T02 Empty / missing ----------
    @Test
    void T02a_empty_file_gives_no_movements() throws Exception {
        Path f = Files.createTempFile("empty", ".csv");
        Files.writeString(f, "movement_id,sku,direction,quantity,warehouse\n");
        assertEquals(0, MovementLoader.loadCsv(f).size());
    }

    @Test
    void T02b_blank_sku_is_rejected_not_replaced() {
        InventoryService s = new InventoryService();
        Result r = s.apply(mv("M1", "", "in", "5", "WH-A"));
        assertFalse(r.accepted());
        assertTrue(r.reason().contains("sku is missing"));
        assertTrue(s.snapshot().isEmpty());
    }

    // ---------- T03 Constraint violation ----------
    @Test
    void T03_out_more_than_stock_is_rejected_and_stock_unchanged() {
        InventoryService s = new InventoryService();
        Result r = s.apply(mv("M1", "SKU-002", "out", "9", "WH-A"));
        assertFalse(r.accepted());
        assertTrue(r.reason().contains("insufficient stock"));
        assertEquals(0, s.getStock("WH-A", "SKU-002"));
    }

    // ---------- T04 Invalid values ----------
    @Test
    void T04_invalid_values_are_rejected() {
        InventoryService s = new InventoryService();
        assertFalse(s.apply(mv("A", "SKU-001", "in", "0", "WH-A")).accepted());
        assertFalse(s.apply(mv("B", "SKU-001", "in", "-5", "WH-A")).accepted());
        assertFalse(s.apply(mv("C", "SKU-001", "in", "abc", "WH-A")).accepted());
        assertFalse(s.apply(mv("D", "SKU-001", "sideways", "5", "WH-A")).accepted());
        assertTrue(s.snapshot().isEmpty());
    }

    // ---------- T05 Duplicate ID ----------
    @Test
    void T05_duplicate_movement_id_rejected() {
        InventoryService s = new InventoryService();
        assertTrue(s.apply(mv("M1", "SKU-001", "in", "5", "WH-A")).accepted());
        Result r = s.apply(mv("M1", "SKU-001", "in", "5", "WH-A"));
        assertFalse(r.accepted());
        assertTrue(r.reason().contains("duplicate"));
        assertEquals(5, s.getStock("WH-A", "SKU-001"));
    }

    // ---------- T06 Concurrent: no lost updates ----------
    @Test
    void T06_concurrent_100_adds_gives_exactly_100() throws Exception {
        InventoryService s = new InventoryService();
        runConcurrently(100, i -> s.apply(mv("C" + i, "SKU-001", "in", "1", "WH-A")));
        assertEquals(100, s.getStock("WH-A", "SKU-001"));
    }

    // ---------- T07 Concurrent: mixed in/out ----------
    @Test
    void T07_concurrent_mixed_in_out_matches_sequential_result() throws Exception {
        InventoryService s = new InventoryService();
        s.apply(mv("PRE", "SKU-001", "in", "50", "WH-A"));
        runConcurrently(100, i -> s.apply(
                mv("X" + i, "SKU-001", i % 2 == 0 ? "in" : "out", "1", "WH-A")));
        assertEquals(50, s.getStock("WH-A", "SKU-001"));   // 50 + 50 in - 50 out
    }

    // ---------- T08 Concurrent: no overselling ----------
    @Test
    void T08_concurrent_outs_never_oversell() throws Exception {
        InventoryService s = new InventoryService();
        s.apply(mv("PRE", "SKU-001", "in", "10", "WH-A"));
        AtomicInteger accepted = new AtomicInteger();
        runConcurrently(50, i -> {
            if (s.apply(mv("O" + i, "SKU-001", "out", "1", "WH-A")).accepted()) {
                accepted.incrementAndGet();
            }
        });
        assertEquals(10, accepted.get());
        assertEquals(0, s.getStock("WH-A", "SKU-001"));
    }

    // ---------- T09 Full practice dataset ----------
    @Test
    void T09_full_practice_dataset() throws Exception {
        List<Movement> all = MovementLoader.loadCsv(Path.of("data/practice-data.csv"));
        assertEquals(24, all.size());
        InventoryService s = new InventoryService();
        long accepted = all.stream().filter(m -> s.apply(m).accepted()).count();
        assertEquals(17, accepted);
        Map<String, Integer> st = s.snapshot();
        assertEquals(10, (int) st.get("WH-B|SKU-001"));
        assertEquals(4, (int) st.get("WH-A|SKU-001"));
        assertEquals(10, (int) st.get("WH-A|SKU-005"));
        assertEquals(1, (int) st.get("WH-B|SKU-008"));
        assertNull(st.get("WH-A|SKU-002"));               // every out was rejected
        assertTrue(st.values().stream().allMatch(v -> v >= 0));
    }

    // ---------- helper: start all tasks at the same moment ----------
    private interface Task { void run(int i); }

    private static void runConcurrently(int n, Task task) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(n);
        CountDownLatch ready = new CountDownLatch(n);
        CountDownLatch go = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(n);
        for (int i = 0; i < n; i++) {
            final int id = i;
            pool.submit(() -> {
                ready.countDown();
                try { go.await(); task.run(id); }
                catch (InterruptedException e) { Thread.currentThread().interrupt(); }
                finally { done.countDown(); }
            });
        }
        ready.await();
        go.countDown();
        assertTrue(done.await(10, TimeUnit.SECONDS), "threads did not finish in time");
        pool.shutdown();
    }
}
