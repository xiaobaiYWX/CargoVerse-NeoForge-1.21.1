package cn.or15.cargoverse.cargo.transport;

public enum ItemAdmissionPolicy {
    STANDARD("standard"), EMPTY_STORAGE("empty_storage"), BLOCKED("blocked");
    private final String id;
    ItemAdmissionPolicy(String id) { this.id = id; }
    public String id() { return id; }
    public static ItemAdmissionPolicy require(String id) {
        for (var policy : values()) if (policy.id.equals(id)) return policy;
        throw new IllegalArgumentException("Unknown admission policy " + id);
    }
}
