package cn.or15.cargoverse.playertrade;

/** Required functional blocks attached to one player trade-point core. */
public enum PlayerTradePointComponentType {
    LOADER("loader"),
    UNLOADER("unloader"),
    INVENTORY_TERMINAL("inventory_terminal"),
    BEACON("beacon");

    private final String serializedName;

    PlayerTradePointComponentType(String serializedName) {
        this.serializedName = serializedName;
    }

    public String serializedName() {
        return serializedName;
    }
}
