package warehouse;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Usage: java -cp target/classes warehouse.Main [input.csv] [outputDir]
 * Defaults: data/practice-data.csv  and  output/
 * Writes: stock-report.csv, rejected-movements.csv
 */
public class Main {
    public static void main(String[] args) throws IOException {
        Path input = Path.of(args.length > 0 ? args[0] : "data/practice-data.csv");
        Path outDir = Path.of(args.length > 1 ? args[1] : "output");

        if (!Files.exists(input)) {
            System.out.println("ERROR: input file not found: " + input);
            return;
        }
        List<Movement> movements = MovementLoader.loadCsv(input);
        if (movements.isEmpty()) {
            System.out.println("Nothing to process: " + input + " has no movements.");
        }

        InventoryService service = new InventoryService();
        List<Result> rejected = new ArrayList<>();
        int accepted = 0;
        for (Movement m : movements) {
            Result r = service.apply(m);
            if (r.accepted()) accepted++; else rejected.add(r);
        }

        Files.createDirectories(outDir);
        List<String> stockLines = new ArrayList<>();
        stockLines.add("warehouse,sku,stock");
        for (Map.Entry<String, Integer> e : service.snapshot().entrySet()) {
            String[] k = e.getKey().split("\\|");
            stockLines.add(k[0] + "," + k[1] + "," + e.getValue());
        }
        Files.write(outDir.resolve("stock-report.csv"), stockLines);

        List<String> rejLines = new ArrayList<>();
        rejLines.add("movement_id,sku,direction,quantity,warehouse,reason");
        for (Result r : rejected) {
            Movement m = r.movement();
            rejLines.add(String.join(",", m.movementId(), m.sku(), m.direction(),
                    m.quantity(), m.warehouse(), r.reason()));
        }
        Files.write(outDir.resolve("rejected-movements.csv"), rejLines);

        System.out.println("Input:    " + input);
        System.out.println("Read:     " + movements.size());
        System.out.println("Accepted: " + accepted);
        System.out.println("Rejected: " + rejected.size());
        rejected.forEach(r -> System.out.println("  REJECTED " + r.movement().movementId()
                + " -> " + r.reason()));
        System.out.println("Output written to " + outDir.toAbsolutePath());
    }
}
