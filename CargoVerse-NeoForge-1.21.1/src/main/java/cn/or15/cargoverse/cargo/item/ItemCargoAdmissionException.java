package cn.or15.cargoverse.cargo.item;

/** Stable user-facing reason; no inventory mutation is performed by validation. */
public final class ItemCargoAdmissionException extends IllegalArgumentException {
    private final String reason;
    public ItemCargoAdmissionException(String reason) {
        super(reason);
        this.reason = reason;
    }
    public String reason() { return reason; }
}
