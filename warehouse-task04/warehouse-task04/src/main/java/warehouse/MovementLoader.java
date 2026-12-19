package warehouse;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Reads movements from a CSV file with header
 * movement_id,sku,direction,quantity,warehouse.
 * Empty file (or header only) -> empty list. Missing columns -> empty text,
 * which the service then rejects (values are never silently filled in).
 */
public class MovementLoader {

    public static List<Movement> loadCsv(Path file) throws IOException {
        List<String> lines = Files.readAllLines(file);
        List<Movement> result = new ArrayList<>();
        for (int i = 1; i < lines.size(); i++) {          // line 0 = header
            String line = lines.get(i);
            if (line.trim().isEmpty() || line.startsWith("#")) continue;
            String[] p = line.split(",", -1);
            result.add(new Movement(col(p, 0), col(p, 1), col(p, 2), col(p, 3), col(p, 4)));
        }
        return result;
    }

    private static String col(String[] p, int i) {
        return i < p.length ? p[i].trim() : "";
    }
}
