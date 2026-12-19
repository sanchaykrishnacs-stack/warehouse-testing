# Warehouse Movements - Task 04: Test and Document Application

All data in this project is **SYNTHETIC / fictional**. No real customer or student records,
passwords or API keys are used.

## 1. Purpose
Tests a small warehouse stock tracker for **invalid** and **concurrent** movements and
documents how to set it up and reproduce the results.

## 2. Tools and versions
| Tool | Version |
|---|---|
| Java (JDK) | 17 or newer (developed with 21) |
| Maven | 3.8+ |
| JUnit | 5.10.2 (downloaded by Maven) |
| OS | _write yours here, e.g. Windows 11_ |

## 3. Setup and how to run
```
git clone <your-repo-url>
cd warehouse-task04

# run all tests, save the log as evidence
mvn test | tee output/test-log.txt

# run the application on the practice data
mvn compile
java -cp target/classes warehouse.Main data/practice-data.csv output
```
Optional: run on the synthetic files
```
java -cp target/classes warehouse.Main data/synthetic/synthetic-invalid.csv output/synthetic
java -cp target/classes warehouse.Main data/synthetic/synthetic-empty.csv output/synthetic
```
Run commands from the project root (the tests read `data/practice-data.csv` by relative path).

## 4. Input files
| File | What it is |
|---|---|
| `data/practice-data.csv` | Supplied practice input, 24 records, 5 fields. **Original, never edited.** |
| `data/mock-input.json` | Same 24 movements in JSON. Kept for reference; the code reads the CSV only. |
| `data/synthetic/synthetic-empty.csv` | SYNTHETIC. Header only, tests empty input. |
| `data/synthetic/synthetic-invalid.csv` | SYNTHETIC. Zero/negative/text quantity, bad direction, blank sku, oversized out, duplicate id. |

Fields: `movement_id` (text), `sku` (text), `direction` (`in`/`out`), `quantity` (units, whole number), `warehouse` (text).

## 5. Original-to-output workflow
```
data/practice-data.csv -> MovementLoader (raw text) -> InventoryService.apply() (validate + update)
        -> output/stock-report.csv        (final stock per warehouse + sku)
        -> output/rejected-movements.csv  (rejected rows with reason)
```
The loader keeps values as raw text so bad values are reported, never silently fixed.

## 6. Constraints and assumptions
1. `movement_id`, `sku`, `warehouse` must be non-empty.
2. `direction` must be `in` or `out`.
3. `quantity` must be a positive whole number.
4. `movement_id` must be unique (a repeat is rejected).
5. Stock can never go below zero (an `out` larger than current stock is rejected).
6. **Assumption:** opening stock is 0 for every warehouse + SKU.
7. Movements are processed in file order. A rejected movement changes nothing.
8. Thread safety: `InventoryService.apply()` is `synchronized`.

## 7. Validation summary
See `validation-results.csv` (columns: test_id, test_case, expected, observed, pass_fail, evidence).
Test code: `src/test/java/warehouse/InventoryServiceTest.java` (T01-T09).
Evidence: `output/test-log.txt` and the screenshots in `output/screenshots/`.

_Fill the observed / pass_fail columns from YOUR `mvn test` run. Only mark Pass if the log shows it._

## 8. Findings
With opening stock 0, **7 of the 24 practice records are rejected** (insufficient stock):
MOVEMENT-0002, 0005, 0008, 0010, 0013, 0018, 0020. For example, SKU-002 in WH-A only has
`out` movements (9, 6, 8), so it never has stock. 17 are accepted.
Final stock is in `output/stock-report.csv`. This suggests the practice data assumes an
opening balance that was not supplied.

## 9. Limitations
- In-memory only; nothing is saved between runs.
- Concurrency tested with threads in a single JVM; multiple processes or a database are not covered.
- Opening stock is assumed to be 0 (not supplied).
- Only the CSV is loaded; the JSON file is not parsed.
- Data is synthetic and small (24 records).

## 10. Changes made to the original input
None. `practice-data.csv` is unchanged. Synthetic files were added separately under `data/synthetic/`.
