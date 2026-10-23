package cn.or15.cargoverse.playertrade;

/** Terminal routing only: reserved types do not create inventories or implement transport. */
public enum PlayerWarehouseType {
    SOLID("solid"), LIQUID("liquid"), LIVING("living"), GAS("gas");

    private final String id;
    PlayerWarehouseType(String id) { this.id = id; }
    public String id() { return id; }
    public cn.or15.cargoverse.cargo.content.CargoKind cargoKind() {
        return cn.or15.cargoverse.cargo.content.CargoKind.require(id);
    }
    public int bit() { return 1 << ordinal(); }
    public boolean connected(int mask) { return (mask & bit()) != 0; }
    public String translationKey() { return "screen.cargoverse.player_trade_inventory.warehouse_" + id; }
    public static PlayerWarehouseType require(String id) {
        for (var type : values()) if (type.id.equals(id)) return type;
        throw new IllegalArgumentException("Unknown warehouse type " + id);
    }
    public static PlayerWarehouseType fromSaved(String id) {
        for (var type : values()) if (type.id.equals(id)) return type;
        return SOLID;
    }
}
