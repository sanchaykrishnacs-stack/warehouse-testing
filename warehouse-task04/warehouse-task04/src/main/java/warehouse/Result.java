package warehouse;

/** Outcome of applying one movement: accepted, or rejected with a reason. */
public record Result(Movement movement, boolean accepted, String reason) {
    public static Result ok(Movement m) {
        return new Result(m, true, "OK");
    }

    public static Result rejected(Movement m, String reason) {
        return new Result(m, false, reason);
    }
}
