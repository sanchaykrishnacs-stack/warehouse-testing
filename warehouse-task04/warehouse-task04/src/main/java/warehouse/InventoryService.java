package warehouse;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Keeps stock per warehouse + SKU (opening stock = 0).
 *
 * Rules (documented in README):
 *  R1 movement_id, sku, warehouse must be non-empty
 *  R2 direction must be "in" or "out"
 *  R3 quantity must be a positive whole number
 *  R4 movement_id must be unique
 *  R5 stock may never go below zero
 *
 * apply() is synchronized so concurrent callers cannot lose updates
 * or oversell stock.
 */
public class InventoryService {

    private final Map<String, Integer> stock = new TreeMap<>();
    private final Set<String> seenIds = new HashSet<>();

    public synchronized Result apply(Movement m) {
        if (isBlank(m.movementId())) return Result.rejected(m, "movement_id is missing");
        if (isBlank(m.sku()))        return Result.rejected(m, "sku is missing");
        if (isBlank(m.warehouse()))  return Result.rejected(m, "warehouse is missing");

        String dir = m.direction() == null ? "" : m.direction().trim();
        if (!dir.equals("in") && !dir.equals("out")) {
            return Result.rejected(m, "invalid direction '" + m.direction() + "' (must be in/out)");
        }

        int qty;
        try {
            qty = Integer.parseInt(m.quantity() == null ? "" : m.quantity().trim());
        } catch (NumberFormatException e) {
            return Result.rejected(m, "quantity '" + m.quantity() + "' is not a whole number");
        }
        if (qty <= 0) return Result.rejected(m, "quantity must be positive, got " + qty);

        String id = m.movementId().trim();
        if (seenIds.contains(id)) return Result.rejected(m, "duplicate movement_id " + id);

        String key = m.warehouse().trim() + "|" + m.sku().trim();
        int current = stock.getOrDefault(key, 0);
        int updated = dir.equals("in") ? current + qty : current - qty;
        if (updated < 0) {
            return Result.rejected(m, "insufficient stock: have " + current + ", out " + qty);
        }

        seenIds.add(id);
        stock.put(key, updated);
        return Result.ok(m);
    }

    public synchronized int getStock(String warehouse, String sku) {
        return stock.getOrDefault(warehouse + "|" + sku, 0);
    }

    /** Snapshot copy of all stock levels, sorted by key. */
    public synchronized Map<String, Integer> snapshot() {
        return new TreeMap<>(stock);
    }

    private static boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }
}
