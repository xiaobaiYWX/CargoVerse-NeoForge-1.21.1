package cn.or15.cargoverse.playertrade;

/** Display facts, not logistics endpoints or a mandatory activation checklist. */
public enum PlayerTradePointReadiness {
    LOADER("loader", 0),
    UNLOADER("unloader", 1),
    LOADING_AREA("loading_area", 2),
    UNLOADING_AREA("unloading_area", 3),
    BEACON("beacon", 4),
    INFORMATION_CABINET("information_cabinet", 5),
    VAULT_RECEIVER("vault_receiver", 6),
    INVENTORY_TERMINAL("inventory_terminal", 7),
    SETTLEMENT_UNIT("settlement_unit", 8);

    private final String id;
    private final int bit;

    PlayerTradePointReadiness(String id, int bitIndex) {
        this.id = id;
        this.bit = 1 << bitIndex;
    }

    public String id() { return id; }
    /** Explicit wire bits remain stable when endpoint types are reordered or extended. */
    public int bit() { return bit; }
    public boolean present(int mask) { return (mask & bit) != 0; }
}
