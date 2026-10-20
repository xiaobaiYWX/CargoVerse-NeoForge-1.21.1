package cn.or15.cargoverse.playertrade;

import java.util.UUID;

/** Per-menu, single-use confirmation. Wall time avoids tick-rate-dependent hold lengths. */
public final class CoreRegistrationHold {
    public static final long HOLD_MILLIS = 3000, EXPIRY_MILLIS = 15000;
    public static final UUID NO_TOKEN = new UUID(0, 0);
    private Operation operation = Operation.NONE;
    private UUID token = NO_TOKEN;
    private long startedAt;

    public enum Operation { NONE, REGISTER, DEREGISTER }
    public Operation operation() { return operation; }
    public UUID token() { return token; }
    public void begin(Operation next, long now) {
        if (next == Operation.NONE) { clear(); return; }
        operation = next;
        token = UUID.randomUUID();
        startedAt = now;
    }
    public boolean consume(Operation expected, UUID suppliedToken, long now) {
        boolean matches = operation != Operation.NONE && operation == expected && token.equals(suppliedToken);
        if (!matches) return false;
        long elapsed = now - startedAt;
        clear();
        return elapsed >= HOLD_MILLIS && elapsed <= EXPIRY_MILLIS;
    }
    public void clear() { operation = Operation.NONE; token = NO_TOKEN; }
}
