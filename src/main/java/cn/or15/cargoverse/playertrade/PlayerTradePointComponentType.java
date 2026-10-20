package cn.or15.cargoverse.playertrade;

/** Functional blocks attached to one player trade-point core. */
public enum PlayerTradePointComponentType {
    LOADER("loader", true),
    UNLOADER("unloader", true),
    LOADING_AREA("loading_area", true),
    UNLOADING_AREA("unloading_area", true),
    BEACON("beacon", false),
    INFORMATION_CABINET("information_cabinet", true),
    VAULT_RECEIVER("vault_receiver", true),
    INVENTORY_TERMINAL("inventory_terminal", false);

    private final String serializedName;
    private final boolean required;

    PlayerTradePointComponentType(String serializedName, boolean required) {
        this.serializedName = serializedName;
        this.required = required;
    }

    public String serializedName() {
        return serializedName;
    }

    public boolean required() {
        return required;
    }
}
