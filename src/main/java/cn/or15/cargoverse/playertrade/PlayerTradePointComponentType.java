package cn.or15.cargoverse.playertrade;

/** Actual functional endpoints attached to one player trade-point core. */
public enum PlayerTradePointComponentType {
    LOADER(PlayerTradePointReadiness.LOADER),
    UNLOADER(PlayerTradePointReadiness.UNLOADER),
    BEACON(PlayerTradePointReadiness.BEACON),
    INFORMATION_CABINET(PlayerTradePointReadiness.INFORMATION_CABINET),
    VAULT_RECEIVER(PlayerTradePointReadiness.VAULT_RECEIVER),
    INVENTORY_TERMINAL(PlayerTradePointReadiness.INVENTORY_TERMINAL),
    BIO_PACKER(PlayerTradePointReadiness.BIO_PACKER);

    private final PlayerTradePointReadiness readiness;

    PlayerTradePointComponentType(PlayerTradePointReadiness readiness) {
        this.readiness = readiness;
    }

    public String serializedName() {
        return readiness.id();
    }

    public PlayerTradePointReadiness readiness() {
        return readiness;
    }
}
