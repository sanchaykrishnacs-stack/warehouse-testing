package warehouse;

/**
 * One stock movement exactly as read from the input. All fields are kept as raw
 * text so that bad values (e.g. quantity "abc") can be reported instead of crashing.
 */
public record Movement(String movementId, String sku, String direction,
                       String quantity, String warehouse) {
}
